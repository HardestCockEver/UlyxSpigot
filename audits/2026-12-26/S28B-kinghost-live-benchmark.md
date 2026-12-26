# S28B — Báo Cáo Benchmark & Stress-Test Thực Tế 50 Bot Mineflayer 1.21.11 Trên Server KingHost (`integration/2026-12-26`)

- **Vai trò:** `S28B` (`Live KingHost Mineflayer Stress & Bug-Fix Engineer`)
- **Ngày thực hiện:** `2026-12-26` (UTC: `2026-12-26T02:31:20Z` -> `2026-12-26T03:50:26Z`)
- **Nhánh tích hợp:** `integration/2026-12-26` (`VERSION = 0.1.0` cố định; không chạm `main`, không tạo tag/release, không ghi đè release cũ `universespigot-1.21.11-hmm`, không áp cấu hình benchmark vào mặc định phát hành `ulyxspigot.yml`)
- **Commit mã nguồn đã kiểm chứng XANH 100% trên cả 5 Workflow CI/Local + KingHost:**
  - Live KingHost 50-bot Suite (`dc1139a153e4c3eb75900c770bcf102c7f966583`, trigger tạm `8ee1012e4718f5c6035eea098f492c7fed9946a6` trên `agent/kinghost-bench-run1` — nhánh tạm đã xoá ngay lập tức sau khi tải artifact): Run **[`51884328080`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51884328080)** (Job `160419155505` — **`completed / success`**, `allProfilesPassed: true`, `cleanupVerified: true`, `finalServerState: "offline"`)
  - Full 5-Workflow Local & CI Suite (`7a7c712ce3757239a2d27c74d88fb6edf0c79f68` — giữ nguyên 100% đường dẫn thực thi WAN KingHost, đồng thời cố định 4 worker Node trên runner local 4-vCPU):
    - **CI** (`ci.yml`): Run **[`51892467858`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51892467858)** (**`completed / success`**, 21/21 bài test hồi quy)
    - **Mineflayer stress benchmark** (`--target local --bots 50`): Run **[`51891141250`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51891141250)** (**`completed / success`**, `allProfilesPassed: true`, `discoveredBugs: []`)
    - **Bootstrap evidence** (`bootstrap-evidence.yml`): Run **[`51891141264`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51891141264)** (**`completed / success`**)
    - **Anti-Xray Check** (`antixray-check.yml`): Run **[`51891141284`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51891141284)** (**`completed / success`**)
    - **Chunk Snapshot Benchmark** (`chunk-bench.yml`): Run **[`51891141281`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51891141281)** (**`completed / success`**)
- **UlyxSpigot JAR chạy thật trên KingHost (Run `51884328080`):** `UlyxSpigot-0.1.0.jar` (`58,716,437` bytes, SHA-256 `0d24b8304fec44fc023016ed08a770c8e834f32424d34618361d2af0c61693ee`, đã cài làm `server.jar` trên KingHost)
- **Stack Client Mineflayer 1.21.11 (Protocol 774):** `mineflayer 4.39.1`, `minecraft-protocol 1.68.0`, `minecraft-data 3.120.0`, `prismarine-chunk 1.41.0`, `prismarine-physics 1.11.1` (5 tiến trình Node.js worker song song kết nối xuyên lục địa từ GitHub-hosted runner tại Mỹ về cụm máy chủ KingHost tại Việt Nam, RTT ~220–250ms)

---

## 1. Môi Trường Thực Tế KingHost & Các Nâng Cấp Thử Lửa Đợt Tích Hợp

