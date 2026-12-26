# Báo cáo Kiểm toán Hệ thống Check, Cấu hình & GitHub Workflows trên Bản Tích hợp (S27B — Lượt 2)

- **Ngày kiểm toán**: `2026-12-26`
- **Vai trò**: `S27B` (`Checks Auditor — Round 2`, mục `10.6` kế hoạch: *"Lượt 2 chạy trên HEAD integration để chắc merge không làm hỏng check nào"*)
- **Nhánh đối tượng (chỉ đọc)**: `origin/integration/2026-12-26`
  - **HEAD commit**: `be9645056f4f4fc4abde64750544132c4b6b297d` (`docs(audit): add S13 surgical integration & full CI verification report [skip ci]`)
  - **Code commit chạy CI**: `1e29c35396b692b4f679b5916c14b52c2448cf0e` (`git diff 1e29c35396b6..be9645056f4f` chỉ thêm duy nhất tệp báo cáo `audits/2026-12-26/S13-integration-report.md`, **0** khác biệt mã nguồn/patch/test/config/workflow)
  - **Base commit (`origin/main`)**: `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`
  - **CI Run đối chiếu**: [`51869008437`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51869008437) (`completed / success`, artifact `UlyxSpigot-0.1.0-1e29c35396b6`, JAR SHA-256 `aafded6222d04811d728da4ec4967338c1966c4b9974d23bdf0741d4436e41a4`)
- **Phiên bản (`VERSION`)**: `0.1.0` (giữ cố định tuyệt đối)
- **Trạng thái workspace `d:\UlyxSpigot`**: `100%` chỉ đọc (`## main...origin/main`, không sửa/tạo/checkout bất kỳ tệp nào)

---

## 1. Phán quyết Tổng hợp (Executive Verdict): `PASS_WITH_FINDINGS` (2 phát hiện cần ghi nhận / đồng bộ nhẹ, 0 lỗi hỏng logic JAR hay rò rỉ workflow `main`)

| Hạng mục kiểm toán | Kết luận | Tóm tắt thực chứng |
|---|---|---|
| **1. Toàn bộ 21 bộ test hồi quy trong `test.py` & CI Run `51869008437`** | **`PASS` (kèm 1 phát hiện flush log `STDOUT`)** | Cả **21/21** bài (11 bài gốc + 10 bài mới) đều thực sự khởi chạy JVM riêng trong CI Run `51869008437` (`21` dòng `WARNING: Using incubator modules: jdk.incubator.vector` ở bước `Test`) và thoát với mã `0` (`check=True`). **0** bài pass rỗng (vacuous pass), **0** bài nuốt `AssertionError`/`Exception`, đầy đủ assert wire-level. **Phát hiện `[F-02]`**: **20/21** bài in `PASS:` ra log CI, riêng bài #16 **`BlockEntityShieldRegression` không hiện dòng `PASS:` trên log CI** (và dòng `PASS:` thứ 2 ở cuối `PerformanceConfigRegression` cũng bị hụt) do gọi `System.out.println` ngay trước khi kết thúc `main()` sau `Bootstrap.bootStrap()`, khiến bộ đệm bất đồng bộ Log4j2 `LoggedPrintStream` chưa kịp xả trước khi JVM đóng. |
| **2a. `ulyxspigot.yml`, `UlyxConfig.java` & Bytecode Consumers** | **`PASS` tuyệt đối** | Toàn bộ **14 khoá YAML lá mới** của S22 (`anti-xray.block-entities.*`), S23 (`anti-xray.line-of-sight.*`), S24 (`anti-xray.mining-alerts.*`), S26 (`performance.idle-furnace-backoff.*`) đều nằm gọn dưới 1 khoá gốc `anti-xray:` / `performance:` duy nhất (**0** khoá YAML trùng lặp trên toàn bộ `288` đường dẫn), **cả 4 tính năng mới đều mặc định `enabled: false`** (kể cả S25 `WorldConfiguration.Anticheat.AntiXray.enabled = false`), nạp đúng trong `UlyxConfig`, có consumer thật trong bytecode server, và được `ConfigUsageAudit` (`236` khoá YAML, `227` active static fields) + `PerformanceConfigRegression` (`73` khoá `performance.*`) kiểm chứng đầy đủ. |
| **2b. Cây bảo vệ (`paper-server/src/minecraft/`, `sv-source/`, `paper-api/`) & Gương `fork/src/main/`** | **`FAIL_MIRROR_SYNC` (`[F-01]`)** | `paper-server/src/minecraft/`, `sv-source/`, `paper-api/`, `VERSION` và `.gitignore` giữ nguyên **100% (`0` diff)** so với `origin/main`. **NHƯNG phát hiện `[F-01]` lệch gương `fork/src/main/`**: tệp `fork/src/main/java/io/papermc/paper/command/UlyxCommand.java` (`4465dde5...`, 149 dòng cũ từ `main`) **KHÔNG khớp byte-for-byte** với `paper-server/src/main/java/io/papermc/paper/command/UlyxCommand.java` (`deefe0a8...`, 489 dòng đã thêm `/ulyx antixray` của S24); đồng thời 5 lớp mới trong `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/antixray/*.java` chưa được chép sang `fork/src/main/`. *(Không ảnh hưởng JAR build vì `source-build.py` không đọc `fork/`, nhưng vi phạm quy ước đồng bộ gương trong `OPTIMIZATIONS.md:53-58`).* |
| **3. Toàn bộ 10 Workflow trong `.github/workflows/` khi fast-forward `main`** | **`PASS` tuyệt đối (`10/10`)** | Có tổng cộng **10** tệp workflow trên `origin/integration/2026-12-26`. Khi fast-forward lên `main`, **CHỈ ĐÚNG `ci.yml` và `release.yml`** tự chạy trên `push: branches: [main]`. Cả **8/8** workflow phụ/benchmark/evidence/KingHost (`antixray-check.yml`, `ax-config-bench.yml`, `bootstrap-evidence.yml`, `chunk-bench.yml`, `hopper-check.yml`, `kinghost-test.yml`, `mineflayer-stress.yml`, `redstone-bench.yml`) **TUYỆT ĐỐI KHÔNG** có `main` trong `push.branches` và **KHÔNG BAO GIỜ** tự chạy hay tự chạm vào KingHost khi push `main`. |

