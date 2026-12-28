# Nghiên cứu đối chiếu Leaf & Báo cáo Tối ưu Wave 4 (`2026-12-28`)

## 1. Phạm vi & commit tham chiếu

- **Worktree kiểm toán:**
  - `ver/1.21.11` (`d:\ulyx_wt_12111`): Purpur `#2568` (`1.21.11`, JDK `21`, protocol `774`) — sau Wave 4: `151` patch, `45` tệp Java (`src/main/java/`), `5` tệp API, `124` `lists/paper.list` + `33` `lists/extra.list` = `202` dòng `lists/sources.txt`.
  - `ver/26.2` (`d:\ulyx_wt_262`): Purpur `#2633` (`26.2`, JDK `25`, protocol `776`) — sau Wave 4: `148` patch, `45` tệp Java (`src/main/java/`), `5` tệp API, `123` `lists/paper.list` + `30` `lists/extra.list` = `198` dòng `lists/sources.txt`.
- **Tham chiếu `D:\Leaf` (chỉ đọc):**
  - `origin/ver/1.21.11`: `d2ef60bf2ee05bac90637280f30273a8308a6b3a` (`2026-12-26 08:14:41 -0500`, `Backport redundant spawn list check optimization from 26.3 (#1032)`)
  - `origin/ver/26.2`: `9bf45eba62cca9de42136ba7c27e82867631b0f1` (`2026-12-19 20:19:41 -0500`, `[Port] Sync changes to 26.2 (#1023)`)
  - `ver/26.3`: `551302c55a744c1cd0880d3848fa57762a8093f2` (`2026-12-26 08:49:47 -0500`, `[ci skip] Update contribution related docs (#1039)` — chứa PR `#1034` commit `80b75b0e`: `Reuse chunk data for per-player mob caps (#1034)` và `0303-reduce-PalettedContainer-lookup-in-collisions.patch` của HaHaWTH).

---

## 2. Đối chiếu UlyxSpigot (Wave 3) vs `D:\Leaf` vs UlyxSpigot (Wave 4)

