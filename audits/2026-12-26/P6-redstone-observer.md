# Kiểm toán & Kế hoạch Đo Thực nghiệm Mục 4 ROADMAP — Redstone, Observer, Piston & Hopper (Prompt 6)

- **Vai trò**: `S6` (`Redstone & Observer Analyst`)
- **Nhánh làm việc**: `agent/p6-redstone`
- **Phiên bản**: `0.1.0` (cố định trong `VERSION`, định danh bằng Git commit)
- **Commit harness đã đo trên CI**: `3c55445123ac6ddeb9f611bce589d793bd8c07b7` (`3c55445123ac`, nhánh nền `main` tại `b654e3c`)
- **JAR SHA-256 (bản build CI)**: `95babfbaf3d6288909dd5fce56e5c8c8c89bc85537e0d194489951ed23cab384`
- **GitHub Actions Run thực chứng**: [`51855943409`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51855943409) (`ubuntu-latest`, Linux `amd64`, 4 vCPU, Temurin JDK `21.0.13.1`, artifact `redstone-bench-51855943409`)
- **Phối hợp phạm vi**: Báo cáo này bao quát toàn bộ bức tranh Mục 4 của `ROADMAP.md` (Prompt 6) và cung cấp harness đo/kiểm chứng chuyên sâu cho `UlyxRedstoneLimiter`, `NeighborUpdater`, `ObserverBlock`, `PistonBaseBlock`, `PoweredRailBlock` và giao tiếp redstone–hopper tại `tools-sv/bench/redstone/` (phối hợp với harness chuyên sâu hopper đầy/rảnh & bảo toàn qua restart live server của `S18` tại `tools-sv/bench/hopper/` và probe tích hợp sẵn có tại `tools-sv/integration/`).
- **Nguyên tắc bất biến**: **Không đổi độ chính xác farm để lấy TPS.** Không sửa bất kỳ giá trị mặc định nào của máy chủ; giữ mọi cờ thực nghiệm ở mặc định tắt (`false` / `-1`) cho tới khi có số liệu kiểm chứng trên tải thực.

---

## 1. Bề mặt cấu hình & Điểm móc mã nguồn hiện hành

Bảng dưới đây đối chiếu toàn bộ các khóa cấu hình trong `ulyxspigot.yml`, `UlyxConfig.java` và các bản vá `paper-server/patches/sources/` có tác động trực tiếp tới thứ tự tín hiệu redstone, observer, piston và hopper:

| Nhóm | Khóa cấu hình / Trường mã nguồn | Mặc định hiện tại | Điểm móc thực thi (`file:line`) | Tác động tới độ chính xác farm |
| --- | --- | --- | --- | --- |
| **Dây Redstone (Paper WorldConfig)** | `misc.redstone-implementation` (`WorldConfiguration.misc.redstoneImplementation`) | **`ALTERNATE_CURRENT`** *(Paper gốc: `VANILLA`)* | `paper-server/patches/sources/io/papermc/paper/configuration/WorldConfiguration.java.patch:8` | **Đổi hành vi mặc định so với Vanilla/Paper**: thay thuật toán lan truyền dây redstone sang `ALTERNATE_CURRENT` (`HORIZONTAL_FIRST_OUTWARD`), làm thay đổi thứ tự cập nhật bụi redstone, tính định hướng/vị trí (locationality) và một số máy 0-tick / instant wire. |
| **Bộ giới hạn Redstone** | `limiters.redstone.enabled` | `false` | `UlyxConfig.java:535`, `UlyxRedstoneLimiter.java:23,58` | Khi `false`: không cắt bất kỳ cập nhật nào, `maxPistonPush` giữ `12`. Khi `true`: kích hoạt đồng thời cả 7 giới hạn dưới đây và làm hỏng farm ngay khi chạm ngưỡng (xem Mục 5). |
| **Bộ giới hạn Redstone** | `limiters.redstone.maxRedstonePerTick` | `2000` *(kẹp `>= 0`)* | `NeighborUpdater.java.patch:57` → `UlyxRedstoneLimiter.tryAcquireRedstone` | Bỏ rơi `NeighborUpdater.executeUpdate` ngay giữa vòng quạt 6 hướng, để lại mạch nửa sáng/nửa tắt. Giá trị `-1` bị kẹp thành `0` gây tê liệt 100%. |
| **Bộ giới hạn Redstone** | `limiters.redstone.maxPistonPerTick`, `maxPistonPush` | `2000`, `12` *(kẹp `>= 0`)* | `PistonBaseBlock.java.patch:173,389` → `tryAcquirePiston`, `getEffectiveMaxPistonPush` | Chặn `triggerEvent` sau khi `ServerLevel.runBlockEvents` đã rút `BlockEventData` khỏi hàng đợi, làm piston kẹt cứng `EXTENDED=true` dù đã mất điện và làm lệch vị trí block farm. |
| **Bộ giới hạn Redstone** | `limiters.redstone.maxObserverPerTick`, `block-threshold.OBSERVER` | `2000`, `2000` | `ObserverBlock.java.patch:53` → `tryAcquireObserver` (`min(maxObserver, threshold)`) | Chặn `ObserverBlock.tick` sau khi `LevelTicks` đã pop tick hẹn giờ: làm mất xung cạnh lên **hoặc** bỏ lỡ cạnh xuống khiến `POWERED=true` kẹt vĩnh viễn. Các khóa `block-threshold` khác ngoài `OBSERVER` bị bỏ qua. |
| **Bộ giới hạn Redstone** | `limiters.redstone.maxHopperPerTick`, `maxDispenserPerTick`, `maxDropperPerTick` | `2000`, `2000`, `2000` | `HopperBlockEntity.java.patch:194`, `DispenserBlock.java.patch:93`, `DropperBlock.java.patch:61` | Dispenser/dropper nuốt xung kích hoạt khi vượt trần; hopper bỏ lượt đẩy/hút mà không đặt `hopperCheck` cooldown. |
| **Cập nhật hàng xóm** | Đường tắt `BlockPhysicsEvent` khi không có listener | Luôn bật | `NeighborUpdater.java.patch:59` | Chỉ bỏ cấp phát `BlockPhysicsEvent` + `CraftBlock` + `CraftBlockData` khi `HandlerList` rỗng (`length == 0`); giữ nguyên 100% thứ tự `handleNeighborChanged`. |
| **Piston** | `behavior.pistons.allowTntDuplication` | `false` | `PistonBaseBlock.java.patch:466-486` | Chỉ mở đường `allowDesync` khi danh sách block bị đẩy thực sự có `Blocks.TNT`; piston đẩy block thường vẫn giữ bản vá chống desync/dupe của Paper. |
| **Piston / Âm thanh** | `sounds.disablePistonSounds` | `false` | `PistonBaseBlock.java.patch:216,302`, `UlyxPacketFilters.java` | Chỉ tắt phát âm `PISTON_EXTEND` / `PISTON_CONTRACT`, không đổi state hay thứ tự tick. |
| **Piston / BlockEntity** | `performance.disableBlockEntityTicking` | `false` | `Level.java.patch:1213-1226` | Khi `true`, dừng mọi block entity (kể cả hopper!) ngoại trừ `Blocks.MOVING_PISTON`. Lưu ý: nhánh `ulyxMovingPiston` bỏ qua `shouldTickBlocksAt` cả khi cờ `false` để tránh kẹt hoạt ảnh ở biên vùng tick. |
| **Đường ray điện** | `performance.optimiseRails` | `false` *(comment YAML ghi sai `Recommended: true`)* | `PoweredRailBlock.java.patch:130-136`, `UlyxRailOptimizations.java:17-139` | Gọi trùng `level.hasNeighborSignal(pos)` 2 lần ở gốc, cấp phát `HashMap` mỗi lần cập nhật và không trả sớm khi `cached == true` → chậm hơn Paper gốc **+33,23%**. |
| **Nhịp tick thế giới** | `performance.ticking.world.ticksBetweenBlockTicking`, `ticksBetweenBlockEvents`, `ticksBetweenFluidTicking` | `1`, `1`, `1` | `ServerLevel.java.patch:873,882,901` | Khi `> 1`: giữ lại công việc trong `LevelTicks` / `blockEvents` (không mất việc), nhưng dồn pha sang bội số tick → phá chu kỳ 2gt/4gt của clock observer–piston. |
| **Nhịp tick thế giới** | `performance.ticking.enableEfficientTickLimiter` | `false` *(comment YAML ghi `Recommended: true`)* | `ServerLevel.java.patch:806-890` | Từ tick 100 khi quá tải kéo dài (ngoài freeze/sprint), thu hẹp số lượng `blockTicks`/`fluidTicks` mỗi tick theo ngân sách `target / 10` nhưng giữ nguyên thứ tự ưu tiên trong `LevelTicks`. Có thể trễ xung khi MSPT > 50 ms. |
| **Tạm dừng chẩn đoán** | `behavior.disableBlockTicking`, `disableBlockEvents`, `disableFluidTicking` | `false`, `false`, `false` | `ServerLevel.java.patch:873,882,901` | Ngừng rút hàng đợi tương ứng; công việc tích tụ không giới hạn, làm đứng toàn bộ observer/repeater/piston. Chỉ dùng chẩn đoán ngắn hạn. |
| **Hopper** | `performance.hoppers.enabled` | `true` | `HopperBlockEntity.java.patch:557,598,685,718` | Dùng mảng slot phẳng tạo sẵn cho rương đôi (54 ô), rút gọn `destination.isEmpty()` trừ khi đích là `HopperBlockEntity` cần nhận cooldown, và là công tắc cổng cho hai tùy chọn dưới. |
| **Hopper đầy** | `performance.hoppers.throttleFullTargetContainer` | `-1` *(comment YAML ghi `Recommended: 8`)* | `HopperBlockEntity.java.patch:557-576` | Khi `> 1` và không có `HopperInventorySearchEvent` listener: hoãn quét đẩy lặp vào cùng container đích đã đầy trong `N` tick (vẫn hút đầu vào bình thường). Giá trị `1` bị bỏ qua; khi đích vừa vơi 1 ô có thể trễ tối đa `N - 1` tick mới đẩy tiếp. |
| **Hopper rảnh** | `performance.hoppers.idle-backoff.enabled`, `max-ticks` | `false`, `8` | `HopperBlockEntity.java.patch:175-315` | Khi bật (cần `hoppers.enabled: true`, không có `HopperInventorySearchEvent` listener, `max-ticks / hopperCheck >= 2`): giãn dò 1→2→4→8 tick khi nguồn rỗng và chunk quanh phễu không có entity; tự thức dậy qua `wakeFromIdle()` khi ghi slot, đổi block state (khóa redstone) hoặc có entity rơi vào chunk. |

