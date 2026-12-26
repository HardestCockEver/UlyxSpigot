# Báo cáo hoàn thiện Parallel World Ticking — 27/12/2026

## Kiến trúc triển khai

Đã hoàn thiện **Parallel World Ticking** tùy chọn (`experimental.parallel-world-ticking.enabled: false` mặc định) trên cả **`1.21.11`** (`#133`, JDK `21`) và **`26.2`** (`#135`, JDK `25`):

- **3 lớp mới (`org.ulyxspigot.ulyxspigot.async`):**
  - `UlyxWorldTickThread`: worker thread gắn `leasedLevel` (kế thừa `TickThread`).
  - `CrossWorldBarrierQueue`: `WorldOutbox` theo từng `ServerLevel`, gắn `loadGeneration`, xả tuần tự xác định tại barrier cuối tick trên coordinator thread; tự hủy và dọn sạch khi world bắt đầu unload.
  - `UlyxParallelWorldTicker`: điều phối fan-out theo mô hình **Dynamic Per-Tick World Lease**, chạy world nặng nhất trực tiếp trên coordinator thread, join toàn bộ worker trước khi xả barrier, và propagations exception qua `MinecraftServer.setFatalException(fatal)` (cùng `server.moonrise$setChunkSystemCrash(fatal)` trên `26.2`).
- **5 khóa YAML mới (`ulyxspigot.yml`):** `experimental.parallel-world-ticking.{enabled, threads, min-active-worlds, min-average-mspt, pinned-coordinator-worlds}` (trong đó `enabled` và `threads` nằm trong `getReloadBlockedOptionsFromFile()`). `performance.collect-world-mspt` vẫn chỉ thu thập telemetry cho `/ulyx mspt world`.
- **Cô lập scratch state & guard sở hữu:**
  - `HopperBlockEntity`: `ulyx$skipHopperEvents` theo từng `ServerLevel`, `CACHED_SLOTS`, `ULYX_SKIP_PULL` / `ULYX_SKIP_PUSH` (`ThreadLocal`).
  - `BlockEntity`: `ulyx$setIgnoreUpdates` (`ThreadLocal`).
  - `ActivationRange`, `CraftBlockEntityState`, `CraftEventFactory` (`ULYX_SOURCE_BLOCK_OVERRIDE`, `ULYX_LAST_BLOCK_LOCK_CHECK_EVENT`).
  - `ChunkTaskScheduler` & `ServerLevel.ulyx$executeWorldMidTickTasks()`: chỉ poll task của chính world đang sở hữu.
  - `RandomSequences`: `synchronized` trên toàn bộ `6` hàm công khai và `10` hàm của `DirtyMarkingRandomSource`.
  - `TickThread.ensureGlobalCoordinatorThread(...)`: từ chối mọi thread ngoài coordinator (kể cả `UlyxWorldTickThread` và `RogueThread` khi `server == null`) hoặc khi `isInParallelFanOut() == true`.
  - `ServerLevel.ulyx$getOwningThread()`: trả về `null` khi `this.server == null` (an toàn cho `Unsafe.allocateInstance` stubs trong test standalone); `TickThread.ulyx$ownsWorld` fallback về `isTickThread()`.
  - `CraftServer.unloadWorld`: gọi `ensureGlobalCoordinatorThread`, bật `ulyx$markUnloading(true)` và xóa `ulyx$barrierOutbox()`.
  - `Entity.handlePortal`, `scheduledEvents`, scoreboard/map cleanup, `ServerLevel.unload` viewer teleport: trì hoãn qua `CrossWorldBarrierQueue` khi đang trong fan-out.

## Lỗi phát hiện & đã sửa trong quá trình kiểm chứng

1. `ServerLevel.ulyx$getOwningThread()` NPE khi `this.server == null` (`ChunkWireRegression` trên `1.21.11`) → trả `null` và fallback `isTickThread()` trong `TickThread.ulyx$ownsWorld` (áp dụng đồng bộ cả `1.21.11` và `26.2`).
2. `TickThread.ensureGlobalCoordinatorThread` chưa chặn thread thường khi `MinecraftServer.getServer() == null` (`WorldOwnershipGuardRegression.java:207`) → bổ sung kiểm tra `current instanceof UlyxWorldTickThread || (server != null ? current != server.getRunningThread() : !(current instanceof TickThread))` cho cả `1.21.11` và `26.2`.
3. `UlyxConfig.java` taint tracking cho `ConfigUsageAudit` → tách helper `normalizePinnedWorlds(...)` và gán trực tiếp trong một biểu thức.
4. `MinecraftServer.java` trên `26.2` đã bỏ `fatalException` tĩnh → khôi phục `fatalException`, `throwIfFatalException()`, `setFatalException(...)`, và `managedBlock(...)` kiểm tra cả `this.chunkSystemCrash == null` để worker crash không gây deadlock.

## Kiểm thử đơn vị & kiểm thử sống 4 world

- **`1.21.11` (`python test.py --mc 1.21.11`):** **23/23 PASS** (`ConfigUsageAudit`: `241` YAML keys, `232` active `UlyxConfig` fields; `ParallelWorldScratchRegression`: PASS; `WorldOwnershipGuardRegression`: PASS).
- **`test_multiworld_parallel.py --mc 1.21.11`:**
  - `parallel_off`: `parallelTicks=0 seqTicks=88 workerEvents=0 barrierOps=0 lastBarrierUs=0.0 avgTickMs=60.78 owCancel=9 owSrc=16 owDst=0 netherCobble=32 endIron=16 syncBlocked=false asyncTp=true` → **PASS** (+ restart conservation **PASS**)
  - `parallel_on`: `parallelTicks=88 seqTicks=0 workerEvents=16 barrierOps=352 lastBarrierUs=32.4 avgTickMs=73.50 owCancel=8 owSrc=16 owDst=0 netherCobble=32 endIron=16 syncBlocked=true asyncTp=true` → **PASS** (+ restart conservation **PASS**)
- **`test_multiworld_parallel.py --mc 26.2`:**
  - `parallel_off`: `parallelTicks=0 seqTicks=88 workerEvents=0 barrierOps=0 lastBarrierUs=0.0 avgTickMs=69.00 owCancel=7 owSrc=16 owDst=0 netherCobble=32 endIron=16 syncBlocked=false asyncTp=true` → **PASS** (+ restart conservation **PASS**)
  - `parallel_on`: `parallelTicks=88 seqTicks=0 workerEvents=18 barrierOps=352 lastBarrierUs=8.3 avgTickMs=55.69 owCancel=9 owSrc=16 owDst=0 netherCobble=32 endIron=16 syncBlocked=true asyncTp=true` → **PASS** (+ restart conservation **PASS**)

## Lưu ý tương thích plugin

Giữ `experimental.parallel-world-ticking.enabled: false` làm mặc định an toàn. Các plugin Bukkit đọc/ghi chéo world hoặc dùng state `static` không thread-safe trong event listener đồng bộ có thể gặp race condition hoặc bị từ chối bởi ownership guard khi bật chế độ song song.