| Trụ cột | UlyxSpigot (Wave 3) | `D:\Leaf` (đối chiếu chỉ đọc) | UlyxSpigot (Wave 4) |
| --- | --- | --- | --- |
| **Idle / Bộ nhớ & Vòng đời** | `UlyxAsyncDataSaving` giữ thread cố định sống mãi; `CombatTracker` dùng list không giới hạn (`MC-301114`); `Sensing` dùng 2 `IntOpenHashSet`; `Level.blockEntityTickers` tạo `ReferenceOpenHashSet` mỗi tick; `Entity.passengers` gọi `.isEmpty()`; `PaperConfigurationTask` không theo cờ virtual-thread; thiếu cache `ServerWaypointManager` trên `1.21.11`. | `EvictingRingList` (`cap == 1` dựa vào `-1 >>> 32` wrap); `SortedArraySet.removeIf` (`0196`) bỏ `Arrays.fill(..., null)` làm giữ rác GC; `BlockEntityTickersList`; `Sensing` gộp 1 map; `ServerDebugSubscribers`, `SynchedEntityData`, `EMPTY_PASSENGERS`; `PaperConfigurationTask` virtual threads; `LivingEntity.activeEffects` empty fast-path. | Nhận các tối ưu an toàn + **sửa lỗi**: `UlyxAsyncDataSaving` bật `allowCoreThreadTimeOut(true)` (60s); `EvictingRingList` thêm guard rõ `if (cap <= 1) return 1;` (`mc-301114-*`); `SortedArraySet` giữ nguyên `Arrays.fill(..., null)` trên cả hai nhánh; thêm `ServerWaypointManager.locatorBarEnabled` (`7e34fba076`), `KeepAlive.copyForListenerHandoff` (`c39822ae08`), và `ItemStack` `captureTreeGeneration` `finally` (`#14001`) trên `1.21.11`. |
| **Player Join & Chunk Pipeline** | Không có ticket `PLAYER_JOIN`; `PlayerList` quét toàn bộ danh sách gửi info định kỳ; `ClientboundLightUpdatePacketData` cấp phát `ArrayList` + `DataLayer.copy()`; chưa gộp tối ưu `SWMRNibbleArray`, `ThreadedTicketLevelPropagator`, `SerializableChunkData`, `ClientboundLevelChunkPacketData`, `ClientboundCommandsPacket`. | Ticket `PLAYER_JOIN`; `PlayerList` bucket 600 tick; `Commands` `PlayerCommandSendEvent`; `ClientboundLightUpdatePacketData` (`0197`) dùng `ThreadLocal<byte[][]>` cố định `256` phần tử và **không xóa `null` trong `finally`**; `SWMRNibbleArray`, `ThreadedTicketLevelPropagator`, `SerializableChunkData`, `ClientboundLevelChunkPacketData`. | Tích hợp `PLAYER_JOIN` (Paper `#11398`), `sendAllPlayerInfoBuckets`, `Commands` `PlayerCommandSendEvent`, `ClientboundCommandsPacket`, `SWMRNibbleArray`, `ThreadedTicketLevelPropagator`, `SerializableChunkData`, `ClientboundLevelChunkPacketData`, và `ClientboundLightUpdatePacketData` **có tự động mở rộng `ThreadLocal<byte[][]>` + `Arrays.fill(..., null)` trong `finally`**. |
| **Networking & Packet Serialization** | `VarInt`/`VarLong` chỉ unroll 2 byte; `FriendlyByteBuf` ghi từng `long`; `Connection` luôn gọi `eventLoop.execute`; chưa có lọc gói move/motion dư trên `ServerEntity` hay bỏ qua `MapItem.update`. | `VarInt`/`VarLong` unrolled (Gale/Velocity); `FriendlyByteBuf` bulk `long[]`; Netty `lazyExecute`; `EventLoopGroupHolder` có cấu hình `io_uring`; Purpur `0165` (`Rot(0,0)` bug); Canvas `0306` lọc motion; `MapItem` skip. | Unrolled `VarInt`/`VarLong` (**giữ nguyên `VarInt.writeOld` trên `1.21.11` & `VarInt.writeSlow` trên `26.2`**); `FriendlyByteBuf` bulk `long[]`; `Connection` `lazyExecute` **opt-in `false`** (cảnh báo ProtocolLib); `EventLoopGroupHolder` **0 phụ thuộc compile-time `io_uring`**; `ServerEntity` sửa lỗi `Rot(0,0)` so với `Mth.unpackDegrees(lastSentYRot/XRot)` + reset cờ gửi + bảo toàn `FishingHook` trong filter motion opt-in; `MapItem` skip (`true`). |
| **Core Tick Power** | `CollisionUtil` gọi `blocks.get(localBlockIndex)` lặp lại; `GoalSelector` dùng `ObjectLinkedOpenHashSet`; `LocalMobCapCalculator` dùng `Object2IntOpenHashMap`; `ChunkMap.entityMap` dùng `Int2ObjectOpenHashMap`; `Minecart` luôn tạo `VehicleEntityCollisionEvent`; `Level.getBlockState(BlockPos)` bọc qua `BlockPos`; `UlyxConfig` tra tên entity bằng `String`. | `CollisionUtil` hoist `PalettedContainer.Data` (`0303`, HaHaWTH GPL-3.0-only §7(b)); `BinaryGoalSet` (**bug chèn vào `left` làm mất FIFO**); `LocalMobCapCalculator` `int[]`; `ChunkMap` `Int2ObjectLinkedOpenHashMap`; `NaturalSpawner` + `EntityGetter` + `EnderMan`; `Minecart` listener guard; `0279` (`LivingEntity.travel` **NPE bug**); **`0055` & `0226`** (rủi ro lệch vật lý/di chuyển). | Tích hợp `CollisionUtil` (kèm thông báo HaHaWTH §7(b)), `BinaryGoalSet` (**sửa chèn tại `gap`**), `LocalMobCapCalculator` `int[]`, `ChunkMap` `Int2ObjectLinkedOpenHashMap`, `NaturalSpawner`, `EntityGetter`, `EnderMan`, `LevelChunk`, `LevelTicks`, `Level.getBlockState`/`canSee`, `New/OldMinecartBehavior` listener guard, `LivingEntity.travel` **gán fallback an toàn trên `1.21.11` / bỏ qua sạch trên `26.2`**, `Entity.isClearVolume`, `WorldBorder` cache, `UlyxConfig` `EntityType` cache. **TỪ CHỐI `0055` & `0226`.** |

---

## 3. Các bản vá bị từ chối & lỗi upstream đã sửa

### Từ chối (không port)
1. **`Leaf 0055` (`0055-Skip-entity-move-if-movement-is-zero.patch`)**: nguy cơ làm lệch vật lý, đẩy entity, hoặc xung đột plugin/anticheat.
2. **`Leaf 0226` (`0226-Optimise-player-movement-checks.patch`)**: nguy cơ ảnh hưởng xác thực di chuyển phía server.

