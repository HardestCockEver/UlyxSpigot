# Báo cáo Kiểm chứng Chéo Độc lập cho Prompt 9 (Giai đoạn 9-D — Blind First, Compare Second)

- **Agent kiểm chứng chéo:** `S12` (`Independent Cross-Verifier` cho chuỗi `S9 -> S10 -> S16 -> S11 -> S12 -> S19`)
- **Chế độ Workspace:** `d:\UlyxSpigot` — **CHỈ ĐỌC TUYỆT ĐỐI** (`0` nhánh tạo mới, `0` commit, `0` tệp sửa/tạo trong kho mã)
- **Tuân thủ Quy trình Kiểm chứng Mù (`Blind First, Compare Second`):** **ĐẠT 100%**
  - Bản ghi kết quả quét độc lập Bước 1 đã được khóa cứng trước khi mở bất kỳ tệp nào của `S11`: `C:\Users\Admin\.gemini\antigravity\brain\f86af90a-3127-41a4-aa0a-e07ad517bf9e\scratch\step1-blind-findings.md`.
- **Kết quả đối chiếu với Phán quyết của S11 (`agrees_with_s11`):** **`true`**
  - **Đồng thuận hoàn toàn (`100%`) với phán quyết thực chất của S11:** `USER_MISTAKEN_NO_BOOTSTRAP_PAPER_REMAINS` (`0` vị trí Loại 1 cần sửa, `6` vị trí runtime chữ thường `paper` thuộc Loại 2 giữ nguyên có chủ đích, `309` vị trí ASM/metadata tĩnh được giải trình đầy đủ, `0` commit sửa mã giả tạo, giữ nguyên `VERSION = 0.1.0` và toàn bộ định danh tương thích).
  - **Kiểm toán trích dẫn `file:line` cơ học:** Toàn bộ nội dung trích dẫn văn bản (`raw_line` / literal), toàn bộ 6 dòng `paper-hits.tsv`, toàn bộ kích thước byte & số dòng từng tệp, và toàn bộ 309 vị trí bytecode trong báo cáo S11 đều **có thật 100% (0 trích dẫn bịa)**. Tuy nhiên, S12 phát hiện **8 chỗ lệch số dòng nhẹ (`±1` đến `±5` dòng) và 1 lỗi cộng nhẩm tổng số dòng (`395` thay vì `396`)** trong phần văn xuôi/bảng tổng hợp của S11 (xem Bảng Đính chính Chi tiết tại Mục 3.2 để `S19` trích dẫn chuẩn xác tuyệt đối tới từng dòng).

---

## 1. Kết quả Bước 1 — Tự Quét Độc lập (Blind Scan Trước Khi Đọc `P9C-brand-adjudication.md` & `S11.json`)

S12 đã tự kiểm tra trực tiếp toàn bộ **20 tệp raw artifact** trong `scratch/p9-probe/` (Run `51859665856`, commit `efafc50e79787a4daa71212b1a153ce446d9d6b0`, JAR SHA-256 `7a9047cb113a81e234d9e0525471a44b7a8ed3a41cd01576811bcd8f37ec57ee`, `58,642,122` bytes), đối chiếu chéo với **15 tệp** trong `scratch/p9-baseline/` (commit `53d92a9752c9ebf9c7a01c1522603caa466b2ffe`) và **16 tệp** trong `scratch/p9-brandscan/` (commit `cdff98faa54ccb8d3c81aaecf28da5dd0f7b90c4`), đồng thời tự đọc mã nguồn trong `d:\UlyxSpigot`.

### 1.1. Xác minh (a): Độ phủ Kịch bản A, B, C, D, E (Đạt 100%)

