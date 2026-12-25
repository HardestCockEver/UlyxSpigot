# P1 — Rà soát Import, Nguồn gốc Cây mã, Clean-Build CI và Tính tái lập (Reproducibility)

- **Vai trò:** `S1` (chỉ đọc trên `d:\UlyxSpigot`, không chỉnh sửa working tree/nhánh/release)
- **Repo & Commit kiểm toán:** `HardestCockEver/UlyxSpigot` — nhánh `main`, HEAD `b654e3cf0867d4ef3fda698d7c6108f90061ef1e` (`VERSION` = `0.1.0`, nền Minecraft Java `1.21.11`, Paper build `#133` / `55000b168182ade302b22cdcd118e8d11547fb89`)
- **Ngày kiểm toán:** `2026-12-26` (UTC `2026-12-25T21:15Z`–`21:20Z`)

---

## 1. Bảng tổng hợp ba cột (Đã khớp / Chưa khớp / Cần sửa)

| Đã khớp | Chưa khớp | Cần sửa |
| --- | --- | --- |
| **Định danh phiên bản & nền Paper:** `VERSION:1` giữ cố định `0.1.0`; `README.md:3-5` và `.github/workflows/ci.yml:59-75` nhận dạng từng bản build qua Git commit (`b654e3cf0867`) mà không đổi nhãn `0.1.0`; `source-build.py:92-94` tự chạy `java -jar UlyxSpigot-0.1.0.jar --version` xác nhận dòng cuối cùng bằng `0.1.0`. | Không có sai lệch giữa tài liệu, `VERSION:1` và đầu ra `--version` trên CI. | Không cần sửa (`VERSION:1`). |
| **Cây nguồn Paper tham chiếu đầy đủ:** `paper-api` (1.938 file / 1.932 `.java`, `paper-api/build.gradle.kts:1-258`), `paper-server` (1.786 file / 1.623 `.java` + 118 patch, `paper-server/build.gradle.kts:1-374`), `paper-generator` (94 file, `paper-generator/build.gradle.kts:1-158`), `build-data` (4 file mapping/AT), `scripts/apatch.sh`, `test-plugin` (11 file) và `build.gradle.kts:1-69`, `settings.gradle.kts:1-80` đều hiện diện đúng như `PROVENANCE.md:9-15,22-23,30-32`. Năm tệp API biên dịch trực tiếp ở `source-build.py:60` (`gg/pufferfish/pufferfish/simd/*.java` và `org/bukkit/map/MapPalette.java`) đều tồn tại và biên dịch sạch. | Không có thiếu hụt ở cây `paper-api` / `paper-server` phục vụ cả đường build tùy chỉnh lẫn đối chiếu metadata. | Không cần sửa (`source-build.py:52-63`). |
| **`sv-source/` cô lập hoàn toàn khỏi build:** `sv-source/api-loader/` chứa 1.812 tệp `.java` decompile tham chiếu đúng mô tả `PROVENANCE.md:24-29` (không phải nguồn chính thức của UniverseSpigot, không mang thương hiệu đó). Quét toàn bộ repo xác nhận **0** tham chiếu tới `sv-source` trong `build.py:1-4`, `source-build.py:1-96`, `test.py:1-16`, `tools-sv/*`, `settings.gradle.kts:1-80`, `build.gradle.kts:1-69` và `.github/workflows/*.yml` (chỉ xuất hiện trong `PROVENANCE.md:24` và `ROADMAP.md:15,57,123`). | Không có rò rỉ `sv-source/` vào classpath, compiler hay JAR đầu ra. | Không cần sửa (`PROVENANCE.md:24-29`). |
| **Bản gương `fork/` đã đồng bộ cho toàn bộ 26 tệp hiện có và không vào build:** Tất cả 26 tệp đang nằm trong `fork/` (24 tệp `.java` + `fork/src/main/resources/configurations/pufferfish.yml` + `ulyxspigot.yml`, bao gồm `fork/src/main/java/org/ulyxspigot/ulyxspigot/metrics/UlyxMetrics.java`) khớp byte-for-byte (`SHA-256` giống hệt 100%) với bản chuẩn trong `paper-server/src/main/...`, đúng mô tả `PROVENANCE.md:16-21` và không được gọi ở `tools-sv/sources.txt:1-153` hay `source-build.py:52-82`. | Ba lớp tùy chỉnh mới thuộc package `org.ulyxspigot.ulyxspigot` đang biên dịch trong `tools-sv/sources.txt:34,35,37` (`AdaptiveWork.java`, `network/MetadataWindow.java`, `async/PlayerSaveBudget.java`) chưa có bản sao trong `fork/src/main/java/org/ulyxspigot/ulyxspigot/`, trong khi `OPTIMIZATIONS.md:54-58` quy định `fork/src/main/java` là bản sao đối chiếu của mã tùy chỉnh trong `paper-server/src`. (Ngoài ra 2 lớp đè package upstream `PaperVersionFetcher.java` ở `tools-sv/sources.txt:3` và `CraftAsyncScheduler.java` ở `tools-sv/sources.txt:28` cũng chỉ nằm ở `paper-server/src/main/java`). | **Đề xuất tối thiểu (tùy chọn):** Hoặc ghi rõ trong `OPTIMIZATIONS.md:54-58` rằng `fork/` chỉ đóng băng 26 tệp lịch sử từ cây cha + `UlyxMetrics`, hoặc chép bổ sung 3 tệp `AdaptiveWork.java`, `MetadataWindow.java`, `PlayerSaveBudget.java` sang `fork/` nếu muốn giữ gương đầy đủ cho `org.ulyxspigot.*`. Không ảnh hưởng build. |
| **Khớp nối `paper-server/patches/sources` với `tools-sv/paper.list`, `extra.list`, `sources.txt`:** Có đúng **118** tệp `.java.patch` trong `paper-server/patches/sources/` (và **0** tệp `.patch` lạc chỗ ngoài thư mục này, khớp `PROVENANCE.md:41-45`). Cả 118 patch đều nằm trong tập 125 lớp decompile (`tools-sv/paper.list:1-120` + `tools-sv/extra.list:1-5`), đều áp sạch với `patch -s --batch --fuzz=0` (`tools-sv/materialize.py:49`), và đều có mặt trong 124 mục `work/generated/*.java` của `tools-sv/sources.txt:1-153` (cộng 29 nguồn trực tiếp = 153 nguồn server). | Có **2 điểm lệch nhỏ về danh sách/tài liệu**: (1) `tools-sv/extra.list:1` liệt kê `net/minecraft/world/entity/ai/sensing/Sensing` khiến `tools-sv/materialize.py:32-48` vẫn giải nén và chép `work/generated/.../Sensing.java`, nhưng lớp này **không có patch** và **không có trong `tools-sv/sources.txt:1-153`** (mục giải nén thừa không biên dịch); (2) `PROVENANCE.md:45-47` chỉ nêu 2 lớp biên dịch không patch từ `paper.list` là `DebugCommand` (`tools-sv/paper.list:22`, `tools-sv/sources.txt:65`) và `BrewingStandMenu` (`tools-sv/paper.list:71`, `tools-sv/sources.txt:114`), trong khi thực tế còn **4** lớp nữa trong `paper.list` + `sources.txt` biên dịch không patch (`V1955`, `V2527`, `V4658` tại `tools-sv/paper.list:1-3` / `tools-sv/sources.txt:51-53` và `CraftItemStack` tại `tools-sv/paper.list:115` / `tools-sv/sources.txt:24`; tổng `118 + 6 = 124`). | **Đề xuất tối thiểu:** Bỏ dòng thừa `net/minecraft/world/entity/ai/sensing/Sensing` khỏi `tools-sv/extra.list:1` (giảm 1 lớp Vineflower decompile vô ích) và cập nhật câu mô tả ở `PROVENANCE.md:45-47` liệt kê đủ 6 lớp biên dịch gốc không patch (`DebugCommand`, `BrewingStandMenu`, `CraftItemStack`, `V1955`, `V2527`, `V4658`). |
| **Quy tắc `.gitignore` bảo vệ kho mã:** `.gitignore:1-20` loại bỏ `/work/` (`:1`), `/smoke/` (`:2`), mọi `*.jar` runtime/build/cache (`:3`, bao gồm `UlyxSpigot-0.1.0.jar` và `tools-sv/*.jar`), nhưng giữ lại duy nhất `gradle/wrapper/gradle-wrapper.jar` qua ngoại lệ `!gradle/wrapper/gradle-wrapper.jar` (`:4`, kiểm chứng bằng `git ls-files *.jar` chỉ trả về đúng 1 file này); đồng thời loại `*.part` (`:11`), `*.class` (`:12`), `*.log` và `/logs/` (`:13,15`), `/ulyxspigot/` và `/plugins/` (`:16-17`), cùng `/world/`, `/world_nether/`, `/world_the_end/` (`:18-20`). | Không có tệp runtime, log, world hay JAR build nào lọt vào `git ls-files`. (Lưu ý phụ: `build-info.txt` sinh bởi `.github/workflows/ci.yml:75` chưa có trong `.gitignore:1-20`, dù `build.py` cục bộ không tạo tệp này). | Không bắt buộc sửa (`.gitignore:1-20` đã đáp ứng đủ toàn bộ yêu cầu kiểm toán). |
| **Phụ thuộc hệ thống & ghim SHA-256 trên đường build (`bstats-base 3.2.1` và upstream):** Đường build trên Linux (`README.md:15`, `.github/workflows/ci.yml:22-37`) chỉ cần JDK 21 (`jdk.incubator.vector`), Python 3.10+, `curl` và GNU `patch`. Mọi đầu vào tải tự động đều kiểm tra SHA-256 nghiêm ngặt: Paperclip #133 `2b1e11c0...e5e8db1` (`source-build.py:20,28,30`), Mojang vanilla `1.21.11` `f83b8e09...5dd1726` đọc từ `META-INF/download-context` (`source-build.py:36-40`), Paper server JAR sau patch `266aa45b...e41bd3a` (`source-build.py:21,43`), và cả 5 thư viện Maven Central trong `tools-sv/materialize.py:9-15,25-30` gồm `checker-qual 3.49.5`, `annotations 26.0.2`, `jsr305 3.0.2`, `vineflower 1.11.2` và **`bstats-base 3.2.1`** (`ea9af6291004e1e7b1ae820105c48803f513ffdd0229edfd5f2402ea7e8ff9a0` tại `tools-sv/materialize.py:14`, nhúng kèm `licenses/BSTATS-LICENSE.txt` tại `source-build.py:68-80`). | (1) Khi chạy lại trên cache cục bộ đã có sẵn `smoke/cache/mojang_1.21.11.jar` nhưng thiếu `work/latest.jar`, nhánh `if not (cache/name).exists():` ở `source-build.py:37-40` không gọi lại `check(cache/name, digest)` trước khi chạy Paperclip (dù Paperclip và `check(server_file, server_hash)` ở `source-build.py:43` vẫn chặn mọi sai lệch); (2) `gradle/wrapper/gradle-wrapper.properties:1-7` chưa khai báo `distributionSha256Sum` (nhưng Gradle hoàn toàn không tham gia đường build); (3) `README.md:32-35` mô tả việc phát hành GitHub Release ngay sau câu nêu `.github/workflows/ci.yml` mà chưa gọi tên `.github/workflows/release.yml:1-110`. | Không bắt buộc sửa cho clean-build; nếu muốn chặt chẽ tuyệt đối trên cache cục bộ có thể đưa `check(cache/name, digest)` ra ngoài `if` ở `source-build.py:40` (1 dòng) và nêu rõ `.github/workflows/release.yml` tại `README.md:33`. |
| **Thực thi clean-build CI & tính tái lập bytecode (`.class` content reproducibility):** Lượt CI sạch `51849245357` trên `ubuntu-latest` từ HEAD `b654e3c` pass toàn bộ build (`ApiCheck` 0 lỗi, `Verify` 474 class với `-Xverify:all`, `--version` = `0.1.0`, 153 nguồn server + 5 nguồn API) và pass cả 11 bộ regression trong `test.py:7-9` trong `1m59s`. Đối chiếu với artifact của run `51842619742` trên cùng commit `b654e3c` chứng minh **10.055/10.055** entry `.class` + **8.593/8.593** tài nguyên trong `ulyx-1.21.11-133.jar` (và **2.272/2.272** `.class` + **197/197** tài nguyên trong `paper-api-*.jar`) trùng khớp SHA-256 tuyệt đối (`content_diffs = 0`). | Hash SHA-256 của JAR bao ngoài `UlyxSpigot-0.1.0.jar` và 2 JAR con bên trong khác nhau giữa 2 lần build trên cùng commit (`a8950ad8...` vs `64137a29...`) vì `source-build.py:14-15,82` và `tools-sv/package.py:24-26` dùng `ZipFile.writestr(name, data)` / `ZipFile.write(f, n)` đóng dấu `ZipInfo.date_time` theo đồng hồ hệ thống lúc build; ngoài ra `source-build.py:12` duyệt `root.rglob('*')` chưa `sorted(...)`. | **Đề xuất tối thiểu (nếu muốn reproducible JAR byte-for-byte):** Cố định `ZipInfo.date_time = (2026, 1, 1, 0, 0, 0)` (hoặc theo `SOURCE_DATE_EPOCH`) và `sorted(root.rglob('*'))` tại `source-build.py:12-15,81-82` cùng `tools-sv/package.py:24-26` (~12 dòng Python, không đụng mã Java). |