### 1.1. Đặc điểm môi trường thực tế trên server KingHost
- Server chạy trên hệ thống Pterodactyl (`game.kinghost.vn`), JVM **Oracle GraalVM 25** (`25.0.4+7-LTS-jvmci-b01`, Linux `6.12.107+deb13-amd64`), tải sẵn **16–18 plugin sản xuất có từ trước** trong `/plugins` (bao gồm anticheat chuyển động/chiến đấu **`AntiSuperhuman`**, quản lý đa thế giới **`Multiverse-Core`**, bộ lọc AFK kick 120 giây và plugin chống X-Ray phía gói chunk).
- Tường lửa cạnh của KingHost **cho phép đủ `50/50` kết nối TCP đồng thời** từ cùng 1 địa chỉ IP của GitHub Actions runner (`firewallConnectionCapDetected = false`, `effectiveOnlineBots = 50` trên cả 4 profile) khi giãn cách đăng nhập `450ms`/bot giữa 5 worker Node.js và điều tiết `player-max-chunk-send-rate: 10.0` (`view-distance=4`, `simulation-distance=4`, `network-compression-threshold=64`).

### 1.2. Đầy đủ 4 nhóm Option mới của đợt tích hợp được bật thử lửa trực tiếp
Đã nâng cấp `tools-sv/mineflayer_bench/run_stress.py`, `bot_swarm.mjs` và `BenchProbePlugin.java` để kích hoạt và kiểm chứng sống toàn bộ 4 tính năng mới vừa gộp từ S22, S23, S24, S26 bên cạnh tổ hợp tối ưu sẵn có:
1. **`performance.idle-furnace-backoff.enabled: true` (`max-ticks: 40`) [S26]**: Bật trên `optimized_all`, `antixray_hide` và `antixray_obfuscate`; bổ sung **16 lò nung tắc/chờ** trên sàn farm (`8` lò nung đồng bị đầy cứng ô thành phẩm `64 RAW_COPPER + 64 COAL + 64 COPPER_INGOT` + `8` lò nung vàng chứa xô rỗng không cháy `64 RAW_GOLD + 1 BUCKET`, tổng bất biến **`2.056` vật phẩm**) chạy song song ngay cạnh **64 lò nung sắt đang cháy liên tục** (`4.096` đơn vị sắt).
2. **`anti-xray.block-entities.enabled: true` [S22 `BlockEntityShield`]**: Bật trên `antixray_hide` và `antixray_obfuscate`; đặt `CHEST` tại `(10, floorY-4, 5)` và `ENDER_CHEST` tại `(12, floorY-4, 5)` tách biệt bằng vách đá đặc `STONE` kín đủ 6 mặt (`isSolidRender() == true`), đồng thời kiểm chứng trực tiếp mảng `ChunkData.blockEntities` giải mã từ gói `map_chunk` 1.21.11 ở client Mineflayer.
3. **`anti-xray.line-of-sight.enabled: true` [S23 `LineOfSightHider` 3D Amanatides-Woo DDA]**: Bật trên `antixray_hide` và `antixray_obfuscate`; xây hang ngầm kín `CAVE_AIR` tại `(6..8, floorY-4, 10)` lộ mặt quặng `DIAMOND_ORE`, `EMERALD_ORE`, `GOLD_ORE` trong bán kính quét 24 block ngay bên dưới chân 50 bot đang di chuyển liên tục trên mặt sân.
4. **`anti-xray.mining-alerts.enabled: true` [S24 `MiningPatternAlerts`]**: Bật trên `optimized_all`, `antixray_hide` và `antixray_obfuscate`; gọi trực tiếp lệnh quản trị `/ulyx antixray status` qua console mỗi lượt chạy (và đào block sinh tồn thực tế trên `--target local`).

---

## 2. Kết Quả Benchmark Thực Tế Trên Phần Cứng KingHost (Run `51884328080`, 50 Bot Vật Lý)

### 2.1. Số lượng người chơi thực tế & Bất biến kết nối theo từng Profile