---

## 2. Chi tiết Phát hiện Đối kháng (`[F-01]` .. `[F-04]`)

### `[F-01]` (Medium — Vệ sinh gương đối chiếu `fork/src/main/`): `UlyxCommand.java` lệch byte-for-byte và thiếu 5 lớp `antixray/` trong `fork/src/main/`
- **Bằng chứng Git Tree trên `origin/integration/2026-12-26` (`be9645056f4f`)**:
  - Trong 26 tệp đang tồn tại sẵn dưới `fork/src/main/`:
    - **25/26 tệp khớp byte-for-byte** với `paper-server/src/main/` (S13 đã đồng bộ `UlyxConfig.java` `b0b53fd7...`, `UlyxRailOptimizations.java`, và `ulyxspigot.yml` `c8c358b...`).
    - **1/26 tệp LỆCH byte-for-byte**:
      - `fork/src/main/java/io/papermc/paper/command/UlyxCommand.java`: blob `4465dde577842c691127e9224b94fe87be27a622` (bản 149 dòng của `origin/main`).
      - `paper-server/src/main/java/io/papermc/paper/command/UlyxCommand.java`: blob `deefe0a8dcb49dfe1de6275ec9879bfd9e6db5b7` (bản 489 dòng sau khi gộp nhánh `origin/agent/ax-alerts` của S24 thêm `/ulyx antixray [status|inspect|reset]`).
  - Ngoài ra, **5 lớp custom mới** thuộc package `org.ulyxspigot.ulyxspigot.antixray` được thêm vào `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/antixray/` chưa có bản sao trong `fork/src/main/java/org/ulyxspigot/ulyxspigot/antixray/`:
    1. `BlockEntityShield.java`
    2. `ImmutableOcclusionVolume.java`
    3. `LineOfSightHider.java`
    4. `MiningPatternAlerts.java`
    5. `VoxelRayCaster.java`
    *(Lưu ý lịch sử từ `origin/main`: 3 lớp `AdaptiveWork.java`, `PlayerSaveBudget.java`, `MetadataWindow.java` vốn cũng chỉ nằm ở `paper-server/src/main/` từ trước đợt này).*
- **Đánh giá tác động**:
  - **Không làm hỏng bản build hay runtime**: `tools-sv/sources.txt` (`162` dòng) biên dịch trực tiếp `paper-server/src/main/java/io/papermc/paper/command/UlyxCommand.java` và cả 5 lớp `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/antixray/*.java`; thư mục `fork/` hoàn toàn không được đọc bởi `build.py` / `source-build.py` / `test.py`.
  - **Khuyến nghị xử lý trước khi fast-forward `main`**: Chép đồng bộ `paper-server/src/main/java/io/papermc/paper/command/UlyxCommand.java` sang `fork/src/main/java/io/papermc/paper/command/UlyxCommand.java` (và chép 5 lớp `antixray/*.java` sang `fork/src/main/java/org/ulyxspigot/ulyxspigot/antixray/`) để tuân thủ tuyệt đối `OPTIMIZATIONS.md:53-58`.

### `[F-02]` (Low — Quan sát log CI): `BlockEntityShieldRegression` chạy đủ 100% và exit `0` nhưng mất dòng `PASS:` trên log CI Run `51869008437` do Log4j2 async `STDOUT`
- **Bằng chứng trong log CI Run `51869008437` (dòng `470–475`)**:
  ```text
  470: 00:13:37.5475196Z [00:13:37 INFO]: [STDOUT]: PASS: AntiXray 1.21.11 defaults (enabled=false), registry & lighting safety, controller wire obfuscation, and YAML preservation
  471: 00:13:37.7091197Z WARNING: Using incubator modules: jdk.incubator.vector
  472: 00:13:38.3184735Z 2026-12-26T00:13:38.317455066Z main WARN Advanced terminal features are not available in this environment
  473: 00:13:43.9101902Z WARNING: Using incubator modules: jdk.incubator.vector
  ```