---

## 2. Kế hoạch đo riêng cho 5 nhóm (Kiểm chứng đồng thời 4 bất biến)

Mọi phép đo hiệu năng đều phải tuân thủ giao thức **ABBA xen kẽ** sau giai đoạn làm nóng JVM (`3` cặp ABBA warmup + tối thiểu `5` cặp ABBA đo = `10` mẫu mỗi cấu hình), cố định cùng JAR (`VERSION = 0.1.0` + SHA-256), cùng seed, cùng tham số bộ nhớ (`-Xms512m -Xmx1024m -XX:+UseG1GC` cho micro-harness; cố định heap & 75 bot trên sân phẳng view 6 / sim 4 khi đo full-server), trên world tạm tách biệt.

Mỗi nhóm bắt buộc kiểm chứng **đồng thời 4 trục bất biến**:
1. **Thứ tự tín hiệu (`Signal Order`)**
2. **Cooldown / Độ trễ chu kỳ (`Cooldown & Tick Delay`)**
3. **Sự kiện plugin phát ra (`Bukkit/Paper Plugin Events`)**
4. **Bảo toàn số lượng item & vị trí block qua restart (`Restart Conservation`)**

### 2.1. Nhóm 1 — Cập nhật hàng xóm (`NeighborUpdater` / `CollectingNeighborUpdater` / Dây & Ray Redstone)

- **Thiết kế bài đo**:
  1. *Vi mô (trong `RedstoneBenchHarness`)*: Nguồn phát xung trung tâm kích hoạt quạt 6 hướng (`level.updateNeighborsAt`) tới 6 khối nhận tín hiệu (`RedstoneLampBlock` / khối ghi thứ tự) x 15.000 lượt/vòng (`90.000` neighbor updates/mẫu), so sánh 0 listener với 1 listener `BlockPhysicsEvent`, và so sánh `limiters.redstone.enabled: false` vs `true`. Đo thêm chuỗi 10 `PoweredRailBlock` nối tiếp (`40.000` rail updates/mẫu) với `performance.optimiseRails: false` vs `true`.
  2. *Full-server*: Mạng lưới dây bụi redstone phân nhánh 15 mức năng lượng so sánh `misc.redstone-implementation: VANILLA` và `ALTERNATE_CURRENT` trên world tạm.
- **4 trục kiểm chứng bắt buộc**:
  - **Thứ tự tín hiệu**: Thứ tự 6 mặt của `NeighborUpdater.UPDATE_ORDER` phải khớp tuyệt đối `[WEST, EAST, DOWN, UP, NORTH, SOUTH]` và ngăn xếp DFS/LIFO của `CollectingNeighborUpdater` không bị đảo chiều; với ray điện, đúng 9 ray đầu (`distance 0..8`) lên `POWERED=true` và ray thứ 10 giữ `POWERED=false`.
  - **Cooldown / Độ trễ**: Lan truyền neighbor update diễn ra đồng bộ ngay trong cùng tick (`0 gt` trễ); không có mặt nào bị hoãn sang tick kế tiếp.
  - **Sự kiện plugin**: Khi không có listener `BlockPhysicsEvent`, xác nhận **0** đối tượng event được cấp phát; khi đăng ký listener hủy riêng hướng `UP`, xác nhận đủ 6 `BlockPhysicsEvent` phát ra đúng thứ tự `UPDATE_ORDER`, chỉ khối `UP` bị chặn `handleNeighborChanged`, 5 khối còn lại vẫn cập nhật; với ray điện xác nhận `BlockRedstoneEvent` phát đúng cặp mức `0 -> 15` và `15 -> 0`.
  - **Bảo toàn sau restart**: Kết hợp mạch khóa phễu bằng dây redstone (`HopperBlock.ENABLED`) đóng/mở liên tục trước khi `world.save()` và khởi động lại JVM: trạng thái `LIT`/`POWERED`/`ENABLED` và tổng item trong container khóa bởi mạch phải khớp 100%.

### 2.2. Nhóm 2 — Piston đẩy/kéo (`PistonBaseBlock` / `PistonStructureResolver` / `PistonMovingBlockEntity`)

- **Thiết kế bài đo**:
  1. *Chuỗi cấu trúc chuẩn*: Sticky piston đẩy chuỗi `SLIME_BLOCK + SLIME_BLOCK + DIAMOND_BLOCK` (và biên tối đa 12 block), hoàn tất chu kỳ `PistonMovingBlockEntity.tick` (tiến độ `0.0 -> 0.5 -> 1.0 -> đặt block đích`), sau đó ngắt nguồn kéo toàn bộ chuỗi về tọa độ gốc.
  2. *Tải farm chuẩn ROADMAP*: Dàn **128 sticky piston** đóng/ngắt 30 chu kỳ (`3.840` lần đẩy + `3.840` lần kéo = `7.680` chuyển động/mẫu) theo giao thức ABBA.
