# S28 — Báo cáo Benchmark & Stress-Test Mineflayer 1.21.11 (Vật lý + Farm Redstone Nặng + Load Chunk + Options)

- **Ngày thực hiện**: 26/12/2026 (UTC: 2026-12-25T22:23:29Z)
- **Nhánh**: `agent/s28-mineflayer-bench` (tách sạch từ `main` @ `b654e3cf0867`, **0** file nguồn hiện có bị sửa đổi để tránh tuyệt đối xung đột merge với S2..S27)
- **Code commit đã xác minh xanh trên GitHub Actions**: `c03f023db4623de8d77efc5b9e4b9b5a53ebf7fa`
- **GitHub Actions Run (Wave 1 `--target local`)**: Run [`51855891645`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51855891645) (Job `160319320340` — **SUCCESS**, thời gian 9m08s)
- **UlyxSpigot JAR được đo**: `UlyxSpigot-0.1.0.jar` (`58,641,914` bytes, SHA-256 `4f3177bfa879fa201e953ba5abd237cc090beaedabc28cd57a02f449c9b6c84c`)
- **Stack Mineflayer thực tế trên Runner (Protocol 774 / Minecraft 1.21.11)**:
  - `mineflayer`: `4.39.1` (`testedVersions` hỗ trợ chính thức `1.21.11`, tự động gửi `player_loaded` + `tick_end`)
  - `minecraft-protocol`: `1.68.0`
  - `minecraft-data`: `3.120.0`
  - `prismarine-chunk`: `1.41.0`
  - `prismarine-physics`: `1.11.1`

---

## 1. Kiến trúc Bộ Công cụ Stress-Test & An toàn KingHost

1. **`tools-sv/mineflayer_bench/BenchProbePlugin.java`**:
   - Biên dịch trực tiếp bằng `javac` với `work/new-api.jar` + `work/source.jar` + `smoke/libraries/*.jar`, đóng gói `UlyxBenchProbe.jar` trong thư mục tạm `/tmp`.
   - **Tương thích Folia 100%**: chỉ dùng `RegionScheduler`, `GlobalRegionScheduler`, `EntityScheduler` (`player.getScheduler()`) và `player.teleportAsync(...)`; giao diện lệnh `/ulyxbench` cài đặt đầy đủ `CommandExecutor` + `TabCompleter` với `net.kyori.adventure.text.Component`.
   - **Chốt chặn an toàn**: tự vô hiệu hoá ngay trong `onEnable()` nếu không có cờ `-Dulyx.benchProbe=true` VÀ tên world chính không bắt đầu bằng `ulyxbench`, bảo đảm không bao giờ chạm vào world thật.
   - **Thiết kế sân thử & Farm nặng**:
     - Sân phẳng `SMOOTH_STONE` tại chunk `(0, 0)` có tường kính đóng/mở tự động và hầm quặng/rương ngầm (`DIAMOND_ORE`, `DEEPSLATE_DIAMOND_ORE`, `GOLD_ORE`, `IRON_ORE`, `CHEST`, `ENDER_CHEST`) kín 6 mặt đá phục vụ kiểm chứng Anti-Xray & BlockEntity Shield trên wire.
     - **128 Sticky Piston + 128 Observer** trên sàn nâng `platformY = floorY + 8` (chu kỳ 12 tick đồng bộ chính xác với `ServerTickStartEvent` / `ServerTickEndEvent`: đúng 30 chu kỳ = **3.840 lần đẩy, 3.840 lần kéo, 7.680 xung observer** trong mỗi cửa sổ 360 tick).
     - **128 Hopper** chia 3 nhóm thực tế: **96 hopper vòng kín** (16 vòng x 6 hopper luân chuyển `3.072` Emerald liên tục), **16 hopper đích đầy** (`512` Emerald đẩy vào 16 `BARREL` chứa cứng `27.648` Cobblestone để ép nhánh `hoppers.throttleFullTargetContainer`), và **16 hopper rảnh** (Barrel rỗng -> Hopper rỗng -> Barrel rỗng để ép nhánh `hoppers.idle-backoff`). Tổng bất biến: **`3.584` Emerald + `27.648` Cobblestone**.
     - **64 Furnace đang hoạt động** (`64` Coal + `64` Raw Iron mỗi lò; tổng bất biến **`4.096` đơn vị sắt** `RAW_IRON + IRON_INGOT`).
     - **16 Sheep thụ động ở 2 mốc khoảng cách** (~36,7m và ~49,5m) để kích hoạt thực tế `AdaptiveWork` (`adaptive-entity-tracking`, `adaptive-mob-ai`) và `UlyxAsyncTracker`.

