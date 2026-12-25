# Báo cáo Quét Tĩnh Bytecode & Metadata `"Paper"` Toàn JAR bằng ASM (Giai đoạn 9-B — Prompt 9)

- **Agent thực hiện:** `S10` (`P9B-brand-scan` trong chuỗi `S9 -> S10 -> S16 -> S11 -> S12 -> S19`)
- **Nhánh thực thi:** `agent/p9-evidence` (nối tiếp trực tiếp sau `S9` commit `4fb733c8f699b243d3df7b300c217f60ee27f11a`)
- **Commit công cụ quét & chạy CI:** `cdff98faa54ccb8d3c81aaecf28da5dd0f7b90c4` (chỉ thêm `tools-sv/BrandScan.java` và tích hợp vào `tools-sv/bootstrap_evidence.py`; **không** thêm vào `tools-sv/sources.txt`, **không** sửa `tools-sv/BrandOutput.java` hay bất kỳ patch/source server/API nào)
- **GitHub Actions Run:** [`51853301790`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51853301790) (Job `160310965667`, workflow `Bootstrap evidence`, `ubuntu-latest`, Temurin JDK `21`, Python `3.12`, trạng thái: **`success`**)
- **Artifact đã tải & đối chiếu:** `bootstrap-evidence-cdff98faa54ccb8d3c81aaecf28da5dd0f7b90c4` → lưu tại `scratch/p9-brandscan/`
- **JAR được quét:** `UlyxSpigot-0.1.0.jar` (`58,641,945` bytes) — SHA-256: `5481278952d4b6513849a03d799b8de8dadeacd2720f0d9d580db0c6976412ad`
- **Kiểm tra phiên bản runtime đi kèm (`A-version.txt` & `D-status-ping.json`):** Dòng cuối `--version` = **`0.1.0` (`PASS`)**, Status Ping `version.name` = **`"UlyxSpigot 1.21.11"`** (`protocol = 774`), `paper-hits.tsv` trên A–E giữ nguyên **6 hit chữ thường `paper`, `0` hit `\bPaper\b`**.

---

## 1. Phạm vi & Thiết kế Công cụ `tools-sv/BrandScan.java`

`tools-sv/BrandScan.java` sử dụng `org.objectweb.asm.*` (`ASM9`, nạp từ `smoke/libraries/org/ow2/asm/**` trên runner sau `python3 build.py`, có fallback tự trích từ `META-INF/libraries/org/ow2/asm/**` bên trong JAR) để quét tĩnh toàn bộ **3 tầng đóng gói** của `UlyxSpigot-0.1.0.jar`:

1. **`outer-paperclip` (`UlyxSpigot-0.1.0.jar`):**
   - **13 tệp metadata văn bản** dưới `META-INF/` (gồm `META-INF/MANIFEST.MF` đã giải dòng gãy 72-byte RFC-822, `META-INF/main-class`, `META-INF/versions.list`, `META-INF/libraries.list`, `META-INF/patches.list`, `META-INF/download-context`, `META-INF/license/*`, `META-INF/maven/**`).
   - **Toàn bộ 6 lớp `.class` của Paperclip** dưới `io/papermc/paperclip/**` (`Main`, `Paperclip`, `DownloadContext`, `FileEntry`, `PatchEntry`, `Util`).
2. **`inner-server` (`META-INF/versions/1.21.11/ulyx-1.21.11-133.jar`):**
   - **35 tệp metadata văn bản** dưới `META-INF/` (`META-INF/MANIFEST.MF`, 29 tệp `META-INF/services/*`, `META-INF/LICENSE`, `META-INF/licenses/bStats-LICENSE.txt`, `META-INF/MOJANGCS.SF`, `META-INF/mappings/reobf.tiny`).
   - **Toàn bộ 10,055 tệp `.class`** trong JAR server đã áp patch và chạy `BrandOutput`.
3. **`inner-api` (`META-INF/libraries/io/papermc/paper/paper-api/1.21.11-R0.1-SNAPSHOT/paper-api-1.21.11-R0.1-SNAPSHOT.jar`):**
   - **1 tệp metadata văn bản** (`META-INF/MANIFEST.MF`).
   - **Toàn bộ 2,272 tệp `.class`** trong JAR API đã áp patch và chạy `BrandOutput`.