- **4 trục kiểm chứng bắt buộc**:
  - **Thứ tự tín hiệu**: Hàng đợi `ServerLevel.blockEvents` (`ObjectLinkedOpenHashSet<BlockEventData>`) thực thi FIFO theo thứ tự ghi nhận trong tick; thứ tự ghi `MOVING_PISTON` từ xa về gần (`i1 = toPush.size() - 1 .. 0`) không ghi đè block lân cận.
  - **Cooldown / Độ trễ**: Hoạt ảnh `PistonMovingBlockEntity` hoàn tất đúng sau 2 game tick (`progressO` qua `0.0 -> 0.5 -> 1.0`); trong trường hợp xung ngắn 1-tick (`id == 1` khi đầu đẩy vẫn là `MOVING_PISTON`), sticky piston thực hiện đúng cơ chế nhả block (block-spitting) chuẩn Vanilla.
  - **Sự kiện plugin**: Đếm chính xác `3.840` `BlockPistonExtendEvent` và `3.840` `BlockPistonRetractEvent`; kiểm tra danh sách `event.getBlocks()` khớp số block thực dịch chuyển; khi listener `setCancelled(true)`, mọi tọa độ block giữ nguyên tuyệt đối và server gửi `sendBlockUpdated` chống ghost-block. Kiểm chứng `allowTntDuplication: true` không bao giờ kích hoạt nhánh `allowDesync` cho block không phải `Blocks.TNT`.
  - **Bảo toàn sau restart**: Sau 30 chu kỳ đẩy/kéo và khi lưu world ngay giữa lúc piston đang giữ `MOVING_PISTON` rồi nạp lại NBT (`saveWithFullMetadata` / `loadStatic` hoặc restart process), không mất block entity đính kèm, không sinh block đôi và 128/128 khối mục tiêu nằm đúng tọa độ `+1`.

### 2.3. Nhóm 3 — Observer phát xung (`ObserverBlock` / `LevelTicks<Block>`)

- **Thiết kế bài đo**:
  1. *Vi mô chu kỳ xung đơn & đa mức ưu tiên*: Đặt `ObserverBlock` quan sát khối phía trước (`FACING`) và cấp xung ra đèn/mạch phía sau (`FACING.getOpposite()`); xếp đồng thời các `ScheduledTick` của diode/repeater (`EXTREMELY_HIGH`, `VERY_HIGH`, `HIGH`) và nhiều observer (`NORMAL`) trong cùng một tick đích trên `LevelTicks<Block>`.
  2. *Tải farm chuẩn ROADMAP*: Dàn **128 observer** chạy 30 chu kỳ kích hoạt = **`7.680` chuyển trạng thái xung** (`3.840` cạnh lên + `3.840` cạnh xuống) theo giao thức ABBA.
- **4 trục kiểm chứng bắt buộc**:
  - **Thứ tự tín hiệu**: Trong cùng một tick đến hạn trên `LevelTicks`, thứ tự thực thi bắt buộc là `EXTREMELY_HIGH (-3) -> VERY_HIGH (-2) -> HIGH (-1) -> NORMAL (0)`, và giữa hai observer cùng `TickPriority.NORMAL` phải giữ tuyệt đối thứ tự FIFO theo `subTickOrder`.
  - **Cooldown / Độ trễ**: Thay đổi hình học tại tick `t` phải phát cạnh lên (`POWERED=true`) đúng tại `t + 2` (trễ `2 gt`), giữ mức cao tại `t + 3` (độ rộng xung `2 gt`), và hạ cạnh xuống (`POWERED=false`) đúng tại `t + 4`. Trong suốt thời gian `POWERED=true` hoặc khi đã có scheduled tick chờ, biến đổi bổ sung không được xếp chồng xung kép.
  - **Sự kiện plugin**: Mỗi chu kỳ biến đổi hợp lệ phát đúng 2 `BlockRedstoneEvent`: `(old=0, new=15)` ở `t + 2` và `(old=15, new=0)` ở `t + 4` (`7.680` event cho 128 observer x 30 chu kỳ). Nếu plugin sửa `event.setNewCurrent(0)` ở cạnh lên, observer giữ `POWERED=false` và không đặt lịch cạnh xuống.
  - **Bảo toàn sau restart**: `LevelChunkTicks<Block>` lưu các `ScheduledTick` chưa chạy vào NBT chunk (`block_ticks`); nếu tắt server tại `t + 3` (lúc `ObserverBlock` đang `POWERED=true` và còn tick tắt hẹn ở `t + 4`), sau khi khởi động lại tick tắt phải chạy để trả `POWERED=false`, không để observer kẹt sáng và không làm thất thoát vật phẩm thu hoạch của farm dùng observer–piston–hopper.

### 2.4. Nhóm 4 — Hopper đầy (`HopperBlockEntity.ejectItems` / `throttleFullTargetContainer`)

- **Thiết kế bài đo**:
  - Chuỗi 3 tầng `Barrel nguồn (16 Diamond)` → `Hopper trung gian` → `Barrel đích đã lấp kín 27x64 Cobblestone`. Đo ABBA `50.000` lượt `HopperBlockEntity.pushItemsTick` giữa `throttleFullTargetContainer: -1` (A), `1` (kiểm tra biên) và `8` (B); sau đó giải phóng 1 ô ở `Barrel đích` để đo độ trễ phục hồi dòng chảy, kết hợp chạy `tools-sv/integration/test_transfers.py` (`TransferProbe.java`).
- **4 trục kiểm chứng bắt buộc**:
  - **Thứ tự tín hiệu**: Quét slot đích giữ đúng thứ tự chỉ số slot từ `0` tới `containerSize - 1` (hoặc `WorldlyContainer.getSlotsForFace`); đầu ra bị đầy **tuyệt đối không được chặn nhánh hút đầu vào (`suckInItems`)** khi bản thân hopper vẫn còn chỗ chứa.
  - **Cooldown / Độ trễ**: Nhịp hút đồ từ `Barrel nguồn` vào hopper vẫn giữ đúng `spigotConfig.hopperTransfer = 8` tick độc lập với bộ đếm `lastFullTargetProbe`. Khi `Barrel đích` vừa trống 1 ô, thời gian trễ trước lần đẩy thành công đầu tiên bị chặn trên bởi `max(cooldownTime, throttle - elapsed)` và sau khi đẩy được phải xóa ngay `fullTarget = null`.
  - **Sự kiện plugin**: Khi có listener `InventoryMoveItemEvent`, sự kiện phát đúng thứ tự từng lần chuyển và hủy sự kiện (`setCancelled(true)`) giữ nguyên số lượng ở cả nguồn lẫn phễu (như `TransferProbe` kiểm chứng). Khi có bất kỳ listener `HopperInventorySearchEvent` nào đăng ký, nhánh `trackFullTarget` phải tự động tắt (`HopperBlockEntity.java.patch:558`).
  - **Bảo toàn sau restart**: Lưu NBT / dừng server ngay khi `Barrel đích` đầy và vật phẩm đang nằm lưng chừng giữa `Barrel nguồn` và `Hopper`, rồi khởi động lại sau khi mở chỗ trống: tổng **16 kim cương** (`source + hopper + destination == 16`) được bảo toàn tuyệt đối và trường tạm `fullTarget` reset về `null` trong `loadAdditional`.

### 2.5. Nhóm 5 — Hopper rảnh (`HopperBlockEntity.pushItemsTick` / `hoppers.idle-backoff`)

- **Thiết kế bài đo**:
  - Chuỗi `Barrel nguồn rỗng` → `Hopper rỗng` → `Barrel đích rỗng` (và trường hợp nguồn lộ thiên hút `ItemEntity`). Đo ABBA `50.000` lượt `pushItemsTick` giữa `hoppers.idle-backoff.enabled: false` (A) và `true, max-ticks: 8` (B); xen kẽ kiểm tra đánh thức bằng ghi slot trực tiếp, khóa/mở xung redstone `HopperBlock.ENABLED`, thả `ItemEntity` vào chunk và chạy `TransferProbe` (16 kim cương + chuỗi 2 hopper hút 12 thỏi vàng qua restart).