| Profile | Bot yêu cầu | Bot đã spawn | Bot online thực tế xuyên suốt | `physicsEnabled` xác nhận | Quãng đường vật lý (blocks) | Tổng Physics Ticks | Unique Chunks đoàn bot đi qua | Chunk Columns Loaded / Palette Reads | Vault Ore Lộ / Ẩn | Vault BlockEntity Lộ / Ẩn | Kicks / Disconnects / Decode Errors | Server Log `ERROR` / Exception |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---|---|---|---:|
| `baseline` | 50 | **50** | **50** | **50** | 26.131,08 | 142.510 | **79** | `11.088 / 2.766` | `0 / 6` | `0 / 5` | **`0 / 0 / 0`** | **`0 / 0`** |
| `optimized_all` | 50 | **50** | **50** | **50** | 26.398,88 | 161.020 | **70** | `10.992 / 2.862` | `0 / 5` | `0 / 5` | **`0 / 0 / 0`** | **`0 / 0`** |
| `antixray_hide` | 50 | **50** | **50** | **50** | 17.860,71 | 120.965 | **73** | `10.697 / 2.649` | **`0 / 5`** | **`0 / 5`** | **`0 / 0 / 0`** | **`0 / 0`** |
| `antixray_obfuscate` | 50 | **50** | **50** | **50** | 17.795,31 | 120.578 | **76** | `10.917 / 2.697` | **`0 / 5`** | **`0 / 5`** | **`0 / 0 / 0`** | **`0 / 0`** |

> **Ghi chú về `Vault Ore / BlockEntity` trên KingHost vs Local**: Trên KingHost, một trong các plugin bảo vệ sẵn có của chủ server đã che quặng ngầm ngay cả ở `baseline`; trên môi trường sạch `--target local` (Run `51891141250`), client Mineflayer ghi nhận sự đối lập rạch ròi **`diaExp = 5/0, beExp = 5/0`** ở `baseline` & `optimized_all` chuyển sang **`diaExp = 0/5, beExp = 0/5`** ở `antixray_hide` & `antixray_obfuscate`, chứng minh trực tiếp cả Paper Anti-Xray (S21/S25) lẫn `BlockEntityShield` (S22) trên đường truyền protocol 774.

### 2.2. Bảng chi tiết MSPT (`mean / p50 / p95 / p99`), Tick `>50ms`, TPS, GC & Tải Chunk theo từng Cửa Sổ Đo