| Kịch bản yêu cầu | Tệp raw artifact kiểm chứng | Kích thước / Số dòng thật | Bằng chứng độc lập xác nhận độ phủ 100% | Kết quả |
| --- | --- | --- | --- | :---: |
| **A (`--version`)** | `A-version.txt` | `146` B / `5` dòng | Ghi trọn vẹn stdout/stderr từ outer Paperclip (`Downloading mojang_1.21.11.jar` → `Applying patches` → `Starting org.bukkit.craftbukkit.Main`) tới kết quả `0.1.0` ở dòng `5`. | **ĐẠT 100%** |
| **B (`--help`)** | `B-help.txt` | `4,880` B / `64` dòng | Ghi trọn vẹn 4 dòng đầu của Paperclip + bảng 60 dòng tùy chọn CLI JOptSimple (`-?` tới `-w`). | **ĐẠT 100%** |
| **C (First-start không `eula.txt`)** | `C-first-start.log`, `C-latest.log` | `883` B / `13` dòng; `789` B / `8` dòng | Chạy từ thư mục sạch chưa có EULA: ghi nhận `[bootstrap] Loading UlyxSpigot 0.1.0 for Minecraft 1.21.11` (`C-first-start.log:7`, `C-latest.log:2`), thread `[UlyxSpigot Plugin Remapper Thread - 1/INFO]` (`C-latest.log:5,8`), `Failed to load eula.txt` và thoát an toàn. | **ĐẠT 100%** |
| **D.1 (Full boot đạt tới `Done (` + First-Start Banner)** | `D-console.log`, `D-latest.log` | `8,919` B / `119` dòng; `10,518` B / `114` dòng | Khởi động đầy đủ 3 chiều world tới `[22:49:17 INFO]: Done (17.133s)! For help, type "help"` (`D-console.log:61`, `D-latest.log:56`), kèm khung sao First-Start (`D-console.log:62-66`, `D-latest.log:57-61` trỏ tới `https://github.com/HardestCockEver/UlyxSpigot#run-and-tune`) và kiểm tra cập nhật khởi động (`D-console.log:67`, `D-latest.log:62`). | **ĐẠT 100%** |
| **D.2 (Lệnh `version` ở console)** | `D-version-cmd.txt` (+ `D-console.log:68-70`, `D-latest.log:63-65`) | `230` B / `3` dòng | `Checking version, please wait...` / `This server is running UlyxSpigot version 0.1.0 (Implementing API version 1.21.11-R0.1-SNAPSHOT)` / `UlyxSpigot updates: https://github.com/HardestCockEver/UlyxSpigot`. | **ĐẠT 100%** |
| **D.3 (Lệnh `/version` in-game qua TCP protocol 774)** | `D-ingame-version.txt` (+ `D-brand-probe.log:14-20`, `D-console.log:75`) | `232` B / `4` dòng | Bot TCP thực `BrandMovementProbeClient` kết nối `127.0.0.1:42961` với `protocol=774`, đăng nhập `UlyxProbe`, gửi `ServerboundChatCommandPacket("version")`, nhận về `This server is running UlyxSpigot version 0.1.0 (Implementing API version 1.21.11-R0.1-SNAPSHOT)` và `UlyxSpigot updates: https://github.com/HardestCockEver/UlyxSpigot` (`D-ingame-version.txt:3-4`). | **ĐẠT 100%** |
| **D.4 (Gói F3 `minecraft:brand` qua TCP protocol 774)** | `D-brand.txt` (+ `D-brand-probe.log:8,11,13`) | `11` B / `1` dòng | Bắt trực tiếp gói custom payload kênh `minecraft:brand` ở pha Configuration trên kết nối TCP `protocol=774`: giá trị chính xác là `UlyxSpigot` (`D-brand.txt:1`). | **ĐẠT 100%** |
| **D.5 (TCP Server List Ping JSON)** | `D-status-ping.json` | `124` B / `1` dòng | Handshake Status ping TCP `protocol=774` trả JSON nguyên văn: `{"description":"A Minecraft Server","players":{"max":20,"online":0},"version":{"name":"UlyxSpigot 1.21.11","protocol":774}}`. | **ĐẠT 100%** |
| **E (`FAILED TO BIND TO PORT`)** | `E-bind-fail.log` | `5,055` B / `64` dòng | Khởi động đụng cổng đã chiếm `127.0.0.1:50033`: in `[22:50:23 WARN]: **** FAILED TO BIND TO PORT!` (`E-bind-fail.log:36`), stacktrace gắn nhãn JAR `~[ulyx-1.21.11-133.jar:0.1.0]` (`E-bind-fail.log:41-43, 52-54`), lưu crash report (`E-bind-fail.log:56`) và đóng server sạch. | **ĐẠT 100%** |