- **4 trục kiểm chứng bắt buộc**:
  - **Thứ tự tín hiệu**: Khi nguồn có vật phẩm trở lại hoặc `ItemEntity` rơi vào vùng hút, vật phẩm đi qua chuỗi phễu theo đúng thứ tự tầng trên → tầng dưới và theo đúng thứ tự slot đầu tiên không rỗng.
  - **Cooldown / Độ trễ**: Khi rỗng liên tiếp, `idleProbeDelay` tăng mũ `1 -> 2 -> 4 -> 8` (không bao giờ vượt `max-ticks` và không nhảy lố hạn `hopperCheck`); mọi sự kiện đánh thức (`setItem`, `removeItem`, `setChanged`, đổi `BlockState` khi khóa/mở redstone, `entityInside`) phải đặt `idleProbeDelay = 0` ngay lập tức **nhưng không được ghi đè `cooldownTime` hiện hành của Paper** (`cooldownTime == 7` hay `17` vẫn giữ nguyên!). Các tick đang ngủ không được tiêu tốn ngân sách `UlyxRedstoneLimiter`.
  - **Sự kiện plugin**: `InventoryPickupItemEvent` và `InventoryMoveItemEvent` phát đầy đủ và hủy an toàn không làm mất `ItemEntity` (đã xác minh với 12 thỏi vàng trong `TransferProbe`); đăng ký listener `HopperInventorySearchEvent` lập tức đánh thức phễu và vô hiệu hóa backoff. Container có `LootTable` chưa mở (`RandomizableContainer`) không bao giờ bị backoff bỏ qua cũng không bị tự sinh loot khi không phải người chơi mở (`onlyPlayersUnpackLootTable: true`).
  - **Bảo toàn sau restart**: Đối chiếu bằng cả vòng tròn NBT `saveWithFullMetadata` → `BlockEntity.loadStatic` trong `RedstoneBenchHarness` lẫn hai pha khởi động thật của `tools-sv/integration/test_transfers.py`: bảo toàn chính xác **16 kim cương + 12 thỏi vàng** và `TransferCooldown` qua restart, đồng thời `idleProbeDelay` reset sạch về `0` khi nạp chunk.

---

## 3. Ma trận bật/tắt cờ (Toggle Matrix), Kết quả kỳ vọng & Cách phát hiện sai lệch

| Mã kịch bản | Tổ hợp cờ thay đổi so với mặc định | Kết quả kỳ vọng (Invariants phải giữ) | Sai lệch / Rủi ro thực tế khi vượt ngưỡng hoặc có lỗi | Cách phát hiện tự động (Assertion / Probe) |
| --- | --- | --- | --- | --- |
| **M0 — Đối chứng chuẩn** | Toàn bộ mặc định `ulyxspigot.yml` + `paper-world` ép `redstone-implementation: VANILLA` | 100% chuẩn Vanilla/Paper: thứ tự 6 hướng, observer trễ 2gt rộng 2gt, piston bảo toàn tọa độ, hopper 8gt/item, bảo toàn 16 KC + 12 vàng sau restart. | Không được phép có bất kỳ sai lệch nào (mốc chuẩn vàng). | Mọi check trong `RedstoneBenchHarness` + `test_transfers.py` đều `PASS`. |
| **M1 — Mặc định Ulyx hiện tại** | Shipped `ulyxspigot.yml` (`ALTERNATE_CURRENT` bật sẵn ở `WorldConfiguration`, `hoppers.enabled: true`, mọi cờ thực nghiệm khác `false`/`-1`) | Không mất xung observer, không kẹt piston, không mất item; nhưng dây bụi redstone chạy theo thứ tự `ALTERNATE_CURRENT` (`HORIZONTAL_FIRST_OUTWARD`). | Các máy farm phụ thuộc thứ tự cập nhật bụi dây redstone Vanilla (locational dust, một số instant-wire / 0-tick) chạy khác thứ tự Vanilla. | So sánh vector thứ tự kích hoạt đầu cuối của dải bụi redstone phân nhánh giữa `VANILLA` và `ALTERNATE_CURRENT`. |
| **M2 — Bật Redstone Limiter dưới trần** | `limiters.redstone.enabled: true`, các trần `max*PerTick: 100000` (không chạm trần) | Hành vi logic khớp M1, không mất xung, không lệch block. | **Thoái hóa hiệu năng thuần**: mỗi `executeUpdate` chậm thêm **+418,7%**, farm 128 observer chậm thêm **+30,1%**, farm 128 piston chậm thêm **+14,5%** do `synchronized` + `ThreadLocal` + `ConcurrentHashMap`. | Đo median & p95 `ns/op` bằng giao thức ABBA trong `RedstoneBenchHarness`. |
| **M3 — Redstone Limiter chạm trần hoặc đặt `-1`** | `limiters.redstone.enabled: true` và tải vượt `max*PerTick` (hoặc admin đặt `max*PerTick: -1`, hoặc world `tickTime=false`) | *(Không an toàn cho survival farms)* | **4 lỗi phá farm nghiêm trọng**: (1) Đặt `-1` bị kẹp thành `0` chặn 100% mạch; (2) Mạch cập nhật dở 3/6 hướng; (3) Observer mất xung cạnh lên hoặc **kẹt chết `POWERED=true` vĩnh viễn**; (4) Piston mất sự kiện thu về, **kẹt `EXTENDED=true` khi không có điện và bỏ rơi block ở `+2`**. | Assert: `obs.getValue(POWERED) == false` sau `t + 4`; tọa độ block piston tại `+1` khi ngắt điện; tổng đèn sáng quanh nguồn == 6 hoặc == 0 (không bao giờ `1..5`). |
| **M4 — Tối ưu đường ray** | `performance.optimiseRails: true` | Chuỗi 9 ray điện nối tiếp sáng, ray thứ 10 tắt giống Vanilla trên đường thẳng. | Gọi `hasNeighborSignal` 2 lần ở ray nguồn, cấp phát `HashMap` mỗi lượt, không thoát sớm khi cache `true` → **chậm hơn +33,2% (p95 chậm hơn +58,1%)**; cache không khóa theo hướng/độ sâu/hình ray dễ sai âm tính ở giao cắt ray dốc. | Bộ đếm `level.neighborSignalQueries` trên ray nguồn (`2` so với `1`) + đối chiếu ma trận trạng thái `POWERED` trên ray dốc giao nhau. |
| **M5 — Throttle Hopper đích đầy** | `performance.hoppers.enabled: true`, `throttleFullTargetContainer: 8` (và thử biên `1`) | Giảm ~61,7% chi phí tick phễu bị nghẽn đầu ra; vẫn hút đồ đầu vào đúng nhịp 8gt; bảo toàn item 100%; tự tắt khi có `HopperInventorySearchEvent`. | Giá trị `1` không có tác dụng (`throttle > 1`). Với giá trị `8`, khi rương đích vừa lấy bớt đồ có thể trễ tối đa `7` tick mới đẩy món đầu tiên xuống (lệch nhịp bộ phân loại đồ chuẩn tick nếu đặt quá cao). | Kiểm tra trường `fullTarget != null` ở mức `>= 2` (và `== null` ở mức `1`); đo số tick từ lúc `dest.clear(0)` tới lúc `dest` nhận vật phẩm đầu tiên; tổng item sau restart. |
| **M6 — Backoff Hopper rảnh** | `performance.hoppers.enabled: true`, `hoppers.idle-backoff.enabled: true`, `max-ticks: 8` | Giãn thăm dò mũ `1->2->4->8` khi nguồn rỗng & chunk không có entity; thức dậy tức thì khi bỏ đồ/đổi khóa redstone mà giữ nguyên `cooldownTime`; tự tắt khi có `HopperInventorySearchEvent`. | Nếu mở rộng sai cho container lạ (`WorldlyContainer`, plugin custom holder) có thể bỏ lỡ đồ sinh động (hiện tại mã đã khóa chặt chỉ cho `Chest`, `TrappedChest`, `Barrel`, `Hopper` không có pending `LootTable`). | `HopperRegression` + Suite 6 của `RedstoneBenchHarness` + `test_transfers.py` (kiểm tra `cooldownTime` không bị ghi đè khi `wakeFromIdle` và bảo toàn 16 KC + 12 vàng). |
| **M7 — Giãn nhịp tick thế giới / Efficient Limiter** | `ticksBetweenBlockTicking > 1` hoặc `ticksBetweenBlockEvents > 1` hoặc `enableEfficientTickLimiter: true` (khi MSPT > 50 ms) | Không mất `ScheduledTick` hay `BlockEventData` trong hàng đợi (`queued + executed` bảo toàn). | `ticksBetweenBlock* > 1` làm méo độ rộng xung 2gt của observer và độ trễ kéo/đẩy piston → **hỏng 100% flying machine, tree farm, cobble/moss farm canh tick**. `enableEfficientTickLimiter` làm trễ pha xung khi server lag nặng. | Đo khoảng cách tick thực tế `(t_off - t_on)` của `ObserverBlock` (phải luôn bằng `2`, nếu `!= 2` báo lỗi lệch pha xung). |
| **M8 — Tắt tick BlockEntity / Snapshot** | `disableBlockEntityTicking: true` hoặc `optimiseBlockEntities: true` / `disable*SnapshotCreation: true` | Với `disableBlockEntityTicking: true`: `MOVING_PISTON` vẫn hoàn tất hoạt ảnh không để lại ghost block. | `disableBlockEntityTicking: true` **làm chết toàn bộ hopper, lò nung, brewer** (mất khả năng gom đồ farm!). Tắt snapshot làm plugin sửa `BlockState`/`TileState` chưa gọi `.update()` vẫn ghi thẳng vào block entity sống. | Kiểm tra `Hopper` không hút đồ khi `disableBlockEntityTicking: true` (chỉ dùng cho lobby/minigame không có hopper); kiểm tra plugin đọc snapshot không làm bẩn state sống khi mặc định `false`. |