---

## 2. Chi tiết kiểm chứng các cây mã, bản vá và phụ thuộc

### 2.1. Thống kê cây mã trong repo (HEAD `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`)

| Đường dẫn | Tổng số file | Số file `.java` | Vai trò thực tế | Tham gia `build.py`? |
| --- | ---: | ---: | --- | --- |
| `paper-api/` | 1.938 | 1.932 | Cây nguồn Paper API + 5 file SIMD/`MapPalette` tùy chỉnh | Chỉ biên dịch 5 file tại `source-build.py:60` |
| `paper-server/` | 1.786 | 1.623 | Cây nguồn Paper Server + 29 nguồn fork trực tiếp + 118 patch + 2 file `.yml` | Chỉ biên dịch 29 file `.java`, 118 `.java.patch` và 2 file `.yml` |
| `paper-generator/` | 94 | 91 | Metadata/tham chiếu Paper generator | Không |
| `build-data/` | 4 | 0 | Mapping/AT tham chiếu của Paper (`paper.at`, `*.tiny`, `dev-imports.txt`) | Không |
| `fork/` | 26 | 24 | Bản gương đối chiếu lịch sử (24 `.java` + `ulyxspigot.yml` + `pufferfish.yml`) | Không |
| `sv-source/` | 1.812 | 1.812 | Decompile tham chiếu (`sv-source/api-loader/`), không phải nguồn chính thức | **Tuyệt đối không** (0 tham chiếu) |
| `scripts/` & `test-plugin/` | 12 | 9 | Script phụ trợ (`apatch.sh`) và plugin mẫu từ cây cha | Không |
| `tools-sv/` | 22 | 15 | Pipeline custom build, `BrandOutput`, `ApiCheck`, `Verify`, 11 regression + integration test | **Có** (trung tâm build & test) |