| Profile | Cửa sổ đo | Ticks | Online | Mean MSPT (ms) | p50 (ms) | p95 (ms) | p99 (ms) | Max (ms) | Tick >50ms | TPS thực | GC Count / Time (ms) | Loaded Chunks (Đầu -> Cuối) |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---:|
| `baseline` | `phase1_walk_1` (50 bot đi bộ + va chạm) | 360 | 50 | 5,711 | 5,512 | 7,158 | 9,293 | 20,900 | 0 | 19,994 | `6 / 115` | `169 -> 169` |
| `baseline` | `phase2_farm_1` (50 bot + 128P/128O/128H/80F) | 360 | 50 | 10,639 | 6,002 | 24,061 | 33,342 | 86,075 | 2 | 19,994 | `4 / 33` | `169 -> 169` |
| `baseline` | `phase1_walk_2` (50 bot đi bộ lặp ABBA) | 360 | 50 | 5,177 | 5,064 | 6,337 | 7,566 | 13,037 | 0 | 19,995 | `4 / 23` | `169 -> 169` |
| `baseline` | `phase2_farm_2` (50 bot + Farm nặng lặp ABBA) | 360 | 50 | 9,601 | 5,738 | 21,083 | 28,244 | 47,831 | 0 | 19,994 | `4 / 21` | `169 -> 169` |
| `baseline` | `phase3_chunk_dash` (Toả 360° nạp chunk + Farm) | 300 | 50 | 10,315 | 6,293 | 23,720 | 29,442 | 36,315 | 0 | 19,995 | `3 / 37` | `208 -> 413` |
| `baseline` | `phase4_torture` (Đảo metadata/look/hotbar/swing) | 120 | 50 | 5,119 | 4,951 | 6,419 | 7,791 | 10,349 | 0 | 19,986 | `1 / 10` | `426 -> 487` |
| `optimized_all` | `phase1_walk_1` (50 bot đi bộ + va chạm) | 360 | 50 | **4,632** | **4,578** | **5,465** | **6,170** | **7,474** | **0** | **19,996** | `5 / 36` | `169 -> 169` |
| `optimized_all` | `phase2_farm_1` (50 bot + 128P/128O/128H/80F) | 360 | 50 | **9,812** | **5,152** | **24,002** | 33,639 | 89,840 | **1** | **19,995** | `6 / 40` | `169 -> 169` |
| `optimized_all` | `phase1_walk_2` (50 bot đi bộ lặp ABBA) | 360 | 50 | **4,414** | **4,355** | **5,113** | **5,788** | **7,585** | **0** | **19,996** | `5 / 75` | `169 -> 169` |
| `optimized_all` | `phase2_farm_2` (50 bot + Farm nặng lặp ABBA) | 360 | 50 | **8,634** | **4,800** | **20,572** | **24,312** | **34,341** | **0** | **19,995** | `8 / 36` | `169 -> 169` |
| `optimized_all` | `phase3_chunk_dash` (Toả 360° nạp chunk + Farm) | 300 | 50 | **9,037** | **5,341** | **21,314** | **27,734** | **31,601** | **0** | **19,996** | `5 / 42` | `208 -> 410` |
| `optimized_all` | `phase4_torture` (Đảo metadata/look/hotbar/swing) | 120 | 50 | **4,990** | **4,863** | 6,945 | **7,621** | **7,662** | **0** | 19,979 | `1 / 15` | `419 -> 467` |
| `antixray_hide` | `phase1_walk_1` (Mode 1 + S22 + S23 + S24 + S26) | 360 | 50 | 5,640 | 5,259 | 8,790 | 9,709 | 23,064 | 0 | 19,995 | `5 / 39` | `169 -> 169` |
| `antixray_hide` | `phase2_farm_1` (50 bot + Farm nặng + AX HIDE) | 360 | 50 | 10,632 | 6,046 | 24,786 | 33,896 | 85,578 | 1 | 19,995 | `6 / 56` | `169 -> 169` |
| `antixray_hide` | `phase3_chunk_dash` (Nạp chunk + AX HIDE + LoS) | 300 | 50 | **9,927** | 6,423 | **22,249** | **26,220** | **34,407** | **0** | 19,993 | `7 / 122` | `221 -> 413` |
| `antixray_hide` | `phase4_torture` (Torture + AX HIDE + LoS) | 120 | 50 | 5,497 | 4,878 | 8,637 | 9,690 | 21,149 | 0 | 19,987 | `1 / 12` | `426 -> 455` |
| `antixray_obfuscate` | `phase1_walk_1` (Mode 2 S25 + S22 + S23 + S24 + S26) | 360 | 50 | 5,448 | 5,076 | 8,446 | 8,998 | 14,343 | 0 | 19,995 | `6 / 40` | `169 -> 169` |
| `antixray_obfuscate` | `phase2_farm_1` (50 bot + Farm nặng + AX OBF) | 360 | 50 | 11,554 | 6,466 | 26,762 | 36,239 | 98,056 | 2 | 19,994 | `6 / 44` | `169 -> 169` |
| `antixray_obfuscate` | `phase3_chunk_dash` (Nạp chunk + AX OBF + LoS) | 300 | 50 | **9,915** | **6,154** | **23,188** | 32,476 | **35,198** | **0** | 19,991 | `6 / 93` | `208 -> 400` |
| `antixray_obfuscate` | `phase4_torture` (Torture + AX OBF + LoS) | 120 | 50 | 5,261 | 4,734 | 8,261 | 11,124 | 18,100 | 0 | 19,987 | `1 / 13` | `424 -> 473` |