Trên toàn bộ **12,333 lớp `.class`** và **49 tệp `META-INF/`**, `BrandScan` thu thập mọi hằng chuỗi `String` khớp `(?i)paper` từ:
- `ClassVisitor.visitField` (`ConstantValue` attribute kiểu `String`, ghi nhãn `FIELD_CONST`);
- `MethodVisitor.visitLdcInsn` (`ldc` / `ldc_w` kiểu `String`, ghi nhãn `LDC` kèm số dòng từ `LineNumberTable`);
- `MethodVisitor.visitInvokeDynamicInsn` (mọi đối số bootstrap kiểu `String` của `java/lang/invoke/StringConcatFactory`, ghi nhãn `INDY_CONCAT[i]` kèm số dòng);
- Ghi nhận thêm `sink_hint` (lệnh gọi hàm/ghi trường/return tiêu thụ hằng chuỗi ngay sau đó trong bytecode), cờ `exact_word_Paper` (`\bPaper\b`), cờ `in_brandoutput_list` (đối chiếu chính xác với **20 lớp server + 3 lớp API** trong `tools-sv/BrandOutput.java:25, 40-50`), và phân loại sơ bộ vào 6 nhóm chuẩn: `Paperclip bootstrap`, `Manifest`, `Command`, `CrashReport`, `Logger-Exception`, `Compatibility-Config-Key`.

---

## 2. Thống kê Tổng hợp từ `evidence/brand-scan.tsv` (`309` dòng kết quả)

### 2.1. Phân bố theo Tầng JAR (`Container`)

| Container | Tệp `META-INF/` đã quét | Lớp `.class` đã quét | Tổng hit `(?i)paper` | Hit `\bPaper\b` (`exact_word_Paper=true`) | Thuộc 23 lớp `BrandOutput` | Thuộc `BrandOutput` & khớp `\bPaper\b` |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `outer-paperclip` | 13 | 6 | **12** | **0** | 0 | 0 |
| `inner-server` | 35 | 10,055 | **275** | **88** | 49 | **4** |
| `inner-api` | 1 | 2,272 | **22** | **3** | 1 | **0** |
| **Tổng cộng** | **49** | **12,333** | **309** | **91** | **50** | **4** |

### 2.2. Phân bố theo 6 Nhóm Phân loại Sơ bộ (`Category`)

| Category | Tổng hit `(?i)paper` | Hit `\bPaper\b` (`exact_word_Paper=true`) | Thuộc 23 lớp `BrandOutput` | Thuộc `BrandOutput` & khớp `\bPaper\b` | Bản chất chính |
| --- | ---: | ---: | ---: | ---: | --- |
| `Paperclip bootstrap` | **10** | **0** | 0 | 0 | 7 dòng tọa độ Maven `META-INF/libraries.list` + 3 hằng `io.papermc.paperclip.*` / `Paperclip` / `paperclip.patchonly`. |
| `Manifest` | **3** | **1** | 0 | 0 | `Main-Class: io.papermc.paperclip.Main`, đường dẫn `paperclip-LICENSE.txt`, và `Specification-Vendor: Paper Team` trong manifest server. |
| `Command` | **29** | **2** | 9 | 0 | Namespace đăng ký lệnh `"Paper"` (`SimpleCommandMap.register` -> prefix `paper:`), lệnh `/paper ...`, quyền `bukkit.command.paper.*`, cờ CLI `--paper*`. |
| `CrashReport` | **2** | **0** | 2 | 0 | 2 dòng chữ in hoa `--- DO NOT REPORT THIS TO PAPER - THIS IS NOT A BUG OR A CRASH ---` trong `WatchdogThread`. |
| `Logger-Exception` | **53** | **10** | 12 | 2 | Gồm 2 `FIELD_CONST` không dùng lúc chạy, 2 khóa NBT `"Paper"` của player, 1 `System.setProperty("library.jansi.version", "Paper")`, 1 `BRAND_PAPER_NAME` không tham chiếu, 2 chuỗi telemetry ngầm `PaperMetrics`, 2 URL `Timings` deprecation, và các chuỗi chữ thường/URL tài liệu/tên class nội bộ. |
| `Compatibility-Config-Key` | **212** | **78** | 27 | 2 | 64 lượt đọc/ghi 25 khóa NBT `Paper.*`, 14 cờ JVM `-DPaper.*`, 29 tệp `META-INF/services/*`, tên tệp `paper*.yml` / `paper-plugin.yml`, `BRAND_PAPER_ID` (`papermc:paper`), datapack `"paper"`, vật phẩm Vanilla `Items.PAPER` / `Material.PAPER`. |
| **Tổng cộng** | **309** | **91** | **50** | **4** | **100% các hit đều được giải trình bên dưới** |