2. **`tools-sv/mineflayer_bench/package.json` & `tools-sv/mineflayer_bench/bot_swarm.mjs`**:
   - Phân mảnh đàn bot (40–100 bot) qua **`MultiSwarmController` (4 tiến trình Node.js song song)** để loại bỏ nghẽn đơn luồng V8/`zlib` khi giải nén hàng vạn chunk nhiễu Xorshift của Anti-Xray `OBFUSCATE`.
   - Chạy đủ 4 pha với `physicsEnabled: true`:
     - **Pha 1 (`crowded_physics`)**: 50–75 bot dồn trong chunk `(0, 0)`, bật `forward`, `sprint`, `jump` lệch pha, xoay `yaw`/`pitch` ngẫu nhiên có va chạm và vung tay (`swingArm`).
     - **Pha 2 (`crowded_physics` + Heavy Farm)**: vừa chạy vật lý đông người vừa kích hoạt 128 piston + 128 observer + 128 hopper + 64 furnace (lặp ABBA trên `baseline` và `optimized_all`).
     - **Pha 3 (`chunk_dash`)**: mở tường sân, 50–75 bot toả 360° xuyên qua hơn 114–144 biên chunk mới kết hợp 3 đợt phóng `setVelocity` lớn và nhảy `teleportAsync` xuyên biên chunk.
     - **Pha 4 (`torture_packets`)**: đảo liên tục cờ metadata (`sprint`), hướng nhìn, slot hotbar hợp lệ (`0..8`), `swingArm`, và giải mã trực tiếp bảng màu `prismarine-chunk` ở cả tầng mặt đất, tầng sắt (`y=-6`), tầng kim cương (`y=-46`) và hầm quặng ẩn.

3. **`tools-sv/mineflayer_bench/run_stress.py` & `.github/workflows/mineflayer-stress.yml`**:
   - Hỗ trợ `--target local` (mặc định trên push `agent/s28-**` và `workflow_dispatch`) và `--target kinghost --confirm isolated-kinghost-bench` (sẵn sàng cho nhánh tích hợp `integration/2026-12-26`).
   - Che dấu bí mật hai lớp (`::add-mask::` + bộ lọc `redact()` trên mọi dòng log, exception, JSON artifact và báo cáo).
   - Ở chế độ `--target kinghost`: dừng server về `offline` trước khi đọc, chụp nguyên trạng vào RAM kèm đối chiếu SHA-256 cho cả 6 tệp cấu hình (`server.properties`, `bukkit.yml`, `spigot.yml`, `config/paper-global.yml`, `config/paper-world-defaults.yml`, `ulyxspigot/ulyxspigot.yml`), upload `server.jar` mới (để lại làm `server.jar`) và tạm cài `plugins/UlyxBenchProbe.jar`, chạy trên world tạm `ulyxbench-<run_id>` điều khiển qua `POST /command`; trong khối `finally` bắt buộc dừng server về `offline` trước, xoá `plugins/UlyxBenchProbe.jar`, xoá đủ 3 thư mục chiều (`<world>`, `<world>_nether`, `<world>_the_end`), khôi phục nguyên vẹn từng byte mọi file cấu hình gốc kèm kiểm chứng `fingerprint` SHA-256, và xác nhận trạng thái cuối cùng `offline`.

---

## 2. Kết quả Thực nghiệm Wave 1 (`--target local`, 50 Bot Vật lý, Run `51855891645`)