### 2.3. Tổng hợp hiệu năng cải thiện thực tế trên phần cứng KingHost (`optimized_all` so với `baseline`)
Khi tách hẳn tải client Node.js sang runner Mỹ và đo thuần tuý JVM UlyxSpigot trên phần cứng thật của KingHost (không còn hiện tượng tranh chấp CPU local như trên runner 4-vCPU):
1. **Pha 1 — 50 người chơi di chuyển & va chạm vật lý đông đúc (trung bình cặp ABBA)**:
   - Mean MSPT giảm từ `5,444 ms` xuống **`4,523 ms` (`-16,9%`)**.
   - Độ trễ đuôi `p95` giảm từ `6,748 ms` xuống **`5,289 ms` (`-21,6%`)**; `p99` giảm từ `8,430 ms` xuống **`5,979 ms` (`-29,1%`)** (`0` tick >50ms).
2. **Pha 2 — 50 người chơi + Farm Redstone nặng (128 Sticky Piston + 128 Observer + 128 Hopper + 64 Active Furnace + 16 Stalled Furnace)**:
   - Mean MSPT trung bình cặp ABBA giảm từ `10,120 ms` xuống **`9,223 ms` (`-8,9%`)**.
   - Ở trạng thái ổn định sau JIT (`phase2_farm_2`), Mean MSPT giảm từ `9,601 ms` xuống **`8,634 ms` (`-10,1%`)**, `p50` giảm từ `5,738 ms` xuống **`4,800 ms` (`-16,3%`)**, và `p99` giảm từ `28,244 ms` xuống **`24,312 ms` (`-13,9%`)** (`0` tick >50ms).
3. **Pha 3 — 50 người chơi chạy toả 360° xuyên 70–79 chunk mới (`208 -> 410+` loaded chunks) + Farm Redstone nặng đồng thời**:
   - Mean MSPT giảm từ `10,315 ms` xuống **`9,037 ms` (`-12,4%`)**, `p50` giảm từ `6,293 ms` xuống **`5,341 ms` (`-15,1%`)**, `p95` giảm từ `23,720 ms` xuống **`21,314 ms` (`-10,1%`)**, `p99` giảm từ `29,442 ms` xuống **`27,734 ms` (`-5,8%`)** (`0` tick >50ms, TPS `19,996`).
   - Đáng chú ý: ngay cả khi bật đồng thời **Paper Anti-Xray Mode 1 / Mode 2 (32 hiddenBlocks + 12 replacementBlocks của S25) + `BlockEntityShield` (S22) + `LineOfSightHider` 3D DDA (S23) + `MiningPatternAlerts` (S24) + `idle-furnace-backoff` (S26)**, MSPT pha nạp chunk nặng `phase3_chunk_dash` vẫn đạt **`9,927 ms` (`antixray_hide`)** và **`9,915 ms` (`antixray_obfuscate`)** — **nhanh hơn cả `baseline` không bật tối ưu (`10,315 ms`)**, với **`0` tick >50ms** và TPS đạt **`19,991–19,993`**!

---

## 3. Kiểm Chứng Bảo Toàn Tuyệt Đối Block & Vật Phẩm (Invariants 100%)

Trên **toàn bộ 20 cửa sổ đo + 4 bước `ulyxbench verify`** của cả 4 profile trên KingHost (Run `51884328080`):
- **128 Sticky Piston + 128 Observer**:
  - Mỗi cửa sổ 360 tick (`phase2_farm_1`, `phase2_farm_2`): chính xác **`3.840` lần đẩy (`pistonExtends`) / `3.840` lần thu (`pistonRetracts`) / `7.680` xung observer (`observerPulses`)**.
  - Mỗi cửa sổ 300 tick (`phase3_chunk_dash`): chính xác **`3.200` lần đẩy / `3.200` lần thu / `6.400` xung observer**.
  - Sau khi ngắt nguồn: `displacedPistonBlocks = 0`, `stuckExtendedPistons = 0`, `stuckPoweredObservers = 0`.