### 2.2. Đối chiếu chính xác `patches/sources` ↔ `paper.list` / `extra.list` ↔ `sources.txt`

- `tools-sv/paper.list:1-120`: **120** lớp.
- `tools-sv/extra.list:1-5`: **5** lớp (`Sensing`, `ServerBuildInfoImpl`, `ChunkGenerator`, `OreFeature`, `ScatteredOreFeature`).
- Hợp của hai danh sách giải nén: **125** lớp duy nhất.
- `paper-server/patches/sources/`: **118** tệp `.java.patch` (100% khớp tên 1-1 vào 125 lớp trên; không có patch mồ côi nào).
- **7 lớp** nằm trong `paper.list` + `extra.list` nhưng không có tệp `.java.patch`:
  1. `net/minecraft/server/commands/DebugCommand` (`tools-sv/paper.list:22`, `tools-sv/sources.txt:65`) — biên dịch bản giải nén gốc, đã ghi nhận ở `PROVENANCE.md:45-47`.
  2. `net/minecraft/world/inventory/BrewingStandMenu` (`tools-sv/paper.list:71`, `tools-sv/sources.txt:114`) — biên dịch bản giải nén gốc, đã ghi nhận ở `PROVENANCE.md:45-47`.
  3. `ca/spottedleaf/dataconverter/minecraft/versions/V1955` (`tools-sv/paper.list:1`, `tools-sv/sources.txt:51`) — biên dịch bản giải nén gốc, chưa ghi trong `PROVENANCE.md:45-47`.
  4. `ca/spottedleaf/dataconverter/minecraft/versions/V2527` (`tools-sv/paper.list:2`, `tools-sv/sources.txt:52`) — biên dịch bản giải nén gốc, chưa ghi trong `PROVENANCE.md:45-47`.
  5. `ca/spottedleaf/dataconverter/minecraft/versions/V4658` (`tools-sv/paper.list:3`, `tools-sv/sources.txt:53`) — biên dịch bản giải nén gốc, chưa ghi trong `PROVENANCE.md:45-47`.
  6. `org/bukkit/craftbukkit/inventory/CraftItemStack` (`tools-sv/paper.list:115`, `tools-sv/sources.txt:24`) — biên dịch bản giải nén gốc, chưa ghi trong `PROVENANCE.md:45-47`.
  7. `net/minecraft/world/entity/ai/sensing/Sensing` (`tools-sv/extra.list:1`) — chỉ giải nén sang `work/generated/`, **không có patch** và **không có trong `tools-sv/sources.txt`** (không được biên dịch).