---

## 4. Kết quả đo thực nghiệm từ GitHub Actions Runner (`Run #51855943409`)

Dữ liệu trích xuất trực tiếp từ artifact `redstone-bench-51855943409/redstone-bench-results.json` trên GitHub-hosted Ubuntu runner (commit `3c55445123ac`, 3 cặp ABBA làm nóng + 5 cặp ABBA đo xen kẽ = 10 mẫu cho mỗi nhánh A và B):

### 4.1. Bảng số đo hiệu năng ABBA

| Mã phép đo | Khối lượng công việc mỗi mẫu | Nhánh A (Đối chứng / Tắt) — Median (`p95`) | Nhánh B (Bật cờ thử nghiệm) — Median (`p95`) | Chênh lệch Median (`B vs A`) | Kết luận kỹ thuật |
| --- | --- | --- | --- | --- | --- |
| `limiter_try_acquire_redstone` | `200.000` lệnh `tryAcquireRedstone` | `5,63 ns/op` (`5,94 ns/op`) | `29,18 ns/op` (`29,64 ns/op`) | **+418,70%** | Khóa `synchronized(state)` + `ThreadLocal` + `ConcurrentHashMap` đắt gấp ~5,2 lần mỗi lần kiểm tra. |
| `neighbor_updater_physics_fastpath` | `90.000` cập nhật (15k quạt 6 hướng): `0 listener` (A) vs `1 BlockPhysicsEvent listener` (B) | `36,70 ns/op` (`38,20 ns/op`) | `54,12 ns/op` (`55,22 ns/op`) | **+47,46%** *(Nhánh A tiết kiệm **-32,19%**)* | Đường tắt bỏ tạo `BlockPhysicsEvent` khi không có listener ở `NeighborUpdater.java.patch:59` hiệu quả rõ rệt và an toàn tuyệt đối. |
| `observer_128_farm_7680_pulses` | Farm **128 Observer** x 30 chu kỳ = **`7.680` xung** (mốc `ROADMAP.md`): Limiter TẮT (A) vs BẬT dưới trần (B) | `1.418,43 ns/xung` (`1.887,27`) — `10,89 ms/lô` | `1.845,88 ns/xung` (`3.215,95`) — `14,18 ms/lô` | **+30,14%** | Bật `limiters.redstone.enabled` vừa tăng 30% chi phí CPU cho farm hợp lệ vừa mang rủi ro kẹt chết observer khi chạm trần. **Phải giữ mặc định `false`.** |
| `piston_128_farm_3840_push_3840_pull` | Farm **128 Sticky Piston** x 30 chu kỳ = **`3.840` đẩy + `3.840` kéo** (mốc `ROADMAP.md`): Limiter TẮT (A) vs BẬT dưới trần (B) | `4.589,66 ns/lượt` (`6.060,00`) — `35,25 ms/lô` | `5.255,37 ns/lượt` (`9.747,19`) — `40,36 ms/lô` | **+14,51%** | Bật limiter làm chậm cả median (+14,5%) lẫn p95 (+60,8%) do đi qua nhiều lượt `NeighborUpdater` + `tryAcquirePiston`. **Phải giữ mặc định `false`.** |
| `powered_rail_9_chain_update` | Chuỗi **10 Powered Rail** x 4.000 lượt = `40.000` cập nhật: `optimiseRails: false` (A) vs `true` (B) | `878,88 ns/op` (`1.085,44`) — `35,16 ms/lô` | `1.170,98 ns/op` (`1.715,55`) — `46,84 ms/lô` | **+33,23%** | **`UlyxRailOptimizations` làm chậm hơn Paper gốc 33,2%!** Tuyệt đối giữ mặc định `false` và cần sửa trước khi khuyến nghị dùng. |
| `hopper_full_target_throttle` | `50.000` tick phễu đẩy vào Barrel đầy: `throttleFullTargetContainer: -1` (A) vs `8` (B) | `264,29 ns/tick` (`281,58`) — `13,22 ms/lô` | `101,27 ns/tick` (`134,92`) — `5,06 ms/lô` | **-61,68%** | Giảm mạnh **61,7%** thời gian CPU cho phễu bị nghẽn đích đầy; tuy nhiên vì có thể trễ tối đa `N-1` tick khi đích vừa vơi nên **đúng khi giữ opt-in mặc định `-1`**. |
| `hopper_idle_empty_backoff` | `50.000` tick phễu rỗng hoàn toàn: `idle-backoff: false` (A) vs `true, max-ticks: 8` (B) | `91,57 ns/tick` (`93,62`) — `4,58 ms/lô` | `83,96 ns/tick` (`84,21`) — `4,20 ms/lô` | **-8,31%** | Giảm 8,3% ngay cả trên chunk trống cô lập (và giảm nhiều hơn trên chunk thực có nhiều container/chunk lân cận), an toàn về bảo toàn đồ, giữ mặc định `false` cho tới khi đo xong trên full-server của S18. |

### 4.2. Tổng hợp 11 kiểm chứng bất biến (`PASS`)