### 1.2. Xác minh (b): Dòng cuối của `A-version.txt`

- Tệp `A-version.txt` có đúng `5` dòng (`146` bytes, kết thúc bằng `\n`).
- Dòng cuối cùng (`A-version.txt:5`) là chuỗi nguyên văn **`0.1.0`** (đồng nhất trên cả 3 bộ artifact `p9-baseline`, `p9-brandscan`, `p9-probe`), khớp tuyệt đối với hằng `VERSION` cố định `0.1.0`.

### 1.3. Xác minh (c): Kết quả Tự Quét Regex `(?i)paper` & `\bPaper\b` trên 20 Tệp Artifact + Kiểm toán 309 Dòng `brand-scan.tsv`

1. **Trên toàn bộ 11 tệp output người dùng nhìn thấy (`396` dòng thực tế):**
   - **Số hit `\bPaper\b` (phân biệt hoa thường):** **`0` hit** trên cả 11 tệp (`0/396` dòng).
   - **Số hit `(?i)paper` (không phân biệt hoa thường):** **`6` hit** (khớp 100% với `paper-hits.tsv` ở cả `p9-baseline`, `p9-brandscan`, và `p9-probe`), tất cả đều là chữ thường `paper` đóng vai trò định danh tương thích:
     - `B-help.txt:49`: `--paper, --paper-settings <File: Yml    File for UlyxSpigot settings (default:`
     - `B-help.txt:50`: `  file>                                   paper.yml)                          `
     - `B-help.txt:51`: `--paper-dir, --paper-settings-          Directory for UlyxSpigot settings     `
     - `D-console.log:13`: `[22:49:09 INFO]: Found new data pack paper, loading it automatically`
     - `D-latest.log:8`: `[22:49:09] [ServerMain/INFO]: Found new data pack paper, loading it automatically`
     - `E-bind-fail.log:13`: `[22:50:19 INFO]: Found new data pack paper, loading it automatically`
2. **Trên 9 tệp phụ trợ/cấu hình còn lại trong `scratch/p9-probe/`:**
   - `D-brand-probe.log` (`59` dòng) & `D-movement.txt` (`47` dòng): `0` hit `(?i)paper`, `0` hit `\bPaper\b`.
   - `D-paper-global.yml` (`148` dòng), `D-paper-world-defaults.yml` (`320` dòng), `D-spigot.yml` (`185` dòng): **`0` hit `\bPaper\b`**; dòng tiêu đề `1` và `5` của cả 3 tệp đều đã là `for UlyxSpigot` / `related to UlyxSpigot`; các dòng khớp `(?i)paper` duy nhất (`5`, `4`, `4` dòng) chỉ là tên tệp `paper-world.yml` và URL tài liệu tham chiếu `https://docs.papermc.io/...`, `https://discord.gg/papermc`, `https://papermc.io/`.
   - `D-ulyxspigot.yml` (`557` dòng): dòng `7` đặt `server-brand-name-display: UlyxSpigot`; 7 dòng khớp `\bPaper\b` (`107, 108, 235, 391, 409, 461, 508`) đều là chú thích kỹ thuật trong template gốc của UlyxSpigot giải thích sự khác biệt hành vi so với upstream Paper.