- `tools-sv/sources.txt:1-153`: **153** tệp nguồn server = **124** tệp `work/generated/*.java` (`118` đã patch + `6` gốc ở trên) + **29** tệp trực tiếp trong `paper-server/src/main/java/` (tất cả 29 tệp đều tồn tại trên đĩa, gồm cả `UlyxMetrics.java` ở dòng `153`).

### 2.3. Bảng SHA-256 đã ghim trên toàn bộ chuỗi tải tự động

| Thành phần | Nơi ghim & kiểm chứng | Phiên bản / Nguồn | SHA-256 đã ghim |
| --- | --- | --- | --- |
| Paperclip #133 (`work/latest-clip.jar`) | `source-build.py:20,28,30` | `paper-1.21.11-133.jar` (`fill-data.papermc.io`) | `2b1e11c038d4ea44d7932c3bbd00c41b120f7e5b7824dd008fdc4dd18e5e8db1` |
| Vanilla Server (`smoke/cache/mojang_1.21.11.jar`) | `source-build.py:36-40` (từ `META-INF/download-context` của clip đã xác thực) | `mojang_1.21.11.jar` (`piston-data.mojang.com`) | `f83b8e093865806f931c7e34aae41b177d4c076335263dd124c75d6d65dd1726` |
| Patched Paper Server (`work/latest.jar`) | `source-build.py:21,43` | Đầu ra `paperclip.patchonly=true` (+ 114 thư viện `META-INF/libraries.list`) | `266aa45b40bb0d27f10d22a148f878bb0b6f3ed7789dbc1a55fb849abe41bd3a` |
| Checker Qual | `tools-sv/materialize.py:10,26,29` | `org.checkerframework:checker-qual:3.49.5` | `508c83c62c344f6f7ee28f47b88a8797d6116d043bfd1ca0576c828dd1df2880` |
| JetBrains Annotations | `tools-sv/materialize.py:11,26,29` | `org.jetbrains:annotations:26.0.2` | `2037be378980d3ba9333e97955f3b2cde392aa124d04ca73ce2eee6657199297` |
| FindBugs JSR305 | `tools-sv/materialize.py:12,26,29` | `com.google.code.findbugs:jsr305:3.0.2` | `766ad2a0783f2687962c8ad74ceecc38a28b9f72a2d085ee438b7813e928d0c7` |
| Vineflower Decompiler | `tools-sv/materialize.py:13,26,29` | `org.vineflower:vineflower:1.11.2` | `e1e2415e7f78b34960402c4beddfc88e033d7842a23ecd132a8ec2eadd54f6bf` |
| **bStats Base** | `tools-sv/materialize.py:14,26,29` & `source-build.py:68-80` | `org.bstats:bstats-base:3.2.1` (+ `licenses/BSTATS-LICENSE.txt`) | `ea9af6291004e1e7b1ae820105c48803f513ffdd0229edfd5f2402ea7e8ff9a0` |