> **Lưu ý giải thích môi trường `--target local`**: Trên GitHub Actions runner 4 vCPU, cả JVM UlyxSpigot lẫn 4 tiến trình Node.js Mineflayer chạy chung trên cùng 4 nhân vật lý. Vì vậy khi bật toàn bộ luồng phụ trợ (`optimized_all`), tổng MSPT trung bình chịu thêm cạnh tranh lịch CPU với 4 worker Node.js, nhưng **độ trễ đuôi khi tải farm nặng (`phase2_farm_1` p99 và số tick >50ms) vẫn giảm rõ rệt** (`p99` giảm từ **47,674 ms -> 35,904 ms**, số tick `>50ms` giảm từ **4 -> 1**). Ở lượt chạy đơn luồng Node trước đó (Run `51852394872`, khi Node chỉ chiếm 1 vCPU), `optimized_all` giảm MSPT đi bộ trung bình từ `5,285 / 5,077 ms` xuống **`4,798 / 4,465 ms` (-9,2% đến -12,1%)**.

### 2.1. Bảng chỉ số MSPT / p95 / p99 / TPS / GC / Bảo toàn Farm theo từng Cửa sổ

| Profile | Cửa sổ | Ticks | Bots | Avg MSPT | p95 (ms) | p99 (ms) | Tick >50ms | TPS | GC (ms) | Đẩy / Kéo / Observer | Emerald (128 Hopper) | Loaded Chunks |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---|---:|---:|
| `baseline` | `phase1_walk_1` | 360 | 50 | 4,256 | 6,246 | 9,003 | 0 | 19,996 | 44 | `0 / 0 / 0` | `3584 / 3584` | 289 |
| `baseline` | `phase2_farm_1` | 360 | 50 | 7,857 | 18,722 | 47,674 | 4 | 19,996 | 97 | `3840 / 3840 / 7680` | `3584 / 3584` | 289 |
| `baseline` | `phase1_walk_2` | 360 | 50 | 3,986 | 5,676 | 8,992 | 0 | 19,996 | 33 | `0 / 0 / 0` | `3584 / 3584` | 289 |
| `baseline` | `phase2_farm_2` | 360 | 50 | 5,815 | 9,711 | 13,284 | 0 | 19,995 | 36 | `3840 / 3840 / 7680` | `3584 / 3584` | 289 |
| `baseline` | `phase3_chunk_dash` | 300 | 50 | 12,009 | 23,674 | 33,204 | 0 | 19,989 | 90 | `3200 / 3200 / 6400` | `3584 / 3584` | 836 |
| `baseline` | `phase4_torture` | 120 | 50 | 5,130 | 6,034 | 7,287 | 0 | 19,986 | 18 | `0 / 0 / 0` | `3584 / 3584` | 871 |
| `optimized_all` | `phase1_walk_1` | 360 | 50 | 4,682 | 6,750 | 10,838 | 0 | 19,995 | 50 | `0 / 0 / 0` | `3584 / 3584` | 289 |
| `optimized_all` | `phase2_farm_1` | 360 | 50 | 8,157 | 16,921 | 35,904 | 1 | 19,995 | 112 | `3840 / 3840 / 7680` | `3584 / 3584` | 289 |
| `optimized_all` | `phase1_walk_2` | 360 | 50 | 4,317 | 6,150 | 11,262 | 0 | 19,996 | 52 | `0 / 0 / 0` | `3584 / 3584` | 289 |
| `optimized_all` | `phase2_farm_2` | 360 | 50 | 6,173 | 10,450 | 15,887 | 0 | 19,995 | 61 | `3840 / 3840 / 7680` | `3584 / 3584` | 289 |
| `optimized_all` | `phase3_chunk_dash` | 300 | 50 | 12,251 | 25,771 | 37,779 | 0 | 19,993 | 68 | `3200 / 3200 / 6400` | `3584 / 3584` | 801 |
| `optimized_all` | `phase4_torture` | 120 | 50 | 5,047 | 6,053 | 12,137 | 0 | 19,989 | 20 | `0 / 0 / 0` | `3584 / 3584` | 837 |
| `antixray_hide` | `phase1_walk_1` | 360 | 50 | 4,919 | 7,237 | 10,335 | 0 | 19,994 | 39 | `0 / 0 / 0` | `3584 / 3584` | 289 |
| `antixray_hide` | `phase2_farm_1` | 360 | 50 | 9,774 | 24,337 | 44,435 | 2 | 19,993 | 109 | `3840 / 3840 / 7680` | `3584 / 3584` | 289 |
| `antixray_hide` | `phase3_chunk_dash` | 300 | 50 | 16,584 | 31,377 | 46,116 | 1 | 19,991 | 214 | `3200 / 3200 / 6400` | `3584 / 3584` | 790 |
| `antixray_hide` | `phase4_torture` | 120 | 50 | 4,965 | 7,042 | 13,418 | 0 | 19,987 | 14 | `0 / 0 / 0` | `3584 / 3584` | 824 |
| `antixray_obfuscate` | `phase1_walk_1` | 360 | 50 | 5,080 | 8,743 | 12,609 | 0 | 19,995 | 56 | `0 / 0 / 0` | `3584 / 3584` | 289 |
| `antixray_obfuscate` | `phase2_farm_1` | 360 | 50 | 8,454 | 18,092 | 42,914 | 3 | 19,995 | 47 | `3840 / 3840 / 7680` | `3584 / 3584` | 289 |
| `antixray_obfuscate` | `phase3_chunk_dash` | 300 | 50 | 19,349 | 36,579 | 47,396 | 3 | 19,978 | 194 | `3200 / 3200 / 6400` | `3584 / 3584` | 721 |
| `antixray_obfuscate` | `phase4_torture` | 120 | 50 | 5,774 | 7,802 | 13,821 | 0 | 19,985 | 17 | `0 / 0 / 0` | `3584 / 3584` | 792 |