### 2.3. Đối chiếu Trạng thái `META-INF/MANIFEST.MF` ở Cả 3 Tầng JAR

| Tầng JAR | Nội dung các thuộc tính Manifest chính thực tế trong JAR phát hành | Hit `\bPaper\b` |
| --- | --- | :---: |
| `outer-paperclip` (`UlyxSpigot-0.1.0.jar`) | `Main-Class: io.papermc.paperclip.Main` | **0** |
| `inner-server` (`ulyx-1.21.11-133.jar`) | `Main-Class: org.bukkit.craftbukkit.Main`, `Brand-Id: ulyxspigot:ulyxspigot`, `Brand-Name: UlyxSpigot`, `Implementation-Title: UlyxSpigot`, `Implementation-Version: 0.1.0`, `Implementation-Vendor: 2026-12-12 20:22:53 +0100`, `Specification-Title: UlyxSpigot`, `Specification-Version: 1.21.11-R0.1-SNAPSHOT`, `Specification-Vendor: Paper Team` | **1** (`Specification-Vendor: Paper Team`) |
| `inner-api` (`paper-api-1.21.11-R0.1-SNAPSHOT.jar`) | Chỉ gồm `Manifest-Version: 1.0` (không có chuỗi `paper`/`Paper`) | **0** |

---

## 3. Phân tích Chuyên sâu Các Lớp Trọng tâm Theo Yêu cầu Prompt 9