---

## 3. Kết quả thực thi Clean-Build trên GitHub Actions

- **Lệnh kích hoạt:** `gh workflow run ci.yml --ref main --repo HardestCockEver/UlyxSpigot`
- **Workflow / Run ID:** `CI` (`ci.yml`, quyền `contents: read` — không tạo hay chạm tới GitHub Release) — Run ID **`51849245357`**, Job ID **`160297947852`**
- **URL:** https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51849245357
- **Commit:** `b654e3cf0867d4ef3fda698d7c6108f90061ef1e` (`main`)
- **Runner:** `ubuntu-latest` (Temurin JDK `21.0.13-2`, Python `3.12.16`, `curl 8.18.0`, GNU `patch 2.8`)
- **Tổng thời gian job:** `1m59s` (`2026-12-25T21:17:00Z` → `2026-12-25T21:18:59Z`), kết quả: **`success`**

### Kết quả từng bước (Step-by-step)

| # | Tên bước | Thời lượng | Trạng thái | Kết quả / Bằng chứng log thực tế |
| ---: | --- | ---: | --- | --- |
| 1 | `Set up job` | 2s | `success` | Khởi tạo runner sạch `ubuntu-latest`. |
| 2 | `Checkout` | 1s | `success` | Clone sạch `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`. |
| 3 | `Set up Java 21` | <1s | `success` | Temurin JDK `21.0.13+2` (`x64`). |
| 4 | `Set up Python` | <1s | `success` | CPython `3.12.16` (`x64`). |
| 5 | `Install build tools` | 8s | `success` | Cài/cập nhật `curl` (`8.18.0-1ubuntu2.9`) và `patch` (`2.8-2ubuntu0.26.04.2`). |
| 6 | `Build` (`python3 build.py`) | 49s | `success` | Tải & xác thực SHA-256 các input đã ghim; `Applying patches`; biên dịch API + 153 nguồn server; `ApiCheck` in 2 dòng `Missing named-class symbols: 0` (server & API); `Verify` với `-Xverify:all` in `Verified: 474`; chạy thử JAR với `--version` in `Starting org.bukkit.craftbukkit.Main` và `0.1.0`; kết thúc `Compiled 153 server sources and SIMD API`. |
| 7 | `Upload patch diagnostics on failure` | 0s | `skipped` | Không có lỗi `.rej`. |
| 8 | `Test` (`python3 test.py`) | 51s | `success` | Biên dịch và chạy độc lập cả **11** suite với `-Dulyxspigot.metrics.test=true`: `PacketRegression` (PASS Netty flush/FIFO), `ChunkRegression` (exit 0), `FilterRegression` (PASS sound/particle/bundles), `PerformanceConfigRegression` (PASS 71 performance keys), `AdaptiveRegression` (PASS behavior flags, mob caps, async tracker, cadence/AI), `PaletteTest` (PASS SIMD/scalar map caches), `async.Regression` (PASS autosave fairness & 1001 ordered saves), `WorldTickRegression` (PASS 20000 distance & scheduled tick queues), `InventoryRegression` (PASS dirty-inventory sync), `HopperRegression` (PASS hopper backoff & double-chest/loot), `MetricsRegression` (PASS bStats test mode, opt-out precedence, config preservation). |
| 9 | `Package build info` | <1s | `success` | Kiểm tra `test -s UlyxSpigot-0.1.0.jar`, xuất `UlyxSpigot-0.1.0.jar.sha256` và `build-info.txt` (`jar_sha256=64137a29e00e1fd6d8a4c6660836f817191142b752738f0ea403dff24378cc9f`). |
| 10 | `Upload build artifact` | 4s | `success` | Upload `UlyxSpigot-0.1.0-b654e3cf0867` (Artifact ID `17873581624`, 58.572.071 bytes nén, gồm 3 tệp). |

