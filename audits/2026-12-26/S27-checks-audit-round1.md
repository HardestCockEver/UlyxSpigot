# Báo cáo Kiểm toán Toàn diện Hệ thống Check, Mutation Testing & Config Usage Audit (S27 — Lượt 1)

- **Ngày kiểm toán**: 2026-12-26
- **Vai trò**: `S27` (Checks Auditor)
- **Nhánh làm việc**: `agent/s27-checks` (tách từ `main` @ `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`)
- **Phiên bản cố định (`VERSION`)**: `0.1.0`

---

## 1. Tóm tắt Điều hành (Executive Summary)

1. **Kiểm kê & mổ xẻ toàn bộ check hiện có (11 bài regression + 5 nhóm check build/bootstrap/SHA-256 + integration probe + KingHost & 3 GitHub Actions workflows)**:
   - **Không có bài test nào bị rỗng hoàn toàn (vacuous pass) hay lặp 0 lần**: mọi vòng lặp trong 11 bài regression và `Verify.java` (`count >= 140`) đều chạy trên tập dữ liệu cố định khác rỗng và ném `AssertionError` / `IllegalStateException` khi sai lệch.
   - **Tuy nhiên đã phát hiện 5 điểm mù / giới hạn kỹ thuật quan trọng**:
     1. **Lỗ hổng thật trong `AdaptiveRegression` đối với `MetadataWindow`** *(đã chứng minh lọt CI bằng `agent/s27-mut-5` và đã vá trên `agent/s27-checks`)*: `MetadataWindow` tuyên bố *"Any intervening packet invalidates the comparison"*, nhưng `AdaptiveRegression` chưa từng truyền bất kỳ gói không phải `ClientboundSetEntityDataPacket` (hoặc gói metadata nhiều mục, hoặc ID boolean `3, 4, 5`) vào `MetadataWindow.duplicate(...)`.
     2. **Cơ chế dùng chung `cwd=tmp` trong `test.py`**: cả 12 bài test chạy chung một thư mục tạm `tmp`; `PerformanceConfigRegression` bắt buộc `ulyxspigot/` chưa tồn tại (`mkdir()` phải trả `true`) rồi để lại `ulyxspigot/ulyxspigot.yml` đã sửa `behavior.*` trên đĩa cho các bài chạy sau (`MetricsRegression`).
     3. **Log4j2 async `STDERR` nuốt stacktrace khi fail sau `Bootstrap.bootStrap()`**: các bài gọi `Bootstrap.bootStrap()` (`ChunkRegression`, `FilterRegression`, `AdaptiveRegression`, `WorldTickRegression`, `InventoryRegression`, `HopperRegression`) bọc `System.err` bằng `LoggedPrintStream`; khi `main` ném `AssertionError`, JVM vẫn thoát với mã `1` (CI vẫn **FAIL** đúng!), nhưng dòng chi tiết stacktrace trong ringbuffer bất đồng bộ của Log4j2 có thể chưa kịp flush ra console trước khi tiến trình kết thúc (như quan sát thực tế ở `agent/s27-mut-2`).
     4. **Giới hạn của `ApiCheck.java` và `PerformanceConfigRegression.java`**:
        - `ApiCheck.java` kiểm tra mọi method/field không `private` (`(access & ACC_PRIVATE) == 0`), bắt được việc xoá method/field hoặc đổi sang `private`, nhưng **không bắt được việc thu hẹp phạm vi từ `public` xuống `protected` hoặc package-private**.
        - `PerformanceConfigRegression.java` chỉ kiểm chứng **71/222** khoá (`performance.*`) làm thay đổi *một* static field nào đó trong `UlyxConfig` khi reload + 7 khoá `behavior.*`, hoàn toàn không kiểm tra 144 khoá còn lại và không kiểm tra liệu field đó có được class nào ngoài `UlyxConfig` sử dụng thật trong bytecode hay không.
     5. **Giới hạn của `UlyxMetrics.start()`, `test_transfers.py` và `kinghost_deploy_test.py`**:
        - `MetricsRegression` chạy với `-Dulyxspigot.metrics.test=true` và `Bukkit.getServer() == null`, nên bảo vệ rất chặt các hàm logic tách rời (`resolveEnabled`, `loadOrCreateConfig`, `isTestMode`, `UlyxConfig.isMetricsEnabled`), nhưng phần thân khởi tạo `MetricsBase` bên trong `UlyxMetrics.start()` (dòng 57–105) không chạy trực tiếp trong unit test.
        - `test_transfers.py` bật nhiều cờ phụ thuộc người chơi (`player-autosave-budget`, `dirty-inventory-tracking`, `adaptive-entity-tracking`, `chunk-send-budget`, `redundant-metadata-suppression`) nhưng `TransferProbe` chạy 0 người chơi nên chỉ thực chứng sâu đường hopper, sự kiện huỷ, teleport `ArmorStand`, branding và bảo toàn vật phẩm qua restart.
        - `kinghost_deploy_test.py` (`wait_for_done`) chỉ kiểm tra chuỗi `"Done ("` trong `logs/latest.log`, không quét thêm `ERROR`/`SEVERE` trong quá trình khởi động.

2. **Mutation Testing thực tế trên GitHub Actions (`agent/s27-mut-1` .. `agent/s27-mut-5`)**:
   - Đã chạy thực tế 5 nhánh đột biến độc lập tách từ `main` trên GitHub Actions (`ci.yml`), thu thập đầy đủ `run-id` + log, và **xoá sạch 100% cả 5 nhánh remote/local cùng artifact tạm ngay sau khi ghi nhận**:
     - `agent/s27-mut-1` (`UlyxMetrics.resolveEnabled`: `&&` -> `||`): **BỊ BẮT (CI FAIL)** tại `MetricsRegression` (`run_id=51850955194`).
     - `agent/s27-mut-2` (`UlyxPacketFilters.shouldBlockSound`: bỏ kiểm tra `DEFAULT_NAMESPACE`): **BỊ BẮT (CI FAIL)** tại `FilterRegression` (`run_id=51850968994`).
     - `agent/s27-mut-3` (`MapPalette.getNearestColor`: xoá public API method): **BỊ BẮT (CI FAIL)** tại `ApiCheck` trong bước `Build` (`run_id=51850982271`).
     - `agent/s27-mut-4` (`UlyxAsyncDataSaving.enqueue`: bỏ nối chuỗi theo UUID): **BỊ BẮT (CI FAIL)** tại `org.ulyxspigot.ulyxspigot.async.Regression` (`run_id=51850995719`).
     - `agent/s27-mut-5` (`MetadataWindow.duplicate`: không xoá `last` khi gặp gói không phải `ClientboundSetEntityDataPacket`): **LỌT LƯỚI (CI PASS!)** trên `main` (`run_id=51851007905`) -> đã siết chặt `tools-sv/AdaptiveRegression.java` trên nhánh `agent/s27-checks`.

3. **Kiểm toán Sử dụng Cấu hình (`tools-sv/ConfigUsageAudit.java`)**:
   - Toàn bộ **222/222 khoá lá** trong `/configurations/ulyxspigot.yml` (221 khoá đọc trực tiếp + 1 khoá `limiters.redstone.block-threshold.OBSERVER` đọc qua section cha `limiters.redstone.block-threshold`) **đều được `UlyxConfig` đọc thật và đều có nơi tiêu thụ thực tế trong bytecode `work/source.jar` / `work/new-api.jar`** (không có khoá YAML nào bị bỏ quên trong file cấu hình phát hành).
   - Phát hiện **12 static field cấu hình cũ đã nghỉ hưu (pre-existing retired/dead static fields)** nằm sẵn trong `UlyxConfig.java` (8 field hoàn toàn mồ côi không có bất kỳ tham chiếu nào ngoài `UlyxConfig` + 4 field hằng số cũ chỉ truyền vào các stub cảnh báo no-op `UlyxAsyncPathfinding`, `UlyxAsyncInventoryUpdates` hoặc tham số `ignoredThreads` của `UlyxAsyncWorldTicking`). Theo đúng quy tắc không tự ý xoá mã sản phẩm/cấu hình của user, cả 12 field được liệt kê trung thực tại Mục 4.2 và đóng băng làm tập trần `PREEXISTING_RETIRED_FIELDS` trong `ConfigUsageAudit.java` (cho phép xoá hoặc hồi sinh sau này, nhưng chặn tuyệt đối mọi khoá/field chết mới).

---

## 2. Kiểm kê & Mổ xẻ Toàn bộ Check Hiện có

### 2.1 Trình chạy test `test.py` (`test.py:1-16`)

- **Cơ chế thực thi**:
  - Gom classpath từ `work/source.jar`, `work/new-api.jar`, `tools-sv/{annotations,checker,bstats-base}.jar`, và toàn bộ `smoke/libraries/**/*.jar`.
  - Biên dịch tất cả lớp test trong một lệnh `javac -proc:none --add-modules jdk.incubator.vector -nowarn` (`check=True`) vào một `tempfile.TemporaryDirectory()` (`tmp`).
  - Chạy tuần tự từng lớp bằng JVM riêng (`-XX:+UseSerialGC -Xmx460m -Dulyxspigot.metrics.test=true --add-modules jdk.incubator.vector`, `cwd=tmp`, `check=True`, `timeout=120`).
- **Điểm cần lưu ý**:
  - Không nuốt lỗi: bất kỳ mã thoát `!= 0` hay treo quá `120s` đều ném `CalledProcessError` / `TimeoutExpired` làm fail bước `Test` trên CI.
  - Dùng chung `cwd=tmp`: `PerformanceConfigRegression` (`tools-sv/PerformanceConfigRegression.java:28`) gọi `FILE.getParentFile().mkdir()` và ném `IllegalStateException("Expected isolated directory")` nếu một bài chạy trước nó lỡ tạo thư mục `ulyxspigot/`. Bài `ConfigUsageAudit` mới được đặt cuối danh sách và chỉ đọc trực tiếp từ `JarFile` nên không chạm vào `ulyxspigot/`.

### 2.2 Toàn bộ 11 Bài Regression trong `test.py`

