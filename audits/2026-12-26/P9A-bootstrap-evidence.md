# Báo cáo Bằng chứng Khởi động Baseline (Giai đoạn 9-A — Prompt 9)

- **Agent thực hiện:** `S9` (`P9A-bootstrap-evidence` trong chuỗi `S9 -> S10 -> S16 -> S11 -> S12 -> S19`)
- **Nhánh thực thi:** `agent/p9-evidence`
- **Commit baseline mã nguồn (`main`):** `b654e3cf0867d4ef3fda698d7c6108f90061ef1e` (không sửa bất kỳ dòng nào của `tools-sv/BrandOutput.java`, `paper-server/patches/**`, hay nguồn Java/build)
- **Commit chạy thu thập bằng chứng trên GitHub Actions:** `53d92a9752c9ebf9c7a01c1522603caa466b2ffe` (chỉ thêm `.github/workflows/bootstrap-evidence.yml` và `tools-sv/bootstrap_evidence.py`)
- **GitHub Actions Run:** [`51850721623`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51850721623) (Job `160302692514` trên `ubuntu-latest`, Temurin JDK `21.0.13.1+2-LTS`, Python `3.12`, trạng thái: **`success`**)
- **Artifact đã tải & kiểm chứng:** `bootstrap-evidence-53d92a9752c9ebf9c7a01c1522603caa466b2ffe`
- **JAR được kiểm thử:** `UlyxSpigot-0.1.0.jar` (`58,641,957` bytes) — SHA-256: `ecaf1a0378bd347b4b84eb10dfe8d5be6a4391ac6b4d0397f1ef37f2a4bdeb87`
- **Phiên bản kỳ vọng (`VERSION`):** `0.1.0` — Dòng cuối `A-version.txt`: **`0.1.0` (`PASS`)**

---

## 1. Đối chiếu Cơ chế Branding Hiện tại trong Mã nguồn (Đọc trước khi Kết luận)

| Thành phần | Tệp & Dòng | Cơ chế hiện tại trên Baseline `b654e3c` |
| --- | --- | --- |
| Đóng gói Paperclip outer JAR | `tools-sv/package.py:10-26`, `source-build.py:88-93` | Ghi `META-INF/versions.list` trỏ tới `1.21.11/ulyx-1.21.11-133.jar`, nhúng trực tiếp server JAR đã patch vào `META-INF/versions/1.21.11/ulyx-1.21.11-133.jar`, thay `paper-api` bằng `work/new-api.jar`, bỏ dòng patch `versions\t` khỏi `META-INF/patches.list` (chỉ giữ patch thư viện `jopt-simple`). |
| Ghi đè Manifest & chuỗi hiển thị bytecode | `tools-sv/BrandOutput.java:10-84` | Đặt `Brand-Id: ulyxspigot:ulyxspigot`, `Brand-Name: UlyxSpigot`, `Implementation-Title: UlyxSpigot`, `Implementation-Version: 0.1.0`, `Specification-Title: UlyxSpigot` trong `META-INF/MANIFEST.MF` bên trong server JAR; dùng ASM `ClassVisitor` viết lại hằng chuỗi `LDC` và công thức nối chuỗi `StringConcatFactory` trên 3 lớp API (`TimingHandler`, `EventExecutor`, `JavaPlugin`) và 20 lớp server (`PaperHooks`, `ServerConnectionListener`, `MinecraftServer`, `MinecraftServerGui`, `Commands`, `MCUtil`, `SparksFly`, `WatchdogThread`, `SpigotConfig`, `Main$1`, `CraftScheduler`, `DamageSource`, `PaperCommand`, `PaperPluginsCommand`, `ReloadCommand`, `Configurations`, `PaperConfigurations`, `PluginRemapper`, `PluginInitializerManager`, `LegacyPluginLoadingStrategy`). Chủ đích không đổi tên package, API key, command, NBT, plugin format hay property (`BrandOutput.java:6-7`). |
| Định danh `ServerBuildInfo` | `paper-server/patches/sources/io/papermc/paper/ServerBuildInfoImpl.java.patch:1-27` | Fallback `Brand-Id` = `ulyxspigot:ulyxspigot`, `Brand-Name` = `UlyxSpigot`; `isBrandCompatible(brandId)` trả `true` cho cả `this.brandId` và `BRAND_PAPER_ID` để tương thích plugin kiểm tra Paper; `asString(...)` trả về `Implementation-Version` (`0.1.0`). |
| Brand mod name (Server List Ping & F3) và debug flag | `paper-server/patches/sources/net/minecraft/server/MinecraftServer.java.patch:101-114`, `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java:45, 466, 751-754` | `MinecraftServer.getServerModName()` gọi `UlyxConfig.getServerBrandNameDisplay()`, mặc định `"UlyxSpigot"` (đọc khóa `server-brand-name-display` trong `ulyxspigot/ulyxspigot.yml`). `MinecraftServer.isDebugging()` trả `!UlyxConfig.isPerformanceDisableServerDebug() && LOGGER.isDebugEnabled()`. |
| Lệnh `/version` & thông báo cập nhật | `paper-server/src/main/java/com/destroystokyo/paper/PaperVersionFetcher.java:7-19` | Giữ nguyên tên lớp entrypoint `com.destroystokyo.paper.PaperVersionFetcher` cho upstream reflection/hook, nhưng logger mang tên `"UlyxSpigot"`, trả `UlyxSpigot updates: https://github.com/HardestCockEver/UlyxSpigot` và startup log `Check for UlyxSpigot updates at https://github.com/HardestCockEver/UlyxSpigot`. |
| Hợp đồng tương thích tài liệu hoá | `README.md:5-8` | Khẳng định rõ: bootstrap, Bukkit version, `--version` và `/version` báo phiên bản fork (`0.1.0`), trong khi upstream build metadata, compatibility identifiers, plugin namespaces và saved data keys được giữ nguyên có chủ đích. |