---

## 4. Kiểm chứng Tính tái lập (Reproducibility) trên cùng commit `b654e3c`

Đối chiếu hai bản build độc lập từ clone sạch trên GitHub-hosted Ubuntu runners cho cùng commit `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`:
- **Run 1:** CI run `51842619742` (`push`, `built_utc=2026-12-25T20:22:06Z`)
- **Run 2:** CI run `51849245357` (`workflow_dispatch`, `built_utc=2026-12-25T21:18:52Z`)

| Tầng kiểm tra | Run 1 (`51842619742`) | Run 2 (`51849245357`) | Kết quả đối chiếu chi tiết |
| --- | --- | --- | --- |
| **JAR ngoài** `UlyxSpigot-0.1.0.jar` | `58.642.026` bytes<br>`a8950ad8345436f4edd8835ace36ac9e433a002a6ad99442a54b29c6dc836b94` | `58.642.186` bytes<br>`64137a29e00e1fd6d8a4c6660836f817191142b752738f0ea403dff24378cc9f` | **Khác SHA-256 file ZIP ngoài.** Cùng tập **602** entry theo đúng một thứ tự (`same_order=True`); `602/602` entry khác `ZipInfo.date_time`; `598/602` entry giống hệt nội dung byte; chỉ `4/602` entry khác nội dung giải nén là 2 JAR con bên dưới và 2 file danh sách chứa SHA-256 của chúng (`META-INF/versions.list`, `META-INF/libraries.list`). |
| **JAR server trong** `META-INF/versions/1.21.11/ulyx-1.21.11-133.jar` | `28.837.759` bytes<br>`dd829b4f8eeb2445e690496ae4aa580550a844d77f43def20ef2984e2ebfc1d5` | `28.837.759` bytes<br>`7953963ccf674c8e2c9318630a7723bcb3a461a961fff7b7c9ae986f5101fdf0` | Cùng đúng kích thước byte (`28.837.759`), cùng tập **18.648** entry theo đúng thứ tự (`same_order=True`).<br>• **`.class` entries:** **10.055 / 10.055** trùng khớp SHA-256 tuyệt đối (**0** khác biệt).<br>• **Non-`.class` entries** (`MANIFEST.MF`, `ulyxspigot.yml`, `pufferfish.yml`, `bStats-LICENSE.txt`, `data/...`): **8.593 / 8.593** trùng khớp SHA-256 tuyệt đối (**0** khác biệt).<br>• Khác biệt duy nhất: `18.648 / 18.648` header ZIP mang `date_time` lúc đóng gói (`20:21:08` vs `21:17:50`). |
| **JAR API trong** `META-INF/libraries/.../paper-api-1.21.11-R0.1-SNAPSHOT.jar` | `2.815.977` bytes<br>`410266ae623cb7398bec59d153f476cf914d1be064a54794cf4bc402bc1986ac` | `2.815.977` bytes<br>`c597d338ef58f2694cfd5dcf6da4954fcab2a5e1361d86606273ba2fef58e5d0` | Cùng đúng kích thước byte (`2.815.977`), cùng tập **2.469** entry theo đúng thứ tự (`same_order=True`).<br>• **`.class` entries:** **2.272 / 2.272** trùng khớp SHA-256 tuyệt đối (**0** khác biệt).<br>• **Non-`.class` entries:** **197 / 197** trùng khớp SHA-256 tuyệt đối (**0** khác biệt).<br>• Khác biệt duy nhất: `2.469 / 2.469` header ZIP mang `date_time` lúc đóng gói (`20:20:58` vs `21:17:40`). |