3. **Trên `brand-scan.tsv` (`310` dòng gồm `1` header + `309` dòng dữ liệu ASM9 quét `12,333` lớp `.class` và `49` tệp `META-INF/`):**
   - Kiểm tra độc lập bằng script Python xác nhận cột `exact_word_Paper` khớp **309/309 dòng (`0` sai lệch)** với biểu thức chính quy `\bPaper\b`: `91` dòng `true`, `218` dòng `false`.
   - Phân bố theo container: `outer-paperclip` = `12` (`0` `\bPaper\b`), `inner-server` = `275` (`88` `\bPaper\b`), `inner-api` = `22` (`3` `\bPaper\b`).
   - Đối chiếu với `p9-brandscan/brand-scan.tsv` xác nhận hai bản quét giống hệt nhau ngoại trừ 2 chi tiết hợp lý sau khi merge nhánh `S20`: mã băm SHA-256 của `paper-api` trong `META-INF/libraries.list` và số dòng bytecode `SpigotConfig.init` dịch từ `65` sang `66`.
   - Đối chiếu với mã nguồn (`tools-sv/BrandOutput.java:1-85`, `MinecraftServer.java.patch:99-112`, `ServerBuildInfoImpl.java.patch:1-27`, `UlyxConfig.java:45,461,751-754`, `PaperVersionFetcher.java:1-20`, `README.md:5-8`) xác nhận: **không tồn tại bất kỳ chuỗi `"Paper"` hiển thị cho người dùng nào còn sót ở bootstrap/khởi động**. Ba hằng `FIELD_CONST` còn giữ chữ `Paper` trong `ServerBuildInfoImpl.BRAND_PAPER_NAME`, `PaperConfigurations.WORLD_DEFAULTS_HEADER`, và `SpigotConfig.HEADER` chỉ là metadata `ConstantValue` chết ở mức compile-time, trong khi các lệnh `LDC` thực thi lúc chạy đều đã xuất `UlyxSpigot`.

---

## 2. Đánh giá Độc lập về Phán quyết của S11 (`USER_MISTAKEN_NO_BOOTSTRAP_PAPER_REMAINS`)

Sau khi hoàn tất Bước 1 và mở `P9C-brand-adjudication.md` cùng `S11.json` ở Bước 2, S12 xác nhận:

1. **Tính chính xác & khách quan của phán quyết:** **ĐẠT TUYỆT ĐỐI.** Phán quyết `USER_MISTAKEN_NO_BOOTSTRAP_PAPER_REMAINS` trùng khớp 100% với kết luận mù độc lập của S12 ở Bước 1.
2. **Không bỏ sót bất kỳ chữ `"Paper"` hiển thị nào ở bootstrap/khởi động:** S11 đã bao quát đầy đủ cả 11 bề mặt runtime A–E, 4 tệp cấu hình sinh mới, toàn bộ 6 dòng `paper-hits.tsv`, và toàn bộ 309 dòng `brand-scan.tsv` (`13` dòng `\bPaper\b` không dấu chấm + `64` dòng NBT `Paper.*` trên `25` khóa + `14` dòng JVM property `-DPaper.*` + `218` dòng chữ thường/tên lớp/URL/banner ngoài bootstrap).
3. **Không tự chế "fix" giả tạo và không phá định danh tương thích:** S11 giữ đúng kỷ luật `0` commit sửa mã (`branch: null`), từ chối chạm vào các định danh tương thích bắt buộc (`--paper*`, datapack `paper` trong `level.dat`, `BRAND_PAPER_ID`, `Specification-Vendor: Paper Team`, 25 khóa NBT `Paper.*` + thẻ player `"Paper"`, lệnh `/paper` & namespace `paper:`, `paper-plugin.yml`, `-DPaper.*`) và từ chối chế ra bản vá ngoài phạm vi bootstrap (như 3 dòng in hoa `DO NOT REPORT THIS TO PAPER` trong `WatchdogThread` / `RegionFileStorage`).
4. **Giải thích nguyên nhân người dùng nhầm lẫn:** Ba giả thuyết thực tế của S11 tại Mục 6 (nhãn Egg/UI của Pterodactyl Panel trên KingHost bên ngoài `server.jar`, dòng nạp built-in datapack ID chữ thường `Found new data pack paper, loading it automatically`, hoặc log phiên cũ trước khi thay `server.jar`) hoàn toàn có cơ sở kỹ thuật xác thực trong repo.