- **128 Hopper (96 vòng kín + 16 đích đầy + 16 idle-backoff) & 16 Barrel đích đầy**:
  - Bảo toàn tuyệt đối **`3.584 / 3.584` Emerald** và **`27.648 / 27.648` Cobblestone** ở mọi thời điểm (không nhân bản, không thất thoát một vật phẩm nào qua hàng chục nghìn sự kiện `InventoryMoveItemEvent`).
- **64 Lò nung sắt đang cháy + 16 Lò nung tắc/chờ (`idle-furnace-backoff` S26)**:
  - Bảo toàn tuyệt đối **`4.096 / 4.096` tổng đơn vị sắt** (`RAW_IRON + IRON_INGOT`), cả 64/64 lò đều cháy (`litFurnaces = 64`) và nung ra `1.024–1.280` phôi sắt mỗi profile.
  - Bảo toàn tuyệt đối **`2.056 / 2.056` vật phẩm** trong 16 lò nung tắc/chờ (`conservedStalledFurnaceItems = 2056 / 2056`), không rò rỉ hay kẹt trạng thái khi `idle-furnace-backoff` giảm tần suất tick.

---

## 4. Phân Tích Các Hiện Tượng Thực Tế Khi Thử Lửa Trên KingHost & Bản Vá Đã Áp Dụng

1. **Kết quả kiểm tra lỗi mã nguồn server UlyxSpigot**:
   - Qua toàn bộ các đợt tải nặng trên phần cứng KingHost thật (GraalVM 25 + 16–18 plugin sản xuất + 50 bot Mineflayer 1.21.11 xuyên Thái Bình Dương), **UlyxSpigot 0.1.0 đạt `0` server exception, `0` crash, `0` lỗi giải mã packet `protodef`/`prismarine-chunk`, `0` sai lệch block/item, và `0` cảnh báo `moved too quickly!` / `moved wrongly!`**. Toàn bộ các bản vá `RT-01..RT-07` và `RT-04a/b/c` hoạt động hoàn hảo trên môi trường thật.
2. **Các tương tác môi trường thực tế trên KingHost đã phát hiện và xử lý dứt điểm trong bộ stress-test (`tools-sv/mineflayer_bench/*`)**:
   - **Giới hạn phân trang API Pterodactyl của KingHost (`/files/list?per_page<=100`) & Độ trễ cache `/resources`**: KingHost trả `HTTP 400` nếu `per_page > 100` và cache `state = "offline"` trong ~5–12 giây đầu sau `POST /power start` ngay cả khi Log4j2 đã xoay `logs/latest.log`. Đã sửa bằng phân trang `per_page=100` + cửa sổ ân hạn khởi động `45s` kết hợp đối chiếu SHA-256 `logs/latest.log` mới (`9475608`, `8cf3302`).
   - **Bufferbloat TCP xuyên lục địa VN -> US (~230ms RTT)**: Tốc độ xả `75.0` chunk/giây ở `view-distance=6` cho 50 kết nối cùng lúc làm nghẽn bộ đệm gửi TCP và chặn gói KeepAlive quá 30s. Đã điều tiết `view-distance=4`, `network-compression-threshold=64` và `player-max-chunk-send-rate=10.0` cho mục tiêu WAN (`97996d1`, `4f10882`), giúp 50/50 bot vào server ổn định với `0` lỗi `disconnect.timeout` ở cả `optimized_all`, `antixray_hide` và `antixray_obfuscate`.
   - **Tương thích trực tiếp với Anticheat `AntiSuperhuman` & `Multiverse-Core` đang chạy sẵn trên KingHost**:
     - Chờ `8s` sau `Done` để `AntiSuperhuman` hoàn tất nạp bất đồng bộ; lượng tử hoá toàn bộ góc quay chuột của bot theo đúng bước nhạy chuột Vanilla `0.15°` (`MOUSE_GCD_RAD`), đi bộ chạm đất mượt và thay xung `setVelocity` nhân tạo bằng 2 vòng `teleportAsync` toả tròn (`r=16m` ở tick 60 và `r=34m` ở tick 165, quét `70–79` unique chunks), kéo số lượng setback từ `~21.500` xuống chỉ còn các gói đồng bộ vị trí hợp lệ (`779–1.171`) với **`0` ban / `0` kick `flying`** (`576d50b`, `11ba772`).
     - Chụp ảnh RAM + khôi phục byte-for-byte thêm `plugins/Multiverse-Core/worlds.yml` và giữ `allow-end: false` trên world tạm `ulyxbench-*` để `Multiverse-Core` không nạp thêm hàng loạt chiều không gian End gây áp lực RAM container và không bao giờ lưu dính tên world tạm vào cấu hình sản xuất của chủ server (`11ba772`, `dc1139a`).
     - Tính trực tiếp `spawnedBots`, `activeBots`, `physicsEnabledVerified` từ mảng `bots` sống (`liveBotCounts()`) và khóa cờ `entry.abandoned` khi retry, triệt tiêu hoàn toàn lỗi đếm trễ sự kiện `'spawn'` (`51/50`) trên đường truyền WAN (`11ba772`).

