# Parallel World Ticking trong UlyxSpigot (`ver/1.21.11`)

Cập nhật 27/12/2026. Nhánh `ver/1.21.11` (Purpur `#2568` / Paper `#133`, JDK `21`) tích hợp **Parallel World Ticking** tùy chọn (mặc định `enabled: false`) theo mô hình **Dynamic Per-Tick World Lease + Coordinator End-of-Tick Barrier**, cùng tồn tại an toàn với cấu hình **`purpur.yml`** (`PurpurConfig` / `PurpurWorldConfig`).

`performance.collect-world-mspt` tiếp tục chỉ bật thu thập số đo thời gian cho `/ulyx mspt world` (không kích hoạt song song hóa). Khóa cũ `asynchronous.world-ticking.{enabled, threads}` vẫn chỉ giữ tương thích/bỏ qua; cấu hình mới nằm tại `experimental.parallel-world-ticking.*`.

## Cấu hình

```yaml
experimental:
  parallel-world-ticking:
    enabled: false              # Mặc định tắt để an toàn với plugin giả định single-thread
    threads: 0                  # 0 = tự động (tối đa min(eligibleWorlds - 1, cpus - 1))
    min-active-worlds: 2        # Chỉ fan-out khi có ít nhất N world đủ điều kiện
    min-average-mspt: 0.0       # Ngưỡng MSPT trung bình để kích hoạt song song
    pinned-coordinator-worlds: [] # Danh sách tên world bắt buộc chạy trên coordinator thread
```

Thay đổi `enabled` hoặc `threads` yêu cầu restart server (`getReloadBlockedOptionsFromFile()`). Xem trạng thái thời gian thực qua `/ulyx mspt world` (sử dụng Adventure Component).

## Cách giải quyết từng điểm nghẽn đã kiểm kê

| Điểm nghẽn cũ | Cách xử lý trong UlyxSpigot |
| --- | --- |
| `HopperBlockEntity.skipHopperEvents` (`static`) | Chuyển sang cờ theo từng world `ServerLevel.ulyx$skipHopperEvents`; cô lập `CACHED_SLOTS`, `ULYX_SKIP_PULL`, `ULYX_SKIP_PUSH` (`ThreadLocal`). |
| `BlockEntity.ignoreBlockEntityUpdates` (`static`) | Chuyển sang trạng thái `ThreadLocal` an toàn song song (`ulyx$setIgnoreUpdates`). |
| `ActivationRange.maxBB` & `ActivationType.boundingBox` | Cô lập scratch state theo thread/world để tránh hai world ghi đè bounding box của nhau. |
| `CraftBlockEntityState.DISABLE_SNAPSHOT`, `CraftEventFactory` | Cô lập `sourceBlockOverride` và `LAST_BLOCK_LOCK_CHECK_EVENT` sang `ThreadLocal` có fallback an toàn khi ngoài fan-out. |
| `ChunkTaskScheduler` & `midTickTasks` xuyên world | Thêm `ServerLevel.ulyx$executeWorldMidTickTasks()` chỉ poll task của chính world đang sở hữu; cô lập hàng đợi trong `ChunkTaskScheduler`. |
| `RandomSequences` | `synchronized` trên toàn bộ 6 phương thức tra cứu/ghi công khai (`get`, `forAllSequences`, `setSeedDefaults`, `clear`, 2 overload `reset`) và 10 phương thức của `DirtyMarkingRandomSource`. |
| `ServerLevel.currentlyTickingEntity` & `Level.lastPhysicsProblem` | Theo dõi an toàn theo từng world (`ulyx$lastPhysicsProblem` `volatile`, guard trong `tickNonPassenger`/`tickPassenger` và `NeighborUpdater`). |
| `TickThread.isTickThreadFor(...)` | Dynamic Per-Tick World Lease: `ServerLevel.ulyx$acquireLease(owner)` / `ulyx$releaseLease(coordinator)`. Worker (`UlyxWorldTickThread`) chỉ pass `isTickThreadFor(world)` đối với đúng world đang giữ lease; `this.server == null` fallback về `isTickThread()` cho test standalone. |
| `Entity.handlePortal`, `unloadWorld`, scoreboard, map data | Khi `UlyxParallelWorldTicker.isInParallelFanOut()`, chuyển đổi liên world (portal transfer, `scheduledEvents`, `unload` viewer, scoreboard/map cleanup) được đẩy vào `CrossWorldBarrierQueue.WorldOutbox` gắn `loadGeneration` và thực thi tuần tự theo thứ tự xác định ở barrier cuối tick trên coordinator thread. Unload world lập tức xóa outbox và đánh dấu `ulyx$markUnloading(true)` để loại bỏ tác vụ thế hệ cũ. |
| `CraftServer.unloadWorld` | Bảo vệ bằng `TickThread.ensureGlobalCoordinatorThread(...)`: từ chối mọi thread ngoài coordinator (kể cả `UlyxWorldTickThread` và `RogueThread` khi `server == null`) hoặc khi đang trong fan-out. |
| Worker crash / `managedBlock` treo | Khi worker ném lỗi, `UlyxParallelWorldTicker` gọi `MinecraftServer.setFatalException(fatal)` (và `server.moonrise$setChunkSystemCrash(fatal)` trên `26.2`), `managedBlock` kiểm tra điều kiện thoát tức thì; `shutdown(...)` hoàn toàn idempotent. |