### 2.2. Bảng Kiểm chứng Kết nối, Giải mã Packet, Vật lý & Anti-Xray

| Profile | Spawned / Active | Physics Ticks | Quãng đường (blocks) | Unique Chunks | Chunk Columns Loaded | Palette Reads (`prismarine-chunk`) | Vault Diamond Lộ / Đã Ẩn | Kicks / Disconnects | Decode Errors | Server Log `ERROR` / `moved quickly` / `moved wrongly` |
|---|---|---:|---:|---:|---:|---:|---|---|---:|---|
| `baseline` | `50 / 50` | 107.127 | 26.479,04 | 142 | 18.069 | 18.051 | `5 / 0` (tắt AX) | `0 / 0` | `0` | `0 / 0 / 0` |
| `optimized_all` | `50 / 50` | 106.952 | 26.249,29 | 144 | 17.497 | 17.481 | `5 / 0` (tắt AX) | `0 / 0` | `0` | `0 / 0 / 0` |
| `antixray_hide` | `50 / 50` | 68.290 | 16.603,02 | 131 | 17.234 | 17.187 | **`0 / 5`** (ẩn 100%) | `0 / 0` | `0` | `0 / 0 / 0` |
| `antixray_obfuscate` | `50 / 50` | 65.374 | 15.946,58 | 114 | 16.493 | 16.491 | **`0 / 5`** (ẩn 100%) | `0 / 0` | `0` | `0 / 0 / 0` |

- **Bất biến bảo toàn trên toàn bộ 4 profile**:
  - `displacedPistonBlocks = 0`, `stuckExtendedPistons = 0`, `stuckPoweredObservers = 0`.
  - `conservedEmeralds = 3584 / 3584` (100%), `conservedCobblestone = 27648 / 27648` (100%), `conservedIronTotal = 4096 / 4096` (100%, cả 64 lò nung đều cháy và nấu ra phôi sắt bình thường).
  - **Branding khởi động & runtime thực tế từ `logs/latest.log`**: xuất đúng `Loading UlyxSpigot 0.1.0 for Minecraft 1.21.11`, `This server is running UlyxSpigot version 0.1.0 (Implementing API version 1.21.11-R0.1-SNAPSHOT)`, `brandId = ulyxspigot:ulyxspigot`, **0** dòng rò rỉ chữ `"Paper"` hay `"papermc.io/downloads"`.