### Lỗi upstream đã khắc phục
1. **`Leaf BinaryGoalSet.add`**: tính `gap` cuối nhóm ưu tiên nhưng lại chèn tại `left`, đảo thứ tự FIFO Vanilla → **đã sửa thành chèn tại `gap`**.
2. **`Leaf 0279` (`LivingEntity.travel`)**: gọi `this.level().getFluidState(blockPos);` mà không gán lại vào biến `fluidState` → nguy cơ NPE khi `getFluidStateIfLoadedUnchecked` trả `null` → **đã gán `ulyxFluid = this.level().getFluidState(ulyxPos);` trên `1.21.11`; giữ nguyên gốc trên `26.2`**.
3. **`Leaf 0197` (`ClientboundLightUpdatePacketData`)**: mảng `ThreadLocal<byte[][]>` cố định `256` và thiếu xóa tham chiếu trong `finally` → **đã thêm tự động mở rộng mảng + `Arrays.fill(..., null)` trong `finally`**.
4. **`Purpur / Leaf 0165` (`ServerEntity`)**: kiểm tra `getYRot() == 0 && getXRot() == 0` thay vì so với góc gửi gần nhất, đồng thời không reset cờ gửi khi bỏ gói → **đã so với `Mth.unpackDegrees(this.lastSentYRot/lastSentXRot)` và đặt `flag3/flag4` (`sentPosition/sentRotation`) = `false`**.
5. **`Leaf 0196` (`SortedArraySet.removeIf`)**: bỏ `Arrays.fill(backingArray, lastIndex, len, null);` gây giữ tham chiếu GC → **đã giữ nguyên `Arrays.fill` trên cả hai nhánh**.
6. **`Leaf EvictingRingList.tableSizeFor`**: dựa vào shift-mask wrap `(-1 >>> 32)` cho `cap == 1` → **đã thêm guard tường minh `if (cap <= 1) { return 1; }`**.
7. **`EventLoopGroupHolder` (`io_uring`)**: tránh lỗi thiếu lớp `io.netty.channel.uring` trên Paper/Purpur runtime → **0 phụ thuộc compile-time**; `1.21.11` fallback thẳng kèm cảnh báo, `26.2` dùng `Class.forName` chuỗi tên lớp bắt `ClassNotFoundException | LinkageError`.
8. **`Leaf VarLong.write` / `VarInt.write` quá ngưỡng inline HotSpot C2**: bản `VarLong.write` đơn khối của Leaf dài ~540 byte bytecode (`> FreqInlineSize = 325`) khiến C2 từ chối inline và làm mọi lời gọi `ByteBuf` thoái hóa thành megamorphic (từng đo `268.90 ns/op` so với vòng lặp `30.14 ns/op` trong bộ test đa buffer), còn `ulyx$pack28Cont`/`ulyx$pack28Last` ban đầu dài 36 byte (`> MaxInlineSize = 35` đúng 1 byte) → **đã tách 2 tầng (`write` + `ulyx$writeCont`) với helper `ulyx$pack28` 33 byte (`<= 35`)**, đạt **`1.09x`** (`1.21.11`) / **`1.35x`** (`26.2`) trên `FriendlyByteBuf(PooledDirect)` và `getByteSize` **`2.02x`** (đo riêng `VarProbe2` trên JDK 25: `1.13 ns/op` so với `2.28 ns/op`).

---

## 4. Kết quả kiểm toán Red-Team (chỉ đọc)