| Lớp / Nhóm lớp kiểm tra | Trong `BrandOutput`? | Tổng hit `(?i)paper` | Hit `\bPaper\b` | Kết quả kiểm chứng Bytecode (`BrandScan` + `javap -c -l -p`) |
| --- | :---: | ---: | ---: | --- |
| `io/papermc/paperclip/*` (6 lớp JAR ngoài) | Không | **3** | **0** | **Không có bất kỳ chữ `"Paper"` độc lập nào.** Chỉ có: (1) `Main.java:24` `Class.forName("io.papermc.paperclip.Paperclip")`; (2) `Paperclip.java:24` `"Paperclip may not run in a directory containing '!'. Please rename the affected folder."` (tên công cụ launcher `Paperclip`, chỉ in ra `System.err` khi đường dẫn thư mục chứa dấu `!`); (3) `Paperclip.java:75` `Boolean.getBoolean("paperclip.patchonly")`. Thông báo thiếu Java < 17 ở `Main.java:18` in `"Minecraft 1.19 requires running the server with Java 17 or above..."` (không có `Paper`). |
| `io/papermc/paper/PaperBootstrap` | Không | **0** | **0** | **0 hit.** Dòng log `[bootstrap] Loading %s %s for Minecraft %s` (`PaperBootstrap.java:105`) lấy trực tiếp `ServerBuildInfo.buildInfo().brandName()` = `"UlyxSpigot"`. |
| `org/bukkit/craftbukkit/Main` & `Main$1` | `Main`: Không; `Main$1`: **Có** | `Main`: **4**; `Main$1`: **5** | `Main`: **2**; `Main$1`: **0** | Trong `Main$1`, mô tả `--help` đã được `BrandOutput` đổi sang `"UlyxSpigot"`, chỉ còn 5 tên cờ CLI/file tương thích (`paper`, `paper-settings`, `paper-dir`, `paper-settings-directory`, `paper.yml`). Trong `Main`: (1) dòng `175` `Boolean.getBoolean("Paper.IgnoreJavaVersion")` (cờ JVM); (2) dòng `201` (offset `269-273`) gọi `System.setProperty("library.jansi.version", "Paper")` — **chỉ gán thuộc tính nội bộ cho Jansi/JLine, không in ra console/log**; (3) dòng `20` tên lớp `io.papermc.paper.log.CustomLogManager`; (4) dòng `181` cảnh báo EA/non-GA JVM trỏ tới URL `https://docs.papermc.io/paper/faq#unsupported-java-detected-what-do-i-do` (`\bPaper\b = false`). |
| `com/destroystokyo/paper/PaperVersionFetcher` | Không (source fork riêng) | **0** | **0** | **0 hit.** Mã nguồn fork (`paper-server/src/main/java/com/destroystokyo/paper/PaperVersionFetcher.java`) dùng logger `"UlyxSpigot"` và trả `"UlyxSpigot updates: https://github.com/HardestCockEver/UlyxSpigot"`. |
| `org/bukkit/craftbukkit/CraftServer` | Không (patched) | **0** | **0** | **0 hit** (kể cả chữ thường). `serverName` lấy từ `ServerBuildInfo.buildInfo().brandName()` (`"UlyxSpigot"`). |
| `net/minecraft/server/MinecraftServer` | **Có** (+ patched) | **1** | **0** | **0 hit `\bPaper\b`.** Mọi chuỗi hiển thị (first-start, `"This server is running..."`, tên thread) đã được `BrandOutput` đổi thành `"UlyxSpigot"`; `getServerModName()` đã patch sang `UlyxConfig.getServerBrandNameDisplay()` (`"UlyxSpigot"`). Hit chữ thường duy nhất ở dòng `1276` là `System.getProperty("paper.disableStartupVersionCheck")`. |
| `net/minecraft/server/dedicated/DedicatedServer` | Không (patched) | **1** | **0** | **0 hit `\bPaper\b`.** Hit chữ thường duy nhất ở dòng `338` là hằng URL `"https://docs.papermc.io/velocity/security"` (chỉ in kèm cảnh báo `SERVER IS RUNNING IN OFFLINE/INSECURE MODE!` khi bật proxy Velocity). |
| `net/minecraft/CrashReport` & `org/bukkit/craftbukkit/CraftCrashReport` | Không | **0** | **0** | **0 hit.** `CraftCrashReport` ghép động `Bukkit.getName()` + `Bukkit.getVersion()` → `"Running: UlyxSpigot version 0.1.0 (MC: 1.21.11) (Implementing API version 1.21.11-R0.1-SNAPSHOT)"`. |
| `ca/spottedleaf/moonrise/paper/PaperHooks` | **Có** | **0** | **0** | **0 hit.** `BrandOutput.java:10` đã viết lại hằng `"Paper"` thành `"UlyxSpigot"`, nên `[MoonriseCommon]` in `"UlyxSpigot is using ... worker threads"`. |
| `io/papermc/paper/ServerBuildInfoImpl` | Không (patched) | **1** | **1** | Chỉ còn `FIELD_CONST` `BRAND_PAPER_NAME = "Paper"` không còn lệnh `LDC` nào tham chiếu sau khi `ServerBuildInfoImpl.java.patch` đổi fallback sang `"UlyxSpigot"`. |
| `io/papermc/paper/command/PaperCommand`, `PaperCommands`, `subcommands/*` | `PaperCommand`, `PaperPluginsCommand`, `ReloadCommand`: **Có**; còn lại: Không | **24** | **2** | `PaperCommand` đã được `BrandOutput` đổi mô tả sang `"UlyxSpigot related commands"`, chỉ giữ tên lệnh `/paper` và quyền `bukkit.command.paper.*`. Hai hit `\bPaper\b` nằm ở `PaperCommands.java:29, 42` truyền `fallbackPrefix = "Paper"` vào `SimpleCommandMap.register` / `registerWithFlagsInternal` (Bukkit hạ chữ thường thành command namespace `paper:` như `/paper:paper`, `/paper:mspt`). Các lớp `subcommands/*` (`ChunkDebugCommand`, `EntityCommand`, `MobcapsCommand`, `DumpListenersCommand`) chỉ chứa hướng dẫn cú pháp chữ thường `/paper ...`. |

---

## 4. Giải trình Đầy đủ 100% Toàn bộ 91 Hit `\bPaper\b` (`exact_word_Paper = true`)

### 4.1. Bảng Chi tiết Toàn bộ 13 Hit `\bPaper\b` Ngoài Nhóm Khóa `Paper.<key>`

Trong 91 hit `\bPaper\b`, chỉ có **13 hit** không mang dạng khóa có dấu chấm `Paper.<key>`:

| # | Container | Category | `in_brandoutput` | Lớp / Tệp :: Thành phần @ Dòng (`source_kind`) | `sink_hint` | Chuỗi nguyên văn (`literal`) | Bản chất thực tế lúc chạy & Lưu ý cho S11 |
| ---: | --- | --- | :---: | --- | --- | --- | --- |
| 1 | `inner-server` | `Manifest` | `false` | `META-INF/MANIFEST.MF` :: `Specification-Vendor` @ `8` (`META_INF`) | `-` | `Specification-Vendor: Paper Team` | Metadata đặc tả API chuẩn trong Manifest JAR server (`Brand-Name`, `Implementation-Title`, `Specification-Title` đều đã là `UlyxSpigot`); không in ra bất kỳ log/lệnh khởi động nào, thuộc diện giữ metadata upstream (`README.md:7`). |
| 2 | `inner-server` | `Logger-Exception` | `false` | `com/destroystokyo/paper/Metrics$PaperMetrics` :: `startMetrics()V` @ `596` (`LDC`) | `com/destroystokyo/paper/Metrics.<init>` | `Paper` | Tên dịch vụ truyền cho bStats legacy của upstream Paper (`DedicatedServer.initServer` gọi `PaperMetrics.startMetrics()`). Chạy ngầm qua HTTPS (khi `plugins/bStats/config.yml` bật), **không in ra console/log khởi động**. |
| 3 | `inner-server` | `Logger-Exception` | `false` | `com/destroystokyo/paper/Metrics$PaperMetrics` :: `startMetrics()V` @ `610` (`LDC`) | `astore` | `git-Paper-%s-%s` | Chuỗi định dạng biểu đồ `paper_version` trong `PaperMetrics` gửi ngầm lên bStats upstream, **không hiển thị cho người dùng**. |
| 4 | `inner-server` | `Logger-Exception` | `false` | `io/papermc/paper/ServerBuildInfoImpl` :: `BRAND_PAPER_NAME:Ljava/lang/String;` @ `-` (`FIELD_CONST`) | `-` | `Paper` | Thuộc tính `ConstantValue` tĩnh chết (`private static final`), không còn bất kỳ phương thức nào nạp `LDC` sau khi `ServerBuildInfoImpl.java.patch` thay bằng `"UlyxSpigot"`. **Không bao giờ phát ra lúc chạy.** |
| 5 | `inner-server` | `Command` | `false` | `io/papermc/paper/command/PaperCommands` :: `registerInternalCommand(...)V` @ `42` (`LDC`) | `...brigadier/PaperCommands.registerWithFlagsInternal` | `Paper` | Tiền tố namespace đăng ký lệnh Brigadier nội bộ (chuyển thành namespace `paper:<cmd>`). Giữ để tương thích plugin/quyền/alias lệnh `/paper:...`. |
| 6 | `inner-server` | `Command` | `false` | `io/papermc/paper/command/PaperCommands` :: `lambda$registerCommands$0(...)V` @ `29` (`LDC`) | `org/bukkit/command/SimpleCommandMap.register` | `Paper` | `fallbackPrefix` của `CommandMap.register(s, "Paper", command)` (Bukkit tự `.toLowerCase()` thành tiền tố lệnh `paper:`). **Không hiển thị ở bootstrap.** |
| 7 | `inner-server` | `Logger-Exception` | **`true`** | `io/papermc/paper/configuration/PaperConfigurations` :: `WORLD_DEFAULTS_HEADER:Ljava/lang/String;` @ `-` (`FIELD_CONST`) | `-` | `This is the world defaults configuration file for Paper.\n...` | Hằng `ConstantValue` trên field `private static final` đã bị `javac` inline thành `LDC` ở dòng `212`. Bản `LDC` thực thi lúc chạy (`lambda$createWorldConfigLoaderBuilder$6` @ `212`) **đã được `BrandOutput` đổi thành `"for UlyxSpigot"`** (đã kiểm chứng trên tệp thật `D-paper-world-defaults.yml`). |
| 8 | `inner-server` | `Logger-Exception` | `false` | `org/bukkit/craftbukkit/CraftOfflinePlayer` :: `getPaperData()Lnet/minecraft/nbt/CompoundTag;` @ `254` (`LDC`) | `net/minecraft/nbt/CompoundTag.getCompound` | `Paper` | **Khóa NBT compound `"Paper"` trong `playerdata/<uuid>.dat`** lưu `firstPlayed`, `lastPlayed`, `lastKnownName`, `LastLogin`, `LastSeen`. Bắt buộc giữ nguyên để không mất dữ liệu người chơi (`README.md:7`). |
| 9 | `inner-server` | `Logger-Exception` | `false` | `org/bukkit/craftbukkit/Main` :: `main([Ljava/lang/String;)V` @ `201` (`LDC`) | `java/lang/System.setProperty` | `Paper` | Lệnh `System.setProperty("library.jansi.version", "Paper")` (bytecode offset `269-273`). Chỉ đặt biến hệ thống nội bộ cho thư viện Jansi/JLine, **không in ra màn hình khởi động**. |
| 10 | `inner-server` | `Logger-Exception` | `false` | `org/bukkit/craftbukkit/entity/CraftPlayer` :: `setExtraData(Lnet/minecraft/world/level/storage/ValueOutput;)V` @ `2078` (`LDC`) | `net/minecraft/world/level/storage/ValueOutput.child` | `Paper` | **Khóa NBT compound `"Paper"` khi ghi `playerdata/<uuid>.dat`** (cặp ghi đối ứng với mục #8). Bắt buộc giữ nguyên cho tương thích saved-data. |
| 11 | `inner-server` | `Logger-Exception` | **`true`** | `org/spigotmc/SpigotConfig` :: `HEADER:Ljava/lang/String;` @ `-` (`FIELD_CONST`) | `-` | `This is the Spigot configuration file for Paper.\n...` | Tương tự mục #7: `ConstantValue` chết trên field `private static final`; lệnh `LDC` thực sự chạy trong `SpigotConfig.init` @ `65` **đã được `BrandOutput` đổi thành `"for UlyxSpigot"`** (đã kiểm chứng trên `D-spigot.yml`). |
| 12 | `inner-api` | `Logger-Exception` | `false` | `co/aikar/timings/Timings` :: `deprecationMessage()...` @ `164` (`LDC`) | `TextComponent$Builder.content` | `https://github.com/PaperMC/Paper/discussions/10565` | Văn bản URL thảo luận giải thích lý do khai tử Aikar Timings sang Spark (chỉ xuất hiện khi plugin/admin gọi API Timings cũ; khớp `\bPaper\b` do đường dẫn repo `/Paper/`). |
| 13 | `inner-api` | `Logger-Exception` | `false` | `co/aikar/timings/Timings` :: `deprecationMessage()...` @ `165` (`LDC`) | `ClickEvent.openUrl` | `https://github.com/PaperMC/Paper/discussions/10565` | Đích `ClickEvent.openUrl` của cùng URL thảo luận khai tử Timings ở mục #12. |

### 4.2. Bảng Tổng hợp Toàn bộ 78 Hit `\bPaper\b` Còn lại (`Compatibility-Config-Key`)

Toàn bộ **78/78 hit** `\bPaper\b` còn lại đều là khóa kỹ thuật không khoảng trắng dạng `Paper.<key>`:

1. **64 hit — 25 khóa NBT Saved-Data (`ValueInput` / `ValueOutput` / `FIELD_CONST`) cho Entity & BlockEntity** *(bắt buộc giữ nguyên theo `README.md:7` để không làm mất thuộc tính world/chunk khi chuyển đổi giữa Paper và UlyxSpigot)*:
   - `Paper.AutoExpire` (2x — `FallingBlockEntity:317,331`)
   - `Paper.CanTickOverride` (3x — `ArmorStand:173,188,189`)
   - `Paper.CookSpeedMultiplier` (2x — `AbstractFurnaceBlockEntity:170,179`)
   - `Paper.Delay`, `Paper.MinSpawnDelay`, `Paper.MaxSpawnDelay` (6x — `BaseSpawner:398,402,403,413,418,419`)
   - `Paper.DespawnInPeacefulOverride` (2x — `Mob:461,494`)
   - `Paper.ExpData` (2x — `ExperienceOrb:52,71`)
   - `Paper.FireOverride`, `Paper.FreezeLock`, `Paper.FromMobSpawner`, `Paper.FromNetherPortal`, `Paper.Origin`, `Paper.OriginWorld`, `Paper.SpawnReason` (14x — `Entity:2689..2844`)
   - `Paper.FrictionState` (6x — `LivingEntity:673,763`, `ItemEntity:401,413`, `AbstractMinecart:497,516`)
   - `Paper.GeneratedByDragonFight` (2x — `EndCrystal:84,91`)
   - `Paper.IgnoreDiscounts` (1x — `MerchantOffer:23`)
   - `Paper.ListenerRange` (4x — `CalibratedSculkSensorBlockEntity:26`, `SculkSensorBlockEntity:FIELD_CONST,46,59`)
   - `Paper.LootableData` (4x — `PaperLootableInventoryData:FIELD_CONST,172,184,202`)
   - `Paper.Range` (4x — `BeaconBlockEntity:FIELD_CONST,136,413,424`)
   - `Paper.ShouldBurnInDay` (6x — `Phantom:180,191`, `AbstractSkeleton:224,231`, `Zombie:429,444`)
   - `Paper.SpawningEntity` (2x — `Phantom:179,190`)
   - `Paper.StopCooking` (2x — `CampfireBlockEntity:179,200`)
   - `Paper.canWander` (2x — `Slime:132,140`)

2. **14 hit — 14 cờ JVM System Property `-DPaper.*` (`Boolean.getBoolean` / `Integer.getInteger` / `System.getProperty`)** *(giữ nguyên cho tương thích script khởi động hệ sinh thái Paper; 2 hit trong số này thuộc `PluginRemapper` và `ServerConnectionListener` nên có `in_brandoutput_list = true` và được `BrandOutput` bảo toàn đúng đắn vì không chứa khoảng trắng)*:
   - `Paper.DisableClassPrioritization` (`SimpleListPluginClassLoaderGroup:14`)
   - `Paper.IgnoreJavaVersion` (`org/bukkit/craftbukkit/Main:175`)
   - `Paper.PluginRemapperDebug` (`PluginRemapper:44`, `in_brandoutput_list=true`)
   - `Paper.WorkerThreadCount` (`net/minecraft/util/Util:219`)
   - `Paper.bypassHostCheck` (`ServerHandshakePacketListenerImpl:26`)
   - `Paper.debugDynamicMissingKeys` (`com/mojang/serialization/Dynamic:23`)
   - `Paper.disableFlushConsolidate` (`ServerConnectionListener:59`, `in_brandoutput_list=true`)
   - `Paper.enable-sync-chunk-writes` (`DedicatedServerProperties:110`)
   - `Paper.excessiveTELimit` (`ClientboundLevelChunkPacketData:44`)
   - `Paper.ignoreWorldDataVersion` (`SerializableChunkData:125`)
   - `Paper.maxSignLength` (`ServerGamePacketListenerImpl:423`)
   - `Paper.minPrecachedDatafixVersion` (`DataFixerBuilder:35`)
   - `Paper.parseYamlCommentsByDefault` (`FileConfigurationOptions:19` trong `inner-api`)
   - `Paper.skipServerPropertiesComments` (`net/minecraft/server/dedicated/Settings:29`)

---

## 5. Các Chuỗi Hiển thị Ngoài Khớp `\bPaper\b` (Chữ In Hoa `PAPER` hoặc Chữ Thường `paper` / `PaperMC`) Ở Nhánh Lỗi Hiếm

Ngoài 91 hit `\bPaper\b`, phép quét không phân biệt hoa thường (`(?i)paper`) phát hiện đầy đủ các thông điệp chỉ kích hoạt ở những nhánh lỗi/cảnh báo đặc biệt (không chạy trong khởi động bình thường A–E), cung cấp bằng chứng hoàn chỉnh để `S11` phân loại theo đúng 3 nhóm của Prompt 9:

1. **Chữ in hoa `PAPER` trong thông báo treo luồng / chunk quá khổ (3 vị trí — `exact_word_Paper = false` do viết hoa toàn bộ `PAPER`):**
   - `org/spigotmc/WatchdogThread.java:105` & `123` (`in_brandoutput_list = true`, `CrashReport`):
     `--- DO NOT REPORT THIS TO PAPER - THIS IS NOT A BUG OR A CRASH  - \u0001 ---` và `--- DO NOT REPORT THIS TO PAPER - THIS IS NOT A BUG OR A CRASH ---`.
     *(Lưu ý kỹ thuật cho `S11`: `WatchdogThread` nằm trong danh sách 20 lớp của `BrandOutput.java`, nên các câu `"The server has stopped responding! This is (probably) not a UlyxSpigot bug."`, `"UlyxSpigot Watchdog Thread"`, `"Server thread dump (Look for plugins here before reporting to UlyxSpigot!):"` và link GitHub Issues bên cạnh đã được đổi sang `"UlyxSpigot"`, riêng 2 dòng banner dùng chữ in hoa toàn bộ `PAPER` không khớp `text.contains("Paper")` phân biệt hoa thường của `BrandOutput.display`; dòng này chỉ phát ra khi server bị treo watchdog >10s, **không phát ra lúc bootstrap**).*
   - `net/minecraft/world/level/chunk/storage/RegionFileStorage.java:312` (`in_brandoutput_list = false`, `Logger-Exception`):
     `... Go clean it up to remove this message. /minecraft:tp \u0001 128 \u0001 - DO NOT REPORT THIS TO PAPER - You may ask for help on Discord, but do not file an issue...` (chỉ phát ra khi chunk vượt ngưỡng oversized >1 MiB trên đĩa, không phát ra lúc bootstrap).
2. **Cụm danh từ kỹ thuật chữ thường `"paper plugin"` / `"paper plugins"` & `"PaperMC Discord"` ở nhánh lỗi nạp plugin (`io/papermc/paper/plugin/**`, 7 vị trí):**
   - `PaperSimplePluginClassLoader:68` (`"The paper plugin classloader for \u0001 has thrown a zip file error."`), `BootstrapMetaDependencyTree:20` (`"Only paper plugins can have a bootstrapper!"`), `MultiRuntimePluginProviderStorage:31`, `SingularRuntimePluginProviderStorage:41`, `PaperPluginMeta$1:90` (`"\u0001 is too old for a paper plugin!"`), `LoadOrderTree:102` & `SimpleProviderStorage:74` (`"...or join the PaperMC Discord server for further help."`).
   - Tất cả chỉ kích hoạt khi nạp một plugin bị hỏng/vòng lặp dependency/sai định dạng `paper-plugin.yml`, **không kích hoạt ở bootstrap chuẩn**.
3. **URL tài liệu tham chiếu `https://docs.papermc.io/...` (9 vị trí):**
   - Nằm trong header comment cấu hình (`PaperConfigurations`, `SpigotConfig`), lỗi thiếu thư viện GUI X11 khi chạy không có `--nogui` trên JRE headless (`net/minecraft/server/Main:158`), lỗi Java EA/non-GA (`org/bukkit/craftbukkit/Main:181`), cảnh báo offline Velocity (`DedicatedServer:338`), lỗi lưu cấu hình (`Configurations:116`), và lệnh `/plugins` (`PaperPluginsCommand:65`).

---

## 6. Kết luận Giai đoạn 9-B & Điểm Bàn giao cho `S16 -> S11`

1. **Kết quả kiểm chứng tĩnh đối với câu hỏi trọng tâm về Bootstrap Branding:**
   - Trên toàn bộ **6 lớp Paperclip ngoài (`io/papermc/paperclip/**`)**, **`io/papermc/paper/PaperBootstrap`**, **`org/bukkit/craftbukkit/Main` / `Main$1`**, **`net/minecraft/server/MinecraftServer`**, **`net/minecraft/server/dedicated/DedicatedServer`**, **`org/bukkit/craftbukkit/CraftServer`**, **`com/destroystokyo/paper/PaperVersionFetcher`**, **`ca/spottedleaf/moonrise/paper/PaperHooks`**, và **`net/minecraft/CrashReport` / `CraftCrashReport`**, **KHÔNG TỒN TẠI bất kỳ hằng chuỗi `"Paper"` hiển thị cho người dùng nào có thể phát ra ở giai đoạn bootstrap/khởi động, `--version`, `/version`, hay Server List Ping** — hoàn toàn khớp 100% với bằng chứng runtime A–E của `S9` (`\bPaper\b = 0`).
2. **Dữ liệu bàn giao sẵn sàng cho `S16` và `S11`:**
   - Mọi lần chạy workflow `Bootstrap evidence` tiếp theo (bao gồm khi `S16` thêm `tools-sv/brand_probe` kiểm chứng gói `minecraft:brand` / F3 trong phiên đăng nhập thực) đều tự động biên dịch và chạy `BrandScan.java`, xuất `evidence/brand-scan.tsv` cùng bảng tổng hợp trong `evidence/SUMMARY.md`.
   - `S11` có thể dùng trực tiếp `scratch/p9-brandscan/brand-scan.tsv` (309 dòng, đầy đủ `sink_hint`, số dòng bytecode, `exact_word_Paper`, `in_brandoutput_list`, `category`) kết hợp với `paper-hits.tsv` của `S9` và kết quả `minecraft:brand` của `S16` để lập bảng phân loại cuối cùng theo đúng yêu cầu Prompt 9.