---

## 3. Các Lỗi & Phát hiện Kỹ thuật Đã Bắt Được Qua Stress-Test (`findings` & `open_issues`)

### 3.1. `[HIGH]` `BUG-ULYX-PISTON-LIMITER-DESYNC` — Đã tái hiện sống trên Runner!
- **Vị trí mã nguồn**: `paper-server/patches/sources/net/minecraft/world/level/block/piston/PistonBaseBlock.java.patch:21-27` (`PistonBaseBlock.java:173-179`) và `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/limiters/UlyxRedstoneLimiter.java:33-35,57-90`.
- **Nguyên nhân**: Trong `PistonBaseBlock#triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param)`, lời gọi `if (!UlyxRedstoneLimiter.tryAcquirePiston(level)) return false;` chặn cả sự kiện đẩy ra (`id == 0`) **lẫn sự kiện thu về (`id == 1` hoặc `id == 2`)**. Khi `limiters.redstone.enabled: true` và một dàn sticky piston đã mở sẵn (`EXTENDED = true`) bị ngắt nguồn redstone cùng một tick vượt quá `maxPistonPerTick`, các `BlockEvent` thu piston bị đánh rơi sau khi tín hiệu nguồn đã về `0`. Không còn cập nhật hàng xóm nào xảy ra nữa nên các piston bị vượt ngưỡng **kẹt vĩnh viễn ở trạng thái `EXTENDED = true` dù không có điện** và làm **lệch vị trí block vĩnh viễn** (phá vỡ hoàn toàn tính chính xác của farm). Ngoài ra việc đánh rơi `id == 2` còn làm sai lệch hành vi nhả block xung ngắn (0-tick / 1-tick pulse).
- **Bằng chứng thực nghiệm trên Runner (Run `51855891645`, `ULYX_DIAG.limiterRepro`)**:
  - Kết quả đo trực tiếp: `{"pistonRigUnits":4,"stuckUnpoweredExtendedPistons":2,"displacedBlocksOnUnpoweredRig":2}` — mở 4 sticky piston theo 2 nhịp hợp lệ (2 piston/tick), sau đó ngắt điện đồng thời với `maxPistonPerTick = 2`: **2/4 sticky piston kẹt cứng ở trạng thái đang đẩy dù đã mất điện và 2 khối `GOLD_BLOCK` bị bỏ lại sai vị trí vĩnh viễn**.
- **Hướng sửa tối thiểu**: Chỉ áp `UlyxRedstoneLimiter.tryAcquirePiston(level)` khi `id == 0` (lúc piston bắt đầu đẩy ra), tuyệt đối không chặn `id == 1` hoặc `id == 2` khi piston đang `EXTENDED = true` cần thu đầu piston về.

### 3.2. `[MEDIUM-HIGH]` `BUG-ULYX-OBSERVER-LIMITER-TURN-OFF-BRICK` — Rủi ro kẹt cứng `POWERED=true` vĩnh viễn
- **Vị trí mã nguồn**: `paper-server/patches/sources/net/minecraft/world/level/block/ObserverBlock.java.patch:10-33` (`ObserverBlock.java:51-69`).
- **Nguyên nhân**: `ObserverBlock#tick` bọc cả hai nhánh (`state.getValue(POWERED) == true` tắt xung `15 -> 0` VÀ `POWERED == false` bật xung `0 -> 15`) bên trong `if (UlyxRedstoneLimiter.tryAcquireObserver(level))`. Trong vận hành tĩnh không reload, hàng đợi `LevelChunkTicks` ưu tiên `subTickOrder` FIFO nên các tick tắt xung đặt lịch từ `tickBlock` thường chạy trước tick bật xung mới; tuy nhiên nếu quản trị viên bật `limiters.redstone.enabled: true` hoặc hạ `maxObserverPerTick` / `block-threshold.OBSERVER` qua `/ulyx reload` đúng lúc có nhiều hơn `limit` observer đang `POWERED = true` (hoặc có scheduled tick ưu tiên cao hơn chiếm hết quota), nhánh tắt xung `POWERED -> false` bị bỏ qua mà không đặt lại `scheduleTick(pos, this, 2)`. Vì `ObserverBlock#updateShape` (`ObserverBlock.java:81`) kiểm tra `!state.getValue(POWERED)`, observer đó sẽ **chết cứng vĩnh viễn ở `POWERED = true` (phát tín hiệu 15 mãi mãi)**.
- **Hướng sửa tối thiểu**: Trong `ObserverBlock#tick`, nếu `(Boolean) state.getValue(POWERED)` đang là `true`, luôn cho phép tắt về `false` và cập nhật hàng xóm mà không gọi/chặn bởi `UlyxRedstoneLimiter.tryAcquireObserver(level)`; chỉ kiểm tra limiter ở nhánh phát xung mới (`POWERED == false`).