---

## 2. Tổng hợp Tệp Bằng chứng Thu thập Thực tế trên GitHub Actions (A–E)

Mỗi kịch bản A–E được chạy độc lập trong một `tempfile.TemporaryDirectory()` sạch hoàn toàn với lệnh:
`java --add-modules jdk.incubator.vector -Xmx1024m -Dulyxspigot.metrics.test=true -jar <abs_jar> --nogui [...]`

| Tệp bằng chứng | Kích thước (bytes) | Tổng số dòng | Đưa vào quét `paper-hits.tsv` | Số hit `paper` (`re.I`) | Số hit `\bPaper\b` | Số hit `\bPaper\b` trong `message_part` |
| --- | ---: | ---: | :---: | ---: | ---: | ---: |
| `A-version.txt` | 146 | 5 | Có | **0** | **0** | **0** |
| `B-help.txt` | 4,880 | 64 | Có | **3** | **0** | **0** |
| `C-first-start.log` | 883 | 13 | Có | **0** | **0** | **0** |
| `C-latest.log` | 789 | 8 | Có | **0** | **0** | **0** |
| `D-console.log` | 7,887 | 103 | Có | **1** | **0** | **0** |
| `D-latest.log` | 9,223 | 98 | Có | **1** | **0** | **0** |
| `D-version-cmd.txt` | 230 | 3 | Có | **0** | **0** | **0** |
| `D-status-ping.json` | 124 | 1 | Có | **0** | **0** | **0** |
| `E-bind-fail.log` | 5,055 | 64 | Có | **1** | **0** | **0** |
| `D-spigot.yml` | 4,911 | 182 | Không (snapshot config) | — | — | — |
| `D-paper-global.yml` | 4,505 | 148 | Không (snapshot config) | — | — | — |
| `D-paper-world-defaults.yml` | 8,570 | 320 | Không (snapshot config) | — | — | — |
| `D-ulyxspigot.yml` | 22,760 | 557 | Không (snapshot config) | — | — | — |
| **Tổng cộng (9 tệp output A–E)** | **29,217** | **359** | **9 tệp** | **6** | **0** | **0** |

---

## 3. Trích dẫn Nguyên văn Từng Kịch bản A–E

### Kịch bản A — `java ... -jar UlyxSpigot-0.1.0.jar --nogui --version` (`A-version.txt:1-5`)
```text
WARNING: Using incubator modules: jdk.incubator.vector
Downloading mojang_1.21.11.jar
Applying patches
Starting org.bukkit.craftbukkit.Main
0.1.0
```
- **Nhận xét:** Giai đoạn Paperclip outer bootstrap (`Downloading mojang_1.21.11.jar` -> `Applying patches` -> `Starting org.bukkit.craftbukkit.Main`) và dòng kết quả `0.1.0` hoàn toàn **không chứa** bất kỳ chữ `Paper` hay `paper` nào.