| # | Hạng mục kiểm toán | `ver/1.21.11` | `ver/26.2` | Bằng chứng / Ghi chú |
| --- | --- | --- | --- | --- |
| 1 | Mọi tệp `.patch` trong `patches/sources/` thuần LF (0 byte CRLF) | **PASS** | **PASS** | `151` patch (`1.21.11`), `148` patch (`26.2`), `0` CRLF (cả `src/` cũng `0` CRLF). |
| 2 | Không có tham chiếu compile-time `io.netty.channel.uring` | **PASS** | **PASS** | `1.21.11`: 0 hits. `26.2`: 0 compile-time refs; 1 chuỗi literal reflective `Class.forName("io.netty.channel.uring.IoUring", false, ...)` tại `patches/sources/net/minecraft/server/network/EventLoopGroupHolder.java.patch:76`. |
| 3 | Không xóa/thu hẹp method/field public/protected/package-private hiện có (`VarInt.writeOld`/`writeSlow`, `ServerWaypointManager()`, `blockEntityTickers`, `entries`, `passengers`) | **PASS** | **PASS** | `VarInt.writeOld` (`1.21.11` base-extra:59) & `VarInt.writeSlow` (`26.2` base-extra:59) giữ nguyên; `ServerWaypointManager()` 0-arg giữ nguyên; `List<TickingBlockEntity> blockEntityTickers`, `List<CombatEntry> entries`, `ImmutableList<Entity> passengers` giữ nguyên kiểu/visibility; `FriendlyByteBuf.writeFixedSizeLongArray` cả 2 overload giữ nguyên; `ChunkMap.entityMap` giữ `Int2ObjectMap<ChunkMap.TrackedEntity>`. |
| 4 | Không port Leaf `0055` và Leaf `0226` | **PASS** | **PASS** | Quét toàn bộ dòng `+` trên `51` (`1.21.11`) / `46` (`26.2`) patch thay đổi/mới; hit duy nhất là mã Vanilla re-indent `deltaMovement.lengthSqr() == 0.0` trong `ServerEntity.java.patch`. |
| 5 | Không có lỗi NPE Leaf `0279` trong `LivingEntity.travel` | **PASS** | **PASS** | `1.21.11` `LivingEntity.java.patch:311-318` gán lại `ulyxFluid = this.level().getFluidState(ulyxPos);`; `26.2` giữ nguyên `travel` gốc. |
| 6 | `BinaryGoalSet.add` chèn tại `gap` (không phải `left`) | **PASS** | **PASS** | `1.21.11` `BinaryGoalSet.java:78-82`; `26.2` `BinaryGoalSet.java:72-76`. |
| 7 | `EvictingRingList.tableSizeFor` xử lý `cap <= 1` | **PASS** | **PASS** | `1.21.11` `EvictingRingList.java:53-55`; `26.2` `EvictingRingList.java:42-44`. |
| 8 | `ClientboundLightUpdatePacketData` tự mở rộng `ThreadLocal<byte[][]>` & xóa `null` trong `finally` | **PASS** | **PASS** | `1.21.11` lines `46-55,116-123` (init `256`); `26.2` lines `46-55,110-112` (init `64`). |
| 9 | `ServerEntity.ulyx$isUselessMoveEntityPacket` so `Mth.unpackDegrees(lastSentYRot/XRot)`, reset `flag3/flag4` (`sentPosition/sentRotation`), giữ `FishingHook` | **PASS** | **PASS** | `1.21.11` `ServerEntity.java.patch:66-71,92,107-125`; `26.2` `ServerEntity.java.patch:66-71,92,104-118`. |
| 10 | `SortedArraySet.removeIf` giữ `Arrays.fill(backingArray, lastIndex, len, null);` | **PASS** | **PASS** | `1.21.11` `SortedArraySet.java.patch:39`; `26.2` giữ nguyên `removeIf` gốc (`work/26.2/base-extra/net/minecraft/util/SortedArraySet.java:38`). |
| 11 | `Level.tickBlockEntities()` không gọi `getBlockState(ulyxTickerPos)` khi `!ulyxDisableBlockEntityTicking && !ulyxDebugChunkTicking` **và bảo toàn `shouldTickBlocksAt`** | **PASS** | **PASS** | `1.21.11` `Level.java.patch:138-143`: giữ `this.shouldTickBlocksAt(ulyxTickerPos)`, không gọi `getBlockState`. `26.2` `Level.java.patch:157`: đã sửa từ `true` về `ulyxShouldTickBlockEntity = this.shouldTickBlocksAt(ticker.getPos());`, không gọi `getBlockState`. |
| 12 | `CollisionUtil.java.patch` có thông báo HaHaWTH GPL-3.0-only §7(b) | **PASS** | **PASS** | Cả `1.21.11` (line `6`) và `26.2` (line `6`) đều giữ nguyên văn `Original patch by HaHaWTH <102713261+HaHaWTH@users.noreply.github.com> (GPL-3.0-only §7(b))`. |
| 13 | `lists/paper.list` không bị chỉnh sửa | **PASS** | **PASS** | `git diff lists/paper.list` rỗng trên cả hai nhánh. |
| 14 | `git ls-files "*.jar"` rỗng & `ROADMAP.md` không bị đụng | **PASS** | **PASS** | Cả hai lệnh rỗng trên cả hai nhánh. |
| 15 | Không lộ bí mật (token prefix API/panel) trong tệp sửa/mới | **PASS** | **PASS** | 0 hits trên toàn bộ patch, `src/`, `lists/`, và mọi tệp trong `git status --short -uall`. |