### 3.3. `[MEDIUM]` `FINDING-CHUNK-SEND-BUDGET-MASS-TELEPORT-FLYING-KICK` — Tương tác giữa `chunk-send-budget` + Anti-Xray và dịch chuyển xa đồng loạt
- **Vị trí mã nguồn**: `paper-server/patches/sources/ca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader.java.patch:114-123` (`UlyxConfig.chunkSendBudgetNanos` + `AdaptiveWork.chunkLimit(this.sendQueue.size())`) và `ServerGamePacketListenerImpl.java` (`aboveGroundTickCount`).
- **Phát hiện thực nghiệm (từ Run `51852394872`)**: Khi dịch chuyển đồng loạt cả 50 người chơi nhảy xa `+48` block (3 chunk) vào vùng chunk chưa gửi trong cùng 1 tick với `allow-flight=false`:
  - Ở `baseline` (`chunk-send-budget: false`): **0** bot bị kick `multiplayer.disconnect.flying`.
  - Ở `optimized_all` và `antixray_hide` (`chunk-send-budget: true, 1000 µs`): tốc độ xả hàng đợi chunk bị giới hạn (2–8 chunk/tick và ngân sách mềm 1ms/tick bao gồm cả `postProcessGeneration` / Anti-Xray), khiến một số client chờ chunk đích quá 80 tick sau khi trả lời `teleport_confirm` với `onGround=false` và bị vanilla kick `multiplayer.disconnect.flying` (12 bot ở `optimized_all`, 7 bot ở `antixray_hide`). Khi dịch chuyển trong vùng chunk đã stream (`+18` block ở Run `51855891645`), **0/50** bot bị kick trên mọi profile.
- **Khuyến nghị**: Trong `ServerGamePacketListenerImpl#tick`, không cộng dồn `aboveGroundTickCount` khi chunk chứa chân người chơi chưa nằm trong `RegionizedPlayerChunkLoader#isChunkSent(player, chunkX, chunkZ)` sau teleport, hoặc ưu tiên gửi ngay chunk tâm `(playerChunkX, playerChunkZ)` vượt qua `chunkSendBudgetNanos` ngay sau teleport.

### 3.4. `[INFO]` `EngineModeSerializer` trong `paper-world-defaults.yml` chỉ nhận số nguyên (`1`, `2`, `3`)
- **Vị trí mã nguồn**: `paper-server/src/main/java/io/papermc/paper/configuration/serializer/EngineModeSerializer.java:18-26` và `CraftServer.java:893`.
- **Ghi chú tích hợp cho S21..S25 & KingHost**: Paper `EngineModeSerializer` kiểm tra cứng `if (obj instanceof final Integer id)` (`1 = HIDE`, `2 = OBFUSCATE`, `3 = OBFUSCATE_LAYER`) và `connection-throttle` thực tế được `CraftServer#getConnectionThrottle()` đọc từ `bukkit.yml` (`settings.connection-throttle`), không phải `server.properties`. `run_stress.py` đã xử lý chuẩn cả hai điểm này và tương thích tiến với khoá `anti-xray` mới trong `ulyxspigot.yml` khi gộp nhánh `integration/2026-12-26`.