### Kịch bản B — `java ... -jar UlyxSpigot-0.1.0.jar --nogui --help` (`B-help.txt:48-53`)
```text
--paper, --paper-settings <File: Yml    File for UlyxSpigot settings (default:
  file>                                   paper.yml)                          
--paper-dir, --paper-settings-          Directory for UlyxSpigot settings     
  directory <File: Config directory>      (default: config)                   
```
- **Nhận xét:** Phần mô tả hiển thị cho người dùng đã được `BrandOutput.java` (`org/bukkit/craftbukkit/Main$1`) đổi thành `File for UlyxSpigot settings` và `Directory for UlyxSpigot settings`. Chỉ còn tên cờ CLI tương thích `--paper`, `--paper-settings`, `--paper-dir`, `--paper-settings-directory` và tên tệp legacy mặc định `paper.yml` viết thường.

### Kịch bản C — Khởi động lần đầu KHÔNG có `eula.txt` (`C-first-start.log:1-13` & `C-latest.log:1-8`)
`C-first-start.log:1-13`:
```text
WARNING: Using incubator modules: jdk.incubator.vector
Downloading mojang_1.21.11.jar
Applying patches
Starting org.bukkit.craftbukkit.Main
2026-12-25T21:30:45.428594318Z ServerMain WARN Advanced terminal features are not available in this environment
[21:30:45 INFO]: [bootstrap] Running Java 21 (OpenJDK 64-Bit Server VM 21.0.13.1+2-LTS; Eclipse Adoptium Temurin-21.0.13.1+2) on Linux 7.0.0-1024-azure (amd64)
[21:30:45 INFO]: [bootstrap] Loading UlyxSpigot 0.1.0 for Minecraft 1.21.11
[21:30:46 INFO]: [PluginInitializerManager] Initializing plugins...
[21:30:46 INFO]: [PluginInitializerManager] Initialized 0 plugins
[21:30:46 INFO]: [ReobfServer] Remapping server...
[21:30:52 INFO]: [ReobfServer] Done remapping server in 5685ms.
[21:30:52 WARN]: Failed to load eula.txt
[21:30:52 INFO]: You need to agree to the EULA in order to run the server. Go to eula.txt for more info.
```
`C-latest.log:5-6` (tên luồng remapper):
```text
[21:30:46] [UlyxSpigot Plugin Remapper Thread - 1/INFO]: [ReobfServer] Remapping server...
[21:30:52] [UlyxSpigot Plugin Remapper Thread - 1/INFO]: [ReobfServer] Done remapping server in 5685ms.
```
- **Nhận xét:** Toàn bộ 13 dòng stdout/stderr của lần chạy đầu chưa có EULA và 8 dòng `logs/latest.log` có **0 hit** `paper` (kể cả không phân biệt hoa thường). Logger `[bootstrap]` in rõ `Loading UlyxSpigot 0.1.0 for Minecraft 1.21.11`, và thread remapper cũng mang tên `UlyxSpigot Plugin Remapper Thread - 1`.

### Kịch bản D — Khởi động đầy đủ tới `Done (`, khối First-Start, lệnh `version`, và TCP Server List Ping

1. **Các dòng branding khởi động & khối thông báo First-Start (`D-console.log:6-65`):**
   ```text
   [21:30:59 INFO]: [bootstrap] Running Java 21 (OpenJDK 64-Bit Server VM 21.0.13.1+2-LTS; Eclipse Adoptium Temurin-21.0.13.1+2) on Linux 7.0.0-1024-azure (amd64)
   [21:30:59 INFO]: [bootstrap] Loading UlyxSpigot 0.1.0 for Minecraft 1.21.11
   ...
   [21:31:06 INFO]: Found new data pack file/bukkit, loading it automatically
   [21:31:06 INFO]: Found new data pack paper, loading it automatically
   ...
   [21:31:07 INFO]: This server is running UlyxSpigot version 0.1.0 (Implementing API version 1.21.11-R0.1-SNAPSHOT)
   [21:31:07 INFO]: [UlyxSpigot] Async data-saving enabled with 1 thread(s)
   [21:31:07 INFO]: Max SIMD vector size on this system is 512 bits (int)
   [21:31:07 INFO]: [Pufferfish] SIMD operations detected as functional. Map rendering SIMD path is enabled.
   [21:31:08 INFO]: [spark] This server bundles the spark profiler. For more information please visit https://spark.lucko.me/docs
   ...
   [21:31:08 INFO]: [MoonriseCommon] UlyxSpigot is using 1 worker threads, 1 I/O threads
   ...
   [21:31:08 INFO]: UlyxSpigot: Using libdeflate (Linux x86_64) compression from Velocity.
   [21:31:08 INFO]: UlyxSpigot: Using OpenSSL 3.x.x (Linux x86_64) cipher from Velocity.
   ...
   [21:31:11 INFO]: Done (12.579s)! For help, type "help"
   [21:31:11 INFO]: *************************************************************************************
   [21:31:11 INFO]: This is the first time you're starting this server.
   [21:31:11 INFO]: It's recommended you read our 'Getting Started' documentation for guidance.
   [21:31:11 INFO]: View this and more helpful information here: https://github.com/HardestCockEver/UlyxSpigot#run-and-tune
   [21:31:11 INFO]: *************************************************************************************
   [21:31:11 INFO]: [UlyxSpigot] Check for UlyxSpigot updates at https://github.com/HardestCockEver/UlyxSpigot
   ```
   (Trong `D-latest.log:60`, thread kiểm tra cập nhật cũng mang tên `[UlyxSpigot Async Task Handler Thread - 1/INFO]`).