---

## 3. Kiểm toán Cơ học Từng Trích dẫn `file:line` & Số liệu trong Báo cáo S11

### 3.1. Các Nhóm Trích dẫn Khớp Tuyệt đối 100% Từng Chữ & Từng Số Dòng

- **Toàn bộ 6/6 vị trí trong `paper-hits.tsv` (Mục 4 của S11):** `B-help.txt:49`, `B-help.txt:50`, `B-help.txt:51`, `D-console.log:13`, `D-latest.log:8`, `E-bind-fail.log:13` — khớp chính xác từng số dòng và từng ký tự `raw_line`.
- **Toàn bộ kích thước byte và số dòng từng tệp của cả 11 tệp A–E trong Bảng Mục 3 của S11:**
  `A-version.txt` (`146` B / `5` dòng), `B-help.txt` (`4,880` B / `64` dòng), `C-first-start.log` (`883` B / `13` dòng), `C-latest.log` (`789` B / `8` dòng), `D-console.log` (`8,919` B / `119` dòng), `D-latest.log` (`10,518` B / `114` dòng), `D-version-cmd.txt` (`230` B / `3` dòng), `D-ingame-version.txt` (`232` B / `4` dòng), `D-status-ping.json` (`124` B / `1` dòng), `D-brand.txt` (`11` B / `1` dòng), `E-bind-fail.log` (`5,055` B / `64` dòng) — **khớp 11/11 tệp**.
- **Các trích dẫn dòng log/output & cấu hình khớp chính xác tuyệt đối:**
  `A-version.txt:1-4`, `A-version.txt:2-5`, `A-version.txt:5`; `B-help.txt:49-52`; `C-first-start.log:1-4`, `C-first-start.log:6-7`, `C-first-start.log:7`; `C-latest.log:2,5`, `C-latest.log:5,8`; `D-console.log:1-4`, `D-console.log:7`, `D-console.log:13`; `D-latest.log:2`, `D-latest.log:5,11`, `D-latest.log:8`, `D-latest.log:18`; `D-version-cmd.txt:1-3`; `D-ingame-version.txt:3-4`; `D-status-ping.json:1`; `D-brand.txt:1`; `E-bind-fail.log:7`, `E-bind-fail.log:13`; `D-ulyxspigot.yml:7`; `D-spigot.yml:1,5`; `D-paper-global.yml:1,5`; `D-paper-world-defaults.yml:1,5`.
- **Toàn bộ 13/13 vị trí bytecode `target :: member @ line` trong Bảng 5.1 và toàn bộ phép cộng phân rã 309 dòng trong Bảng 5.2 (`13 + 64 + 14 + 12 + 43 + 55 + 42 + 63 + 3 = 309`):** khớp 100% với `brand-scan.tsv` (kể cả số lượng `64` dòng trên đúng `25` khóa NBT `Paper.*` khác nhau và `14` cờ JVM `-DPaper.*`).
- **Các trích dẫn mã nguồn khớp chính xác:** `tools-sv/BrandOutput.java:6-85` (`6-7`, `11`, `19`, `31-42`), `UlyxConfig.java:45, 751-754`, `PaperVersionFetcher.java:6-20`, `ServerBuildInfoImpl.java.patch:1-27`, `README.md:5-8` (`README.md:7`), `tools-sv/kinghost_deploy_test.py:32, 108-112`, và toàn bộ Run ID / Commit SHA / JAR SHA-256.

### 3.2. Bảng Đính chính Các Chỗ Lệch Số Dòng Nhẹ (`±1` đến `±5` Dòng) & 1 Lỗi Cộng Nhẩm Đã Phát hiện ở S11