| # | Bài check (`tools-sv/`) | Thực sự assert điều gì (`file:line`) | Nuốt lỗi / Lặp 0 lần / Vacuous? | Điểm mù / Giới hạn thực tế |
|---:|---|---|---|---|
| 1 | `PacketRegression.java` (`1-146`) | Kiểm tra `UlyxAsyncPacketSending`: (1) `checkFlushes` (`26-45`) đối chiếu 3 tổ hợp `(enabled, paperConsolidates)` -> chỉ gộp flush (`2 -> 1`) khi cả hai cùng `true`, giữ đúng thứ tự FIFO (`List.of(first, second)`); (2) `checkWriteBoundaries` (`47-89`) chứng minh gói điều khiển `ClientboundKeepAlivePacket` ép flush ngay (`flushes == 2`), gói `write` không flush có `ChannelPromise` không bị hoàn tất sớm bởi flush đang treo (`!callback.isDone()`), `writeAndFlush` có listener hoàn tất đồng bộ, và `reconfigure(false)` tắt gộp ngay trên channel đang mở. | **Không**. `runBurst` gọi `channel.checkException()` (`118`) nên mọi lỗi trong pipeline đều ném ra ngoài. | Chưa test ngưỡng xả cưỡng bức `DEFAULT_EXPLICIT_FLUSH_AFTER_FLUSHES` (256), sự kiện `channelWritabilityChanged` (channel đầy buffer), `close`/`disconnect`, hoặc gói `isTerminal()` / `hasFinishListener()`. |
| 2 | `ChunkRegression.java` (`1-258`) | Kiểm tra `ClientboundLevelChunkWithLightPacket.withDeferredSections`: (1) Đặt `Paper.excessiveTELimit=1` (`55`) để test đồng thời BE nội tuyến và BE tràn (`extraPackets`); (2) Xác nhận `buffer == null` lúc chụp snapshot (`63`); (3) Encode gói `eager` lấy mảng byte chuẩn, sau đó sửa đổi trực tiếp block, biome, heightmap, blockLight và NBT của chunk sống (`72, 211-219`), rồi encode gói `deferred` trên **virtual thread khác** (`75-80`), assert byte-for-byte khớp tuyệt đối với `eager` trước khi sửa và proxy thread-check chứng minh worker không chạm vào chunk/light/BE sống; (4) `verifyControllerFallback` (`89-103`) xác nhận khi có anti-xray controller khác `NO_OPERATION_INSTANCE` thì quay về đường eager của Paper (`!packet.isReady()`). | **Không**. `Future.get(10, SECONDS)` truyền thẳng `AssertionError`; assert `extraPackets.size() == 1` chống trường hợp property `excessiveTELimit` bị nạp muộn. | Chỉ dựng chunk giả lập 1 section bằng `sun.misc.Unsafe`; chưa test thứ tự gói khi unload chunk, teleport hoặc đổi chiều trên kết nối thật. |
| 3 | `FilterRegression.java` (`1-314`) | Chạy toàn bộ ma trận lọc gói ở cả 2 chế độ `fastPacketFilters = false` (reflection) và `true` (direct getter) (`46-53`): (1) `testSounds` (`58-87`) thử 5 cờ `sounds.*` trên cả `ClientboundSoundPacket` và `ClientboundSoundEntityPacket` (qua `STREAM_CODEC`), xác nhận chặn đúng âm thanh mục tiêu nhưng giữ nguyên âm thanh khác và namespace tuỳ chỉnh (`example:*`); (2) `testSpawnerParticles` (`127-163`) kiểm tra hạt `SMOKE`/`FLAME` quanh spawner (tâm + 6 hướng kề bị chặn; đường chéo, ngoài main thread `lookup=null`, hoặc hạt `LARGE_SMOKE` không gọi đọc block), `ClientboundBundlePacket` trộn giữ đúng thứ tự và không sửa gói gốc; (3) `testParticlePackets` (`165-206`) & `testMixedLevelEvents` (`208-241`) kiểm tra thay thế `PARTICLES_DESTROY_BLOCK` và bình thuốc nổ bằng gói âm thanh thuần với đúng công thức `volume`/`pitch`. | **Không**. Mọi danh sách mẫu đều cố định khác rỗng. | Chỉ gọi hàm package-private `UlyxPacketFilters.filter(Packet, Predicate)`, chưa gọi entrypoint `filter(ServerGamePacketListenerImpl, Packet)` kiểm tra `Bukkit.isPrimaryThread()`; 3 cờ `disableSprintParticles`, `disableFallParticles`, `disableShoulderEntityAmbientSound` nằm ở patch entity nên ngoài phạm vi bài này. |
| 4 | `PerformanceConfigRegression.java` (`1-79`) | (1) Sao chép `/configurations/ulyxspigot.yml`, bật sẵn các khoá `performance.**.enabled`, chụp map giá trị mọi static field kiểu primitive/record/`List` của `UlyxConfig` + `ImagePalette.isEnabled()` (`13-25`); (2) Lần lượt đổi từng khoá lá trong `performance.*` (71 khoá), `reload()`, assert map trạng thái khác `baseline`, trả về giá trị gốc, `reload()`, assert khớp lại `baseline` (`39-58`); (3) Kiểm tra 7 khoá `behavior.*` (kẹp `ticksBeforeKillerReset: -1 -> 0`, 4 boolean và `skipMobSetup` cho `Cow`, `minecraft:zombie`, `SKELETON`) (`60-77`). | **Không**. Assert `checked` in ra `71`; nếu gặp kiểu lạ trong `performance.*` sẽ `default -> throw new AssertionError(key)`. | Chỉ quét **78/222** khoá YAML; bỏ qua các static field kiểu `String`, `Set`, `Map`; và chỉ chứng minh reload làm đổi field trong `UlyxConfig`, **không chứng minh server có đọc field đó hay không** (đã được bổ sung bởi `ConfigUsageAudit`). |
| 5 | `AdaptiveRegression.java` (`1-139` -> `1-149`) | (1) `checkMobSnapshots` (`104-131`): 50 vòng x 2 chế độ cho `UlyxAsyncMobSpawning.calculate` với 1.024 mob, kiểm tra tính bất biến của snapshot, callback chạy trên owner thread, đếm đúng `256 CREATURE` / `768 MONSTER` và điện tích `6.0`; (2) `checkTrackerSnapshots` (`57-102`): kiểm tra ngưỡng `Admission` (`75*75=5625`), nghỉ đúng 20 lượt khi quá nửa cặp trễ hạn, `Viewers` dùng `IdentityHashMap`, worker tính đúng biên ngang/dọc và `getIfCurrent` vô hiệu kết quả ngay khi toạ độ/viewDistance đổi; (3) `MetadataWindow` (`21-40`) & `AdaptiveWork` (`41-55`): kiểm tra cửa sổ chống lặp metadata, nhịp `trackingSlot` (`40/120`, `60/120`), `deferPhase` theo MSPT (`45ms`, `46ms`, `55ms`) và `chunkLimit` xả hết hàng đợi 1.000 trong `< 200` tick. | **Không** có vòng lặp rỗng. **NHƯNG có lỗ hổng phủ nhánh** ở `MetadataWindow` (xem Mục 3 `agent/s27-mut-5`). | Trước bản vá S27, `MetadataWindow` chưa được test với gói không phải metadata xen giữa, gói metadata `>1` phần tử, và các ID boolean `3, 4, 5` / sai serializer. Đã vá đầy đủ trên `agent/s27-checks`. |
| 6 | `PaletteTest.java` (`1-66`) | (1) Với ảnh 128x128 gồm `16`, `256`, `16384` màu (có pixel alpha `< 128` và `>= 128`), so sánh kết quả byte của `MapPalette.imageToBytes` khi bật `ImagePalette` với chuẩn tắt `ImagePalette` + tắt SIMD, trên cả đường thường (`SIMD=false`) và `VectorMapPalette` (`SIMD=true`), lặp đối xứng 31 cặp (`19-40`); (2) Kiểm tra `MapColorCache` đang nạp (`isCached()=false` -> `0` lần gọi cache) và đã sẵn sàng (`isCached()=true` -> giảm từ `8192` xuống `128` lần tra cứu trên ảnh sọc 128 hàng) (`41-64`). | **Không**. Nhánh `continue` ở dòng `30` không bao giờ kích hoạt trong `test.py` vì `test.py` luôn truyền `--add-modules jdk.incubator.vector`. | Chưa tách test riêng cho biên kích thước `< 1024` pixel của `ImagePalette.tryConvert`. |
| 7 | `Regression.java` (`async.Regression`, `1-72`) | (1) `checkAutosaves` (`45-70`): kiểm tra `PlayerSaveBudget` vẫn lưu tối thiểu 1 người chơi đến hạn mỗi tick khi quá ngân sách (`1600 > 1000`), xoay vòng công bằng `[1,3,4,5,6,7]`, tôn trọng trần `maximum=2` của Paper và xử lý xoá người chơi giữa vòng; (2) `ItemMergeSchedule` (`10-16`): dàn đều đúng `10` item/tick trên 400 ID liên tiếp trong 80 tick khi `stagger=true`, giữ nhịp vanilla `2`/`40` khi `stagger=false`; (3) `UlyxAsyncDataSaving` (`17-43`): bơm 1.000 tác vụ ghi nối tiếp cho UUID 1 đang bị chặn bởi `CountDownLatch`, chứng minh UUID 2 vẫn hoàn tất độc lập không bị nghẽn, sau khi mở chốt thì 1.000 bản ghi của UUID 1 giữ đúng thứ tự `0..999`, và `shutdown()` xả nốt bản ghi `1000` (`writes.size() == 1001`). | **Không**. Đã thực chứng bắt lỗi ngay lập tức ở `agent/s27-mut-4`. | Test trực tiếp `UlyxAsyncDataSaving.enqueue` với `Runnable` giả lập, chưa gọi qua `savePlayerData` với `NbtIo` và `replaceWithBackup` trên file `.dat`/`.dat_old`. |
| 8 | `WorldTickRegression.java` (`1-61`) | (1) Kiểm tra `ParticlePolicy.range` ở chế độ chuẩn/giảm bán kính, `forced=512`, `alwaysShow=32`, hạt chiến đấu giữ `32` (`20-26`); (2) Đối chiếu **20.000** phép tính `ParticlePolicy.inRange` (gồm toạ độ biên `±30.000.000` và đúng trên mặt cầu bán kính `radius`) khớp 100% với `BlockPos.closerToCenterThan` của Paper (`27-35`); (3) Kiểm tra `ServerLevel.ulyxNextTickBudget` giảm tải về `1`, không bao giờ kẹt ở `0`, và hồi phục khi tải nhẹ (`37-41`); (4) Kiểm tra `LevelTicks` với `ulyxTickDue(..., 3)` và `cap=1` không làm mất tick nào (`count + executed == 3`) và chạy đúng thứ tự ưu tiên `["3:high", "6:normal", "9:later"]` (`43-59`). | **Không**. | Mới test các hàm tĩnh/package-private của `ServerLevel` và `LevelTicks` độc lập, chưa dựng vòng lặp `ServerLevel.tick` đầy đủ với `TickRateManager` freeze/sprint. |
| 9 | `InventoryRegression.java` (`1-250`) | Chạy toàn bộ kịch bản đồng bộ `AbstractContainerMenu` ở cả 2 chế độ `dirtyInventoryTracking = false` và `true` (`29-34`): (1) Dùng `StackWalker` trên `lastSlots` chứng minh đường tắt thực sự bỏ qua `triggerSlotListeners` cho các ô `ItemStack.EMPTY` không đổi khi bật cờ (`65-86`); (2) Kiểm chứng đồng bộ đúng khi ghi qua `CraftInventory.setItem`, listener tái nhập sửa ô khác + `setRemoteSlotUnsafe`, sửa trực tiếp `CraftItemStack` mirror (`setAmount`), sửa component NBT tại chỗ, `suppressRemoteUpdates`/`resumeRemoteUpdates`, mirror `amount=0 -> 4` không qua `Slot.set`, `carried`, `DataSlot`, `forceSlot` và `broadcastFullState` (`88-157`); (3) `checkCustomHooks` (`160-187`) chứng minh `ClassValue` tự tắt đường tắt khi lớp con override `triggerSlotListeners` hoặc `synchronizeSlotToRemote`. | **Không**. Một trong những bài unit test chặt nhất trong repo. | Test trên `TestMenu` 3 ô trong bộ nhớ, chưa đi qua gói mạng `ServerPlayer` thật. |
| 10 | `HopperRegression.java` (`1-70`) | (1) Kiểm chứng lịch backoff luỹ thừa `1, 2, 4, 8, 16, 32, 40, 40` của `HopperBlockEntity.recordIdleProbe` & `waitingForIdleProbe` (`21-28`); (2) Kiểm chứng tắt backoff (`maxTicks=0`), hạ trần (`maxTicks=3`), đồng hồ lùi, và biên chống vượt hạn khi `hopperCheck=3` (`elapsed=36` ngủ, `39` thức) (`30-34`); (3) Ghi slot (`setItem`) và đổi blockState redstone (`ENABLED=false`) đánh thức hopper ngay mà **không ghi đè** `cooldownTime == 17` của Paper (`36-46`); (4) `isEmptyIdleSource` nhận diện rương đôi rỗng, thức khi nửa thứ hai có đồ, quan sát `stack.setCount(0)` trực tiếp, không bỏ qua và **không kích hoạt sinh loot** khi rương có `LootTable` chờ mở, từ chối `SimpleContainer` lạ (`48-61`). | **Không**. | Test các phương thức package-private của `HopperBlockEntity` tách rời world; đường ghép với world/redstone/restart được kiểm tra ở `TransferProbe` (chạy thủ công ngoài CI). |
| 11 | `MetricsRegression.java` (`1-90`) | (1) Xác nhận `-Dulyxspigot.metrics.test=true`, `SERVICE_ID == 36282`, đường dẫn `plugins/bStats/config.yml` (`12-15`); (2) Bảng chân trị `resolveEnabled` đảm bảo bất kỳ lớp opt-out nào (`testMode`, `ulyxspigot.yml`, hoặc `bStats/config.yml`) đều tắt metrics (`17-20`); (3) `start()` trong test mode là no-op hoàn toàn (`!isRunning()`), `shutdown()` luỹ đẳng (`22-27`); (4) `loadOrCreateConfig` tạo UUID mới lần đầu và không bao giờ ghi đè `enabled: false`, `enabled: true` hay `serverUuid` đã có (`29-55`); (5) `UlyxConfig.reload()` nạp đúng mặc định `metrics.enabled: true` và tôn trọng toggle `false`/`true` (`57-79`). | **Không**. Đã thực chứng bắt lỗi ngay lập tức ở `agent/s27-mut-1`. | Vì `isTestMode() == true` và `Bukkit.getServer() == null`, hàm `UlyxMetrics.start()` luôn thoát sớm ở dòng `53`, nên đoạn dây nối dòng `57-105` trong `start()` không chạy trực tiếp khi test. |