## Kết quả kiểm thử sống 4 world (`tools-sv/integration/test_multiworld_parallel.py`)

Số đo gốc ghi nhận trước khi rebase sang Purpur (nền Paper `#133` / `#135`, `-XX:ActiveProcessorCount=4`, `-Xmx1024m`) với 4 world (`world`, `world_nether`, `world_the_end`, và world tùy biến), chính sách hopper đối lập xen kẽ, sự kiện hủy item move, dịch chuyển liên world qua barrier, chặn `unloadWorld` trong pha fan-out, và kiểm tra bảo toàn item qua restart:

| Phiên bản | Chế độ | `parallelTicks` | `seqTicks` | `workerEvents` | `barrierOps` | `lastBarrierUs` | `avgTickMs` | `owCancel` | `owSrc/Dst` | `netherCobble` | `endIron` | `syncBlocked` | `asyncTp` | Restart |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | :---: | ---: | ---: | :---: | :---: | :---: |
| `1.21.11` | `parallel_off` | `0` | `88` | `0` | `0` | `0.0` | `60.78` | `9` | `16/0` | `32` | `16` | `false` | `true` | `PASS` |
| `1.21.11` | `parallel_on` | `88` | `0` | `16` | `352` | `32.4` | `73.50` | `8` | `16/0` | `32` | `16` | `true` | `true` | `PASS` |
| `26.2` | `parallel_off` | `0` | `88` | `0` | `0` | `0.0` | `69.00` | `7` | `16/0` | `32` | `16` | `false` | `true` | `PASS` |
| `26.2` | `parallel_on` | `88` | `0` | `18` | `352` | `8.3` | `55.69` | `9` | `16/0` | `32` | `16` | `true` | `true` | `PASS` |

*(Ghi chú: 4 world nhỏ trên máy Windows với tải hopper nhẹ dao động theo GC/lập lịch OS; `avgTickMs` trên `26.2` giảm `69.00 → 55.69 ms`, trong khi trên `1.21.11` pha `parallel_on` cao hơn do chi phí đồng bộ với tải nhỏ. Cần benchmark thực tế với nhiều player và chunk nặng trước khi bật trên server production; chạy lại probe cho bản Purpur bằng `python3 tools-sv/integration/test_multiworld_parallel.py /path/to/eula.txt --mc 1.21.11`.)*

## Cảnh báo tương thích plugin Bukkit (vì sao giữ `enabled: false` mặc định)

- Plugin lắng nghe sự kiện đồng bộ (`BlockPhysicsEvent`, `InventoryMoveItemEvent`, `EntityMoveEvent`, v.v.) có thể được gọi từ `UlyxWorldTickThread` của world đang giữ lease.
- Nếu plugin đó **đọc/ghi trực tiếp sang một world khác** hoặc thay đổi trạng thái `static`/singleton không thread-safe ngay bên trong listener, việc chạy song song có thể gây race condition hoặc kích hoạt `TickThread.ensureTickThread` / `ensureGlobalCoordinatorThread`.
- Chỉ nên bật `experimental.parallel-world-ticking.enabled: true` khi đã kiểm thử đầy đủ toàn bộ bộ plugin trên môi trường staging có nhiều world nặng.