Cả 11 phép kiểm chứng bất biến trong `RedstoneBenchHarness` (chạy nối tiếp sau 11 bài test gốc của `python3 test.py`) đều đạt `PASS`:
1. `limiter.default_off`: Khi tắt mặc định, cả 6 bộ đếm không giới hạn và `maxPistonPush == 12`.
2. `limiter.world_isolation_and_tick_reset`: Ngân sách tách biệt giữa `worldA` và `worldB`, tự reset chính xác khi `gameTime` sang tick mới.
3. `neighbor.zero_listener_fast_path`: 6 `RedstoneLamp` quanh nguồn sáng đúng thứ tự với `0` lần cấp phát `BlockPhysicsEvent`.
4. `neighbor.update_order_and_physics_cancellation`: Khớp tuyệt đối thứ tự `[WEST, EAST, DOWN, UP, NORTH, SOUTH]`; hủy riêng hướng `UP` qua `BlockPhysicsEvent` chỉ chặn `UP`, 5 hướng kia vẫn sáng.
5. `observer.pulse_2gt_delay_2gt_width_and_events`: Đúng độ trễ `2 gt` (`t=10 -> t=12`), độ rộng xung `2 gt` (`t=12..14`), cập nhật đèn đầu ra và phát đúng cặp `BlockRedstoneEvent` `[0->15, 15->0]`.
6. `observer.plugin_event_current_override`: Plugin ghi đè `BlockRedstoneEvent.setNewCurrent(0)` chặn sạch xung cạnh lên mà không để treo lịch tắt.
7. `observer.scheduled_tick_priority_and_fifo`: `LevelTicks` thực thi đúng `EXTREMELY_HIGH -> VERY_HIGH -> HIGH -> NORMAL(#1 -> #2)`.
8. `piston.sticky_push_pull_coordinate_conservation`: Sticky piston đẩy chuỗi 3 khối (`2 Slime + 1 Diamond`) tới `+4` qua `PistonMovingBlockEntity.tick` và kéo toàn bộ về `+1..+3`, phát đúng `1` `BlockPistonExtendEvent` + `1` `BlockPistonRetractEvent`, `0` ghost block.
9. `piston.cancellation_pushlimit_sounds_and_tnt_isolation`: Hủy event hoàn tác nguyên trạng tọa độ; `maxPistonPush=2` chặn chuỗi 3 khối nhưng cho qua 1 khối; `disablePistonSounds=true` triệt âm thanh; `allowTntDuplication=true` không làm desync/nhân bản khối `DIAMOND_BLOCK`.
10. `hopper.idle_backoff_redstone_wake_and_search_listener_safety`: Backoff tăng mũ, khóa redstone `ENABLED=false` đánh thức ngay mà vẫn bảo toàn `cooldownTime=7`, đăng ký `HopperInventorySearchEvent` tự ngắt backoff tức thì.
11. `hopper.nbt_restart_item_and_cooldown_conservation`: Bảo toàn chính xác **16 Kim cương + 12 Thỏi vàng** cùng `TransferCooldown=6` qua chu trình lưu/nạp NBT `saveWithFullMetadata` → `BlockEntity.loadStatic`, đồng thời xóa sạch `idleProbeDelay=0` và `fullTarget=null`.

---

## 5. Điểm nghẽn nghi ngờ & Sai lệch phát hiện kèm bằng chứng mã nguồn

Tất cả 10 sai lệch dưới đây đều được chứng minh bằng cả mã nguồn (`file:line`) lẫn bằng chứng tái hiện thực nghiệm (`[ANOMALY-PROVEN]` trong `redstone-bench-results.json`):

1. **`[OBS-LOST-PULSE-AND-PERMANENT-STUCK-ON]` Kẹt chết `ObserverBlock[POWERED=true]` vĩnh viễn và mất xung khi bật `UlyxRedstoneLimiter`**
   - **Bằng chứng mã nguồn**: `paper-server/patches/sources/net/minecraft/world/level/block/ObserverBlock.java.patch:52-69`.
   - **Cơ chế lỗi**: `ServerLevel.tickBlock` rút (pop) `ScheduledTick` ra khỏi `LevelTicks` trước khi gọi `ObserverBlock.tick`. Bên trong `tick`, bản vá bọc toàn bộ thân hàm bằng `if (UlyxRedstoneLimiter.tryAcquireObserver(level))`.
     - Nếu `POWERED == false` (cạnh lên) bị từ chối: xung biến mất hoàn toàn không được hẹn lại.
     - Nghiêm trọng hơn, nếu observer đã bật `POWERED = true` ở `t` và hẹn lịch tắt ở `t + 2`, nhưng tại `t + 2` ngân sách trong tick vừa cạn bởi các observer xếp trước: lần gọi `tick()` tắt nguồn bị bỏ qua sau khi tick hẹn giờ đã bị xóa khỏi `LevelTicks`! Khối observer giữ `POWERED = true` mãi mãi; vì `ObserverBlock.updateShape` chỉ đặt lịch mới khi `!state.getValue(POWERED)`, khối observer này **bị hỏng vĩnh viễn** ngay cả sau khi tắt limiter cho tới khi người chơi đập đi đặt lại (đã tái hiện: `obs1_permanently_bricked_after_limiter_disabled: true`).

2. **`[PIS-RETRACTION-DROP-POSITION-DRIFT]` Lệch vị trí block farm và kẹt piston đang vươn (`EXTENDED=true`) khi không còn điện**
   - **Bằng chứng mã nguồn**: `paper-server/patches/sources/net/minecraft/world/level/block/piston/PistonBaseBlock.java.patch:173-179`.
   - **Cơ chế lỗi**: `ServerLevel.runBlockEvents()` rút `BlockEventData` khỏi `blockEvents` rồi gọi `PistonBaseBlock.triggerEvent`. Khi `UlyxRedstoneLimiter.tryAcquirePiston(level)` trả `false`, hàm trả ngay `false` mà không đẩy lại sự kiện vào hàng đợi. Nếu đây là sự kiện thu piston (`id == 1` hoặc `2`) sau khi dây redstone bên cạnh đã tắt, sẽ không còn cập nhật hàng xóm nào tới nữa: piston nằm chết ở trạng thái `EXTENDED = true` giữa không khí không điện và bỏ rơi khối mục tiêu ở `+2` (đã tái hiện: `p2_stuck_extended_unpowered: true, p2_iron_block_offset: "+2 (drifted)"`).

3. **`[NU-MID-PROPAGATION-DESYNC]` Cắt ngang quạt 6 hướng trong `NeighborUpdater.executeUpdate` làm lệch pha mạch**
   - **Bằng chứng mã nguồn**: `paper-server/patches/sources/net/minecraft/world/level/redstone/NeighborUpdater.java.patch:57`.
   - **Cơ chế lỗi**: Khi một nguồn điện bật/tắt, `CollectingNeighborUpdater` phát cập nhật tới 6 mặt lân cận. Nếu `maxRedstonePerTick` cạn đúng ở mặt thứ 3, 3 mặt đầu (`WEST, EAST, DOWN`) nhận trạng thái mới còn 3 mặt sau (`UP, NORTH, SOUTH`) bị nuốt mất cập nhật, để lại nửa mạch sáng / nửa mạch tắt không thể tự phục hồi. Ngoài ra, ngay cả khi không chạm trần, `UlyxRedstoneLimiter.java:60` dùng `synchronized (state)` + `ThreadLocal` + `ConcurrentHashMap` trên đường nóng đơn luồng làm tốn `29,18 ns` mỗi lần gọi (+418,7%).

4. **`[LIM-NEGATIVE-ONE-CLAMP-BLACKOUT]` Đặt `-1` ("không giới hạn") trong `limiters.redstone.max*` gây tê liệt 100% mạch**
   - **Bằng chứng mã nguồn**: `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java:536-542` đối nghịch với `UlyxRedstoneLimiter.java:23,75`.
   - **Cơ chế lỗi**: `UlyxRedstoneLimiter` kiểm tra `if (limit < 0) return true;` với chủ đích `-1` là không giới hạn cho từng bộ đếm riêng lẻ (giống `limiters.item.max-merge-attempts-per-tick: -1` ngay phía trên trong `ulyxspigot.yml:317`). Thế nhưng `UlyxConfig.loadConfig()` lại kẹp cả 7 trường bằng `Math.max(0, getInt(...))`! Người vận hành đặt `maxObserverPerTick: -1` để miễn trừ observer sẽ bị đổi ngầm thành `0`, khiến `current (0) >= limit (0)` chặn sạch **100% xung observer trên toàn server** ngay từ xung đầu tiên.