**Kết luận mức độ Reproducible:** Bản build hiện đạt mức **100% Class-Content & Resource-Content Reproducible** (toàn bộ `12.327` tệp `.class` và `8.790` tài nguyên/manifest bên trong server JAR + API JAR, cũng như toàn bộ `598` thư viện/metadata còn lại của Paperclip bundle, tái lập khớp từng byte 100%). Bản build **chưa đạt Byte-for-Byte Outer JAR Reproducible** chỉ vì `ZipInfo.date_time` trong các hàm đóng gói ZIP Python (`source-build.py:14-15,82` và `tools-sv/package.py:24-26`) lấy thời gian thực lúc chạy build.

---

## 5. Đề xuất sửa tối thiểu (Minimal Fix Proposals — không sửa hàng loạt)

1. **Xóa 1 mục giải nén thừa không biên dịch (`tools-sv/extra.list:1`):**
   - *Đề xuất:* Xóa dòng `net/minecraft/world/entity/ai/sensing/Sensing` tại `tools-sv/extra.list:1`.
   - *Lý do:* Lớp này không có tệp `.java.patch` trong `paper-server/patches/sources/` và không có mặt trong `tools-sv/sources.txt:1-153`, nên việc Vineflower giải nén nó ở mỗi lần clean build hoàn toàn không tạo ra `.class` nào.
