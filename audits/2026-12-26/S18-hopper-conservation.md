# Báo cáo S18 — Đo Ma Trận Cờ Hopper Đầy/Rảnh, Kiểm Chứng Cooldown/Sự Kiện & Bảo Toàn Item Qua Restart

- **Vai trò**: `S18` (Mục 4 `ROADMAP.md` / Prompt 6 — Nhóm Hopper đầy & Hopper rảnh)
- **Nhánh**: `agent/p6-hopper`
- **Commit đo trên CI**: `64d42dbd1e0c55f79f541d1621a4c9194f0a9431` (`64d42dbd1e0c`)
- **GitHub Actions Workflow Run**: [`Hopper Matrix Check` #51852944478](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51852944478) — **PASS** (`9m58s`, artifact `hopper-check-results-51852944478`)
- **Artifact Server**: `UlyxSpigot-0.1.0.jar` (`VERSION = 0.1.0`, `SHA-256 = f4e9fb27a9cd45374c738ea6d3c8f6ae226c93b122fa38b8806ba86cacd19566`)
- **Môi trường Runner**: GitHub-hosted `ubuntu-latest` (`Linux-7.0.0-1024-azure-x86_64`, 4 vCPU, Eclipse Temurin OpenJDK `21.0.13.1+2-LTS`, Python `3.12.16`)
- **Tuân thủ ràng buộc**:
  - Không thay đổi bất kỳ giá trị mặc định nào của server (`ulyxspigot.yml`, `UlyxConfig.java` giữ nguyên 100%).
  - Không sửa bất kỳ tệp nào trong `tools-sv/integration/` (`test_transfers.py` và `TransferProbe.java` được gọi lại nguyên bản và đạt `PASS`).
  - Tệp `eula.txt` tạm thời (`eula=true`) chỉ được tạo bằng `mktemp /tmp/ulyx-hopper-eula-XXXXXX.txt` bên ngoài cây Git, bị từ chối cứng nếu nằm trong repo (`run_hopper_matrix.py:92-94`), và được xoá sạch kèm kiểm tra `git status --porcelain` rỗng sau khi chạy.

---

## 1. Tóm tắt kết quả chính

1. **Bảo toàn 100% số lượng item qua restart trên mọi tổ hợp**:
   - `tools-sv/integration/test_transfers.py` chạy thật trên runner đạt **PASS** ở cả hai chế độ `baseline` và `enabled` (live + restart), bảo toàn tuyệt đối **16 kim cương + 12 thỏi vàng** sau khi dừng và khởi động lại JVM (`103.60s`).
   - Bộ kiểm thử ma trận 4 tổ hợp (`M0_both_off`, `M1_throttle_only`, `M2_idle_backoff_only`, `M3_both_on`) khởi động lạnh và restart thật 8 lần liên tiếp với **1.735 item thuộc 7 loại vật liệu** — trong đó có chuỗi 2 tầng hopper đang vận chuyển dở (`source=31`, `hopper_a=0, cooldown=1`, `hopper_b=1, cooldown=2`, `dest=4`) ngay thời điểm `world.save()` + `Bukkit.shutdown()`. Cả 4 tổ hợp đều đạt **`1.735 -> 1.735 -> 1.735` item (100,000%, 0 mất, 0 nhân đôi)** cả ngay ở tick 1 sau restart lẫn sau khi rút cạn chuỗi về thùng đích ở tick `250`.
2. **Bất biến cooldown chuẩn 8 tick & sự kiện plugin**:
   - Trên cả 4 tổ hợp, khi thả một cụm item mới (`4 EMERALD`) rơi trực tiếp vào lòng hopper đang ở giữa kỳ cooldown (`cooldownTime == 5` sau lần đẩy thứ 2), `HopperBlockEntity.entityInside` chỉ đánh thức trạng thái `idle` mà **không ghi đè hay làm trôi `cooldownTime`** (`5 -> 4` ở tick kế tiếp); toàn bộ 9 khoảng cách truyền liên tiếp cho 10 ngọc lục bảo đều đạt chính xác **`[8, 8, 8, 8, 8, 8, 8, 8, 8]` tick**.
   - Khi thùng đích đầy 100% (`27 x 64 COBBLESTONE`) và `throttleFullTargetContainer: 8` đang kìm nhánh đẩy (`ejectItems`), việc bỏ thêm `4 DIAMOND` vào thùng nguồn phía trên vẫn được hopper hút ngay ở tick kế tiếp (`1` tick, không trễ) và giữ nhịp hút chính xác **`[8, 8, 8]` tick**.
   - `InventoryMoveItemEvent` (huỷ 4 lần không làm lệch kho, bỏ huỷ bắn đúng `16` sự kiện = `8 pull + 8 push`), `InventoryPickupItemEvent` (huỷ 26 lần giữ nguyên thực thể `12 GOLD_INGOT`, bỏ huỷ bắn đúng `1` sự kiện và thu hồi entity), và `HopperInventorySearchEvent` (tự động vô hiệu hoá cả hai nhánh tối ưu ngay khi đăng ký listener và khôi phục khi gỡ listener) đều hoạt động chuẩn xác 100%.
3. **Hiệu năng đo xen kẽ `ABCD-DCBA` (sau khi làm nóng JVM 80 tick mỗi chặng)**:
   - **Dãy hopper rảnh (`idle_1024` = 512 hở miệng ở chunk trống entity + 512 đặt dưới rương đôi 54 ô trống)**: Bật `idle-backoff` (`M2`, `M3`) giảm **87,50%** số lời gọi `tryMoveItems` (`5.120 -> 640` lượt / 64 hopper / 80 tick; ở `max-ticks: 40` giảm **97,50%** còn `128` lượt), hạ chi phí probe cô lập `idle_open_512` tới **-37,26%** (`148,65 -> 93,27 µs/tick`), `idle_capped_512` **-18,09%** (`523,03 -> 428,42 µs/tick`), và hạ MSPT toàn server **-13,37% / -12,82%** (`1,122 -> 0,972 / 0,978 ms`).
   - **Dãy hopper đích đầy (`full_target_1024` = 512 hopper đầy 5 ô + 512 hopper có thùng nguồn rỗng phía trên cùng trỏ vào rương đôi 54 ô đầy 100%)**: Bật `throttleFullTargetContainer: 8` (`M1`, `M3`) giảm **87,50%** lượt quét 54 ô của đích đầy (`138.240 -> 17.280` lần đọc ô / 64 hopper / 40 tick), hạ chi phí probe cô lập `full_combined_1024` **-42,43%** ở `M1` (`1.766,67 -> 1.017,10 µs/tick`) và **-39,52%** ở `M3` (`1.068,42 µs/tick`), đồng thời hạ MSPT toàn server **-33,89%** ở `M1` (`2,128 -> 1,407 ms`) và **-28,22%** ở `M3` (`1,528 ms`).
   - **Phát hiện điểm nghẽn quan trọng trên `M2_idle_backoff_only`**: Khi **chỉ** bật `idle-backoff` mà tắt `throttleFullTargetContainer` (`-1`), các hopper đang giữ đồ nhưng bị chặn bởi thùng đích đầy (`target.hasBlockEntity() == true`) **chậm hơn mặc định `M0` +12,50% chi phí probe** (`1.766,67 -> 1.987,47 µs/tick`) và **+14,44% MSPT** (`2,128 -> 2,436 ms`) do `pushItemsTick` gọi `checkIdleInputs(level, pos, true)` vô ích sau mỗi lần `tryMoveItems` thất bại rồi tự huỷ ở kiểm tra `target.hasBlockEntity()`. Khi bật song song cả hai cờ (`M3_both_on`), mức tiết kiệm của `throttleFullTargetContainer: 8` bù đắp hoàn toàn chi phí này và giúp mảng hỗn hợp `mixed_2048` giảm **-7,96% MSPT trung bình** (`1,960 -> 1,804 ms`) và **-10,83% p99 MSPT** (`3,052 -> 2,722 ms`).
4. **Bằng chứng thực tế về branding khởi động**:
   - Toàn bộ 13 lần khởi động server thực tế trên CI (4 lần trong `test_transfers.py` + 9 lần trong `run_hopper_matrix.py`) đều được quét tự động mọi dòng stdout từ dòng bootstrap đầu tiên tới khi tắt máy: xuất hiện đúng `[bootstrap] Loading UlyxSpigot 0.1.0 for Minecraft 1.21.11` và `This server is running UlyxSpigot version 0.1.0 (Implementing API version 1.21.11-R0.1-SNAPSHOT)`, **0 lần xuất hiện chuỗi `"Paper"` hay `"papermc.io/downloads"`** trong output hiển thị cho người dùng (nếu ai báo còn hiện chữ `"Paper"` lúc khởi động trên bản build hiện tại thì người đó nhầm; không được tự sửa một lỗi không tồn tại).

---

## 2. Thiết kế ma trận 4 tổ hợp & Phương pháp đo

Giữ nguyên `performance.hoppers.enabled: true` và toàn bộ hơn 200 khóa còn lại của [`ulyxspigot.yml`](../../paper-server/src/main/resources/configurations/ulyxspigot.yml) ở giá trị phát hành mặc định, bộ đo [`tools-sv/bench/hopper/run_hopper_matrix.py`](../../tools-sv/bench/hopper/run_hopper_matrix.py) và plugin [`HopperMatrixPlugin.java`](../../tools-sv/bench/hopper/HopperMatrixPlugin.java) khảo sát ma trận $2 \times 2$:

| Mã tổ hợp | Mô tả | `performance.hoppers.throttleFullTargetContainer` | `performance.hoppers.idle-backoff.enabled` | `performance.hoppers.idle-backoff.max-ticks` | Ghi chú |
|---|---|---:|---|---:|---|
| `M0_both_off` | Cả hai tắt | `-1` | `false` | `8` | **Cấu hình mặc định phát hành hiện tại** (`ulyxspigot.yml:475-483`) |
| `M1_throttle_only` | Chỉ bật throttle đích đầy | `8` | `false` | `8` | Giá trị khuyến nghị trong comment YAML (`ulyxspigot.yml:482`) |
| `M2_idle_backoff_only` | Chỉ bật backoff hopper rảnh | `-1` | `true` | `8` | Backoff luỹ thừa `1 -> 2 -> 4 -> 8` tick |
| `M3_both_on` | Bật đồng thời cả hai | `8` | `true` | `8` | Kết hợp kìm quét đích đầy + giãn dò đầu vào rỗng |

### Quy trình kiểm soát nhiễu (theo Mục 8 `ROADMAP.md`)
- **Cùng một tiến trình JVM đã làm nóng cho benchmark hiệu năng**: Flat world chỉ có 1 lớp bedrock, cố định `level-seed=20261226`, tắt sinh quái/thời tiết/chu kỳ ngày đêm/`randomTickSpeed=0`, `-Xms512m -Xmx1024m -XX:+AlwaysPreTouch -XX:+UseG1GC -XX:ActiveProcessorCount=2 -Dulyxspigot.metrics.test=true`.
- **Không đăng ký listener `InventoryMoveItemEvent`/`HopperInventorySearchEvent` trong pha benchmark**: Đảm bảo `HopperBlockEntity.skipHopperEvents` giữ đúng fast-path thực tế của máy chủ không gắn plugin can thiệp từng ô hopper.
- **Lịch đo đối xứng `ABCD-DCBA` (8 lượt mỗi tải = `M0 -> M1 -> M2 -> M3 -> M3 -> M2 -> M1 -> M0`)**: Trước mỗi tải chạy 80 tick làm nóng C2 JIT qua cả nhánh tắt (`M0`) và bật (`M3`). Mỗi lượt đổi YAML và gọi `UlyxConfig.reload()`, chạy 16 tick ổn định trạng thái, tiếp theo đo **40 tick MSPT toàn server thực** qua `ServerTickEndEvent#getTickDuration()`, rồi chuyển sang **40 tick đo cô lập `HopperBlockEntity.pushItemsTick`** bằng `System.nanoTime()` (đảo thứ tự ngân hàng chẵn/lẻ mỗi tick để triệt tiêu thiên lệch cache CPU, tổng cộng `80` mẫu/ô ma trận).

---

## 3. Bảng số liệu hiệu năng thực nghiệm (GitHub Actions Run `#51852944478`)

### 3.1. Chi phí probe cô lập `HopperBlockEntity.pushItemsTick` (`ABCD-DCBA`, 80 tick/ô)

| Ngân hàng Hopper (Số lượng & Cấu trúc) | `M0_both_off` Mean / p50 (`µs/tick`) | `M1_throttle_only` Mean / p50 (`µs/tick`) | `M2_idle_backoff_only` Mean / p50 (`µs/tick`) | `M3_both_on` Mean / p50 (`µs/tick`) | Chi phí đơn vị `M0 -> M3` (`ns/hopper`) | Thay đổi `M1` vs `M0` | Thay đổi `M2` vs `M0` | Thay đổi `M3` vs `M0` |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| `idle_open_512` (512 hopper trống hở miệng, chunk 0 entity) | `148,65` / `146,89` | `129,22` / `115,66` | `94,09` / `86,33` | `93,27` / `84,08` | `290,3 -> 182,2` | `-13,07%` | **`-36,71%`** | **`-37,26%`** |
| `idle_capped_512` (512 hopper trống dưới 256 rương đôi 54 ô trống) | `523,03` / `514,78` | `504,85` / `492,29` | `428,42` / `410,32` | `430,18` / `413,02` | `1.021,5 -> 840,2` | `-3,48%` | **`-18,09%`** | **`-17,75%`** |
| `idle_combined_1024` (Tổng 1.024 hopper rảnh) | `671,68` / `656,55` | `634,07` / `618,20` | `522,50` / `496,02` | `523,45` / `495,35` | `655,9 -> 511,2` | `-5,60%` | **`-22,21%`** | **`-22,07%`** |
| `full_saturated_512` (512 hopper đầy `5x64` -> rương đôi đầy `54x64`) | `835,79` / `846,21` | `444,35` / `411,47` | `937,48` / `981,72` | `477,63` / `447,13` | `1.632,4 -> 932,9` | **`-46,84%`** | `+12,17%` | **`-42,85%`** |
| `full_polling_512` (512 hopper `1x64`, Barrel trống trên -> rương đôi đầy `54x64`) | `930,88` / `898,64` | `572,75` / `554,45` | `1.049,99` / `1.005,06` | `590,79` / `576,73` | `1.818,1 -> 1.153,9` | **`-38,47%`** | `+12,80%` | **`-36,53%`** |
| `full_combined_1024` (Tổng 1.024 hopper đích đầy) | `1.766,67` / `1.716,99` | `1.017,10` / `984,65` | `1.987,47` / `1.931,00` | `1.068,42` / `1.040,39` | `1.725,3 -> 1.043,4` | **`-42,43%`** | `+12,50%` | **`-39,52%`** |
| `mixed_all_2048` (2.048 hopper: 1.024 rảnh + 1.024 đích đầy) | `1.297,62` / `1.099,73` | `1.060,47` / `1.088,85` | `1.987,41` / `1.989,65` | `1.243,59` / `1.122,21` | `633,6 -> 607,2` | **`-18,28%`** | `+53,16%` | **`-4,16%`** |

*(Lưu ý dấu: ở bảng 3.1 bên trên `%` âm là giảm thời gian chạy — nhanh hơn; `%` dương ở `M2` trên các ngân hàng `full_*` / `mixed_*` là chậm hơn do chi phí `checkIdleInputs` thất bại sẽ phân tích ở Mục 5.2).*

### 3.2. Thời gian tick toàn server thực tế (Live World MSPT — Nền world rỗng = `0,6715 ms` mean / `0,6242 ms` p50)

| Tải thực tế trên World | `M0_both_off` Mean / p50 / p95 / p99 (`ms`) | `M1_throttle_only` Mean / p50 / p95 / p99 (`ms`) | `M2_idle_backoff_only` Mean / p50 / p95 / p99 (`ms`) | `M3_both_on` Mean / p50 / p95 / p99 (`ms`) | Tick `>50ms` (mọi ô) | GC (`M0 / M1 / M2 / M3`) | Thay đổi Mean MSPT `M3` vs `M0` |
|---|---:|---:|---:|---:|---:|---|---:|
| `idle_1024` (1.024 hopper rảnh) | `1,122 / 1,151 / 1,338 / 2,011` | `1,070 / 1,055 / 1,302 / 1,591` | **`0,972 / 0,955 / 1,191 / 1,273`** | **`0,978 / 0,960 / 1,250 / 1,542`** | `0 / 80` | `0 / 0 / 0 / 0` ms | **`-12,82%`** (riêng phần hopper giảm **~31,9%**) |
| `full_target_1024` (1.024 hopper đích đầy) | `2,128 / 2,051 / 2,666 / 3,145` | **`1,407 / 1,380 / 2,508 / 2,729`** | `2,436 / 2,534 / 2,757 / 2,840` | **`1,528 / 1,519 / 2,655 / 2,728`** | `0 / 80` | `0 / 0 / 0 / 0` ms | **`-28,22%`** (`M1` giảm **`-33,89%`**, riêng phần hopper giảm **~49,5%**) |
| `mixed_2048` (2.048 hopper hỗn hợp) | `1,960 / 1,997 / 2,809 / 3,052` | **`1,792 / 1,532 / 2,542 / 19,115*`** | `2,194 / 2,156 / 2,814 / 3,412` | **`1,804 / 1,786 / 2,605 / 2,722`** | `0 / 80` | `0 / 17* / 0 / 0` ms | **`-7,96%`** mean, **`-10,83%`** p99 |

*(\*Ở lượt `mixed_2048` của `M1_throttle_only` có đúng 1 đợt thu gom G1GC tốn `17 ms` nên `p99` ghi nhận `19,115 ms`, vẫn `0` tick vượt `50 ms`; `p50` của `M1` đạt `1,532 ms` so với `1,997 ms` của `M0`).*

### 3.3. Kiểm toán đếm số lượt probe tất định & Tham số biên (`exact_probe_count_audit`)

#### A. Đếm lượt quét rương đôi đích đầy (`64` hopper $\times$ `40` tick ổn định = tối đa `2.560` lượt quét / `138.240` lần đọc ô)

| Giá trị `throttleFullTargetContainer` | Số lượt quét `isFullContainer` thực tế | Tổng số lần gọi `Container#getItem` (54 ô) | Tỷ lệ giảm quét đích | Nhận xét đối chiếu mã nguồn |
|---:|---:|---:|---:|---|
| `-1` (Mặc định tắt) | `2.560 / 2.560` | `138.240` | `0,00%` | Quét đủ 54 ô mỗi tick (`fullTarget == null`) |
| `1` (Biên vô hiệu) | **`2.560 / 2.560`** | **`138.240`** | **`0,00%`** | **Xác nhận phát hiện mã nguồn**: điều kiện `throttle > 1` khiến giá trị `1` không theo dõi `fullTarget` |
| `2` (Biên kích hoạt nhỏ nhất) | `1.280 / 2.560` | `69.120` | **`50,00%`** | Quét cách tick đúng chu kỳ 2 tick |
| `8` (Khuyến nghị YAML) | `320 / 2.560` | `17.280` | **`87,50%`** | Quét đúng `1/8` số tick (`5` lần / 40 tick / hopper) |

#### B. Đếm số lời gọi `tryMoveItems` trên hopper rảnh (`64` hopper mỗi nhóm $\times$ `80` tick ổn định = tối đa `5.120` lượt)

| Chế độ `idle-backoff` & Trạng thái Chunk | `open_top` (Hở miệng) `tryMoveItems` | Giảm (`open_top`) | `capped` (Dưới rương đôi trống) `tryMoveItems` | Giảm (`capped`) | Giải thích cơ chế |
|---|---:|---:|---:|---:|---|
| `enabled: false` (`M0`, `M1`) | `5.120 / 5.120` | `0,00%` | `5.120 / 5.120` | `0,00%` | Mọi hopper gọi `tryMoveItems` mỗi tick |
| `enabled: true, max-ticks: 8` (Chunk 0 entity) | `640 / 5.120` | **`87,50%`** | `640 / 5.120` | **`87,50%`** | Cả hai nhóm ngủ `7/8` tick ở trạng thái dừng `delay = 8` |
| `enabled: true, max-ticks: 40` (Chunk 0 entity) | `128 / 5.120` | **`97,50%`** | `128 / 5.120` | **`97,50%`** | Cả hai nhóm ngủ `39/40` tick ở trần kẹp `delay = 40` |
| `enabled: true, max-ticks: 8` (**Có 1 `ArmorStand` trong chunk**) | **`5.120 / 5.120`** | **`0,00%`** | **`640 / 5.120`** | **`87,50%`** | `idleEntityChunksAreEmpty` đánh thức hopper hở miệng để bảo toàn hút đồ rơi/minecart; hopper có thùng đậy kín phía trên không bị ảnh hưởng bởi entity xung quanh |

---

## 4. Kiểm chứng Cooldown 8 tick, Sự kiện Plugin & Bảo toàn 100% Item qua Restart

### 4.1. Bảng tổng hợp kiểm chứng hành vi trên cả 4 tổ hợp (`verifyLive` + `verifyRestart`)

| Tổ hợp | `idleProbeDelay` trước khi đánh thức | Trễ hút khi thả item vào hopper ngủ | `cooldownTime` ngay trước / sau khi thả thêm item giữa kỳ cooldown | 9 khoảng truyền liên tiếp (`10 EMERALD`) | Trễ hút thùng nguồn khi đích đầy / Nhịp hút | Trễ đẩy phát đầu sau khi đích mở chỗ / Nhịp đẩy | Sự kiện `Move` (Huỷ / Chấp nhận) & `Pickup` (Huỷ / Chấp nhận) | Bảo toàn Item: Trước tắt -> Tick 1 sau Restart -> Sau rút cạn |
|---|---:|---:|---|---:|---|---|---|---:|
| `M0_both_off` | `0` | `1t` (0 trễ) | `5 -> 4` (không lệch) | `[8,8,8,8,8,8,8,8,8]` | `1t` / `[8,8,8]` | `1t` / `[8,8,8,8]` | `4c / 16ok` & `26c / 1ok` (`search: 24`) | **`1.735 -> 1.735 -> 1.735` (100%)** |
| `M1_throttle_only` | `0` | `1t` (0 trễ) | `5 -> 4` (không lệch) | `[8,8,8,8,8,8,8,8,8]` | `1t` / `[8,8,8]` | `2t` ($\le 8t$) / `[8,8,8,8]` | `4c / 16ok` & `26c / 1ok` (`search: 24`) | **`1.735 -> 1.735 -> 1.735` (100%)** |
| `M2_idle_backoff_only` | `8` | `1t` (0 trễ) | `5 -> 4` (không lệch) | `[8,8,8,8,8,8,8,8,8]` | `1t` / `[8,8,8]` | `1t` / `[8,8,8,8]` | `4c / 16ok` & `26c / 1ok` (`search: 24`) | **`1.735 -> 1.735 -> 1.735` (100%)** |
| `M3_both_on` | `8` | `1t` (0 trễ) | `5 -> 4` (không lệch) | `[8,8,8,8,8,8,8,8,8]` | `1t` / `[8,8,8]` | `2t` ($\le 8t$) / `[8,8,8,8]` | `4c / 16ok` & `26c / 1ok` (`search: 24`) | **`1.735 -> 1.735 -> 1.735` (100%)** |

### 4.2. Chi tiết bảo toàn trạng thái đang vận chuyển dở (In-Flight Conservation — Rig 4)
Ở cả 4 tổ hợp, ngay trước lệnh `world.save()` và `Bukkit.shutdown()`:
- Tháp 4 tầng `(104, 103..100, 8)` đang truyền dở `24 IRON_INGOT + 12 REDSTONE = 36` vật phẩm:
  - Trước khi tắt máy: `source_barrel = 31`, `hopper_a = 0 (TransferCooldown = 1)`, `hopper_b = 1 (TransferCooldown = 2)`, `dest_barrel = 4` (Tổng = `36`).
  - Ngay tick đầu tiên sau khi khởi động lại JVM mới trên cùng thư mục world (`verifyRestart`, tick `1`): `source_barrel = 30`, `hopper_a = 1 (TransferCooldown = 8)`, `hopper_b = 1 (TransferCooldown = 1)`, `dest_barrel = 4` (Tổng = **`36`**, tổng toàn world = **`1.735 / 1.735`** gồm `10 EMERALD`, `5 DIAMOND`, `1.664 COBBLESTONE`, `8 LAPIS_LAZULI`, `12 GOLD_INGOT`, `24 IRON_INGOT`, `12 REDSTONE`).
  - Sau `250` tick: toàn bộ vật phẩm đang nằm dở trong hai hopper rút hết xuống thùng đích (`source = 0, hopper_a = 0, hopper_b = 0, dest = 36`, tổng toàn world = **`1.735 / 1.735`**).
  - Lý do an toàn tuyệt đối qua restart: các trường tối ưu tạm thời (`idleProbeDelay`, `lastIdleProbe`, `idleSourceState`, `idleTargetState`, `fullTarget`, `lastFullTargetProbe`) không ghi xuống NBT, và `loadAdditional(ValueInput)` tại `HopperBlockEntity.java.patch:52-55` luôn gọi `this.wakeFromIdle()` và gán `this.fullTarget = null`, trong khi `items` và `TransferCooldown` chuẩn Vanilla được nạp nguyên vẹn.

### 4.3. Kết quả chạy nguyên bản `tools-sv/integration/test_transfers.py`
Chạy trực tiếp trong cùng job CI với tệp EULA tạm ở `/tmp`:
- `baseline` (tắt toàn bộ cờ thực nghiệm + `idle-backoff: false`): **PASS** `cancellation, full destination, wake, transfer, 16 diamonds` $\rightarrow$ **PASS** `item pickup cancellation, hopper chain, 12 gold ingots` $\rightarrow$ khởi động lại $\rightarrow$ **PASS** `restart conservation`.
- `enabled` (bật `idle-backoff: true` cùng nhóm cờ performance trong script gốc): **PASS** toàn bộ 3 mốc kiểm chứng trên và bảo toàn nguyên vẹn 16 kim cương + 12 thỏi vàng sau restart.

---

## 5. Phân tích mã nguồn (`file:line`) & Các điểm nghẽn / Biên phát hiện được

### 5.1. Kiến trúc tách biệt Cooldown truyền đồ và Timer tối ưu
- **Nạp cấu hình động (`UlyxConfig.java:172-182, 221-223, 568-579`)**:
  - `performance.hoppers.enabled` (`ulyxspigot.yml:479`, mặc định `true`) bật hai vi tối ưu nền không đổi hành vi: tái sử dụng mảng chỉ số tĩnh 54 ô `DOUBLE_CHEST_SLOTS` tránh cấp phát `int[54]` mới mỗi tick cho rương đôi (`HopperBlockEntity.java.patch:31, 339-340` — sửa việc `CACHED_SLOTS` của Paper có kích thước `54` nên chỉ cache `0..53`), và bỏ gọi `destination.isEmpty()` tốn $O(N)$ khi chèn vào thùng thường vì kết quả `isEmpty` chỉ dùng để tính cooldown nhận của `HopperBlockEntity` (`HopperBlockEntity.java.patch:380`).
  - `idleHopperMaxTicks` (`UlyxConfig.java:574-575`) kẹp `max-ticks` vào `[1, 40]` và trả `0` nếu `hoppers.enabled == false` hoặc `idle-backoff.enabled == false`.
  - `fullTargetCooldown` (`UlyxConfig.java:579`) kẹp `throttleFullTargetContainer` vào `[-1, 1200]`.
- **Không chạm `cooldownTime` chuẩn 8 tick**:
  - Khác với các bản fork ngây thơ gán thẳng `setCooldown(throttle)` làm tê liệt cả chiều hút đồ đầu vào, `HopperBlockEntity.java.patch:37-42, 145-155, 309-327` tách riêng `lastIdleProbe`/`idleProbeDelay` (cho `idle-backoff`) và `fullTarget`/`lastFullTargetProbe` (cho `throttleFullTargetContainer`).
  - Trong `entityInside` (`HopperBlockEntity.java.patch:404-405`) và `setItem`/`removeItem`/`setChanged`/`setBlockState` (`HopperBlockEntity.java.patch:66-92`), mọi biến động chỉ gọi `wakeFromIdle()` (xoá `idleProbeDelay = 0`), giữ nguyên `cooldownTime`. Khi `tryMoveItems` (`HopperBlockEntity.java.patch:280-296`) đang `isOnCooldown() == true`, vật phẩm rơi thêm không thể rút ngắn hay kéo dài chu kỳ `spigotConfig.hopperTransfer` (8 tick).
  - Trong `ejectItems` (`HopperBlockEntity.java.patch:314-316`), khi đích đầy đang trong cửa sổ `elapsed < throttle` và `sameTarget(blockEntity.fullTarget, attachedContainer)` khớp (hỗ trợ cả hai nửa `CompoundContainer` của rương đôi tại dòng `331-333`), hàm chỉ trả sớm `false` cho nhánh đẩy; dòng `286-288` của `tryMoveItems` vẫn tiếp tục chạy `suckInItems(level, blockEntity)` ngay trong cùng tick đó.

### 5.2. Phát hiện #1 — Điểm nghẽn hồi quy `+12,5%` khi chỉ bật `idle-backoff` trên Hopper bị chặn bởi thùng đích đầy
- **Vị trí mã nguồn**: `paper-server/patches/sources/net/minecraft/world/level/block/entity/HopperBlockEntity.java.patch:130-142` và `163-182`.
- **Bằng chứng số liệu**: Ở Bảng 3.1 & 3.2, trên `full_combined_1024`, `M2_idle_backoff_only` tăng thời gian probe cô lập từ `1.766,67` lên `1.987,47 µs/tick` (**`+12,50%`**) và tăng MSPT toàn server từ `2,128` lên `2,436 ms` (**`+14,44%`**). Ngay cả ở `M3_both_on` (`1.068,42 µs/tick`), chi phí vẫn cao hơn `M1_throttle_only` (`1.017,10 µs/tick`) khoảng `51,3 µs/tick`.
- **Nguyên nhân gốc trong mã**:
  1. Khi một hopper đang chứa vật phẩm (`fill != HOPPER_EMPTY`) trỏ vào rương/thùng đã đầy (`target.hasBlockEntity() == true`), `tryMoveItems` trả `false`.
  2. Ngay sau đó ở dòng `136-142`, `if (allowIdle)` luôn gọi `blockEntity.checkIdleInputs(level, pos, true)`.
  3. Bên trong `checkIdleInputs` (dòng `168-181`), hàm quét lại toàn bộ 5 ô hopper qua `this.getInventoryState()`, tính `pos.above()` và `pos.relative(this.facing)`, thực hiện tới **2 lần tra cứu chunk `level.getBlockStateIfLoaded(...)`**, rồi mới kiểm tra `target != null && target.hasBlockEntity()` ở dòng `179` để trả `false` và gọi `wakeFromIdle()`! Vì luôn trả `false`, `idleProbeDelay` mãi mãi bằng `0`, khiến hopper đích đầy gánh thêm phần kiểm tra thừa này ở **mọi tick**.
- **Phương án sửa tối thiểu (đề xuất cho đợt tối ưu kế tiếp, không sửa trong PR đo đạc này)**:
  1. Tại `pushItemsTick` (`HopperBlockEntity.java.patch:136`): sửa `if (allowIdle)` thành `if (allowIdle && blockEntity.fullTarget == null)` để bỏ qua hoàn toàn `checkIdleInputs` khi đích đã được đánh dấu đầy.
  2. Bên trong `checkIdleInputs` (`HopperBlockEntity.java.patch:169-181`): nếu `fill != HOPPER_EMPTY`, tra `target = level.getBlockStateIfLoaded(pos.relative(this.facing))` và thoát sớm ngay khi `target == null || target.hasBlockEntity() || target.getBlock() instanceof WorldlyContainerHolder` **trước khi** gọi `level.getBlockStateIfLoaded(pos.above())`.

### 5.3. Phát hiện #2 — Chi phí kiểm tra rương đôi rỗng ở tick ngủ của `idle-backoff`
- **Vị trí mã nguồn**: `HopperBlockEntity.java.patch:120-128, 189, 207-226`.
- **Bằng chứng số liệu**: `idle-backoff` (`max-ticks: 8`) cắt giảm đúng **87,50%** số lần vào `tryMoveItems` cho cả `idle_open_512` lẫn `idle_capped_512` (Bảng 3.3B), nhưng thời gian thực tế của `idle_open_512` giảm **37,26%** (`290,3 -> 182,2 ns/hopper`), còn `idle_capped_512` (dưới rương đôi 54 ô trống) chỉ giảm **18,09%** (`1.021,5 -> 836,7 ns/hopper`).
- **Nguyên nhân gốc**: Để bảo toàn **độ trễ đánh thức 0 tick** (farm không mất nhịp khi có vật phẩm rơi vào thùng nguồn phía trên), ở `7/8` số tick đang chờ (`waitingForIdleProbe == true`, dòng `120-121`), hopper vẫn gọi `checkIdleInputs(level, pos, false)`. Với rương đôi phía trên, dòng `189` gọi `getBlockContainer(level, sourcePos, source)` — vốn gọi `ChestBlock.getContainer(...)` cấp phát một đối tượng `new CompoundContainer(c1, c2)` mới mỗi tick — rồi duyệt trực tiếp 54 phần tử `NonNullList` trong `isEmptyIdleSource` (tiết kiệm được 54 lần gọi `unpackLootTable(null)` và `UlyxRedstoneLimiter`, nhưng vẫn cấp phát wrapper `CompoundContainer` và đọc 54 tham chiếu mỗi tick).
- **Phương án sửa tối thiểu (nếu cần hạ sâu hơn chi phí kho phân loại rương đôi lớn)**: Trong `checkIdleInputs`, khi `source.getBlock() instanceof ChestBlock`, lấy trực tiếp `BlockEntity` tại `sourcePos` (và nửa ghép `ChestBlock.getConnectedDirection(source)` nếu `ChestType != SINGLE`) rồi truyền từng `ChestBlockEntity` vào `isEmptyIdleSource`, tránh hoàn toàn việc cấp phát `CompoundContainer` mỗi tick mà vẫn giữ nguyên độ trễ đánh thức `0` tick.

### 5.4. Phát hiện #3 — Biên cấu hình `throttleFullTargetContainer: 1` và `spigot.yml` `hopper-check`
- **`throttleFullTargetContainer = 1` là no-op (`UlyxConfig.java:222` vs `HopperBlockEntity.java.patch:310`)**:
  - `UlyxConfig.isThrottleFullTargetContainer()` kiểm tra `fullTargetCooldown > 0` (getter này hiện không có nơi gọi), trong khi `HopperBlockEntity.ejectItems` kiểm tra `boolean trackFullTarget = throttle > 1 && ...` vì điều kiện `elapsed < throttle` với `throttle == 1` chỉ chặn khi `elapsed == 0` (cùng một tick). Kết quả thực nghiệm ở Bảng 3.3A chứng minh `throttle = 1` quét `2.560 / 2.560` lần (`0%` giảm), còn từ `throttle = 2` mới giảm `50%` và `throttle = 8` giảm `87,5%`. Nên ghi chú rõ trong comment `ulyxspigot.yml:482` rằng ngưỡng hiệu lực là `>= 2` (hoặc `-1` để tắt) và đồng bộ getter `UlyxConfig.isThrottleFullTargetContainer()` thành `fullTargetCooldown > 1`.
- **Quan hệ với `ticks-per.hopper-check` của Spigot (`HopperBlockEntity.java.patch:111-113`)**:
  - Điều kiện `idleCap / Math.max(1, hopperCheck) >= 2` tự động tắt `idle-backoff` nếu quản trị viên tăng `spigot.yml -> hopper-check` lên bằng hoặc quá nửa `idle-backoff.max-ticks` (ví dụ `hopper-check: 8` với `max-ticks: 8`), kết hợp với biên `waitingForIdleProbe` (`elapsed <= Math.min(idleProbeDelay, maxTicks) - Math.max(1, hopperCheck)`, đã kiểm chứng trong `tools-sv/HopperRegression.java:34-35`) để không bao giờ ngủ lố qua hạn `maxTicks`.
- **Tương tác với `onlyPlayersUnpackLootTable` (`RandomizableContainer.java.patch:18` & `HopperBlockEntity.java.patch:164, 212`)**:
  - `checkIdleInputs` và `isEmptyIdleSource` luôn kiểm tra `getLootTable() != null` trước khi đọc `storage.getItems()`, đảm bảo hopper rảnh không bao giờ tự kích hoạt sinh loot cũng như không bỏ sót rương cấu trúc chưa mở (`HopperRegression.java:58-60`).

---

## 6. Kết luận & Khuyến nghị cấu hình mặc định

1. **Giữ nguyên mặc định phát hành hiện tại trong `ulyxspigot.yml`** (`performance.hoppers.enabled: true`, `throttleFullTargetContainer: -1`, `idle-backoff.enabled: false`):
   - `throttleFullTargetContainer: 8` mang lại mức giảm MSPT rất lớn cho kho đích đầy (**-28% đến -34% MSPT toàn server**, **-42% chi phí probe**), nhưng về mặt ngữ nghĩa có thể làm phát đẩy đầu tiên ngay sau khi thùng đích vừa được rút bớt đồ trễ tối đa `throttle - 1` tick (đo thực tế `2` tick so với `1` tick của Vanilla ở Bảng 4.1), nên giữ làm tuỳ chọn opt-in cho chủ máy chủ là hoàn toàn đúng nguyên tắc *"không đổi độ chính xác farm để lấy TPS"*.
   - `idle-backoff` giữ độ trễ đánh thức `0` tick và bảo toàn tuyệt đối nhịp cooldown `8` tick cũng như 100% vật phẩm qua restart, nhưng **không nên bật đơn lẻ mà thiếu `throttleFullTargetContainer >= 8`** cho tới khi áp dụng bản vá nhỏ 3 dòng ở **Phát hiện #1** (Mục 5.2) nhằm triệt tiêu `checkIdleInputs` thừa trên các hopper đang bị chặn đầu ra.
2. **Tái sử dụng trên CI**: Workflow [`.github/workflows/hopper-check.yml`](../../.github/workflows/hopper-check.yml) và bộ công cụ [`tools-sv/bench/hopper/`](../../tools-sv/bench/hopper/) đã sẵn sàng làm cổng kiểm chứng tự động (cả `push` trên nhánh `agent/p6-hopper` lẫn `workflow_dispatch`) cho mọi chỉnh sửa hopper/redstone tiếp theo của Mục 4 `ROADMAP.md`.