5. **`[LIM-STATIONARY-GAMETIME-LOCKOUT]` Khóa chết vĩnh viễn trên world có `tickTime=false` hoặc khi `/tick freeze`**
   - **Bằng chứng mã nguồn**: `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/limiters/UlyxRedstoneLimiter.java:63-66`.
   - **Cơ chế lỗi**: `TickState` chỉ reset khi `level.getGameTime() != state.tick`. Trên các dimension tùy chỉnh có `tickTime = false` (nơi `ServerLevel` phải dùng `server.getTickCount()` trong `ulyxTickCadence` tại `ServerLevel.java.patch:798`) hoặc khi đóng băng tick, `getGameTime()` đứng yên nên một khi chạm trần 1 lần, toàn bộ redstone/piston/hopper/observer của world đó bị khóa vĩnh viễn.

6. **`[LIM-DEAD-BLOCK-THRESHOLD-MAP]` & `[LIM-SUBSTRING-CLASSIFICATION-SKEW]` Cấu hình `block-threshold` nửa vời và lọc chuỗi tên block sai lệch**
   - **Bằng chứng mã nguồn**: `UlyxRedstoneLimiter.java:68-73` và `130-143`.
   - **Cơ chế lỗi**: (a) `block-threshold` đọc cả section YAML thành `Map<String, Integer>` nhưng `tryAcquire` chỉ tra cứng khóa `"OBSERVER"`, mọi khóa khác như `PISTON`, `HOPPER` bị bỏ qua ngầm; (b) `computeRedstoneLike` dò chuỗi con `key.contains("redstone")` nên tính cả quặng `redstone_ore` / `deepslate_redstone_ore` vào ngân sách mạch điện, trong khi bỏ lọt 11 thành phần mạch thực thụ gồm `powered_rail`, `detector_rail`, `activator_rail`, `hopper`, `dropper`, `dispenser`, `crafter`, `sculk_sensor`, `copper_bulb`, `trapped_chest`, `note_block`.

7. **`[WC-ALTERNATE-CURRENT-DEFAULT]` Đổi ngầm mặc định `redstoneImplementation` từ `VANILLA` sang `ALTERNATE_CURRENT`**
   - **Bằng chứng mã nguồn**: `paper-server/patches/sources/io/papermc/paper/configuration/WorldConfiguration.java.patch:8`.
   - **Cơ chế lỗi**: Paper giữ mặc định `VANILLA` để bảo toàn 100% cơ học máy farm kỹ thuật và để chủ server chủ động bật `ALTERNATE_CURRENT` trong `paper-world-defaults.yml` khi chấp nhận khác biệt thứ tự dây dẫn. Việc đổi cứng mặc định lớp `WorldConfiguration` sang `ALTERNATE_CURRENT` đi ngược nguyên tắc "không đổi độ chính xác farm để lấy TPS" đối với các farm phụ thuộc thứ tự cập nhật bụi redstone chuẩn Vanilla. *(Lưu ý: theo ràng buộc nhiệm vụ hiện tại, S6 KHÔNG tự sửa giá trị mặc định này trong mã; chỉ ghi nhận bằng chứng và nêu phương án tại Mục 6).*

8. **`[RAIL-DUPLICATE-ROOT-CHECK-AND-HASHMAP-ALLOC]` Điểm nghẽn thoái hóa hiệu năng +33,23% trong `UlyxRailOptimizations`**
   - **Bằng chứng mã nguồn**: `PoweredRailBlock.java.patch:130-136` và `UlyxRailOptimizations.java:18-48`.
   - **Cơ chế lỗi**:
     1. Tại `PoweredRailBlock.java.patch:130`, biểu thức `boolean flag = level.hasNeighborSignal(pos) || ...` luôn gọi `level.hasNeighborSignal(pos)` (6 phép tra tín hiệu khối kề) trước, rồi dòng `134-135` lại ghi đè `flag = UlyxRailOptimizations.computePoweredState(...)` — bên trong gọi `level.hasNeighborSignal(pos)` **lần thứ hai**!
     2. Mỗi lần gọi `computePoweredState` đều cấp phát một `new HashMap<>()` mới cộng các đối tượng `new BlockPos(x, y, z)` / `next.below()`, đắt hơn rất nhiều so với đệ quy 8 bước không cấp phát bộ nhớ của Vanilla.
     3. Tại `UlyxRailOptimizations.java:29-32`, khi `cached != null` và `cached == Boolean.TRUE`, hàm **không trả về `true`** mà lại chạy lại `level.hasNeighborSignal(pos) || findPoweredRailSignalFaster(...)` từ đầu! Ngược lại khi `cached == Boolean.FALSE`, kết quả âm tính được lưu không kèm `(expectedShape, distance)` nên có nguy cơ cắt nhầm nhánh hợp lệ ở ray dốc giao nhau.
     4. Comment trong `ulyxspigot.yml:476` đang ghi `# Recommended value: true` dù thực nghiệm chứng minh bật cờ này làm chậm đi **+33,23%**.

9. **`[HOP-THROTTLE-ONE-DEAD-ZONE]` Giá trị `1` của `hoppers.throttleFullTargetContainer` không hoạt động & xung đột cờ tĩnh `skipHopperEvents`**
   - **Bằng chứng mã nguồn**: `HopperBlockEntity.java.patch:558` (`boolean trackFullTarget = throttle > 1 && ...`) và `WORLD-TICKING.md:9`.
   - **Cơ chế lỗi**: Cấu hình cho phép kẹp `-1..1200`, nhưng điều kiện `throttle > 1` khiến giá trị `1` vô tác dụng (cùng bản chất với ghi nhận tại `PERFORMANCE.md:10`). Ngoài ra, `HopperBlockEntity.skipHopperEvents` vẫn là biến `static` dùng chung toàn JVM được ghi lại trước từng world, là rào cản trực tiếp nếu sau này tách tick nhiều world song song.

---

## 6. Phương án sửa tối thiểu cho từng nhóm & Điều kiện giữ cờ thực nghiệm

> **Chính sách phát hành**: Giữ **mọi** cờ thực nghiệm ở mặc định tắt (`limiters.redstone.enabled: false`, `performance.optimiseRails: false`, `performance.hoppers.idle-backoff.enabled: false`, `performance.hoppers.throttleFullTargetContainer: -1`, `performance.ticking.enableEfficientTickLimiter: false`, `behavior.pistons.allowTntDuplication: false`, các `ticksBetween*` của block/fluid/event giữ `1`). Không đưa bất kỳ cấu hình benchmark nào vào mặc định phát hành.

Khi đội ngũ quyết định mở đợt sửa mã tiếp theo (sau khi duyệt kế hoạch này), áp dụng **sửa tối thiểu** theo đúng từng nhóm sau:

### 6.1. Nhóm Neighbor Updater & Dây/Ray Redstone
1. **Giữ nguyên** đường tắt `BlockPhysicsEvent.getHandlerList().getRegisteredListeners().length != 0` tại `NeighborUpdater.java.patch:59` (đã chứng minh giảm **32,2%** thời gian quạt cập nhật mà không đổi bất kỳ hành vi nào).
2. **Với `WorldConfiguration.java.patch:8`**: Khảo sát ý kiến người vận hành trước khi trả mặc định `redstoneImplementation` về `VANILLA` (hoặc ghi chú rõ trong tài liệu chuyển đổi từ Paper rằng Ulyx đang chọn `ALTERNATE_CURRENT` mặc định và cần đặt `redstone-implementation: VANILLA` trong `config/paper-world-defaults.yml` nếu server chạy máy farm bụi redstone locational/0-tick chuẩn Vanilla).
3. **Sửa tối thiểu `PoweredRailBlock` + `UlyxRailOptimizations` (khi giữ cờ `optimiseRails` mặc định `false`)**:
   - Ở `PoweredRailBlock.java.patch:130-136`: chỉ gọi `level.hasNeighborSignal(pos)` đúng **1** lần (`boolean flag = level.hasNeighborSignal(pos) || (UlyxConfig.isPerformanceOptimiseRails() ? UlyxRailOptimizations.findIndirectSignal(...) : (this.findPoweredRailSignal(..., true, 0) || this.findPoweredRailSignal(..., false, 0)));`).
   - Ở `UlyxRailOptimizations.java`: bỏ `new HashMap<>()` mỗi lần gọi (với giới hạn chiều dài tìm kiếm chỉ `8` ô trên đường ray 1 chiều, duyệt vòng lặp phẳng không cấp phát `BlockPos`/`HashMap` hoặc mảng bit 16 phần tử trên stack nhanh hơn HashMap hàng chục lần và không bao giờ dính lỗi cache sai `expectedShape`/`distance`), đồng thời đổi comment `ulyxspigot.yml:476` từ `Recommended value: true` sang `Recommended value: false`.
   - **Test hồi quy bắt buộc**: chạy lại `powered_rail_9_chain_update` trong `RedstoneBenchHarness`, yêu cầu `B_vs_A_median_delta_pct < -5%` (nhanh hơn thật sự) và khớp 100% ma trận `POWERED` trên ray thẳng, ray dốc và ray giao nhau vuông góc.