2. **Ghi chính xác danh sách lớp giải nén không patch trong tài liệu nguồn gốc (`PROVENANCE.md:45-47`):**
   - *Đề xuất:* Sửa câu tại `PROVENANCE.md:45-47` từ việc chỉ nêu 2 lớp (`DebugCommand`, `BrewingStandMenu`) sang đủ 6 lớp đang nằm trong `tools-sv/paper.list` + `tools-sv/sources.txt` mà không có `.java.patch` (`DebugCommand`, `BrewingStandMenu`, `CraftItemStack`, `V1955`, `V2527`, `V4658`).
   - *Lý do:* Khớp chính xác phép kiểm chứng `118 patch + 6 lớp gốc = 124 mục work/generated` trong `tools-sv/sources.txt`.
3. **Làm rõ phạm vi bản gương `fork/` (`OPTIMIZATIONS.md:54-58`):**
   - *Đề xuất:* Ghi chú rõ tại `OPTIMIZATIONS.md:54-58` rằng `fork/` chỉ lưu 26 tệp đối chiếu tương ứng cây cha + `UlyxMetrics` (hoặc chép thêm 3 tệp `org.ulyxspigot.ulyxspigot.{AdaptiveWork,network.MetadataWindow,async.PlayerSaveBudget}` nếu chủ đích giữ gương toàn bộ package `org.ulyxspigot`).
   - *Lý do:* Tránh hiểu nhầm khi đối chiếu 29 nguồn trực tiếp của `tools-sv/sources.txt` với 24 tệp `.java` trong `fork/`.
4. **(Tùy chọn, giá trị cao) Đạt Byte-for-Byte Reproducible JAR (`source-build.py:11-16,80-82` và `tools-sv/package.py:24-26`):**
   - *Đề xuất:* Khi ghi ZIP bằng `ZipFile`, truyền `ZipInfo(arcname, date_time=(2026, 1, 1, 0, 0, 0))` kèm `compress_type=ZIP_DEFLATED` và dùng `sorted(root.rglob('*'))` thay vì `root.rglob('*')` không sắp xếp.
   - *Lý do:* Vì bytecode `.class` và `MANIFEST.MF` đã tất định 100%, chuẩn hóa timestamp/thứ tự entry ZIP (~12 dòng Python) sẽ giúp hai lần CI build trên cùng một commit cho ra **cùng một SHA-256 cho `UlyxSpigot-0.1.0.jar`**.