### 2.3 Các Check trong Quá trình Build (`source-build.py`, `materialize.py`, `ApiCheck.java`, `Verify.java`, `package.py`)

1. **Kiểm tra SHA-256 & `patch --fuzz=0`**:
   - `source-build.py:17-45`: hàm `check(path, digest)` kiểm tra SHA-256 của `work/latest-clip.jar` (`2b1e11c0...`, Paper 1.21.11 #133) **cả lúc mới tải lẫn khi đọc lại từ cache**, kiểm tra jar Mojang tải về theo SHA-256 trong `META-INF/download-context`, và luôn kiểm tra `work/latest.jar` (`266aa45b...`) mỗi lần chạy.
   - `tools-sv/materialize.py:9-31`: ghim cứng SHA-256 cho cả 5 thư viện build (`checker.jar`, `annotations.jar`, `jsr305.jar`, `vf112.jar`, `bstats-base.jar`) và xác thực lại **mọi lần build** kể cả khi file đã có sẵn trong cache. Dòng `49` áp patch với `patch -s --batch --fuzz=0` (`check=True`), từ chối mọi độ lệch ngữ cảnh.
2. **`tools-sv/ApiCheck.java` (`1-45`)**:
   - Chạy 2 lượt trong `source-build.py:86-87`: so sánh `work/latest.jar -> work/source.jar` và `api.jar -> work/new-api.jar`.
   - Quét mọi `.class` có CRC thay đổi (trừ anonymous inner class `.*\$[0-9]+(?:\$.*)?\.class`), trích xuất toàn bộ method/field không `private` và không phải `lambda$`, báo thiếu nếu chữ ký `[static ]name+desc` biến mất. Đã thực chứng bắt lỗi chính xác ở `agent/s27-mut-3`.
   - **Giới hạn**: Nếu class của Paper bị xoá hẳn khỏi fork thì `fork.getJarEntry(n).getCrc()` ném `NullPointerException` (vẫn fail-closed); nhưng nếu một method `public` bị hạ xuống `protected` hoặc package-private thì `(access & ACC_PRIVATE) == 0` vẫn đúng nên `ApiCheck` sẽ không báo lỗi.
3. **`tools-sv/Verify.java` (`1-18`)**:
   - Chạy với cờ JVM `-Xverify:all` (`source-build.py:88`) trên toàn bộ thư mục class vừa biên dịch + viết lại hằng chuỗi bởi `BrandOutput` (`root/server` và `root/api`).
   - `Class.forName(name, false, loader).getDeclaredMethods()` buộc JVM Bytecode Verifier kiểm tra stackmap frame, kiểu lệnh và liên kết mọi kiểu tham số/trả về của ~473 class mà không chạy `<clinit>`. Chặn vacuous pass bằng `if (count < 140) throw new IllegalStateException(...)`.
   - **Lưu ý nhỏ**: `replace('/', '.')` giả định dấu phân cách đường dẫn POSIX `/` (luôn đúng trên Linux GitHub-hosted runners; nếu chạy lẻ trên Windows sẽ còn `\`).
4. **Kiểm tra đóng gói `tools-sv/package.py` (`26-29`) & `--version` cuối `source-build.py` (`90-95`)**:
   - `package.py` mở lại JAR Paperclip thành phẩm, kiểm tra CRC toàn bộ entry (`check.testzip() is None`) và đối chiếu lại SHA-256 của `META-INF/versions/1.21.11/ulyx-1.21.11-133.jar` bên trong bundle.
   - `source-build.py:91-94` khởi chạy thật `java -Xmx320m -jar ../UlyxSpigot-0.1.0.jar --version` trong `smoke/`, kiểm chứng luồng giải nén/xác thực Paperclip bootstrap và assert dòng cuối cùng của stdout bằng đúng `VERSION` (`0.1.0`).

### 2.4 Integration Test (`tools-sv/integration/test_transfers.py` & `TransferProbe.java`)

- **Phạm vi**: Chạy thủ công ngoài CI (cần file `eula.txt` đã chấp thuận), khởi chạy **4 vòng đời server thật** trên localhost (`baseline` tắt cờ tối ưu và `enabled` bật cờ tối ưu; mỗi chế độ gồm 1 lần chạy tạo dữ liệu + 1 lần khởi động lại kiểm tra bảo toàn dữ liệu trên đĩa).
- **Các bất biến được kiểm chứng thật**:
  - **Branding khởi động & runtime** (`test_transfers.py:45-50`, `TransferProbe.java:28-38`): stdout phải có `Loading UlyxSpigot 0.1.0 for Minecraft`, `This server is running UlyxSpigot version 0.1.0`, **không một dòng log nào được chứa chuỗi `'Paper'` hay `'papermc.io/downloads'`** (kể cả sau khi `TransferProbe` thực thi lệnh console `version`), đồng thời `ServerBuildInfo` giữ tương thích `BRAND_PAPER_ID` và `brandId == "ulyxspigot:ulyxspigot"`.
  - **Vật lý & sự kiện Hopper**: teleport `ArmorStand` qua Bukkit API; hopper nghỉ 50 tick vào trạng thái `idle-backoff`, nhận 16 kim cương qua Bukkit API và thức dậy đúng hạn; plugin huỷ `InventoryMoveItemEvent` giữ nguyên `16/0/0`; khi thùng đích đầy đá thì hopper vẫn hút được kim cương từ thùng nguồn; khi mở chỗ trống thì chuyển đủ `0/0/16`; chuỗi 2 hopper hút 12 thỏi vàng lơ lửng tôn trọng việc huỷ `InventoryPickupItemEvent` và chuyển đủ `12` thỏi vàng về thùng đáy; sau `world.save()` + tắt server + khởi động lại JVM mới (`verifyRestart=true`), toàn bộ 16 kim cương và 12 thỏi vàng được bảo toàn tuyệt đối, không dòng log nào có `'FAIL '` hay `' ERROR]'`.
- **Giới hạn**: `later()` trong `TransferProbe.java:142-150` bắt `Throwable`, ghi `SEVERE("FAIL ...")` rồi gọi `Bukkit.shutdown()` (exit code 0), nên độ tin cậy phụ thuộc vào việc `test_transfers.py:53` kiểm tra đồng thời marker `PASS `, `'FAIL '` và `' ERROR]'` (hiện cả 3 kiểm tra đều có mặt và chặt). Ngoài ra các cờ tối ưu gắn với kết nối người chơi được bật trong `test_transfers.py:86-100` chưa được kích hoạt sâu vì server tích hợp không có client đăng nhập.

### 2.5 Check Triển khai KingHost & GitHub Actions Workflows

- **`tools-sv/kinghost_deploy_test.py` (`1-356`)**:
  - Ràng buộc an toàn rất chặt: `NoRedirect` chặn rò rỉ `Authorization: Bearer` qua HTTP redirect (`25-27`); kiểm tra tên miền upload phải kết thúc bằng `.kinghost.vn` và đường dẫn `/upload/file` (`113-114`); đối chiếu SHA-256 từ xa (`/files/fingerprint`) ngay sau khi tải JAR lên (`132-135`) và một lần nữa sau khi hoàn tất bài test (`338-339`); từ chối chạy nếu panel không ở trạng thái `offline` (`256-257`); yêu cầu `--confirm replace-jar-delete-world` cho `deploy_test` (`234-235`); dọn sạch cả 3 thư mục chiều của world tạm (`<level>`, `<level>_nether`, `<level>_the_end`) và khôi phục `level-name` gốc trong khối cleanup kể cả khi startup lỗi (`300-328`).
  - **Giới hạn nhỏ**: `wait_for_done` (`199-214`) chỉ chờ thấy `"Done ("` trong `logs/latest.log`, chưa kiểm tra log có dòng `ERROR]`/`SEVERE` hay không; sau bước khôi phục `server.properties` (`322-327`) script bắt lỗi ghi file qua `cleanup_errors` nhưng chưa đọc ngược lại `server.properties` để assert `get_level_name == original_level` như cách đã làm với `fingerprint("server.jar")`.
- **`.github/workflows/ci.yml`, `release.yml`, `kinghost-test.yml`**:
  - `ci.yml`: quyền tối thiểu `contents: read`, `timeout-minutes: 60`, `cancel-in-progress: true` theo `github.ref`, chạy `build.py` + `test.py`, kiểm tra `test -s "$jar"`, tải artifact với `if-no-files-found: error`.
  - `release.yml`: chặn cứng mọi nhánh khác `main` ngay bước đầu (`github.ref != 'refs/heads/main'` -> `exit 1`), `cancel-in-progress: false` để không làm gãy release đang chạy, tag theo commit `ulyxspigot-0.1.0-<short_sha>` không bao giờ đụng `universespigot-1.21.11-hmm`, và kiểm tra `gh release view "$tag"` để bỏ qua êm (idempotent) khi rerun.
  - `kinghost-test.yml`: chỉ `workflow_dispatch` thủ công với mặc định `dry_run`, luôn build và chạy `test.py` trên chính JAR sắp thử trước khi gọi API KingHost.

---

## 3. Kết quả Mutation Testing Thực tế (`agent/s27-mut-1` .. `agent/s27-mut-5`)

Toàn bộ 5 nhánh đột biến tạm thời được tách trực tiếp từ `main` (`b654e3cf0867d4ef3fda698d7c6108f90061ef1e`), không bao giờ merge, và **đã bị xoá ngay lập tức khỏi `origin` lẫn local** ngay sau khi thu thập `run_id` và dòng lỗi (kèm xoá luôn artifact build của `mut-5` qua `DELETE /actions/artifacts/17874425884`).

| Nhánh tạm (đã xoá) | Commit | File & Đột biến cấy vào code sản phẩm | GitHub Actions Run | Kết quả CI | Bài check bắt lỗi / Phát hiện |
|---|---|---|---|---|---|
| `agent/s27-mut-1` | `0355bb31bf6e` | `UlyxMetrics.java:40` — Đổi `!testMode && ulyxEnabled && bStatsEnabled` thành `!testMode && (ulyxEnabled \|\| bStatsEnabled)` (làm hỏng quyền ưu tiên opt-out 2 lớp). | [`51850955194`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51850955194) | **FAILURE (Bị bắt)** | `MetricsRegression` fail tại dòng `19`: `java.lang.AssertionError: UlyxSpigot opt-out wins` |
| `agent/s27-mut-2` | `211e5efcee0f` | `UlyxPacketFilters.java:115` — Bỏ điều kiện `!Identifier.DEFAULT_NAMESPACE.equals(key.getNamespace())` trong `shouldBlockSound` (làm hỏng cô lập âm thanh custom namespace). | [`51850968994`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51850968994) | **FAILURE (Bị bắt)** | `org.ulyxspigot.ulyxspigot.network.FilterRegression` fail với `exit status 1` (`Exception in thread "main"`) |
| `agent/s27-mut-3` | `b7adb12eadee` | `MapPalette.java:497-501` — Xoá public API method `MapPalette.getNearestColor(Color)` (không có caller nội bộ nên `javac` biên dịch qua). | [`51850982271`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51850982271) | **FAILURE (Bị bắt)** | `ApiCheck` chặn ngay trong `build.py`: `org/bukkit/map/MapPalette.class missing static getNearestColor(Ljava/awt/Color;)Ljava/awt/Color;` -> `IllegalStateException: Incompatible Paper API` |
| `agent/s27-mut-4` | `4348e8b37777` | `UlyxAsyncDataSaving.java:101` — Bỏ nối chuỗi `previous.handleAsync(...)`, gọi thẳng `CompletableFuture.runAsync(write, executor)` (làm hỏng thứ tự ghi tuần tự theo từng UUID). | [`51850995719`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51850995719) | **FAILURE (Bị bắt)** | `org.ulyxspigot.ulyxspigot.async.Regression` fail tại dòng `34`: `java.lang.AssertionError at org.ulyxspigot.ulyxspigot.async.Regression.main(Regression.java:34)` |
| `agent/s27-mut-5` | `7a8b5637d081` | `MetadataWindow.java:14` — Thêm `if (!(packet instanceof ClientboundSetEntityDataPacket)) return false;` ở đầu `duplicate(...)` (không xoá mẫu `last` khi có gói tin khác xen giữa trên cùng kết nối). | [`51851007905`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51851007905) | **SUCCESS (LỌT LƯỚI trên `main`!)** | **Phát hiện lỗ hổng kiểm thử thật trong `AdaptiveRegression.java`!** CI xanh toàn bộ 11 bài test trên `main` dù bất biến giao thức bị phá vỡ. |
| `agent/s27-mut-5b` *(hậu sửa đổi)* | `17d2e4ab5600` | Áp lại đúng đột biến `mut-5` (`MetadataWindow.java:14`) trên nền `agent/s27-checks` sau khi siết `AdaptiveRegression.java`. | [`51852941523`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51852941523) | **FAILURE (Đã bị bắt!)** | `org.ulyxspigot.ulyxspigot.AdaptiveRegression` chặn ngay tại dòng `40`: `java.lang.AssertionError at AdaptiveRegression.main(AdaptiveRegression.java:40)` |
| `agent/s27-mut-6` *(kiểm chứng audit)* | `813d77e7cc8e` | `ulyxspigot.yml:10` — Cấy thêm khoá mồ côi `unread-dead-probe-key: false` chưa được đọc trong `UlyxConfig` trên nền `agent/s27-checks`. | [`51852951258`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51852951258) | **FAILURE (Đã bị bắt!)** | `ConfigUsageAudit` chặn ngay tại dòng `474`: `AssertionError: YAML keys in ulyxspigot.yml never read by UlyxConfig: [unread-dead-probe-key]` |

### Bằng chứng Log & Phân tích Lỗ hổng `agent/s27-mut-5`

- **Vì sao `mut-5` là lỗi giao thức nghiêm trọng nếu xảy ra thật**:
  Trong `ServerCommonPacketListenerImpl.send(...)`, mọi gói tin chiều gửi xuống client đều đi qua `this.metadataWindow.duplicate(...)`. Javadoc của `MetadataWindow` quy định rõ: *"One entry per connection. Any intervening packet invalidates the comparison."* Nếu trong cùng một tick, Entity ID `3` gửi gói metadata `flags=1`, sau đó bị remove/respawn hoặc nằm xen kẽ với gói điều khiển/bundle làm thay đổi trạng thái phía client rồi gửi lại `flags=1`, việc không xoá `last` khi gặp gói xen giữa sẽ khiến gói `flags=1` thứ hai bị nuốt mất, gây desync trạng thái entity trên client.
- **Cách vá tối thiểu trong `tools-sv/AdaptiveRegression.java` trên nhánh `agent/s27-checks`**:
  Bổ sung 10 dòng kiểm chứng trực tiếp vào `AdaptiveRegression.java` (`39-48`):
  1. Gói không phải metadata xen giữa (`ClientboundKeepAlivePacket`) bắt buộc xoá cửa sổ nhớ `last` (gói `update` ngay sau đó trong cùng tick `2` không được phép bị đánh dấu `duplicate`).
  2. Gói `ClientboundSetEntityDataPacket` chứa nhiều hơn 1 `DataValue` cũng phải xoá `last`.
  3. Kiểm chứng thêm nhánh `DataValue` kiểu `BOOLEAN` hợp lệ (ID `3`) được chống lặp đúng khi liên tiếp và bị từ chối + xoá `last` khi sai `EntityDataSerializer` (`BYTE` cho ID `3`).

---

## 4. Kiểm toán Sử dụng Cấu hình (`tools-sv/ConfigUsageAudit.java`)

### 4.1 Kiến trúc `tools-sv/ConfigUsageAudit.java` (Tự động mở rộng, không hardcode tổng số khoá)

`tools-sv/ConfigUsageAudit.java` được tích hợp trực tiếp vào `test.py` và phân tích thẳng bytecode ASM (`org.objectweb.asm` + `org.objectweb.asm.tree`) trên `work/source.jar` và `work/new-api.jar`:
1. **Không hardcode số lượng khoá (222)**: Khi các nhánh khác thêm khoá mới hợp lệ vào `ulyxspigot.yml`, đọc khoá đó trong `UlyxConfig` (trực tiếp, qua helper mới, qua `ConfigurationSection`, hoặc qua lớp loader phụ trong `org.ulyxspigot.*`) và sử dụng giá trị đó ở bất kỳ class server/API nào trong `work/source.jar` / `work/new-api.jar`, `ConfigUsageAudit` tự động phát hiện chuỗi lệnh bytecode và công nhận hợp lệ.
2. **4 hàng rào bảo vệ tự động**:
   - **Rào 1 (Chống khoá YAML bị bỏ quên)**: Mọi khoá lá trong `/configurations/ulyxspigot.yml` phải được `UlyxConfig` đọc giá trị (hoặc đọc qua section cha đối với map động như `limiters.redstone.block-threshold`); các chuỗi chỉ nằm trong danh sách cảnh báo `config.isSet(path)` cho khoá retired bị loại trừ tự động. Nếu kết quả đọc bị `POP` bỏ đi cũng báo lỗi ngay.
   - **Rào 2 (Chống đọc khoá ma / sai chính tả)**: Mọi đường dẫn khoá mà `UlyxConfig` đọc phải thực sự tồn tại trong `/configurations/ulyxspigot.yml` đi kèm.
   - **Rào 3 (Chống static field quên nạp trong `loadConfig`)**: Mọi static field không `final` (ngoài 5 biến trạng thái nội bộ của bộ nạp và tập đóng băng 12 field retired có sẵn từ trước) bắt buộc phải được ghi (`PUTSTATIC`) trong quá trình `loadConfig()`.
   - **Rào 4 (Chống khoá cấu hình chết / dead config key)**: Mọi static field cấu hình đang hoạt động của `UlyxConfig` và mọi khoá lá trong `ulyxspigot.yml` (ngoài nhãn phiên bản schema `config-version`) bắt buộc phải có ít nhất một điểm tiêu thụ bytecode thực tế bên ngoài `UlyxConfig` trong `work/source.jar` hoặc `work/new-api.jar` (hoặc tác vụ dọn log khởi động `UlyxConfig:runStartupLogCleanerIfNeeded`; các stub cảnh báo no-op `UlyxAsyncPathfinding` và `UlyxAsyncInventoryUpdates` bị loại trừ rõ ràng để không làm giả tham chiếu sống).

### 4.2 Danh sách Trung thực 12 Static Field Cấu hình Cũ/Chết Có sẵn trong `UlyxConfig.java`

> **Ghi chú**: Toàn bộ **222/222 khoá lá** hiện có trong `/configurations/ulyxspigot.yml` đều đang sống 100%. Tuy nhiên trong mã nguồn `UlyxConfig.java` còn lưu lại **12 static field + public getter của các khoá đã nghỉ hưu từ `config-version: 2`** (đã có cảnh báo `"Retired setting ignored"` ở `UlyxConfig.java:424-441`). Theo đúng yêu cầu, chúng tôi **không tự xoá** các field/getter này mà liệt kê đầy đủ dưới đây và đóng băng chúng trong `PREEXISTING_RETIRED_FIELDS` của `ConfigUsageAudit.java`:

| # | Static Field (`UlyxConfig.java:line`) | Public Getter tương ứng (`UlyxConfig.java:line`) | Đường dẫn YAML cũ đã nghỉ hưu | Thực trạng tham chiếu trong Bytecode `work/source.jar` |
|---:|---|---|---|---|
| 1 | `asyncPathfindingEnabled` (`66`) | `isAsyncPathfindingEnabled()` (`776`) | `asynchronous.pathfinding.enabled` | **Khoá/Field chết**: Không nạp từ YAML (luôn `false`); getter **0 caller**; `maybeConfigureAsyncSystems` chỉ truyền vào stub cảnh báo no-op `UlyxAsyncPathfinding.reconfigure`. |
| 2 | `asyncPathfindingThreads` (`67`) | `getAsyncPathfindingThreads()` (`781`) | `asynchronous.pathfinding.threads` | **Khoá/Field chết**: Không nạp từ YAML (luôn `2`); getter **0 caller**; tham số `configuredThreads` của `UlyxAsyncPathfinding.reconfigure` bị bỏ qua hoàn toàn. |
| 3 | `asyncInventoryUpdatesEnabled` (`71`) | `isAsyncInventoryUpdatesEnabled()` (`796`) | `asynchronous.inventory-updates.enabled` | **Khoá/Field chết**: Không nạp từ YAML (luôn `false`); getter **0 caller**; `maybeConfigureAsyncSystems` chỉ truyền vào stub cảnh báo no-op `UlyxAsyncInventoryUpdates.reconfigure`. |
| 4 | `asyncWorldTickingThreads` (`74`) | `getAsyncWorldTickingThreads()` (`811`) | `asynchronous.world-ticking.threads` | **Khoá/Field chết**: Không nạp từ YAML (luôn `0`); getter **0 caller**; truyền vào tham số mang tên `ignoredThreads` của `UlyxAsyncWorldTicking.reconfigure`. |
| 5 | `miscSentryDsn` (`96`) | `getMiscSentryDsn()` (`916`) | `misc.sentry.dsn` | **Khoá/Field chết hoàn toàn**: Không nạp từ YAML; **0 tham chiếu** ở bất kỳ class nào ngoài `UlyxConfig`. |
| 6 | `miscSentryTags` (`97`) | `getMiscSentryTags()` (`921`) | `misc.sentry.tags` | **Khoá/Field chết hoàn toàn**: Không nạp từ YAML; **0 tham chiếu** ở bất kỳ class nào ngoài `UlyxConfig`. |
| 7 | `performancePacketReducerFirePacketsEnabled` (`141`) | `isPerformancePacketReducerFirePacketsEnabled()` (`1096`) | `performance.packet-reducer.fire-packets.enabled` | **Khoá/Field chết hoàn toàn**: Không nạp từ YAML; **0 tham chiếu** ở bất kỳ class nào ngoài `UlyxConfig`. |
| 8 | `performancePacketReducerFirePacketsIgnoreInvisible` (`142`) | `isPerformancePacketReducerFirePacketsIgnoreInvisible()` (`1101`) | `performance.packet-reducer.fire-packets.ignore-invisible` | **Khoá/Field chết hoàn toàn**: Không nạp từ YAML; **0 tham chiếu** ở bất kỳ class nào ngoài `UlyxConfig`. |
| 9 | `performanceOptimiseDataPacks` (`143`) | `isPerformanceOptimiseDataPacks()` (`1106`) | `performance.optimiseDataPacks` | **Khoá/Field chết hoàn toàn**: Không nạp từ YAML; **0 tham chiếu** ở bất kỳ class nào ngoài `UlyxConfig`. |
| 10 | `performanceDisableSpawnerChunkTickIteration` (`171`) | `isPerformanceDisableSpawnerChunkTickIteration()` (`1246`) | `performance.disableSpawnerChunkTickIteration` | **Khoá/Field chết hoàn toàn**: Không nạp từ YAML; **0 tham chiếu** ở bất kỳ class nào ngoài `UlyxConfig`. |
| 11 | `performanceTickingWorldTicksBetweenStatisticUpdate` (`235`) | `getPerformanceTickingWorldTicksBetweenStatisticUpdate()` (`1256`) | `performance.ticking.world.ticksBetweenStatisticUpdate` | **Khoá/Field chết hoàn toàn**: Không nạp từ YAML; **0 tham chiếu** ở bất kỳ class nào ngoài `UlyxConfig`. |
| 12 | `performanceTickingEntityTicksBetweenGeneralPathCreation` (`263`) | `getPerformanceTickingEntityTicksBetweenGeneralPathCreation()` (`1301`) | `performance.ticking.entity.ticksBetweenGeneralPathCreation` | **Khoá/Field chết hoàn toàn**: Không nạp từ YAML; **0 tham chiếu** ở bất kỳ class nào ngoài `UlyxConfig`. |

*(Lưu ý phụ: 4 raw-list getter `getLimitersNonTickableEntities()`, `getLoadChunksEntities()`, `getWaterSensitiveEntities()`, `getEntityUpdateInterval()` hiện không có caller bên ngoài vì các class server gọi 4 hàm tra cứu đã chuẩn hoá `Set`/`Map` tương ứng là `isLimitersNonTickableEntity`, `isLoadChunksEntity`, `isWaterSensitiveEntity`, `getEntityUpdateIntervalFor` — cả 4 khoá YAML đó đều đang hoạt động bình thường).*

### 4.3 Bảng Kiểm toán Chi tiết Toàn bộ 222 Khoá Cấu hình trong `/configurations/ulyxspigot.yml`

| # | Khoá cấu hình (`ulyxspigot.yml:line`) | Nơi đọc (`UlyxConfig:line`) | Nơi dùng thực tế trong Server/API (`Class:method`) | Bài test bảo vệ |
|---:|---|---|---|---|
| 1 | `config-version` (`yml:4`) | `UlyxConfig:458` | `UlyxConfig:loadConfig (schema stamp config-version=2)` | `ConfigUsageAudit.java` |
| 2 | `server-brand-name-display` (`yml:7`) | `UlyxConfig:461` | `MinecraftServer:getServerModName` | `ConfigUsageAudit (bytecode)` |
| 3 | `use-spark-tps-at-tps-command` (`yml:10`) | `UlyxConfig:462` | `TicksPerSecondCommand:<class>` | `ConfigUsageAudit (bytecode)` |
| 4 | `metrics.enabled` (`yml:16`) | `UlyxConfig:463` | `UlyxMetrics:synchronized` | `MetricsRegression.java`, `ConfigUsageAudit (bytecode)` |
| 5 | `asynchronous.packet-sending.enabled` (`yml:20`) | `UlyxConfig:468` | `UlyxAsyncPacketSending:reconfigure (via UlyxConfig:maybeConfigureAsyncSystems)` | `PacketRegression.java`, `ConfigUsageAudit (bytecode)` |
| 6 | `asynchronous.chunks-sending.enabled` (`yml:23`) | `UlyxConfig:467` | `UlyxAsyncChunkSend:createPacket` | `ChunkRegression.java`, `ConfigUsageAudit (bytecode)` |
| 7 | `asynchronous.tracker.enabled` (`yml:26`) | `UlyxConfig:466` | `UlyxAsyncTracker:reconfigure (via UlyxConfig:maybeConfigureAsyncSystems)` | `AdaptiveRegression.java`, `ConfigUsageAudit (bytecode)` |
| 8 | `asynchronous.mob-spawning.enabled` (`yml:29`) | `UlyxConfig:465` | `UlyxAsyncMobSpawning:reconfigure (via UlyxConfig:maybeConfigureAsyncSystems)` | `AdaptiveRegression.java`, `ConfigUsageAudit (bytecode)` |
| 9 | `asynchronous.data-saving.enabled` (`yml:32`) | `UlyxConfig:464` | `PlayerList:<class>`, `UlyxAsyncDataSaving:reconfigure (via UlyxConfig:maybeConfigureAsyncSystems)` | `Regression.java`, `ConfigUsageAudit (bytecode)` |
| 10 | `network.tcp-fast-open` (`yml:37`) | `UlyxConfig:470` | `ServerConnectionListener:ServerHandshakePacketListenerImpl` | `ConfigUsageAudit (bytecode)` |
| 11 | `behavior.disableBlockTicking` (`yml:41`) | `UlyxConfig:659` | `ServerLevel:tick` | `PerformanceConfigRegression.java`, `ConfigUsageAudit (bytecode)` |
| 12 | `behavior.disableFluidTicking` (`yml:42`) | `UlyxConfig:660` | `ServerLevel:tick` | `PerformanceConfigRegression.java`, `ConfigUsageAudit (bytecode)` |
| 13 | `behavior.disableBlockEvents` (`yml:43`) | `UlyxConfig:661` | `ServerLevel:tick` | `PerformanceConfigRegression.java`, `ConfigUsageAudit (bytecode)` |
| 14 | `behavior.disableMobWaterSensitivity` (`yml:45`) | `UlyxConfig:662` | `LivingEntity:aiStep` | `PerformanceConfigRegression.java`, `ConfigUsageAudit (bytecode)` |
| 15 | `behavior.ticksBeforeKillerReset` (`yml:47`) | `UlyxConfig:663` | `LivingEntity:resolvePlayerResponsibleForDamage` | `PerformanceConfigRegression.java`, `ConfigUsageAudit (bytecode)` |
| 16 | `behavior.disable-goals.entities` (`yml:50`) | `UlyxConfig:664` | `Mob:<class>`, `Mob:populateDefaultEquipmentSlots` | `PerformanceConfigRegression.java`, `ConfigUsageAudit (bytecode)` |
| 17 | `behavior.disable-default-equipment-population.entities` (`yml:53`) | `UlyxConfig:665` | `Mob:<class>`, `Mob:populateDefaultEquipmentSlots` | `PerformanceConfigRegression.java`, `ConfigUsageAudit (bytecode)` |
| 18 | `behavior.allowTeleportationWithPassengers` (`yml:55`) | `UlyxConfig:658` | `CraftEntity:teleport` | `ConfigUsageAudit (bytecode)` |
| 19 | `behavior.disableInitialWorldSpawn` (`yml:57`) | `UlyxConfig:666` | `MinecraftServer:<class>` | `ConfigUsageAudit (bytecode)` |
| 20 | `behavior.disableWorldDataSaving` (`yml:59`) | `UlyxConfig:667` | `ServerChunkCache:close`, `ServerChunkCache:save`, `ServerChunkCache:scheduleSave`, `ServerLevel:moonrise$issueEmergencySave`, `ServerLevel:noSave`, `ServerLevel:save`, `ServerLevel:saveIncrementally` | `ConfigUsageAudit (bytecode)` |
| 21 | `behavior.disableChatReporting` (`yml:61`) | `UlyxConfig:668` | `DedicatedServer:enforceSecureProfile` | `ConfigUsageAudit (bytecode)` |
| 22 | `behavior.disablePortalHandling` (`yml:63`) | `UlyxConfig:669` | `EndPortalBlock:entityInside`, `NetherPortalBlock:entityInside` | `ConfigUsageAudit (bytecode)` |
| 23 | `behavior.disableProjectileMarginExpansion` (`yml:65`) | `UlyxConfig:670` | `ProjectileUtil:computeMargin` | `ConfigUsageAudit (bytecode)` |
| 24 | `behavior.disableActivationRange` (`yml:67`) | `UlyxConfig:671` | `ActivationRange:checkIfActive` | `ConfigUsageAudit (bytecode)` |
| 25 | `behavior.disableEntityAI` (`yml:69`) | `UlyxConfig:672` | `Mob:serverAiStep` | `ConfigUsageAudit (bytecode)` |
| 26 | `behavior.disableTurtleHelmetTicking` (`yml:71`) | `UlyxConfig:673` | `Player:turtleHelmetTick` | `ConfigUsageAudit (bytecode)` |
| 27 | `behavior.oldDeathItemDropBehavior` (`yml:73`) | `UlyxConfig:674` | `ServerPlayer:handleShoulderEntities` | `ConfigUsageAudit (bytecode)` |
| 28 | `behavior.revertFoodRegeneration` (`yml:75`) | `UlyxConfig:675` | `FoodData:<class>` | `ConfigUsageAudit (bytecode)` |
| 29 | `behavior.cookSpeedMultiplier` (`yml:77`) | `UlyxConfig:676` | `AbstractFurnaceBlockEntity:<class>` | `ConfigUsageAudit (bytecode)` |
| 30 | `behavior.onlyPlayersPushEntities` (`yml:79`) | `UlyxConfig:677` | `Entity:push` | `ConfigUsageAudit (bytecode)` |
| 31 | `behavior.disableEntitySuffocationCheck` (`yml:81`) | `UlyxConfig:678` | `LivingEntity:baseTick` | `ConfigUsageAudit (bytecode)` |
| 32 | `behavior.disableEntityWorldBorderDamageCheck` (`yml:83`) | `UlyxConfig:679` | `LivingEntity:baseTick` | `ConfigUsageAudit (bytecode)` |
| 33 | `behavior.disableLavaCatchesBlocksOnFire` (`yml:85`) | `UlyxConfig:680` | `LavaFluid:<class>` | `ConfigUsageAudit (bytecode)` |
| 34 | `behavior.disableLeafDecay` (`yml:87`) | `UlyxConfig:681` | `LeavesBlock:randomTick` | `ConfigUsageAudit (bytecode)` |
| 35 | `behavior.disableDragonFightTicking` (`yml:89`) | `UlyxConfig:682` | `EndDragonFight:<class>` | `ConfigUsageAudit (bytecode)` |
| 36 | `behavior.disableWardenSpawnTracking` (`yml:91`) | `UlyxConfig:683` | `Warden:increaseAngerAt` | `ConfigUsageAudit (bytecode)` |
| 37 | `behavior.disableSleepAnnounceStatus` (`yml:93`) | `UlyxConfig:684` | `SleepStatus:<class>` | `ConfigUsageAudit (bytecode)` |
| 38 | `behavior.disableEntityBrain` (`yml:95`) | `UlyxConfig:685` | `Mob:isBrainTickEnabled` | `ConfigUsageAudit (bytecode)` |
| 39 | `behavior.disablePlayerStats` (`yml:97`) | `UlyxConfig:686` | `ServerStatsCounter:save`, `ServerStatsCounter:setValue` | `ConfigUsageAudit (bytecode)` |
| 40 | `behavior.disableEntityCollisions` (`yml:99`) | `UlyxConfig:687` | `Entity:push`, `LivingEntity:pushEntities` | `ConfigUsageAudit (bytecode)` |
| 41 | `behavior.disableWeatherCycle` (`yml:101`) | `UlyxConfig:688` | `ServerLevel:resetWeatherCycle`, `ServerLevel:tick`, `ServerLevel:tickChunk` | `ConfigUsageAudit (bytecode)` |
| 42 | `behavior.disableSkyBrightnessUpdates` (`yml:103`) | `UlyxConfig:689` | `ServerLevel:moonrise$issueEmergencySave` | `ConfigUsageAudit (bytecode)` |
| 43 | `behavior.disableDolphinTreasureGoal` (`yml:105`) | `UlyxConfig:690` | `Dolphin:canUse` | `ConfigUsageAudit (bytecode)` |
| 44 | `behavior.pistons.allowTntDuplication` (`yml:109`) | `UlyxConfig:691` | `PistonBaseBlock:get` | `ConfigUsageAudit (bytecode)` |
| 45 | `behavior.structures.disableTrialChambersGeneration` (`yml:112`) | `UlyxConfig:459` | `ChunkGenerator:<class>` | `ConfigUsageAudit (bytecode)` |
| 46 | `behavior.structures.disableAncientDebrisGeneration` (`yml:114`) | `UlyxConfig:460` | `OreFeature:<class>`, `ScatteredOreFeature:<class>` | `ConfigUsageAudit (bytecode)` |
| 47 | `behavior.structures.mineshaftMinYLevel` (`yml:116`) | `UlyxConfig:692` | `MineshaftStructure:<class>` | `ConfigUsageAudit (bytecode)` |
| 48 | `behavior.structures.strongholdMinYLevel` (`yml:118`) | `UlyxConfig:693` | `StrongholdStructure:<class>` | `ConfigUsageAudit (bytecode)` |
| 49 | `behavior.structures.strongholdMaxYLevel` (`yml:120`) | `UlyxConfig:694` | `StrongholdStructure:<class>` | `ConfigUsageAudit (bytecode)` |
| 50 | `load-chunks.entities` (`yml:124`) | `UlyxConfig:695` | `Entity:<class>` | `ConfigUsageAudit.java` |
| 51 | `water-sensitive.entities` (`yml:129`) | `UlyxConfig:696` | `LivingEntity:aiStep` | `ConfigUsageAudit (bytecode)` |
| 52 | `entity-update-interval` (`yml:133`) | `UlyxConfig:697` | `ChunkMap:<class>` | `ConfigUsageAudit (bytecode)` |
| 53 | `disableGrassLightChecks` (`yml:137`) | `UlyxConfig:701` | `SpreadingSnowyDirtBlock:<class>` | `ConfigUsageAudit (bytecode)` |
| 54 | `disableSnowLightChecks` (`yml:139`) | `UlyxConfig:702` | `SnowLayerBlock:randomTick` | `ConfigUsageAudit (bytecode)` |
| 55 | `disableSpawnerLightChecks` (`yml:141`) | `UlyxConfig:703` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 56 | `spawner.minSpawnDelay` (`yml:145`) | `UlyxConfig:704` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 57 | `spawner.maxSpawnDelay` (`yml:147`) | `UlyxConfig:705` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 58 | `spawner.spawnCount` (`yml:149`) | `UlyxConfig:706` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 59 | `spawner.maxNearbyEntities` (`yml:151`) | `UlyxConfig:707` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 60 | `spawner.requiredPlayerRange` (`yml:153`) | `UlyxConfig:708` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 61 | `spawner.spawnRange` (`yml:155`) | `UlyxConfig:709` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 62 | `spawner.disableMaxNearbyEntitiesCheck` (`yml:157`) | `UlyxConfig:710` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 63 | `spawner.disableNearbyPlayersCheck` (`yml:159`) | `UlyxConfig:711` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 64 | `spawner.disableObstructionCheck` (`yml:161`) | `UlyxConfig:712` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 65 | `spawner.disableWaterPreventSpawnCheck` (`yml:163`) | `UlyxConfig:713` | `BaseSpawner:serverTick` | `ConfigUsageAudit (bytecode)` |
| 66 | `alternative-farms.raids.old-behavior` (`yml:168`) | `UlyxConfig:714` | `CraftEventFactory:applyUlyxRaidBehaviorConfig`, `Raids:<class>` | `ConfigUsageAudit (bytecode)` |
| 67 | `alternative-farms.raids.drop-ominous-bottles` (`yml:170`) | `UlyxConfig:715` | `CraftEventFactory:applyUlyxRaidBehaviorConfig` | `ConfigUsageAudit (bytecode)` |
| 68 | `combat.mace.limit-fall-distance` (`yml:175`) | `UlyxConfig:716` | `MaceItem:getSmashFallDistance` | `ConfigUsageAudit (bytecode)` |
| 69 | `combat.mace.ignore-fall-distance` (`yml:177`) | `UlyxConfig:717` | `MaceItem:getSmashFallDistance` | `ConfigUsageAudit (bytecode)` |
| 70 | `combat.alternative-hit-registration` (`yml:180`) | `UlyxConfig:718` | `ServerGamePacketListenerImpl:removePlayerFromWorld` | `ConfigUsageAudit (bytecode)` |
| 71 | `combat.disableKnockbackScaling` (`yml:182`) | `UlyxConfig:719` | `Player:playServerSideSound` | `ConfigUsageAudit (bytecode)` |
| 72 | `combat.legacyBlastProtection` (`yml:184`) | `UlyxConfig:720` | `LivingEntity:handleEntityDamage` | `ConfigUsageAudit (bytecode)` |
| 73 | `combat.disableShieldEffectiveness` (`yml:186`) | `UlyxConfig:721` | `LivingEntity:handleEntityDamage`, `LivingEntity:hurtServer` | `ConfigUsageAudit (bytecode)` |
| 74 | `combat.oldEnchantedGappleEffects` (`yml:188`) | `UlyxConfig:722` | `Consumable:Consumable` | `ConfigUsageAudit (bytecode)` |
| 75 | `combat.imitateSwordBlocking` (`yml:190`) | `UlyxConfig:723` | `LivingEntity:isLegacySwordBlocking` | `ConfigUsageAudit (bytecode)` |
| 76 | `combat.revertArmorProtection` (`yml:192`) | `UlyxConfig:724` | `LivingEntity:handleEntityDamage` | `ConfigUsageAudit (bytecode)` |
| 77 | `combat.disableNetheriteKnockbackResistance` (`yml:194`) | `UlyxConfig:725` | `LivingEntity:knockback` | `ConfigUsageAudit (bytecode)` |
| 78 | `combat.oldSharpnessDamageBuff` (`yml:196`) | `UlyxConfig:726` | `Player:turtleHelmetTick` | `ConfigUsageAudit (bytecode)` |
| 79 | `combat.preventCriticalsIfSprinting` (`yml:198`) | `UlyxConfig:727` | `Player:playServerSideSound` | `ConfigUsageAudit (bytecode)` |
| 80 | `combat.disableHitDelay` (`yml:200`) | `UlyxConfig:728` | `LivingEntity:actuallyHurt` | `ConfigUsageAudit (bytecode)` |
| 81 | `combat.enableBowBoosting` (`yml:202`) | `UlyxConfig:729` | `Projectile:readAdditionalSaveData` | `ConfigUsageAudit (bytecode)` |
| 82 | `combat.oldCollisionsProjectile` (`yml:204`) | `UlyxConfig:730` | `Projectile:readAdditionalSaveData` | `ConfigUsageAudit (bytecode)` |
| 83 | `combat.disableSweepingEdge` (`yml:206`) | `UlyxConfig:731` | `Player:playServerSideSound`, `UlyxPacketFilters:filterBundle`, `UlyxPacketFilters:shouldBlockParticle` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 84 | `combat.fishingHooksDoKnockback` (`yml:208`) | `UlyxConfig:732` | `FishingHook:<class>` | `ConfigUsageAudit (bytecode)` |
| 85 | `combat.fishingHooksPullEntities` (`yml:210`) | `UlyxConfig:733` | `FishingHook:<class>` | `ConfigUsageAudit (bytecode)` |
| 86 | `combat.oldToolAttackDamage` (`yml:212`) | `UlyxConfig:734` | `Player:turtleHelmetTick` | `ConfigUsageAudit (bytecode)` |
| 87 | `combat.criticalModifier` (`yml:214`) | `UlyxConfig:735` | `Player:turtleHelmetTick` | `ConfigUsageAudit (bytecode)` |
| 88 | `combat.knockback.oldKnockback` (`yml:218`) | `UlyxConfig:736` | `Player:playServerSideSound` | `ConfigUsageAudit (bytecode)` |
| 89 | `combat.knockback.vertical` (`yml:220`) | `UlyxConfig:737` | `Player:playServerSideSound` | `ConfigUsageAudit (bytecode)` |
| 90 | `combat.knockback.horizontal` (`yml:222`) | `UlyxConfig:738` | `Player:playServerSideSound` | `ConfigUsageAudit (bytecode)` |
| 91 | `combat.knockback.friction` (`yml:224`) | `UlyxConfig:739` | `Player:playServerSideSound` | `ConfigUsageAudit (bytecode)` |
| 92 | `combat.knockback.verticalLimit` (`yml:226`) | `UlyxConfig:740` | `Player:playServerSideSound` | `ConfigUsageAudit (bytecode)` |
| 93 | `experimental.reducePlayerChunkSourceUpdates` (`yml:231`) | `UlyxConfig:471` | `ServerGamePacketListenerImpl:<class>`, `ServerGamePacketListenerImpl:WrittenBookContent` | `ConfigUsageAudit (bytecode)` |
| 94 | `experimental.reduceChunkMidTickTaskExecution` (`yml:234`) | `UlyxConfig:472` | `MinecraftServer:<class>` | `ConfigUsageAudit (bytecode)` |
| 95 | `experimental.disableChunkNewerVersionLoadCheck` (`yml:237`) | `UlyxConfig:380`, `UlyxConfig:473` | `SerializableChunkData:SerializableChunkData`, `UlyxCommand:execute (/ulyx reload guard)` | `ConfigUsageAudit (bytecode)` |
| 96 | `experimental.compactPalettes` (`yml:239`) | `UlyxConfig:476` | `Strategy:<class>` | `ConfigUsageAudit (bytecode)` |
| 97 | `experimental.netty-transport-type` (`yml:243`) | `UlyxConfig:477` | `EventLoopGroupHolder:remote` | `ConfigUsageAudit (bytecode)` |
| 98 | `experimental.prestartVirtualThreads` (`yml:245`) | `UlyxConfig:478` | `UlyxVirtualThreadDispatcher:reconfigure (via UlyxConfig:loadConfig)` | `ConfigUsageAudit (bytecode)` |
| 99 | `developer.recalculateChunksOutOfBounds` (`yml:249`) | `UlyxConfig:479` | `RegionFile:roundToSectors` | `ConfigUsageAudit (bytecode)` |
| 100 | `developer.allowInvalidEnchantLevels` (`yml:251`) | `UlyxConfig:480` | `CraftMetaEnchantedBook:<class>`, `CraftMetaItem:<class>` | `ConfigUsageAudit (bytecode)` |
| 101 | `developer.disableAsyncCatcher` (`yml:253`) | `UlyxConfig:481` | `AsyncCatcher:catchOp` | `ConfigUsageAudit (bytecode)` |
| 102 | `developer.disableSessionLockFile` (`yml:256`) | `UlyxConfig:384`, `UlyxConfig:482` | `LevelStorageSource:checkLock`, `UlyxCommand:execute (/ulyx reload guard)` | `ConfigUsageAudit (bytecode)` |
| 103 | `developer.enable-threads-command` (`yml:258`) | `UlyxConfig:483` | `ThreadCommandSupport:isEnabled` | `ConfigUsageAudit (bytecode)` |
| 104 | `developer.debug.pistons` (`yml:261`) | `UlyxConfig:484` | `UlyxDebug:pistonsEnabled` | `ConfigUsageAudit (bytecode)` |
| 105 | `developer.debug.item-entities` (`yml:263`) | `UlyxConfig:485` | `UlyxDebug:itemEntitiesEnabled` | `ConfigUsageAudit (bytecode)` |
| 106 | `developer.debug.chunk-ticking` (`yml:265`) | `UlyxConfig:486` | `UlyxDebug:chunkTickingEnabled` | `ConfigUsageAudit (bytecode)` |
| 107 | `developer.debug.rate-limit-ms` (`yml:267`) | `UlyxConfig:487` | `UlyxDebug:shouldLog` | `ConfigUsageAudit (bytecode)` |
| 108 | `misc.log-cleaner.enabled` (`yml:272`) | `UlyxConfig:502` | `UlyxConfig:runStartupLogCleanerIfNeeded` | `ConfigUsageAudit (bytecode)` |
| 109 | `misc.log-cleaner.older-than` (`yml:274`) | `UlyxConfig:503` | `UlyxConfig:runStartupLogCleanerIfNeeded` | `ConfigUsageAudit (bytecode)` |
| 110 | `misc.log-cleaner.max-count` (`yml:277`) | `UlyxConfig:504` | `UlyxConfig:runStartupLogCleanerIfNeeded` | `ConfigUsageAudit (bytecode)` |
| 111 | `misc.disableJoinMessage` (`yml:279`) | `UlyxConfig:505` | `PlayerList:<class>` | `ConfigUsageAudit (bytecode)` |
| 112 | `misc.disableQuitMessage` (`yml:281`) | `UlyxConfig:506` | `PlayerList:remove` | `ConfigUsageAudit (bytecode)` |
| 113 | `fixes.disableUnacknowledgedChatKick` (`yml:287`) | `UlyxConfig:507` | `ServerGamePacketListenerImpl:removePlayerFromWorld` | `ConfigUsageAudit (bytecode)` |
| 114 | `fixes.fixPluginPlaceholderExploits` (`yml:289`) | `UlyxConfig:508` | `ChatProcessor:legacyFormat` | `ConfigUsageAudit (bytecode)` |
| 115 | `fixes.allowTripwireDisarmingExploit` (`yml:291`) | `UlyxConfig:509` | `TripWireBlock:playerWillDestroy` | `ConfigUsageAudit (bytecode)` |
| 116 | `fixes.disableInvalidItemWarn` (`yml:293`) | `UlyxConfig:510` | `ServerGamePacketListenerImpl:removePlayerFromWorld` | `ConfigUsageAudit (bytecode)` |
| 117 | `fixes.useSecureSeedLogic` (`yml:295`) | `UlyxConfig:511` | `CraftChunk:isSlimeChunk`, `Slime:<class>` | `ConfigUsageAudit (bytecode)` |
| 118 | `fixes.alternativeProfileLookup` (`yml:297`) | `UlyxConfig:512` | `YggdrasilGameProfileRepository:<class>` | `ConfigUsageAudit (bytecode)` |
| 119 | `fixes.disableSavingSnowballs` (`yml:300`) | `UlyxConfig:513` | `Snowball:shouldBeSaved` | `ConfigUsageAudit (bytecode)` |
| 120 | `fixes.disableSavingFireworks` (`yml:303`) | `UlyxConfig:514` | `FireworkRocketEntity:shouldBeSaved` | `ConfigUsageAudit (bytecode)` |
| 121 | `fixes.lockOpSystem` (`yml:305`) | `UlyxConfig:515` | `CraftOfflinePlayer:setOp`, `CraftPlayer:setOp`, `CraftServer:extraPluginJars`, `DedicatedServer:enforceSecureProfile`, `DedicatedServer:handleConsoleInput` | `ConfigUsageAudit (bytecode)` |
| 122 | `limiters.item.max-merge-attempts-per-tick` (`yml:312`) | `UlyxConfig:525` | `ItemEntity:mergeWithNeighbours`, `UlyxItemMergeLimiter:checkMergeBudget` | `ConfigUsageAudit (bytecode)` |
| 123 | `limiters.redstone.enabled` (`yml:315`) | `UlyxConfig:516` | `UlyxRedstoneLimiter:getEffectiveMaxPistonPush`, `UlyxRedstoneLimiter:tryAcquire`, `UlyxRedstoneLimiter:tryAcquireRedstone` | `ConfigUsageAudit (bytecode)` |
| 124 | `limiters.redstone.maxRedstonePerTick` (`yml:317`) | `UlyxConfig:517` | `UlyxRedstoneLimiter:resolveLimit`, `UlyxRedstoneLimiter:tryAcquireRedstone` | `ConfigUsageAudit (bytecode)` |
| 125 | `limiters.redstone.maxPistonPerTick` (`yml:319`) | `UlyxConfig:518` | `UlyxRedstoneLimiter:resolveLimit` | `ConfigUsageAudit (bytecode)` |
| 126 | `limiters.redstone.maxHopperPerTick` (`yml:321`) | `UlyxConfig:519` | `UlyxRedstoneLimiter:resolveLimit` | `ConfigUsageAudit (bytecode)` |
| 127 | `limiters.redstone.maxDispenserPerTick` (`yml:323`) | `UlyxConfig:520` | `UlyxRedstoneLimiter:resolveLimit` | `ConfigUsageAudit (bytecode)` |
| 128 | `limiters.redstone.maxDropperPerTick` (`yml:325`) | `UlyxConfig:521` | `UlyxRedstoneLimiter:resolveLimit` | `ConfigUsageAudit (bytecode)` |
| 129 | `limiters.redstone.maxObserverPerTick` (`yml:327`) | `UlyxConfig:522` | `UlyxRedstoneLimiter:resolveLimit` | `ConfigUsageAudit (bytecode)` |
| 130 | `limiters.redstone.maxPistonPush` (`yml:329`) | `UlyxConfig:523` | `UlyxRedstoneLimiter:getEffectiveMaxPistonPush` | `ConfigUsageAudit (bytecode)` |
| 131 | `limiters.redstone.block-threshold.OBSERVER` (`yml:331`) | `UlyxConfig:524` *(qua section `limiters.redstone.block-threshold`)* | `UlyxRedstoneLimiter:synchronized` | `ConfigUsageAudit.java` |
| 132 | `limiters.remove-excess.removeExcessMinecarts` (`yml:334`) | `UlyxConfig:526` | `UlyxVehicleLimiter:tryCullExcessMinecart` | `ConfigUsageAudit (bytecode)` |
| 133 | `limiters.remove-excess.removeExcessBoats` (`yml:336`) | `UlyxConfig:527` | `UlyxVehicleLimiter:tryCullExcessBoat` | `ConfigUsageAudit (bytecode)` |
| 134 | `limiters.remove-excess.excessMinecartsLimit` (`yml:338`) | `UlyxConfig:528` | `UlyxVehicleLimiter:tryCullExcessMinecart` | `ConfigUsageAudit (bytecode)` |
| 135 | `limiters.remove-excess.excessBoatsLimit` (`yml:340`) | `UlyxConfig:529` | `UlyxVehicleLimiter:tryCullExcessBoat` | `ConfigUsageAudit (bytecode)` |
| 136 | `limiters.non-tickable-entities` (`yml:342`) | `UlyxConfig:530` | `ServerLevel:resetWeatherCycle` | `ConfigUsageAudit (bytecode)` |
| 137 | `particles.disableSprintParticles` (`yml:347`) | `UlyxConfig:532` | `Entity:<class>` | `ConfigUsageAudit (bytecode)` |
| 138 | `particles.disableFallParticles` (`yml:349`) | `UlyxConfig:533` | `LivingEntity:checkFallDamage` | `ConfigUsageAudit (bytecode)` |
| 139 | `particles.disableDeathParticles` (`yml:351`) | `UlyxConfig:534` | `LivingEntity:tickDeath`, `UlyxPacketFilters:filterBundle`, `UlyxPacketFilters:shouldBlock` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 140 | `particles.disableBlockBreakParticles` (`yml:353`) | `UlyxConfig:535` | `UlyxPacketFilters:levelEventPacket`, `UlyxPacketFilters:shouldBlockParticle` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 141 | `particles.disableEffectParticles` (`yml:355`) | `UlyxConfig:536` | `UlyxPacketFilters:filterBundle`, `UlyxPacketFilters:levelEventPacket`, `UlyxPacketFilters:shouldBlockParticle` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 142 | `particles.disableWaterSplashParticles` (`yml:357`) | `UlyxConfig:537` | `UlyxPacketFilters:filterBundle`, `UlyxPacketFilters:shouldBlockParticle` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 143 | `particles.disableBubbleColumnParticles` (`yml:359`) | `UlyxConfig:538` | `Entity:sendBubbleColumnParticles`, `UlyxPacketFilters:filterBundle`, `UlyxPacketFilters:shouldBlockParticle` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 144 | `particles.disableSpawnerParticles` (`yml:361`) | `UlyxConfig:539` | `BaseSpawner:serverTick`, `UlyxPacketFilters:filter`, `UlyxPacketFilters:filterBundle`, `UlyxPacketFilters:shouldBlock` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 145 | `particles.disableNewCombatParticles` (`yml:363`) | `UlyxConfig:540` | `UlyxPacketFilters:filterBundle`, `UlyxPacketFilters:shouldBlock`, `UlyxPacketFilters:shouldBlockParticle` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 146 | `sounds.disableShoulderEntityAmbientSound` (`yml:367`) | `UlyxConfig:541` | `ServerPlayer:handleShoulderEntities` | `ConfigUsageAudit (bytecode)` |
| 147 | `sounds.disablePiglinAngerSound` (`yml:369`) | `UlyxConfig:542` | `UlyxPacketFilters:hasSoundFilters`, `UlyxPacketFilters:shouldBlockSound`, `ZombifiedPiglin:playAngerSound` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 148 | `sounds.disableFootStepSounds` (`yml:371`) | `UlyxConfig:543` | `UlyxPacketFilters:hasSoundFilters`, `UlyxPacketFilters:shouldBlockSound` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 149 | `sounds.disableNewCombatSounds` (`yml:373`) | `UlyxConfig:544` | `Player:playServerSideSound`, `UlyxPacketFilters:hasSoundFilters`, `UlyxPacketFilters:shouldBlockSound` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 150 | `sounds.disableShieldSounds` (`yml:375`) | `UlyxConfig:545` | `UlyxPacketFilters:hasSoundFilters`, `UlyxPacketFilters:shouldBlockSound` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 151 | `sounds.disablePistonSounds` (`yml:377`) | `UlyxConfig:546` | `PistonBaseBlock:triggerEvent`, `UlyxPacketFilters:hasSoundFilters`, `UlyxPacketFilters:shouldBlockSound` | `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 152 | `performance.adaptive-entity-tracking` (`yml:382`) | `UlyxConfig:569` | `AdaptiveWork:trackingDue` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 153 | `performance.adaptive-mob-ai` (`yml:384`) | `UlyxConfig:570` | `AdaptiveWork:deferGoalSearch` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 154 | `performance.redundant-metadata-suppression` (`yml:386`) | `UlyxConfig:571` | `ServerCommonPacketListenerImpl:suspendFlushing` | `PerformanceConfigRegression (reload/state)`, `AdaptiveRegression.java`, `ConfigUsageAudit (bytecode)` |
| 155 | `performance.chunk-send-budget.enabled` (`yml:388`) | `UlyxConfig:572` | `RegionizedPlayerChunkLoader:PlayerChunkUnloadEvent` | `PerformanceConfigRegression (reload/state)`, `AdaptiveRegression.java`, `ConfigUsageAudit (bytecode)` |
| 156 | `performance.chunk-send-budget.microseconds` (`yml:390`) | `UlyxConfig:572` | `RegionizedPlayerChunkLoader:PlayerChunkUnloadEvent` | `PerformanceConfigRegression (reload/state)`, `AdaptiveRegression.java`, `ConfigUsageAudit (bytecode)` |
| 157 | `performance.dirty-inventory-tracking` (`yml:392`) | `UlyxConfig:576` | `AbstractContainerMenu:broadcastChanges` | `PerformanceConfigRegression (reload/state)`, `InventoryRegression.java`, `ConfigUsageAudit (bytecode)` |
| 158 | `performance.player-autosave-budget.enabled` (`yml:395`) | `UlyxConfig:578` | `PlayerList:saveAll` | `PerformanceConfigRegression (reload/state)`, `Regression.java`, `ConfigUsageAudit (bytecode)` |
| 159 | `performance.player-autosave-budget.microseconds` (`yml:397`) | `UlyxConfig:577`, `UlyxConfig:578` | `PlayerList:saveAll` | `PerformanceConfigRegression (reload/state)`, `Regression.java`, `ConfigUsageAudit (bytecode)` |
| 160 | `performance.item-merge-prefilter` (`yml:399`) | `UlyxConfig:586` | `ItemEntity:mergeWithNeighbours` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 161 | `performance.skip-exhausted-merge-scans` (`yml:401`) | `UlyxConfig:587` | `ItemEntity:mergeWithNeighbours` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 162 | `performance.fast-packet-filters` (`yml:403`) | `UlyxConfig:588` | `UlyxPacketFilters:shouldBlock` | `PerformanceConfigRegression (reload/state)`, `FilterRegression.java`, `ConfigUsageAudit (bytecode)` |
| 163 | `performance.particle-broadcast.early-cull` (`yml:406`) | `UlyxConfig:589` | `ServerLevel:levelEvent` | `PerformanceConfigRegression (reload/state)`, `WorldTickRegression.java`, `ConfigUsageAudit (bytecode)` |
| 164 | `performance.particle-broadcast.limit-ambient` (`yml:408`) | `UlyxConfig:589` | `ServerLevel:levelEvent` | `PerformanceConfigRegression (reload/state)`, `WorldTickRegression.java`, `ConfigUsageAudit (bytecode)` |
| 165 | `performance.particle-broadcast.ambient-radius` (`yml:410`) | `UlyxConfig:589` | `ServerLevel:levelEvent` | `PerformanceConfigRegression (reload/state)`, `WorldTickRegression.java`, `ConfigUsageAudit (bytecode)` |
| 166 | `performance.collect-world-mspt` (`yml:412`) | `UlyxConfig:469` | `UlyxAsyncWorldTicking:reconfigure (via UlyxConfig:maybeConfigureAsyncSystems)`, `UlyxCommand:sendWorldMsptMessage` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 167 | `performance.map-palette-deduplication` (`yml:414`) | `UlyxConfig:585` | `ImagePalette:setEnabled (via UlyxConfig:loadConfig)`, `MapPalette:imageToBytes` | `PerformanceConfigRegression (reload/state)`, `PaletteTest.java`, `ConfigUsageAudit (bytecode)` |
| 168 | `performance.packet-reducer.enabled` (`yml:417`) | `UlyxConfig:547` | `ServerGamePacketListenerImpl:removePlayerFromWorld` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 169 | `performance.packet-reducer.reduceHandSwingUpdates` (`yml:419`) | `UlyxConfig:548` | `ServerGamePacketListenerImpl:removePlayerFromWorld` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 170 | `performance.cacheWorldConfigurations` (`yml:421`) | `UlyxConfig:551` | `PaperConfigurations:PaperConfigurations` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 171 | `performance.disableServerDebug` (`yml:423`) | `UlyxConfig:552` | `DedicatedServer:isDebugging`, `MinecraftServer:isDebugging` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 172 | `performance.biome-seed.enabled` (`yml:427`) | `UlyxConfig:553` | `BiomeManager:obfuscateSeed` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 173 | `performance.biome-seed.obfuscation-key` (`yml:429`) | `UlyxConfig:554` | `BiomeManager:obfuscateSeed` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 174 | `performance.dynamic-brain.enabled` (`yml:432`) | `UlyxConfig:555` | `ActivationRange:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 175 | `performance.dynamic-brain.minimum-distance` (`yml:434`) | `UlyxConfig:556` | `UlyxDab:startDistanceSquared` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 176 | `performance.dynamic-brain.maximum-activation-priority` (`yml:436`) | `UlyxConfig:557` | `ActivationRange:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 177 | `performance.dynamic-brain.activation-distance-modifier` (`yml:438`) | `UlyxConfig:560` | `ActivationRange:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 178 | `performance.dynamic-brain.disabled-entities` (`yml:440`) | `UlyxConfig:563` | `UlyxDab:dabEnabled` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 179 | `performance.disableCriterionTrigger` (`yml:442`) | `UlyxConfig:618` | `SimpleCriterionTrigger:trigger` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 180 | `performance.optimiseBlockEntities` (`yml:445`) | `UlyxConfig:594` | `CraftBlockEntityState:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 181 | `performance.optimiseChunkWriting` (`yml:447`) | `UlyxConfig:567` | `RegionFile:ChunkBuffer` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 182 | `performance.virtual-threads.enabled` (`yml:450`) | `UlyxConfig:595` | `Commands:<class>`, `CraftAsyncScheduler:CraftAsyncScheduler`, `MinecraftServer:<class>`, `ServerGamePacketListenerImpl:<class>`, `ServerGamePacketListenerImpl:removePlayerFromWorld`, `ServerLoginPacketListenerImpl:<class>`, `ServerLoginPacketListenerImpl:getAddress`, `ServerTextFilter:createWorkerPool`, `UlyxVirtualThreadDispatcher:reconfigure (via UlyxConfig:loadConfig)` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 183 | `performance.virtual-threads.bukkit-scheduler` (`yml:452`) | `UlyxConfig:565` | `CraftAsyncScheduler:CraftAsyncScheduler` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 184 | `performance.virtual-threads.chat-scheduler` (`yml:454`) | `UlyxConfig:566` | `MinecraftServer:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 185 | `performance.virtual-threads.authenticator-scheduler` (`yml:456`) | `UlyxConfig:600` | `ServerLoginPacketListenerImpl:<class>`, `ServerLoginPacketListenerImpl:getAddress`, `UlyxVirtualThreadDispatcher:reconfigure (via UlyxConfig:loadConfig)` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 186 | `performance.virtual-threads.command-logging` (`yml:458`) | `UlyxConfig:596` | `ServerGamePacketListenerImpl:removePlayerFromWorld`, `UlyxVirtualThreadDispatcher:reconfigure (via UlyxConfig:loadConfig)` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 187 | `performance.virtual-threads.tab-completing` (`yml:460`) | `UlyxConfig:597` | `ServerGamePacketListenerImpl:<class>`, `UlyxVirtualThreadDispatcher:reconfigure (via UlyxConfig:loadConfig)` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 188 | `performance.virtual-threads.command-sending` (`yml:462`) | `UlyxConfig:598` | `Commands:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 189 | `performance.virtual-threads.chat-text-filtering` (`yml:464`) | `UlyxConfig:599` | `ServerTextFilter:createWorkerPool` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 190 | `performance.disableBlockEntityTicking` (`yml:467`) | `UlyxConfig:619` | `Level:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 191 | `performance.alwaysMoistFarmland` (`yml:469`) | `UlyxConfig:609` | `FarmBlock:randomTick` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 192 | `performance.alwaysMoistSugarcane` (`yml:471`) | `UlyxConfig:610` | `SugarCaneBlock:canSurvive` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 193 | `performance.checkIfCactusCanSurviveBeforeGrowth` (`yml:473`) | `UlyxConfig:611` | `CactusBlock:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 194 | `performance.hoppers.idle-backoff.enabled` (`yml:477`) | `UlyxConfig:575` | `HopperBlockEntity:setChanged` | `PerformanceConfigRegression (reload/state)`, `HopperRegression.java`, `ConfigUsageAudit (bytecode)` |
| 195 | `performance.hoppers.idle-backoff.max-ticks` (`yml:478`) | `UlyxConfig:574`, `UlyxConfig:575` | `HopperBlockEntity:setChanged` | `PerformanceConfigRegression (reload/state)`, `HopperRegression.java`, `ConfigUsageAudit (bytecode)` |
| 196 | `performance.hoppers.enabled` (`yml:480`) | `UlyxConfig:568` | `HopperBlockEntity:addItem`, `HopperBlockEntity:sameTarget`, `HopperBlockEntity:setChanged`, `HopperBlockEntity:tryMoveItems` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 197 | `performance.hoppers.throttleFullTargetContainer` (`yml:483`) | `UlyxConfig:579` | `HopperBlockEntity:tryMoveItems` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 198 | `performance.disableTileSnapshotCreation` (`yml:485`) | `UlyxConfig:620` | `CraftBlockEntityState:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 199 | `performance.disableBlockSnapshotCreation` (`yml:487`) | `UlyxConfig:621` | `CraftBlockStates:getBlockState` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 200 | `performance.onlyPlayersUnpackLootTable` (`yml:490`) | `UlyxConfig:614` | `RandomizableContainer:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 201 | `performance.optimisePlayerMovement` (`yml:493`) | `UlyxConfig:615` | `SingleUserAreaMap:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 202 | `performance.optimisePlayerPickup` (`yml:496`) | `UlyxConfig:617` | `ItemEntity:mergeWithNeighbours` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 203 | `performance.optimiseRails` (`yml:499`) | `UlyxConfig:616` | `PoweredRailBlock:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 204 | `performance.disableBukkitVanishAPI` (`yml:501`) | `UlyxConfig:657` | `CraftPlayer:canSee` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 205 | `performance.ticking.enableEfficientTickLimiter` (`yml:505`) | `UlyxConfig:581` | `ServerLevel:ulyxScheduledTickBudget` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 206 | `performance.ticking.entity.ticksBetweenCollisions` (`yml:509`) | `UlyxConfig:636` | `LivingEntity:aiStep` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 207 | `performance.ticking.entity.ticksBetweenLineOfSightUpdate` (`yml:512`) | `UlyxConfig:639` | `LivingEntity:hasLineOfSight` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 208 | `performance.ticking.entity.ticksBetweenWaterChecks` (`yml:515`) | `UlyxConfig:642` | `Entity:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 209 | `performance.ticking.entity.ticksBetweenEquipmentUpdate` (`yml:518`) | `UlyxConfig:645` | `LivingEntity:causeExtraKnockback` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 210 | `performance.ticking.entity.ticksBetweenFluidOnEyes` (`yml:521`) | `UlyxConfig:648` | `Entity:updateFluidOnEyes` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 211 | `performance.ticking.entity.ticksBetweenSuffocation` (`yml:524`) | `UlyxConfig:651` | `LivingEntity:shouldCheckForSuffocation` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 212 | `performance.ticking.entity.ticksBetweenActivationRangeDelay` (`yml:527`) | `UlyxConfig:654` | `ActivationRange:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 213 | `performance.ticking.world.ticksBetweenFluidTicking` (`yml:531`) | `UlyxConfig:582` | `ServerLevel:tick` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 214 | `performance.ticking.world.ticksBetweenBlockTicking` (`yml:534`) | `UlyxConfig:583` | `ServerLevel:tick` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 215 | `performance.ticking.world.ticksBetweenBlockEvents` (`yml:537`) | `UlyxConfig:584` | `ServerLevel:tick` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 216 | `performance.ticking.world.ticksBetweenRaidTicking` (`yml:540`) | `UlyxConfig:622` | `Raid:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 217 | `performance.ticking.world.ticksBetweenMovingItemMergeSearch` (`yml:543`) | `UlyxConfig:631` | `ItemEntity:<class>` | `PerformanceConfigRegression (reload/state)`, `Regression.java`, `ConfigUsageAudit (bytecode)` |
| 218 | `performance.ticking.world.ticksBetweenStaticItemMergeSearch` (`yml:546`) | `UlyxConfig:631` | `ItemEntity:<class>` | `PerformanceConfigRegression (reload/state)`, `Regression.java`, `ConfigUsageAudit (bytecode)` |
| 219 | `performance.ticking.world.staggerItemMergeSearch` (`yml:548`) | `UlyxConfig:631` | `ItemEntity:<class>` | `PerformanceConfigRegression (reload/state)`, `Regression.java`, `ConfigUsageAudit (bytecode)` |
| 220 | `performance.ticking.world.ticksBetweenItemStuck` (`yml:551`) | `UlyxConfig:580` | `ItemEntity:<class>` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 221 | `performance.ticking.world.ticksBetweenPrecipitationUpdates` (`yml:554`) | `UlyxConfig:625` | `ServerLevel:ulyxPrecipitationDue` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |
| 222 | `performance.ticking.world.ticksBetweenChunkUpdate` (`yml:557`) | `UlyxConfig:628` | `ServerChunkCache:<class>`, `ServerLevel:tickChunk` | `PerformanceConfigRegression (reload/state)`, `ConfigUsageAudit (bytecode)` |

---

## 5. Bằng chứng Thực thi CI trên Nhánh `agent/s27-checks`

- **Lượt chạy xác minh code check mới (`test.py` + `AdaptiveRegression` đã siết + `ConfigUsageAudit`)**:
  - Commit: `2267ff96ab65261b927d3311fee9f5dddde35e96`
  - GitHub Actions Run: [`51852377776`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51852377776) — **SUCCESS (Xanh 100%)**
  - Dòng kết quả thực tế từ `ConfigUsageAudit` trên runner:
    `PASS: audited 222 YAML keys (1 via parent section) and 217 active UlyxConfig fields across server/API bytecode (12 frozen pre-existing retired fields)`