- **Giải phẫu nguyên nhân**:
  - JVM thứ 16 trong `test.py` (`net.minecraft.network.protocol.game.BlockEntityShieldRegression`) khởi chạy lúc `00:13:37.709Z`, gọi `Bootstrap.bootStrap()` ở `BlockEntityShieldRegression.java:88` (bọc `System.out` vào `LoggedPrintStream` bất đồng bộ của Log4j2), chạy toàn bộ 4 hàm kiểm chứng wire-level trong ~6,2 giây, khôi phục `ulyxspigot.yml` trong `finally`, gọi `System.out.println("PASS: BlockEntityShield...")` ở dòng `105` rồi thoát ngay hàm `main()` với exit code `0` (`subprocess.run(..., check=True)` qua sạch).
  - Do JVM kết thúc ngay lập tức sau `System.out.println(...)` mà không flush `FileDescriptor.out` gốc (khác với `ChunkWireRegression.java:99` lưu `PrintStream rawOut = System.out` trước `Bootstrap.bootStrap()`, và khác với `MiningPatternRegression.java:51` ghi thẳng ra `new FileOutputStream(FileDescriptor.out)`), hàng đợi async của Log4j2 chưa kịp xả dòng `[STDOUT]: PASS: BlockEntityShield...` trước khi tiến trình đóng. Hiện tượng y hệt cũng xảy ra với dòng `PASS:` thứ hai ở cuối `PerformanceConfigRegression.java:77` (sau `Bootstrap.bootStrap()` ở dòng `71`).
  - **Không làm lọt lỗi**: nếu bất kỳ `check(...)` nào trong `BlockEntityShieldRegression` thất bại, `AssertionError` chưa bắt làm JVM thoát với mã `!= 0` và `test.py` (`check=True`) đánh trượt CI ngay lập tức. Nếu muốn log CI hiện đủ 21/21 banner `PASS:`, chỉ cần ghi ra `FileDescriptor.out` hoặc lưu `PrintStream rawOut = System.out` trước `Bootstrap.bootStrap()`.

### `[F-03]` (Low — Vệ sinh thư mục dùng chung `cwd=tmp` trong `test.py`): Phụ thuộc thứ tự của `PerformanceConfigRegression`
- `test.py` chạy tuần tự cả 21 JVM trong cùng `cwd=tmp`:
  - Các bài #1–#3 (`PacketRegression`, `ChunkRegression`, `FilterRegression`) giữ sạch `tmp` (không tạo `tmp/ulyxspigot/`), nên bài #4 (`PerformanceConfigRegression.java:28`, `if (!FILE.getParentFile().mkdir()) throw ...`) chạy thành công.
  - Bài #4 vẫn để lại `tmp/ulyxspigot/ulyxspigot.yml` với `performance.**.enabled: true` và 7 cờ `behavior.*` đã bật trên đĩa cho các bài #5–#15 (khiến bài #14 `AntiXrayEquivalenceRegression` khi khởi tạo `UlyxConfig` bật 1 daemon thread `UlyxAsyncDataSaving`, không gây sai lệch kết quả).
  - Từ bài #16 (`BlockEntityShieldRegression.java:395-401`) trở đi, khối `finally` ghi đè lại nguyên bản `/configurations/ulyxspigot.yml` sạch về mặc định phát hành, và các bài #17 (`LineOfSightHiderRegression`), #18 (`MiningPatternRegression`), #19 (`FurnaceRegression`), #20 (`RuntimeBugFixesRegression`) đều dọn sạch/khôi phục `ulyxspigot.yml` trong `finally` (các bài #11 `MetricsRegression`, #13 `MovementDefaultsRegression`, #15 `AntiXrayConfigRegression` xoá sạch thư mục tạm `Files.createTempDirectory(...)` riêng trong `finally`). Bài #21 (`ConfigUsageAudit`) đọc trực tiếp từ `work/source.jar` và không đụng `tmp/ulyxspigot/`.
  - **Kết luận**: Với thứ tự 21 bài hiện tại trên `origin/integration/2026-12-26`, **không có bất kỳ rò rỉ file tạm nào làm sai lệch hay vô hiệu hoá bài chạy sau**.

### `[F-04]` (Informational — Độ bền chống nhiễu thời gian & phạm vi quét bytecode):
- `FurnaceRegression.java:649` có 1 lệnh assert thời gian thực `check(totalOnNanos < totalOffNanos, ...)` cuối microbenchmark ABBA. Trên CI Run `51869008437`, biên an toàn rất rộng (`OFF avg = 56.805 ms` vs `ON avg = 13.712 ms`, nhanh hơn **4,14 lần** qua 8 pha x 1.000 tick sau warmup), và `LineOfSightHiderRegression.java:818` đặt trần rất rộng (`medianSnapBot < 50_000us`, thực đo `~3_040us`, biên **16 lần**; warmup dùng trần `5s` từ commit `292278d`).
- `RuntimeBugFixesRegression.java:320-383` đã quét ASM9 rất tốt cho `ServerGamePacketListenerImpl#tickPlayer` (`isChunkSent` trước `aboveGroundTickCount` & `aboveGroundVehicleTickCount`), `RegionizedPlayerChunkLoader$PlayerChunkLoaderData` (`chunkSendBudgetNanos` + `chunkPosition`), và `PlayerList#remove` (`MiningPatternAlerts.onPlayerQuit` + `LineOfSightHider.onPlayerDisconnect`), nhưng chưa thêm assert ASM cho 3 dòng reset `clientIsFloating` / `resetFlyingTicks()` trong `internalTeleport` mới thêm ở commit `1e29c35` (đã được thực chứng runtime bởi 50 bot Mineflayer ở Run `51868999036` với `0` kick `flying`).

---

## 3. Kiểm toán Chi tiết Toàn bộ 21 Bộ Test Hồi quy trong `test.py` (Mục 1)

Đối chiếu từng bài theo đúng thứ tự thực thi trong `test.py` (`lines 8-30`) và log thực tế của CI Run `51869008437`:

| # | Lớp test (`test.py`) | Nhóm | Chạy & Exit `0` trên Run `51869008437`? | Dòng `PASS:` thực tế trong log Run `51869008437` | Vacuous / Nuốt lỗi / Rò file `tmp`? | Đánh giá Assert Wire-Level & Bất biến Cốt lõi |
|---:|---|---|---|---|---|---|
| 1 | `PacketRegression` | Gốc | Có (JVM #1) | Dòng `414`: `PASS: opt-in Netty flush consolidation, FIFO writes, control flushes and callback boundaries` | Không (`channel.checkException()`, không chạm đĩa) | Giữ nguyên FIFO Netty writes, flush gói control `ClientboundKeepAlivePacket`, cô lập `ChannelPromise` write-only. |
| 2 | `net.minecraft.network.protocol.game.ChunkRegression` | Gốc | Có (JVM #2) | Dòng `417`: `PASS: deferred chunk snapshot, codec parity, overflow block entities and anti-xray controller handoff` | Không (`Future.get`, không tạo `ulyxspigot/`) | Đối chiếu byte-for-byte `ClientboundLevelChunkWithLightPacket.STREAM_CODEC` giữa eager và virtual-thread deferred sau khi sửa chunk sống, `extraPackets` (`excessiveTELimit=1`), fallback anti-xray readiness. |
| 3 | `org.ulyxspigot.ulyxspigot.network.FilterRegression` | Gốc | Có (JVM #3) | Dòng `420`: `PASS: sound and particle packets, both filter modes, spawn boundaries, and mixed bundles` | Không (giữ `loaded=true` tạm thời, không chạm đĩa) | Kiểm chứng `ClientboundSoundPacket`, `ClientboundSoundEntityPacket.STREAM_CODEC`, `ClientboundAnimatePacket`, `ClientboundEntityEventPacket`, `ClientboundLevelEventPacket`, giữ nguyên thứ tự & tính bất biến của `ClientboundBundlePacket`. |
| 4 | `PerformanceConfigRegression` | Gốc | Có (JVM #4) | Dòng `423`: `PASS: 73 performance keys changed and restored runtime config state individually` *(dòng `PASS:` thứ 2 ở line 77 hụt flush Log4j2)* | Không vacuous; tạo & để lại `tmp/ulyxspigot/ulyxspigot.yml` (xem `[F-03]`) | Tự động mở rộng từ `71` lên **`73` khoá `performance.*`** (bao gồm cả 2 khoá mới S26 `idle-furnace-backoff.enabled` & `max-ticks`), chứng minh từng khoá đều đổi và khôi phục state `UlyxConfig`. |
| 5 | `org.ulyxspigot.ulyxspigot.AdaptiveRegression` | Gốc + S27 vá | Có (JVM #5) | Dòng `426, 427, 428` (đủ 3 dòng `PASS:`) | Không (`UlyxAsyncTracker.shutdown()`, `UlyxAsyncMobSpawning.shutdown()` trong `finally`) | Giữ nguyên bản vá S27 Lượt 1 (`lines 39-48`): kiểm chứng `MetadataWindow` xoá mẫu `last` khi xen gói `ClientboundKeepAlivePacket`, gói đa mục, boolean ID `3` và sai serializer. |
| 6 | `PaletteTest` | Gốc | Có (JVM #6) | Dòng `436`: `PASS: warming and ready map caches; 8192 to 128 lookups on stripes` | Không | Đối chiếu byte-for-byte `MapPalette.imageToBytes` giữa `SIMD=false/true` và `ImagePalette=false/true` trên `16/256/16384` màu + `MapColorCache`. |
| 7 | `org.ulyxspigot.ulyxspigot.async.Regression` | Gốc | Có (JVM #7) | Dòng `438, 440` (đủ 2 dòng `PASS:`) | Không (`UlyxAsyncDataSaving.shutdown()` trong `finally`) | `PlayerSaveBudget` xoay vòng công bằng, `ItemMergeSchedule` dàn đều `10/tick`, `1001` tác vụ ghi tuần tự theo UUID không chặn chéo UUID khác. |
| 8 | `net.minecraft.server.level.WorldTickRegression` | Gốc | Có (JVM #8) | Dòng `443, 444` (đủ 2 dòng `PASS:`) | Không | `20.000` phép so sánh `ParticlePolicy.inRange` vs Paper `closerToCenterThan`, `ulyxNextTickBudget` không bao giờ kẹt `0`, thứ tự ưu tiên `LevelTicks`. |
| 9 | `net.minecraft.world.inventory.InventoryRegression` | Gốc | Có (JVM #9) | Dòng `447`: `PASS: inventory sync with tracking off and on, Bukkit writes and mirrors, listeners, suppression and forced sync` | Không (khôi phục `dirtyInventoryTracking` trong `finally`) | Kiểm chứng đầy đủ sự kiện đồng bộ container (`full:3`, `offhand`, `slot:<idx>:<count>`, `carried:<count>`, `data:<slot>:<val>`), mirror `CraftItemStack`, `suppressRemoteUpdates`, `forceSlot`, `ClassValue` custom hook fallback. |
| 10 | `net.minecraft.world.level.block.entity.HopperRegression` | Gốc | Có (JVM #10) | Dòng `450`: `PASS: hopper backoff deadlines, wake and cooldown isolation, and live double-chest and loot checks` | Không | Lịch backoff luỹ thừa `1..40`, cô lập `cooldownTime == 17`, đánh thức bởi `setItem`/redstone, rương đôi & bảo toàn `LootTable` chưa mở. |
| 11 | `MetricsRegression` | Gốc | Có (JVM #11) | Dòng `453`: `PASS: bStats test mode, opt-out precedence, config preservation and metrics toggle` | Không (xoá sạch `tempDir` trong `finally`) | Bảng chân trị opt-out 2 lớp (`ulyxspigot.yml` & `plugins/bStats/config.yml`), `SERVICE_ID == 36282`, không chạm mạng ở test mode. |
| 12 | `net.minecraft.network.protocol.game.ChunkWireRegression` | **Mới (S17)** | Có (JVM #12) | Dòng `456`: `PASS: chunk wire layout, reverse section decode, deferred snapshot byte parity, BlockEntityInfo wire codec and anti-xray ChunkPacketInfo offsets` | Không (khoá `loaded=true` và khôi phục trong `finally`; in qua `rawOut` kèm `flush()`) | **Rất chặt ở mức bit/wire**: giải mã thủ công từng byte `HEIGHTMAPS_STREAM_CODEC` (3 client heightmaps), 8 chế độ `PalettedContainer` (`0/4/5/8/15`-bit + kiểm tra mọi bit đệm thừa `== 0`), `LevelChunkSection#read`, chặn `> 2 MiB`, 4 cổng `UlyxAsyncChunkSend` + 4 luồng đua `encodeSectionSnapshots()`, raw wire `BlockEntityInfo.LIST_STREAM_CODEC` (`packedXZ=0xFF`, signed short `y=-2032/2031`, `TAG_COMPOUND`/`TAG_END`, lọc `PublicBukkitValues`, `readableBytes()==0`), và offset byte/bit chính xác của `ChunkPacketInfo` qua ranh giới từ 64-bit. |
| 13 | `MovementDefaultsRegression` | **Mới (S20)** | Có (JVM #13) | Dòng `459`: `PASS: SpigotConfig ASM parity, ServerGamePacketListenerImpl (i * speed) bytecode, 4 spigot.yml migration states and IEEE-754 movement math` | Không (xoá sạch `tempDir` và gỡ `Logger` handler trong `finally`) | Quét ASM9 chữ ký `SpigotConfig` & thứ tự lệnh `ILOAD; I2D; DLOAD; DMUL; DMUL` `(i * speed)` chống `0.0 * Double.MAX_VALUE = NaN`, kiểm tra đủ 4 trạng thái di trú `spigot.yml` (`config-version: 12`, marker một lần) + toán học IEEE-754. |
| 14 | `io.papermc.paper.antixray.AntiXrayEquivalenceRegression` | **Mới (S21)** | Có (JVM #14) | Dòng `464`: `PASS: AntiXrayEquivalenceRegression verified 234 chunk matrix runs (8065536 packet bytes bit-for-bit identical) and 792 updateNearbyBlocks coordinate scenarios` | Không (`URLClassLoader` đóng trong `try-with-resources`) | Nạp trực tiếp class Paper gốc từ `work/latest.jar`, đối chiếu **bit-for-bit 8.065.536 byte gói chunk** qua **234** tổ hợp (`HIDE`/`OBFUSCATE`/`OBFUSCATE_LAYER`, 3 môi trường, `0/4/5/6/7/8/15`-bit `GlobalPalette`, số lần rút `ThreadLocalRandom` khớp tuyệt đối) + **792** kịch bản `onBlockChange` / `onPlayerLeftClickBlock`. |
| 15 | `AntiXrayConfigRegression` | **Mới (S25)** | Có (JVM #15) | Dòng `470`: `PASS: AntiXray 1.21.11 defaults (enabled=false), registry & lighting safety, controller wire obfuscation, and YAML preservation` | Không (xoá sạch `tempRoot` và khôi phục `Bukkit.server` / `MinecraftServer.SERVER` / `SpigotConfig.config` trong `finally`) | Kiểm chứng mặc định `enabled == false`, `lavaObscures == false`, `32` `hiddenBlocks` & `12` `replacementBlocks` đăng ký hợp lệ trong 1.21.11, toàn bộ 28 non-`EntityBlock` có `lightEmission == 0` & `canOcclude()`, giải mã wire `BitStorageReader` xác nhận che quặng chôn và giữ nguyên quặng lộ khí, không ghi đè `paper-world-defaults.yml` / `paper-world.yml` cũ. |
| 16 | `net.minecraft.network.protocol.game.BlockEntityShieldRegression` | **Mới (S22)** | Có (JVM #16, chạy `6.2s`, exit `0`) | **Không hiện trên log CI** do Log4j2 async `STDOUT` chưa flush khi JVM thoát (xem `[F-02]`) | Không vacuous; `finally` reset sạch `tmp/ulyxspigot/ulyxspigot.yml` về mặc định gốc | **Assert wire-level rất đầy đủ**: giải mã luồng nhị phân `ClientboundLevelChunkPacketData` (`packedXZ`, `short y`, `VarInt typeId`, `CompoundTag tag`, `readableBytes()==0`), lọc `PublicBukkitValues`, lọc cả `blockEntitiesData` lẫn `extraPackets` (`excessiveTELimit=7`), bảo toàn 100% cho bypass/chunk biên chưa nạp, và **assert thứ tự gói trên wire** khi đào vách kề (`ClientboundSectionBlocksUpdatePacket` / `ClientboundBlockUpdatePacket` bắt buộc đi TRƯỚC `ClientboundBlockEntityDataPacket`). |
| 17 | `org.ulyxspigot.ulyxspigot.antixray.LineOfSightHiderRegression` | **Mới (S23)** | Có (JVM #17) | Dòng `475–486` (**9** dòng `PASS:`, kết thúc bằng `PASS: LineOfSightHider 3D DDA geometry, wire packets, race safety, fail-open and 1/10/30-bot benchmark`) | Không (`LineOfSightHider.shutdown()` trong `finally`, trả `enabled: false`) | Kiểm chứng snapshot thuần nguyên thuỷ (0 tham chiếu chunk/world), bảng che khuất 1.21.11, hình học 3D DDA & tia góc 4-ray, round-trip `ClientboundBlockUpdatePacket.STREAM_CODEC` (`readableBytes()==0`, kích thước wire `9..12` byte), chống race đào tường/đào quặng giữa snapshot và apply, fail-open + cooldown 20 tick (`RT-06`). |
| 18 | `MiningPatternRegression` | **Mới (S24)** | Có (JVM #18) | Dòng `489`: `PASS: mining pattern alerts scoring, buried veins, vein dedup, cooldown, window expiry, quit/reset and /ulyx antixray UX` | Không (`MiningPatternAlerts.clearAll()`, xoá nhánh `anti-xray` tạm khỏi `ulyxspigot.yml`, ghi thẳng `FileDescriptor.out`) | Kiểm chứng mặc định `enabled: false`, lọc creative/bypass/trên `maxBlockHeight`, đào thường 0 cảnh báo giả, gộp mạch liên thông đá/deepslate, cửa sổ trượt `120s`, `nanoTime == 0` sentinel, cooldown `30s`, Adventure `Component` (`ClickEvent` `/tp 0 -54 39` + `HoverEvent`), `onPlayerQuit`, quyền & tab-complete `/ulyx antixray [status|inspect|reset]`. |
| 19 | `net.minecraft.world.level.block.entity.FurnaceRegression` | **Mới (S26)** | Có (JVM #19) | Dòng `503`: `PASS: idle-furnace-backoff deadlines, 0-tick wakes, smelting equivalence, NBT preservation and ABBA benchmark` | Không (khôi phục nguyên byte `ulyxspigot.yml`, static fields, `Bukkit.server` và `UlyxAsyncDataSaving.shutdown()` trong `finally`) | Kiểm chứng mặc định `enabled: false`, lịch backoff `1..40`, thức tức thì **0-tick** trên mọi đường sửa slot, `CraftItemStack` mirror in-place, thêm recipe động, đăng ký `FurnaceBurnEvent` động, tương đương từng tick qua 750 tick trên cả 3 loại lò (`Furnace`/`BlastFurnace`/`Smoker`), không rò khoá NBT lạ khi save/load, kèm ABBA benchmark (`4.14x`). |
| 20 | `RuntimeBugFixesRegression` | **Mới (S13/RT-04/S6)** | Có (JVM #20) | Dòng `522`: `PASS: Piston retraction (id=1,2), Observer turn-off, Limiter -1 unlimited, UlyxRailOptimizations cache hit, and chunk-sent flying guard` | Không (khôi phục nguyên byte `ulyxspigot.yml`, `Bukkit.server`, `GlobalConfiguration.instance` trong `finally`) | Chạy thực `PistonBaseBlock#triggerEvent` (`id=1,2` thu đầu không bao giờ bị chặn ở `maxPistonPerTick=0`, `id=0` bị chặn), `ObserverBlock#tick` (cạnh xuống `15->0` không bị kẹt ở `maxObserverPerTick=0`), `max*PerTick=-1` không bị kẹp về `0`, `UlyxRailOptimizations` cache hit `0` truy vấn lặp, và ASM9 bytecode cho `tickPlayer`, `PlayerChunkLoaderData`, `PlayerList#remove`. |
| 21 | `ConfigUsageAudit` | **Mới (S27)** | Có (JVM #21) | Dòng `524`: `PASS: audited 236 YAML keys (1 via parent section) and 227 active UlyxConfig fields across server/API bytecode (12 frozen pre-existing retired fields)` | Không (đọc trực tiếp từ `JarFile` `work/source.jar` & `work/new-api.jar`) | Kiểm chứng động bằng ASM9 toàn bộ **236** khoá YAML lá và **227** static field hoạt động trong `UlyxConfig`, đảm bảo **0** khoá mồ côi, **0** khoá thiếu trong YAML, **0** field hoạt động chết. |

---

## 4. Kiểm chứng `ulyxspigot.yml`, `UlyxConfig.java`, Bytecode Consumers & Cây Nguồn (Mục 2)

### 4.1 Bảng Đối chiếu Toàn bộ 14 Khoá Cấu hình Mới (S22, S23, S24, S26)

Quét toàn bộ `paper-server/src/main/resources/configurations/ulyxspigot.yml` xác nhận **`288` đường dẫn YAML duy nhất (`236` khoá lá + `52` section), `0` khoá trùng lặp** ở mọi cấp độ. So với `origin/main` (`222` khoá lá), đúng **14 khoá lá mới** được thêm vào và **không một khoá sẵn có nào bị đổi sang cấu hình benchmark**:

| Nhóm | Khoá YAML trong `ulyxspigot.yml` | Giá trị mặc định phát hành | Nạp tại `UlyxConfig.java` | Nơi tiêu thụ thực tế trong Bytecode (`work/source.jar`) | Bài Test Bảo vệ Trực tiếp |
|---|---|---|---|---|---|
| **S22** | `anti-xray.block-entities.enabled` | **`false`** | `loadConfig():574` -> `antiXrayBlockEntitiesEnabled` | `BlockEntityShield.isActive`, `BlockEntityShield.onBlockChange` (gọi từ `ClientboundLevelChunkPacketData`, `ServerLevel`) | `BlockEntityShieldRegression`, `ConfigUsageAudit` |
| **S22** | `anti-xray.block-entities.types` | `12` loại (`chest`..`smoker`) | `loadConfig():575-577` -> `antiXrayBlockEntitiesTypes` / `TypeKeys` + `BlockEntityShield.invalidateCache()` | `BlockEntityShield.rebuildSet` / `isShieldedType` | `BlockEntityShieldRegression`, `ConfigUsageAudit` |
| **S23** | `anti-xray.line-of-sight.enabled` | **`false`** | `loadConfig():861,865-871` -> `antiXrayLineOfSightEnabled` / `LineOfSightConfig` + `LineOfSightHider.reconfigure(...)` | `LineOfSightHider.tickLevel` (gọi từ `ServerLevel`), `PlayerList#remove` (`onPlayerDisconnect`) | `LineOfSightHiderRegression`, `RuntimeBugFixesRegression`, `ConfigUsageAudit` |
| **S23** | `anti-xray.line-of-sight.radius` | `48` (kẹp `1..64`) | `loadConfig():862,865-870` | `LineOfSightHider.tickLevel` | `LineOfSightHiderRegression`, `ConfigUsageAudit` |
| **S23** | `anti-xray.line-of-sight.max-micros-per-tick` | `250` (kẹp `1..10000`) | `loadConfig():863,865-870` | `LineOfSightHider.tickLevel` | `LineOfSightHiderRegression`, `ConfigUsageAudit` |
| **S23** | `anti-xray.line-of-sight.rays-per-block` | `4` (kẹp `1..14`) | `loadConfig():864-870` | `LineOfSightHider.tickLevel` | `LineOfSightHiderRegression`, `ConfigUsageAudit` |
| **S24** | `anti-xray.mining-alerts.enabled` | **`false`** | `loadConfig():623-631` -> `miningAlertsPolicy` + `MiningPatternAlerts.onConfigReload(...)` | `MiningPatternAlerts.onPlayerBreakBlock` (gọi từ `ServerPlayerGameMode` / `ServerLevel`), `PlayerList#remove`, `UlyxCommand` | `MiningPatternRegression`, `RuntimeBugFixesRegression`, `ConfigUsageAudit` |
| **S24** | `anti-xray.mining-alerts.window-seconds` | `300` (kẹp `10..3600`) | `loadConfig():625` (`MiningAlertsPolicy`) | `MiningPatternAlerts`, `UlyxCommand` | `MiningPatternRegression`, `ConfigUsageAudit` |
| **S24** | `anti-xray.mining-alerts.min-stone-blocks` | `40` (kẹp `1..10000`) | `loadConfig():626` (`MiningAlertsPolicy`) | `MiningPatternAlerts`, `UlyxCommand` | `MiningPatternRegression`, `ConfigUsageAudit` |
| **S24** | `anti-xray.mining-alerts.ore-ratio-threshold` | `0.18` (kẹp `0.01..10.0`) | `loadConfig():627` (`MiningAlertsPolicy`) | `MiningPatternAlerts`, `UlyxCommand` | `MiningPatternRegression`, `ConfigUsageAudit` |
| **S24** | `anti-xray.mining-alerts.buried-vein-weight` | `2.0` (kẹp `1.0..20.0`) | `loadConfig():628` (`MiningAlertsPolicy`) | `MiningPatternAlerts`, `UlyxCommand` | `MiningPatternRegression`, `ConfigUsageAudit` |
| **S24** | `anti-xray.mining-alerts.alert-cooldown-seconds` | `30` (kẹp `0..3600`) | `loadConfig():629` (`MiningAlertsPolicy`) | `MiningPatternAlerts`, `UlyxCommand` | `MiningPatternRegression`, `ConfigUsageAudit` |
| **S26** | `performance.idle-furnace-backoff.enabled` | **`false`** | `loadConfig():692-693` -> `idleFurnaceMaxTicks` (`0` khi `false`) | `AbstractFurnaceBlockEntity.serverTick` (`UlyxConfig.idleFurnaceMaxTicks()`) | `FurnaceRegression`, `PerformanceConfigRegression`, `ConfigUsageAudit` |
| **S26** | `performance.idle-furnace-backoff.max-ticks` | `40` (kẹp `1..200`) | `loadConfig():692-693` -> `idleFurnaceMaxTicks` | `AbstractFurnaceBlockEntity.serverTick` (`UlyxConfig.idleFurnaceMaxTicks()`) | `FurnaceRegression`, `PerformanceConfigRegression`, `ConfigUsageAudit` |

*(Ngoài ra, preset Anti-Xray 1.21.11 của S25 trong `WorldConfiguration.java.patch` cũng giữ nguyên `public boolean enabled = false;` và `public boolean lavaObscures = false;`, được `AntiXrayConfigRegression` kiểm chứng trực tiếp).*

### 4.2 Kiểm chứng Bảo toàn Cây Nguồn & Đối chiếu Byte-for-Byte Gương `fork/`

1. **Cây nguồn bảo vệ (`git diff --name-status origin/main...origin/integration/2026-12-26`)**:
   - `paper-server/src/minecraft/`: **`0` tệp thay đổi** (100% nguyên vẹn so với `origin/main`; tệp `AbstractFurnaceBlockEntity.java` từng bị sửa nhầm ở nhánh con đã được khôi phục sạch về `origin/main` theo `RT-05`).
   - `sv-source/`: **`0` tệp thay đổi** (100% nguyên vẹn so với `origin/main`).
   - `paper-api/`: **`0` tệp thay đổi** (100% nguyên vẹn so với `origin/main`).
   - `VERSION`: **`0.1.0`** (`0` thay đổi).
   - `.gitignore`: **`0` thay đổi**.
2. **Gương đối chiếu `fork/src/main/` vs `paper-server/src/main/`**:
   - `fork/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java` == `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java` (`b0b53fd7a7ce27c806d9a77c452948be1d6b03d9` — **KHỚP 100%**).
   - `fork/src/main/java/org/ulyxspigot/ulyxspigot/rails/UlyxRailOptimizations.java` == `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/rails/UlyxRailOptimizations.java` (**KHỚP 100%**).
   - `fork/src/main/resources/configurations/ulyxspigot.yml` == `paper-server/src/main/resources/configurations/ulyxspigot.yml` (`c8c358b...` — **KHỚP 100%**).
   - **Điểm lệch `[F-01]`**: `fork/src/main/java/io/papermc/paper/command/UlyxCommand.java` (`4465dde5...`) **!=** `paper-server/src/main/java/io/papermc/paper/command/UlyxCommand.java` (`deefe0a8...`), và 5 tệp mới trong `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/antixray/*.java` chưa được chép sang `fork/src/main/java/org/ulyxspigot/ulyxspigot/antixray/`.

---

## 5. Kiểm chứng Toàn bộ 10 Workflow trong `.github/workflows/` Khi Fast-Forward Lên `main` (Mục 3)

Lưu ý: Trên `origin/integration/2026-12-26` hiện có **10 tệp workflow** (3 tệp gốc đã cập nhật + 7 tệp benchmark/check/evidence mới). Đã kiểm tra từng dòng khối `on:` và toàn bộ bước chạy của cả **10/10** tệp:

| # | Tệp Workflow (`.github/workflows/`) | Cấu hình Trigger `on:` chính xác trên `origin/integration/2026-12-26` | Tự chạy khi `push` lên `main`? | Có đụng KingHost khi `push` lên `main`? | Phán quyết An toàn cho `main` |
|---:|---|---|---|---|---|
| 1 | `ci.yml` | `push: branches: [main]`, `pull_request:`, `workflow_dispatch:` | **CÓ (Đúng thiết kế)** | **KHÔNG** (`contents: read`, chỉ `build.py` + `test.py` + upload artifact) | **`PASS`** |
| 2 | `release.yml` | `push: branches: [main]`, `workflow_dispatch:` (chặn cứng `github.ref != 'refs/heads/main'`) | **CÓ (Đúng thiết kế)** | **KHÔNG** (tạo tag `ulyxspigot-0.1.0-<short_sha>`, bảo vệ `universespigot-1.21.11-hmm`, vá bù asset thiếu không `--clobber` theo `RT-02`) | **`PASS`** |
| 3 | `kinghost-test.yml` | **CHỈ `workflow_dispatch:`** (`choice: dry_run \| deploy_test \| stop`, mặc định `dry_run`) | **KHÔNG** | **KHÔNG** | **`PASS`** |
| 4 | `antixray-check.yml` | `workflow_dispatch:`, `push: branches: ['agent/ax-**', 'integration/**']` | **KHÔNG** | **KHÔNG** | **`PASS`** |
| 5 | `ax-config-bench.yml` | `push: branches: [agent/ax-config]`, `workflow_dispatch:` | **KHÔNG** | **KHÔNG** | **`PASS`** |
| 6 | `bootstrap-evidence.yml` | `workflow_dispatch:`, `push: branches: ['agent/p9-**', 'agent/s20-**', 'integration/**']` | **KHÔNG** | **KHÔNG** | **`PASS`** |
| 7 | `chunk-bench.yml` | `push: branches: ['agent/p5-**', 'integration/**']`, `workflow_dispatch:` | **KHÔNG** | **KHÔNG** | **`PASS`** |
| 8 | `hopper-check.yml` | `push: branches: ['agent/p6-hopper']`, `workflow_dispatch:` | **KHÔNG** | **KHÔNG** | **`PASS`** |
| 9 | `mineflayer-stress.yml` | `push: branches: ['agent/s28-**', 'integration/**', 'agent/kinghost-bench-**']`, `workflow_dispatch:` | **KHÔNG** | **KHÔNG** (kể cả trên `integration/**` vẫn mặc định `target="local"`; chỉ dùng `target="kinghost"` trên `agent/kinghost-bench-*` hoặc `workflow_dispatch` chọn `target=kinghost` kèm `::add-mask::` và khóa nối tiếp `kinghost-serial`) | **`PASS`** |
| 10 | `redstone-bench.yml` | `push: branches: ['agent/p6-redstone']`, `workflow_dispatch:` | **KHÔNG** | **KHÔNG** | **`PASS`** |

**Kết luận Mục 3**: **An toàn tuyệt đối 100%**. Khi nhánh `integration/2026-12-26` được fast-forward lên `main`, **chỉ duy nhất `ci.yml` và `release.yml`** được kích hoạt tự động; không có bất kỳ workflow benchmark/evidence nào chạy thừa gây tốn tài nguyên GitHub Actions, và không có bất kỳ đường tự động nào chạm vào máy chủ KingHost.

---

## 6. Khuyến nghị Hành động Trước Khi Gộp Lên `main`

1. **(Nên sửa — 1 commit nhỏ không đổi hành vi JAR)**: Đồng bộ gương `fork/src/main/` cho khớp 100% với `paper-server/src/main/` (`[F-01]`):
   - Chép `paper-server/src/main/java/io/papermc/paper/command/UlyxCommand.java` -> `fork/src/main/java/io/papermc/paper/command/UlyxCommand.java`.
   - Chép 5 tệp `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/antixray/*.java` -> `fork/src/main/java/org/ulyxspigot/ulyxspigot/antixray/`.
2. **(Tuỳ chọn — cải thiện khả năng đọc log CI)**: Trong `tools-sv/BlockEntityShieldRegression.java:105` (và `tools-sv/PerformanceConfigRegression.java:77`), ghi dòng `PASS:` cuối cùng qua `FileDescriptor.out` hoặc `PrintStream` gốc lưu trước `Bootstrap.bootStrap()` (`[F-02]`) để log CI luôn hiển thị đủ 21/21 banner `PASS:` không phụ thuộc tốc độ xả hàng đợi bất đồng bộ của Log4j2 khi JVM đóng.