> **Lưu ý đánh giá mức độ:** Không có bất kỳ chuỗi văn bản nào bị S11 trích dẫn bịa; mọi câu trích dẫn đều nằm nguyên văn trong chính tệp đó (chỉ lệch chỉ số dòng `1–5` dòng do S11 ước lượng offset giữa `D-latest.log` và `D-console.log`/`E-bind-fail.log` hoặc cộng nhẩm thủ công). Các lệch dòng này **không làm thay đổi bất kỳ kết luận kỹ thuật nào**, nhưng được S12 lập bảng đính chính đầy đủ để báo cáo tổng hợp cuối cùng (`S19`) đạt độ chính xác cơ học 100%:

| # | Nơi xuất hiện trong S11 (`P9C` / `S11.json`) | Trích dẫn của S11 | Giá trị / Dòng thật trong Raw File | Giải thích chênh lệch cơ học |
| ---: | --- | --- | --- | --- |
| 1 | `P9C:23-24`, `S11.json:69` | `395 dòng log/output thực tế` (`0/395` dòng) | **`396` dòng** (`0/396` dòng) | Tổng 11 con số dòng đúng ngay trong Bảng 3 của S11: `5 + 64 + 13 + 8 + 119 + 114 + 3 + 4 + 1 + 1 + 64 = 396` (S11 cộng nhẩm thiếu `1`). |
| 2 | `P9C:30, 59`, `S11.json:70` | `D-console.log:22` (`This server is running UlyxSpigot version 0.1.0...`) | **`D-console.log:23`** | Dòng `22` thật là `[22:49:12 INFO]: Loading properties` (`D-console.log` có 5 dòng tiền-Log4j ở đầu so với `D-latest.log:18`, nên `18 + 5 = 23`, S11 cộng `4` thành `22`). |
| 3 | `P9C:31, 59` | `D-console.log:29,33-34` (`[MoonriseCommon] UlyxSpigot...` & `UlyxSpigot: Using libdeflate / OpenSSL...`) | **`D-console.log:30,34-35`** | Dòng `29` thật là `Using 4 threads for Netty based IO` và dòng `33` là `Starting Minecraft server on *:42961` (cùng độ lệch `-1` dòng ở `D-console.log`). |
| 4 | `P9C:32, 59`, `S11.json:70` | `D-console.log:60-65` / `D-console.log:59-65` (`Done (17.133s)!` + khung sao First-Start + `Check for UlyxSpigot updates...`) | **`D-console.log:61-67`** | Dòng `59-60` thật là `[spark] Starting background profiler...` và `Running delayed init tasks`; `Done (17.133s)!` ở dòng **`61`**, khung sao First-Start ở **`62-66`** (link `#run-and-tune` ở dòng **`65`**), và `[UlyxSpigot] Check for UlyxSpigot updates...` ở dòng **`67`** (lệch `-2` dòng). |
| 5 | `P9C:29, 32, 60` | `D-latest.log:5,11,60` và `D-latest.log:2,5,18,54-60,64` | **`D-latest.log:5,11,62`** và **`D-latest.log:2,5,18,56-62,66`** | Dòng `2, 5, 11, 18` đúng tuyệt đối; nhưng `Done (17.133s)!` bắt đầu ở dòng **`56`** (dòng `54-55` là `[spark]` / `Running delayed init tasks`), thread `[UlyxSpigot Async Task Handler Thread - 1/INFO]` ở dòng **`62`** (dòng `60` là dòng URL `#run-and-tune`), và thread `[Ulyx-Authenticator-0/INFO]` ở dòng **`66`** (dòng `64` là kết quả lệnh `version` trên console). |
| 6 | `P9C:30, 36, 65`, `S11.json:70` | `E-bind-fail.log:22` và `E-bind-fail.log:35-56` | **`E-bind-fail.log:23`** và **`E-bind-fail.log:36-56`** | Dòng `22` thật là `Loading properties` (`This server is running UlyxSpigot version 0.1.0...` ở dòng **`23`**); dòng `35` thật là `UlyxSpigot: Using OpenSSL...` (`**** FAILED TO BIND TO PORT!` bắt đầu ở dòng **`36`**, các frame `~[ulyx-1.21.11-133.jar:0.1.0]` ở dòng **`41-43, 52-54`**, thông báo lưu crash report ở dòng **`56`**). |
| 7 | `P9C:46` (Bảng Mục 2, STT 2) | `MinecraftServer.java.patch:101-114` | **`MinecraftServer.java.patch:99-112`** | Hai hunk `getServerModName()` (`99-105`) và `isDebugging()` (`106-112`) nằm ở dòng **`99-112`**; dòng `113-114` đã sang header `@@ -2929,5 +2948,5 @@` của hunk kế tiếp. |
| 8 | `P9C:47` (Bảng Mục 2, STT 3) | `UlyxConfig.java:45, 466, 751-754` | **`UlyxConfig.java:45, 461, 751-754`** | Dòng `45` và `751-754` đúng tuyệt đối; lệnh đọc `server-brand-name-display` nằm ở dòng **`461`** trên cả `efafc50` lẫn `main` (dòng `466` là `asyncTrackerEnabled = getBoolean("asynchronous.tracker.enabled", false);`). |
| 9 | `P9C:133` (Mục 6.1) | `tools-sv/kinghost_deploy_test.py:32, 108-112, 283` (`Uploaded JAR as server.jar`) | **`tools-sv/kinghost_deploy_test.py:32, 108-112, 285-286`** | Dòng `32` và `108-112` đúng tuyệt đối; dòng `283` là kiểm tra xóa `server.jar` cũ, còn `upload_file("server.jar", ...)` và `print("Uploaded JAR as server.jar...")` nằm ở dòng **`285-286`**. |