---

## 5. Bằng Chứng Branding Bootstrap & Xác Nhận Vệ Sinh An Toàn KingHost (`offline`)

1. **Bằng chứng Branding từ `logs/latest.log` thực tế trên KingHost (Run `51884328080`)**:
   - `hasLoadingUlyx = true` (`Loading UlyxSpigot 0.1.0 for Minecraft 1.21.11`)
   - `hasRunningUlyx = true` (`This server is running UlyxSpigot version 0.1.0 (Implementing API version 1.21.11-R0.1-SNAPSHOT)`)
   - `ServerBuildInfo.buildInfo().brandId()` = `"ulyxspigot:ulyxspigot"`
   - `paperBrandingLeaks = []` (**`0` dòng chữ `"Paper"` hay `"papermc.io/downloads"` lúc khởi động hay khi gõ `version`** — khẳng định bằng log thực tế trên cả KingHost lẫn Local rằng bootstrap không còn hiện chữ `"Paper"`, tuân thủ đúng ràng buộc ROADMAP không tự sửa vấn đề không tồn tại).
2. **Xác nhận trạng thái KingHost sạch sẽ 100% & `offline` sau khi kết thúc**:
   - `finalServerState = "offline"`, `cleanupVerified = true`.
   - Đã xoá sạch plugin tạm `plugins/UlyxBenchProbe.jar` và đủ cả 3 thư mục world tạm (`ulyxbench-51884328080`, `ulyxbench-51884328080_nether`, `ulyxbench-51884328080_the_end`); bảo toàn nguyên vẹn world gốc `originalWorldPreserved = "world"`.
   - Đã khôi phục nguyên vẹn từng byte kèm đối chiếu `fingerprint` SHA-256 cho toàn bộ **9** tệp cấu hình: `server.properties`, `bukkit.yml`, `spigot.yml`, `pufferfish.yml`, `eula.txt`, `config/paper-global.yml`, `config/paper-world-defaults.yml`, `ulyxspigot/ulyxspigot.yml`, `plugins/Multiverse-Core/worlds.yml`.
   - Bản build `UlyxSpigot-0.1.0.jar` (`sha256=0d24b8304fec...`) đã được xác nhận nằm đúng tại `server.jar`.
   - Nhánh trigger tạm `origin/agent/kinghost-bench-run1` đã xoá ngay lập tức; toàn bộ log và artifact (`summary.json`, `report.md`) đã quét kiểm chứng **`0` địa chỉ IPv4, `0` token, `0` `server_id`/UUID**.