2. **Output lệnh `version` trong console server (`D-version-cmd.txt:1-3`):**
   ```text
   [21:31:13 INFO]: Checking version, please wait...
   [21:31:13 INFO]: This server is running UlyxSpigot version 0.1.0 (Implementing API version 1.21.11-R0.1-SNAPSHOT)
   UlyxSpigot updates: https://github.com/HardestCockEver/UlyxSpigot
   ```

3. **JSON nguyên văn từ gói tin TCP Minecraft Server List Ping (`D-status-ping.json:1` trên cổng `48811`):**
   ```json
   {"description":"A Minecraft Server","players":{"max":20,"online":0},"version":{"name":"UlyxSpigot 1.21.11","protocol":774}}
   ```

### Kịch bản E — Thông điệp lỗi khởi động `FAILED TO BIND TO PORT` (`E-bind-fail.log:33-45`)
```text
[21:31:28 INFO]: Starting Minecraft server on 127.0.0.1:50711
[21:31:28 INFO]: UlyxSpigot: Using libdeflate (Linux x86_64) compression from Velocity.
[21:31:28 INFO]: UlyxSpigot: Using OpenSSL 3.x.x (Linux x86_64) cipher from Velocity.
[21:31:28 WARN]: **** FAILED TO BIND TO PORT!
[21:31:28 WARN]: The exception was: io.netty.channel.unix.Errors$NativeIoException: bind(..) failed with error(-98): Address already in use
[21:31:28 WARN]: Perhaps a server is already running on that port?
[21:31:28 ERROR]: Encountered an unexpected exception
java.lang.IllegalStateException: Failed to bind to port
	at net.minecraft.server.dedicated.DedicatedServer.initServer(DedicatedServer.java:330) ~[ulyx-1.21.11-133.jar:0.1.0]
	at net.minecraft.server.MinecraftServer.runServer(MinecraftServer.java:1251) ~[ulyx-1.21.11-133.jar:0.1.0]
	at net.minecraft.server.MinecraftServer.lambda$spin$2(MinecraftServer.java:495) ~[ulyx-1.21.11-133.jar:0.1.0]
	at java.base/java.lang.Thread.run(Thread.java:1583) ~[?:?]
```
- **Nhận xét:** Ngay cả nhãn JAR trong stacktrace lỗi khởi động cũng hiển thị `~[ulyx-1.21.11-133.jar:0.1.0]`. Không có chữ `"Paper"` nào xuất hiện trong khối lỗi bind port hay stacktrace.

---

## 4. Bảng Toàn bộ 6 Vị trí Khớp `paper` (Không phân biệt hoa thường) từ `paper-hits.tsv`

Trên toàn bộ 359 dòng của 9 tệp output người dùng nhìn thấy (`A-version.txt`, `B-help.txt`, `C-first-start.log`, `C-latest.log`, `D-console.log`, `D-latest.log`, `D-version-cmd.txt`, `D-status-ping.json`, `E-bind-fail.log`), **không có bất kỳ dòng nào chứa từ độc lập viết hoa `Paper` (`\bPaper\b` = 0)**. Chỉ có đúng **6 dòng** khớp chuỗi chữ thường `paper`:

| # | Tệp & Dòng | `\bPaper\b` | `logger_or_thread_part` | `message_part` / Trích dẫn nguyên văn | Phân loại sơ bộ cho chuỗi kiểm chứng Prompt 9 |
| ---: | --- | :---: | --- | --- | --- |
| 1 | `B-help.txt:49` | `false` | *(trống — CLI stdout)* | `--paper, --paper-settings <File: Yml    File for UlyxSpigot settings (default:` | **Loại (2) — Giữ nguyên có chủ đích:** Tên cờ dòng lệnh joptsimple (`org.bukkit.craftbukkit.Main$1`) phục vụ tương thích script khởi động hệ sinh thái Paper; văn bản mô tả hiển thị cạnh đó đã là `File for UlyxSpigot settings`. |
| 2 | `B-help.txt:50` | `false` | *(trống — CLI stdout)* | `  file>                                   paper.yml)` | **Loại (2) — Giữ nguyên có chủ đích:** Giá trị tên tệp cấu hình legacy mặc định (`paper.yml`) của cờ `--paper-settings` dùng cho di trú cấu hình cũ. |
| 3 | `B-help.txt:51` | `false` | *(trống — CLI stdout)* | `--paper-dir, --paper-settings-          Directory for UlyxSpigot settings` | **Loại (2) — Giữ nguyên có chủ đích:** Tên cờ dòng lệnh tương thích `--paper-dir` / `--paper-settings-directory`; văn bản mô tả đã là `Directory for UlyxSpigot settings`. |
| 4 | `D-console.log:13` | `false` | `[21:31:06 INFO]` | `Found new data pack paper, loading it automatically` | **Loại (2) — Giữ nguyên có chủ đích:** Định danh built-in datapack `"paper"` do Vanilla `PackRepository` nạp và lưu vào `level.dat` (`DataPacks.Enabled`). Đổi khóa này sẽ phá tương thích saved-data `level.dat` khi chuyển world giữa Paper và UlyxSpigot (đúng mục `saved data keys are retained` tại `README.md:7`). |
| 5 | `D-latest.log:8` | `false` | `[21:31:06] [ServerMain/INFO]` | `Found new data pack paper, loading it automatically` | **Loại (2) — Giữ nguyên có chủ đích:** Bản ghi tương ứng trong `logs/latest.log` của cùng dòng nạp built-in datapack `"paper"` ở mục #4. |
| 6 | `E-bind-fail.log:13` | `false` | `[21:31:25 INFO]` | `Found new data pack paper, loading it automatically` | **Loại (2) — Giữ nguyên có chủ đích:** Cùng dòng nạp built-in datapack `"paper"` trước khi server mở cổng TCP ở Kịch bản E. |

*(Ghi chú thêm về các snapshot cấu hình không nằm trong tập log output: `D-ulyxspigot.yml:7` sinh mặc định `server-brand-name-display: UlyxSpigot`; `D-paper-global.yml:1` có header `# This is the global configuration file for UlyxSpigot.` nhưng giữ tên tệp `config/paper-global.yml`, `config/paper-world-defaults.yml` và URL tài liệu tham chiếu khóa cấu hình Paper ở comment đầu file theo thiết kế tương thích).*

---

## 5. Điểm Bàn giao cho Các Agent Kế tiếp (`S10 -> S16 -> S11 -> S12 -> S19`)

1. **Bằng chứng baseline giai đoạn khởi động đã đầy đủ và nguyên vẹn:** Không có bất kỳ chữ `"Paper"` viết hoa nào xuất hiện ở Paperclip bootstrap (`A-version.txt`, `C-first-start.log`), banner `[bootstrap] Loading UlyxSpigot 0.1.0 for Minecraft 1.21.11`, khối thông báo first-start, dòng `This server is running UlyxSpigot version 0.1.0`, lệnh `version` (`D-version-cmd.txt`), JSON Server List Ping (`version.name = "UlyxSpigot 1.21.11"`), hay thông báo lỗi `FAILED TO BIND TO PORT` (`E-bind-fail.log`).
2. **Hook mở sẵn cho `S16` (kiểm chứng gói `minecraft:brand` / F3 trong phiên đăng nhập thực):**
   - `tools-sv/bootstrap_evidence.py` đã tích hợp sẵn `resolve_brand_probe_hook()` và `prepare_brand_probe_deps()`: ngay khi `S16` thêm `tools-sv/brand_probe/run_probe.py` hoặc `tools-sv/brand_probe/probe.mjs` (kèm `package.json` hoặc `requirements.txt` nếu cần) và push lên nhánh `agent/p9-**` (hoặc gọi `workflow_dispatch`), Kịch bản D sẽ tự động cài dependencies trước khi mở server và gọi hook với `--port <port> --out <evidence_dir>`, tự lưu log probe vào `D-brand-probe.log` và tự quét mọi tệp `D-*.json` / `D-*.txt` / `D-*.log` mới vào `paper-hits.tsv` + `SUMMARY.md`.