### 6.2. Nhóm Observer (`ObserverBlock` & `UlyxRedstoneLimiter`)
1. **Không bao giờ cắt cạnh xuống (`POWERED == true -> false`) của `ObserverBlock`!**
   - Sửa tối thiểu tại `ObserverBlock.java.patch:52`:
     - Nếu `(Boolean) state.getValue(POWERED)` là `true` (nhịp tắt xung): **luôn cho phép thực thi không qua limiter** để đảm bảo 100% observer đã bật đều tắt đúng sau `2 gt`, tuyệt đối không bao giờ kẹt chết `POWERED=true`.
     - Nếu `POWERED == false` (cạnh lên) và `limiters.redstone.enabled: true` từ chối lượt: gọi `level.scheduleTick(pos, this, 2)` để **hoãn** xung sang chu kỳ kế tiếp thay vì làm mất xung vĩnh viễn.
2. **Test hồi quy bắt buộc**: kịch bản `3.3` trong `RedstoneBenchHarness` phải xác nhận `obs1` luôn trở về `POWERED=false` và vẫn phát xung bình thường ở các chu kỳ kế tiếp.

### 6.3. Nhóm Piston (`PistonBaseBlock` & `UlyxRedstoneLimiter`)
1. **Không làm rơi `BlockEventData` đã rút khỏi `ServerLevel.runBlockEvents`!**
   - Thay vì trả `false` vô điều kiện trong `PistonBaseBlock.triggerEvent` làm mất luôn lệnh thu/đẩy: nếu `limiters.redstone.enabled: true` và vượt trần `maxPistonPerTick`, xếp lại `level.blockEvent(pos, this, id, param)` cho tick kế tiếp (hoặc kiểm tra ngân sách trước khi rút khỏi hàng đợi giống cách `ServerLevel.blockTicks` giữ lại `ScheduledTick` quá hạn), nhờ đó khi nguồn điện đã ngắt piston chắc chắn vẫn thu đầu về ở tick ngay sau mà không bao giờ bị kẹt cứng `EXTENDED=true` hay bỏ rơi block farm.
2. **Test hồi quy bắt buộc**: kịch bản `4.3` trong `RedstoneBenchHarness` xác nhận sau khi tải giảm ở tick kế tiếp, `Piston #2` thu về `EXTENDED=false` và kéo `IRON_BLOCK` về đúng `+1`.

### 6.4. Nhóm `UlyxRedstoneLimiter` & `UlyxConfig` dùng chung
1. **Sửa lỗi kẹp `-1 -> 0` tại `UlyxConfig.java:536-541`**: đổi `Math.max(0, getInt(...))` thành `Math.max(-1, getInt(...))` cho 6 khóa `max*PerTick` (riêng `maxPistonPush` giữ `Math.clamp(..., 0, 12)`) để `-1` đúng nghĩa "không giới hạn cho bộ đếm đó" khớp với `UlyxRedstoneLimiter.java:23,75`.
2. **Sửa đồng hồ reset tick tại `UlyxRedstoneLimiter.java:63`**: dùng nhịp tick đơn điệu của server (`ServerLevel` → `ulyxTickCadence` hoặc `MinecraftServer.currentTick`) thay cho riêng `level.getGameTime()` để không khóa chết world có `tickTime = false`.
3. **Bỏ khóa đồng bộ thừa trên đường đơn luồng**: vì tick block/redstone thuộc luồng sở hữu của từng `ServerLevel` (xem `WORLD-TICKING.md`), giữ `TickState` làm trường trực tiếp trên `Level` (không qua `WeakHashMap` + `ThreadLocal` + `synchronized (state)`) sẽ kéo chi phí từ `29,18 ns/op` xuống gần `~2–3 ns/op`.
4. **Cảnh báo rõ trong comment `ulyxspigot.yml:321`**: ghi rõ `limiters.redstone.enabled` là cầu dao chống máy lag khẩn cấp, có thể làm trễ pha máy farm kỹ thuật và phải giữ `false` cho máy chủ survival chuẩn Vanilla.

### 6.5. Nhóm Hopper đầy & Hopper rảnh
1. **Sửa ngưỡng biên `1` của `throttleFullTargetContainer`** *(nếu muốn hỗ trợ mọi số dương, hoặc kẹp rõ ràng)*: trong một cùng game tick, `ejectItems` chỉ chạy tối đa 1 lần cho mỗi phễu theo chu kỳ tick block entity (trừ khi có `entityInside` khi phễu chưa vào cooldown), nên `elapsed < 1` chỉ chặn lần thử đẩy trùng trong cùng một tick (`elapsed == 0`). Cần sửa điều kiện tại `HopperBlockEntity.java.patch:558` thành `throttle >= 1` (chặn đẩy lặp cùng tick khi `throttle == 1`, hoãn qua tick khi `throttle >= 2`) **hoặc** ghi rõ trong comment `ulyxspigot.yml:467` rằng giá trị hiệu lực là `>= 2` (`<= 1` tắt) và chỉnh `UlyxConfig.isThrottleFullTargetContainer()` cho nhất quán (`fullTargetCooldown > 1` thay vì `> 0` tại `UlyxConfig.java:217`).
2. **Đổi comment `ulyxspigot.yml:466`**: bỏ dòng `# Recommended value: 8` hoặc ghi kèm lưu ý `"Values >= 2 can delay pushing into a newly freed slot by up to N-1 ticks; keep -1 for tick-exact item sorters"`.
3. **Chuyển `HopperBlockEntity.skipHopperEvents` về theo từng `Level`** trước khi triển khai Mục 6 ROADMAP (Parallel World Ticking) theo đúng lộ trình tại `WORLD-TICKING.md:9`.

---

## 7. Tài nguyên & Cách tái lập phép đo

- **Mã nguồn harness**: [`tools-sv/bench/redstone/RedstoneBenchHarness.java`](../../tools-sv/bench/redstone/RedstoneBenchHarness.java)
- **Trình điều phối build/run & xuất JSON/Markdown**: [`tools-sv/bench/redstone/run_redstone_bench.py`](../../tools-sv/bench/redstone/run_redstone_bench.py)
- **Workflow GitHub Actions**: [`.github/workflows/redstone-bench.yml`](../../.github/workflows/redstone-bench.yml) (hỗ trợ `push` lên `agent/p6-redstone` và `workflow_dispatch` với tham số `warmup_rounds`, `measure_rounds`)
- **Lệnh chạy lại trên runner Linux sau `python3 build.py`**:
  ```bash
  python3 tools-sv/bench/redstone/run_redstone_bench.py \
    --output-dir work/redstone-bench \
    --warmup-rounds 3 \
    --measure-rounds 5
  # Khi chạy kèm kiểm thử server localhost & bảo toàn item qua restart process (cần file eula.txt đã chấp thuận):
  python3 tools-sv/bench/redstone/run_redstone_bench.py \
    --output-dir work/redstone-bench \
    --eula /path/to/accepted-eula.txt
  ```