---

## 4. Kết luận Nghiệm thu Cuối cùng của Giai đoạn 9-D (`S12`)

- **Xác nhận đồng thuận với S11 (`agrees_with_s11`):** **`true`**.
- **Kết luận nghiệm thu Prompt 9:**
  1. Phản ánh *"bootstrap vẫn hiện chữ Paper"* của người dùng **đã được bác bỏ hoàn toàn bằng bằng chứng thực nghiệm độc lập hai lớp** (`S11` + kiểm chứng mù `S12`) trên toàn bộ 11 bề mặt runtime A–E (`396` dòng, `0` hit `\bPaper\b`) và toàn bộ 309 vị trí quét tĩnh ASM9 trên 12,333 lớp `.class` + 49 tệp `META-INF/`.
  2. Toàn bộ bề mặt thương hiệu của UlyxSpigot từ Paperclip bootstrap, `[bootstrap]` logger, dòng phiên bản server, khối thông báo First-Start, `--version`, mô tả `--help`, lệnh `version` ở console, `/version` trong game qua TCP protocol 774, gói F3 `minecraft:brand`, TCP Server List Ping JSON, cho tới stacktrace lỗi khởi động `FAILED TO BIND TO PORT` đều đã hiển thị đúng **`UlyxSpigot`** và phiên bản cố định **`0.1.0`**.
  3. Toàn bộ 6 dòng chữ thường `paper` trong log/`--help` và các khóa nội bộ trong bytecode là định danh tương thích bắt buộc (`--paper*`, datapack `paper` lưu trong `level.dat`, `BRAND_PAPER_ID`, `Specification-Vendor: Paper Team`, lệnh `/paper`, `paper-plugin.yml`, khóa NBT `Paper.*`, cờ `-DPaper.*`), phải giữ nguyên theo đúng kiến trúc tại `README.md:7`.
  4. Quyết định **không tạo nhánh sửa mã và không tạo bất kỳ commit sửa mã nào (`0` commits)** là chính xác tuyệt đối theo Ràng buộc chung của `ROADMAP.md`. Khi tổng hợp câu trả lời cuối cho người dùng (`S19`), chỉ cần áp dụng các số dòng đã chuẩn hóa ở Bảng 3.2 để mọi trích dẫn `file:line` chính xác 100% tới từng dòng.