---

## 5. Kết quả build, kiểm thử, benchmark & phát hành (Bước 4)

| Hạng mục | `ver/1.21.11` | `ver/26.2` |
| --- | --- | --- |
| Clean build JAR SHA-256 | `841F5E5FD09AE95A84588BD8364E009CFE23548D7F0289CA265A892D70139A94` (`202` server, `5` API, `ApiCheck 0`, `Verified: 620`, `--version = 0.1.0`) | `872DB405E537D78A2F886E438362A846A8A487FD102371CFBD7D7F6C95D293DB` (`198` server, `5` API, `ApiCheck 0`, `Verified: 596`, `--version = 0.1.0`) |
| Regression suite (`27/27`) | **27/27 PASS** (`247` YAML keys, `241` active `UlyxConfig` fields, `123` `purpur.yml` keys, `S26 5.68x` / `-96.72%` alloc) | **27/27 PASS** (`247` YAML keys, `241` active `UlyxConfig` fields, `124` `purpur.yml` keys, `S26 4.44x` / `-96.74%` alloc) |
| ABBA microbenchmarks | `VarInt+VarLong`: `16.61 → 15.30 ns/op` (`1.09x`) · `LightUpdatePacketData`: `28.33 → 24.56 us/op` (`1.15x`) · `GoalSet-iter12`: `25.44 → 5.23 ns/op` (`4.86x`) · `Evict128-add`: `38.78 → 12.71 ns/op` (`3.05x`) · `SWMR-getSaveState-zero`: `609.57 → 31.69 ns/op` (`19.24x`) · `BlockEntityTickersList`: `0.250 vs 0.203 ms` (`0.8x`) | `VarInt+VarLong`: `24.66 → 18.26 ns/op` (`1.35x`) · `LightUpdatePacketData`: `18.17 → 18.95 us/op` (`0.96x`, giữ `Arrays.fill(..., null)`) · `GoalSet-iter12`: `18.06 → 3.99 ns/op` (`4.53x`) · `Evict128-add`: `32.24 → 5.32 ns/op` (`6.06x`) · `SWMR-getSaveState-zero`: `324.99 → 20.48 ns/op` (`15.87x`) · `BlockEntityTickersList`: `0.233 vs 0.257 ms` (`1.1x`) |
| `MultiWorldParallelProbe` (`%TEMP%`) | **PASS** (`OFF`: `62.21 ms`, `ON`: `55.07 ms`, `barrierOps=352`, `lastBarrierUs=11.5`, restart conservation PASS) | **PASS** (`OFF`: `65.87 ms`, `ON`: `55.70 ms`, `barrierOps=352`, `lastBarrierUs=12.4`, restart conservation PASS) |
| Live EULA boot time (`%TEMP%`) | `Done (15.358s)!` (`23.01s` wall, `exit_code=0`, `0` lỗi Java/Netty) | `Done (23.612s)!` (`34.25s` wall, `exit_code=0`, `0` lỗi Java/Netty) |
| Idle probe (`%TEMP%`, 65s+ sau boot) | `66.9s` rảnh · `RSS 1133.8 → 1132.7 MB` · `CPU 32.49%` (1 core, chạy song song 2 server lúc test) · `jstack`: `65` threads, **`0` `Ulyx-AsyncDataSave-*`** · `TPS 20.0` | `66.2s` rảnh · `RSS 859.1 → 843.0 MB` · `CPU 26.14%` (1 core, chạy song song 2 server lúc test) · `jstack`: `71` threads, **`0` `Ulyx-AsyncDataSave-*`** · `TPS 20.0` |
| SLP & offline TCP Login Start probe | SLP `124.08 ms` (`UlyxSpigot 1.21.11`, proto `774`) · Login Start `209.25 ms` (compression `256`, `uuid_match=true`) | SLP `124.08 ms` (`UlyxSpigot 26.2`, proto `776`) · Login Start `138.65 ms` (compression `256`, `uuid_match=true`) |
| CI run ID / Release tag | Cập nhật sau khi push trên nhánh `main` | Cập nhật sau khi push trên nhánh `main` |
| KingHost deploy status | Cập nhật sau khi chạy `kinghost-test.yml` trên nhánh `main` | Không áp dụng (workflow `kinghost-test.yml` chạy `1.21.11` JDK 21) |
