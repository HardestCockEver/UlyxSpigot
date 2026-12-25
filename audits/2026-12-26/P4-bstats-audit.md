# Kiểm toán Quyền riêng tư & Hiệu năng: Tích hợp bStats Metrics (`serviceId = 36282`)

- **Vai trò:** `S4` (Prompt 4 — Kiểm toán quyền riêng tư/hiệu năng tính năng metrics của UlyxSpigot)
- **Commit kiểm toán (`HEAD`):** `b654e3cf0867d4ef3fda698d7c6108f90061ef1e` (`VERSION = 0.1.0`, MC `1.21.11`, Paper `#133`)
- **Phụ thuộc kiểm chứng:** `org.bstats:bstats-base:3.2.1` — SHA-256 `ea9af6291004e1e7b1ae820105c48803f513ffdd0229edfd5f2402ea7e8ff9a0` (đối chiếu khớp 100% giữa `tools-sv/materialize.py:14` và Maven Central, đã dịch ngược bytecode bằng `javap -p -c -v`)
- **Trạng thái tổng thể:** **ĐẠT (PASS)** tất cả 6 yêu cầu bắt buộc `(1)`–`(6)`, kèm 2 ghi chú phòng thủ mức `LOW` (không chặn phát hành).

---

## 1. Kiểm chứng Chuỗi cung ứng, Nhúng Bytecode & Giấy phép

| Hạng mục | Tệp & Dòng | Bằng chứng mã nguồn / bytecode | Kết luận |
| --- | --- | --- | --- |
| Ghim SHA-256 `bstats-base` | `tools-sv/materialize.py:14, 21-30` | Ghim `'bstats-base.jar': ('org/bstats/bstats-base/3.2.1/bstats-base-3.2.1.jar', 'ea9af6291004e1e7b1ae820105c48803f513ffdd0229edfd5f2402ea7e8ff9a0')`. Hàm `prepare()` kiểm tra SHA-256 cả ngay khi tải `.part` (`line 25`) lẫn file đã cache `tools-sv/bstats-base.jar` (`line 29`); sai lệch ném `ValueError`. Tải độc lập từ Maven Central cho SHA-256 khớp tuyệt đối. | **PASS** |
| Biên dịch & nhúng `org.bstats` | `source-build.py:51, 69-82`, `tools-sv/sources.txt:153`, `tools-sv/package.py:16, 26` | `source-build.py:51` thêm `tools-sv/bstats-base.jar` vào classpath biên dịch; `sources.txt:153` biên dịch `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/metrics/UlyxMetrics.java` (bản gương `fork/.../UlyxMetrics.java` khớp 100%, `git diff` exit `0`). `source-build.py:69-76` trích nguyên vẹn 12 tệp `.class` dưới `org/bstats/**` (bỏ `META-INF/`) vào `bstats_root`, không chỉnh sửa bytecode (`BrandOutput` chỉ chạy trên `root/'api'` và `root/'server'` ở `lines 64, 68`), rồi trộn vào `work/source.jar` (`line 82`) và đóng gói vào `META-INF/versions/1.21.11/ulyx-1.21.11-133.jar`. `UlyxMetrics.java:96` truyền `skipRelocateCheck = true` (tham số thứ 14 của `MetricsBase`). | **PASS** |
| Giấy phép MIT bStats | `licenses/BSTATS-LICENSE.txt:1-21`, `source-build.py:77-81` | Giấy phép MIT gốc (`Copyright (c) 2021 Bastian Oppermann`) có mặt tại `licenses/BSTATS-LICENSE.txt` và được nhúng vào JAR phát hành tại `META-INF/licenses/bStats-LICENSE.txt` (`source-build.py:78-80`). | **PASS** |

---

## 2. Kiểm chứng Chi tiết 6 Yêu cầu Bắt buộc

### (1) Opt-out hai lớp & Không bao giờ ghi đè `enabled: false` hay `serverUuid` đã có — **PASS**

1. **Lớp cấu hình UlyxSpigot (`ulyxspigot/ulyxspigot.yml` → `metrics.enabled`):**
   - Giá trị mặc định phát hành: `paper-server/src/main/resources/configurations/ulyxspigot.yml:12-16` (và bản gương `fork/src/main/resources/configurations/ulyxspigot.yml:12-16`) khai báo `metrics.enabled: true`.
   - `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java:36, 47, 468, 759-762, 1750-1765, 1927-1931`:
     - `copyDefaultConfigIfMissing()` (`lines 1750-1765`) chỉ sao chép template khi `!CONFIG_FILE.exists()`, không bao giờ đè file `ulyxspigot/ulyxspigot.yml` sẵn có.
     - `loadConfig()` đọc `metricsEnabled = getBoolean("metrics.enabled", metricsEnabled)` (`line 468`); nếu chủ server đặt `metrics.enabled: false`, `isMetricsEnabled()` trả `false` và `config.save(CONFIG_FILE)` (`line 743`) giữ nguyên `false`.
   - Trong `UlyxMetrics.start()` (`paper-server/src/main/java/org/ulyxspigot/ulyxspigot/metrics/UlyxMetrics.java:57-59`):
     - `if (server == null || !UlyxConfig.isMetricsEnabled()) { return; }` thoát sớm trước cả bước đọc/tạo `plugins/bStats/config.yml` và không khởi tạo `MetricsBase`.
   - Khi tắt nóng lúc runtime qua `/ulyx reload` (`paper-server/src/main/java/io/papermc/paper/command/UlyxCommand.java:81` → `UlyxConfig.reload()`):
     - `checkServiceEnabledSupplier` truyền cho `MetricsBase` tại `UlyxMetrics.java:90` là `() -> metrics != null && UlyxConfig.isMetricsEnabled()`.
     - Theo bytecode `MetricsBase.lambda$startSubmitting$1` (`MetricsBase.java:148-150`, offsets `0-34`), trước mỗi lần thu thập dữ liệu, nếu `checkServiceEnabledSupplier.get()` trả `false`, `MetricsBase` gọi ngay `this.scheduler.shutdown()` và dừng gửi.

2. **Lớp cấu hình bStats toàn cục (`plugins/bStats/config.yml` → `enabled`):**
   - `UlyxMetrics.bStatsConfigFile()` (`UlyxMetrics.java:42-44`) trỏ đúng tới `plugins/bStats/config.yml` (cùng đường dẫn chuẩn với `bstats-bukkit` của hệ sinh thái plugin Paper/Bukkit).
   - `UlyxMetrics.resolveEnabled(boolean ulyxEnabled, boolean bStatsEnabled, boolean testMode)` (`UlyxMetrics.java:38-40`):
     `return !testMode && ulyxEnabled && bStatsEnabled;`
   - `UlyxMetrics.start()` (`UlyxMetrics.java:63-67`) đọc `boolean globalEnabled = bStatsConfig.getBoolean("enabled", true)` và kiểm tra `if (!resolveEnabled(true, globalEnabled, false)) return;`. Chỉ cần một trong hai nơi đặt `false`, `MetricsBase` không được tạo.

3. **Bảo toàn `enabled: false` và `serverUuid` sẵn có khi tạo/nạp cấu hình (`UlyxMetrics.loadOrCreateConfig`, `UlyxMetrics.java:134-180`):**
   - `line 140-141`: kiểm tra `boolean existed = Files.isRegularFile(file.toPath());` và nạp `YamlConfiguration.loadConfiguration(file)`.
   - `lines 144-147`: `if (!config.isSet("enabled")) { config.set("enabled", defaultEnabled); changed = true; }` — dùng `isSet("enabled")`, nên nếu file đã có `enabled: false` (do admin tạo sẵn hoặc do plugin khác tạo trước), `isSet("enabled") == true` → **không bao giờ ghi đè** `enabled: false`.
   - `lines 148-152`: `String serverUuid = config.getString("serverUuid"); if (serverUuid == null || serverUuid.isBlank()) { config.set("serverUuid", UUID.randomUUID().toString()); changed = true; }` → nếu `serverUuid` đã tồn tại và khác rỗng, **không bao giờ ghi đè**.
   - `lines 153-178`: các khóa `logFailedRequests`, `logSentData`, `logResponseStatusText` cũng chỉ gán mặc định `false` khi `!config.isSet(...)`; header chỉ được đặt khi `!existed` (`line 167`), và `config.save(file)` chỉ chạy khi `!existed || changed` (`line 166`).

---

### (2) UUID ổn định qua các lần khởi động — **PASS**

- Lần khởi động đầu tiên chưa có `plugins/bStats/config.yml` (hoặc khóa `serverUuid` bị thiếu/trắng): `UlyxMetrics.loadOrCreateConfig` (`UlyxMetrics.java:148-152, 177`) sinh `UUID.randomUUID().toString()` và lưu xuống đĩa tại `plugins/bStats/config.yml`.
- Mọi lần khởi động kế tiếp: `loadOrCreateConfig(bStatsConfigFile(), true)` (`UlyxMetrics.java:63, 141, 148-152`) đọc lại chính `serverUuid` từ `plugins/bStats/config.yml`, không sinh lại, không ghi lại file nếu đủ 5 khóa (`!existed || changed == false`), và truyền nguyên giá trị đó vào `new MetricsBase("bukkit", serverUuid, ...)` (`UlyxMetrics.java:69, 82-84`).
- Được kiểm thử tự động trong `tools-sv/MetricsRegression.java:34-48` qua 3 lần gọi `loadOrCreateConfig` liên tiếp với cả `defaultEnabled = true` và `defaultEnabled = false`.

---

### (3) `-Dulyxspigot.metrics.test=true` làm `start()` thành no-op hoàn toàn, không tạo `MetricsBase`, không kết nối mạng — **PASS**

- `UlyxMetrics.java:24`: `public static final String TEST_PROPERTY = "ulyxspigot.metrics.test";`
- `UlyxMetrics.java:35-37`: `isTestMode()` trả `Boolean.getBoolean(TEST_PROPERTY)`.
- `UlyxMetrics.java:50-55`: ngay đầu `synchronized (LOCK)` của `start()`:
  ```java
  if (running || metrics != null || isTestMode()) {
     return;
  }
  ```
- Khi chạy với `-Dulyxspigot.metrics.test=true` (như toàn bộ suite `test.py:16` truyền `"-Dulyxspigot.metrics.test=true"`):
  1. `start()` thoát ngay ở dòng `53` — trước cả `Bukkit.getServer()`, `UlyxConfig.isMetricsEnabled()`, và `loadOrCreateConfig()`.
  2. Không chạm filesystem `plugins/bStats/config.yml`.
  3. Không khởi tạo `MetricsBase` → không tạo `ScheduledThreadPoolExecutor` / thread `"bStats-Metrics"`.
  4. Không mở bất kỳ socket/HTTPS connection nào; `isRunning()` luôn là `false`.
  5. Lớp chắn thứ hai: `resolveEnabled(..., testMode)` (`UlyxMetrics.java:38-40`) cũng trả `false` khi `testMode == true`.

---

### (4) Thu thập & gửi dữ liệu hoàn toàn trên thread daemon của bStats (`submitTaskConsumer == null`), không qua Bukkit scheduler hay tick thread — **PASS**

1. **Phía `UlyxMetrics.java`:**
   - Không import và không gọi `BukkitScheduler`, `CraftScheduler`, `RegionScheduler`, hay `MinecraftServer` main-thread queue ở bất kỳ đâu trong `UlyxMetrics.java:1-220`.
   - Tại `UlyxMetrics.java:81-96`, đối số thứ 7 (`submitTaskConsumer`) của `new MetricsBase(...)` được truyền tường minh là `null` (`line 89`).

2. **Chứng minh từ bytecode `org.bstats.MetricsBase` (`bstats-base-3.2.1.jar`):**
   - **Tạo thread daemon duy nhất** (`MetricsBase.<init>`, bytecode offsets `15-39` & `MetricsBase.lambda$new$0`, `MetricsBase.java:101-112`):
     - Khởi tạo `new ScheduledThreadPoolExecutor(1, MetricsBase::lambda$new$0)` và gọi `setExecuteExistingDelayedTasksAfterShutdownPolicy(false)` (offset `33`).
     - Trong `lambda$new$0(Runnable task)` (offsets `0-18`):
       `Thread thread = new Thread(task, "bStats-Metrics"); thread.setDaemon(true); return thread;` (`iconst_1` → `invokevirtual java/lang/Thread.setDaemon:(Z)V`).
   - **Thu thập dữ liệu không chạm tick thread khi `submitTaskConsumer == null`** (`MetricsBase.lambda$startSubmitting$1`, `MetricsBase.java:152-156`, offsets `35-64`):
     - Bytecode kiểm tra `getfield #55 submitTaskConsumer; ifnull 60`. Vì `submitTaskConsumer == null`, luồng nhảy thẳng tới offset `60`: `aload_0; invokespecial #413 submitData:()V` ngay trên thread daemon `"bStats-Metrics"`.
     - Bên trong `submitData()` (`MetricsBase.java:174-193`, offsets `0-153`): `appendPlatformDataConsumer.accept(...)`, `appendServiceDataConsumer.accept(...)`, và toàn bộ `customCharts` (`minecraft_version`, `server_online_mode`) đều thực thi trực tiếp trên `"bStats-Metrics"`.
   - **Gửi mạng trên cùng thread daemon** (`MetricsBase.submitData`, offset `136-153` & `lambda$submitData$4`, `MetricsBase.java:193-202`):
     - `this.scheduler.execute(() -> sendData(data))` nén GZIP và gửi HTTPS `POST` ngay trên cùng `ScheduledThreadPoolExecutor` 1 thread daemon `"bStats-Metrics"`.
   - **An toàn đa luồng (thread-safety) khi đọc trạng thái server từ `"bStats-Metrics"`:**
     - `server.getOnlinePlayers().size()` (`UlyxMetrics.java:183`): `CraftServer.playerView` (`CraftServer.java:473-477`) bọc `PlayerList.players` vốn là `CopyOnWriteArrayList<ServerPlayer>` (`PlayerList.java:170`) qua `Lists.transform`; gọi `.size()` chỉ đọc độ dài mảng volatile của `CopyOnWriteArrayList` (`O(1)`, lock-free, không cấp phát đối tượng, không chạm trạng thái mutable của tick thread).
     - `server.getOnlineMode()` (`UlyxMetrics.java:100, 184`), `server.getVersion()` (`line 185`), `server.getName()` (`line 186`), `server.getBukkitVersion()` (`line 199`): chỉ đọc các trường boolean/`final String` bất biến trên `MinecraftServer`/`CraftServer` (`CraftServer.java:337-339, 710-721, 1692-1694`).

---

### (5) Không sửa chu kỳ 30 phút và delay ngẫu nhiên khởi tạo của thư viện — **PASS**

- Bytecode `org.bstats.MetricsBase` trong `bstats-base-3.2.1.jar` được nhúng nguyên bản (`source-build.py:69-76`), không bị patch, không bị subclass hay can thiệp reflection trong `UlyxMetrics.java`.
- Chứng minh công thức định thời nguyên bản từ bytecode `MetricsBase.startSubmitting()` (`MetricsBase.java:147-171`, offsets `7-74`):
  - `initialDelay` (offsets `7-23`): `(long) (60000.0d * (3.0d + Math.random() * 3.0d))` = **`[180_000 ms, 360_000 ms)` (3 đến 6 phút ngẫu nhiên)**.
  - `secondDelay` (offsets `24-36`): `(long) (60000.0d * (Math.random() * 30.0d))` = **`[0 ms, 1_800_000 ms)` (0 đến 30 phút ngẫu nhiên)**.
  - Lần gửi đầu tiên (offsets `38-52`): `scheduler.schedule(submitTask, initialDelay, TimeUnit.MILLISECONDS)`.
  - Chu kỳ lặp cố định 30 phút (offsets `53-73`): `scheduler.scheduleAtFixedRate(submitTask, initialDelay + secondDelay, 1800000L, TimeUnit.MILLISECONDS)` với hằng số `ldc2_w #121 = 1800000l` ms (**đúng 30 phút**).

---

### (6) Mọi lỗi metrics đều bị bắt và không làm hỏng quá trình khởi động hay tắt server — **PASS**

1. **Khi khởi động (`MinecraftServer.runServer` → `UlyxMetrics.start()`):**
   - Vị trí hook (`paper-server/patches/sources/net/minecraft/server/MinecraftServer.java.patch:63-67`): gọi `org.ulyxspigot.ulyxspigot.metrics.UlyxMetrics.start();` ngay sau `LOGGER.info("Done ({})! For help, type \"help\"", ...)`.
   - Trong `UlyxMetrics.start()` (`UlyxMetrics.java:62-106`): toàn bộ thao tác I/O file cấu hình, khởi tạo `MetricsBase` và đăng ký biểu đồ nằm trong khối `try { ... } catch (Throwable err)` (`lines 102-106`), đặt lại `metrics = null; running = false;` và chỉ ghi `logger.log(Level.WARNING, "[UlyxSpigot] bStats metrics could not start and remain disabled", err)`. Không bao giờ ném ngoại lệ ra `runServer()`.
2. **Khi thu thập chart & gửi HTTPS định kỳ (`MetricsBase`):**
   - `CustomChart.getRequestJsonObject` (`CustomChart.java:22-33`, exception table `19..41 -> 44 Class java/lang/Throwable`): bắt mọi `Throwable` khi tính từng chart, trả `null` để bỏ qua chart lỗi mà không làm hỏng gói tin.
   - `MetricsBase.lambda$submitData$4` (`MetricsBase.java:195-201`, exception table `0..5 -> 8 Class java/lang/Exception`): bắt mọi `Exception` từ `sendData(data)` (lỗi DNS, mất mạng, timeout, TLS, HTTP 4xx/5xx); chỉ ghi cảnh báo nếu `logFailedRequests: true` (mặc định `false`).
3. **Khi tắt server (`MinecraftServer.stopServer` → `UlyxMetrics.shutdown()`):**
   - Vị trí hook (`MinecraftServer.java.patch:53-61`): gọi `org.ulyxspigot.ulyxspigot.metrics.UlyxMetrics.shutdown();` trong `stopServer()` ngay sau `playerList.saveAll()` và `playerList.removeAll(...)` (trước khi lưu world `saveAllChunks`).
   - Trong `UlyxMetrics.shutdown()` (`UlyxMetrics.java:110-128`): xóa `metrics = null; running = false;` trong `synchronized (LOCK)` (đảm bảo idempotent), rồi gọi `toStop.shutdown()` (`ScheduledExecutorService.shutdown()`, không block) bên trong 2 tầng `try / catch (Throwable)` lồng nhau (`lines 118-126`). Ngay cả khi `toStop.shutdown()` và `logger(...)` cùng ném `Throwable`, ngoại lệ đều bị nuốt an toàn, tuyệt đối không cản trở quá trình lưu world hay thoát JVM.
   - Trường hợp `initServer()` thất bại sớm trước khi tạo `playerList` (`this.playerList == null` trong `stopServer()`): `runServer()` đã thoát trước dòng `Done (...)` nên `UlyxMetrics.start()` chưa bao giờ được gọi; ngoài ra thread `"bStats-Metrics"` là daemon (`setDaemon(true)`) và có `setExecuteExistingDelayedTasksAfterShutdownPolicy(false)` nên không bao giờ giữ JVM sống.

---

## 3. Danh mục Chính xác Dữ liệu Thực sự Được Gửi (Theo Mã nguồn & Bytecode, Không Suy đoán)

Khi và chỉ khi `!isTestMode() && UlyxConfig.isMetricsEnabled() && bStatsConfig.getBoolean("enabled", true)`, cứ mỗi 30 phút thread daemon `"bStats-Metrics"` nén GZIP (UTF-8) và gửi `HTTPS POST` tới:

- **Endpoint:** `https://bStats.org/api/v2/data/bukkit` (`MetricsBase.REPORT_URL` + `platform = "bukkit"`, `UlyxMetrics.java:83`, `MetricsBase.java:210`)
- **HTTP Headers (`MetricsBase.sendData`, `MetricsBase.java:216-222`):**
  `Accept: application/json`, `Connection: close`, `Content-Encoding: gzip`, `Content-Length: <bytes>`, `Content-Type: application/json`, `User-Agent: Metrics-Service/1`

### Bảng toàn bộ trường JSON trong payload

| Đường dẫn JSON | Kiểu | Nguồn tạo (File:Line) | Giá trị thực tế trên UlyxSpigot 0.1.0 |
| --- | --- | --- | --- |
| `playerAmount` | `int` | `UlyxMetrics.java:183` (`server.getOnlinePlayers().size()`) | Số lượng người chơi đang online tại thời điểm lấy mẫu (ví dụ `0`, `12`). |
| `onlineMode` | `int` | `UlyxMetrics.java:184` (`server.getOnlineMode() ? 1 : 0`) | `1` nếu `online-mode=true`, `0` nếu `online-mode=false`. |
| `bukkitVersion` | `String` | `UlyxMetrics.java:185` → `CraftServer.java:478, 714-716` → `ServerBuildInfoImpl.java.patch:19-25` | `"0.1.0 (MC: 1.21.11)"` (hoặc `"unknown"` nếu rỗng). |
| `bukkitName` | `String` | `UlyxMetrics.java:186` → `CraftServer.java:337, 710-712` → `BrandOutput.java:34` / `ServerBuildInfoImpl.java.patch:9` | `"UlyxSpigot"`. |
| `javaVersion` | `String` | `UlyxMetrics.java:187` (`System.getProperty("java.version")`) | Phiên bản runtime Java (ví dụ `"21.0.13"`). |
| `osName` | `String` | `UlyxMetrics.java:188` (`System.getProperty("os.name")`) | Tên hệ điều hành (ví dụ `"Linux"`, `"Windows Server 2022"`). |
| `osArch` | `String` | `UlyxMetrics.java:189` (`System.getProperty("os.arch")`) | Kiến trúc CPU (ví dụ `"amd64"`, `"aarch64"`). |
| `osVersion` | `String` | `UlyxMetrics.java:190` (`System.getProperty("os.version")`) | Phiên bản kernel/OS. |
| `coreCount` | `int` | `UlyxMetrics.java:191` (`Runtime.getRuntime().availableProcessors()`) | Số luồng CPU khả dụng của JVM. |
| `service.pluginVersion` | `String` | `UlyxMetrics.java:195, 207-211` (`Package.getImplementationVersion()` / `FALLBACK_VERSION`) + `BrandOutput.java:36` | `"0.1.0"` (cố định theo `VERSION`). |
| `service.id` | `int` | `UlyxMetrics.java:23, 85` + `MetricsBase.java:185` | `36282`. |
| `service.customCharts[0]` | `Object` | `UlyxMetrics.java:99, 198-205` + `CustomChart.java:20-35` + `SimplePie.java:24-31` | `{"chartId":"minecraft_version","data":{"value":"1.21.11"}}` (cắt phần trước dấu `'-'` từ `server.getBukkitVersion()` = `"1.21.11-R0.1-SNAPSHOT"`). |
| `service.customCharts[1]` | `Object` | `UlyxMetrics.java:100` + `CustomChart.java:20-35` + `SimplePie.java:24-31` | `{"chartId":"server_online_mode","data":{"value":"online"}}` hoặc `"offline"`. |
| `serverUUID` | `String` | `UlyxMetrics.java:69, 84, 148-152` + `MetricsBase.java:188` | UUID v4 ngẫu nhiên ẩn danh lưu trong `plugins/bStats/config.yml` (`serverUuid`). |
| `metricsVersion` | `String` | `MetricsBase.java:40, 189` (`METRICS_VERSION`) | `"3.2.1"`. |

**Xác nhận dữ liệu KHÔNG thu thập / KHÔNG gửi:** Không có IP/port/hostname máy chủ, không có tên/UUID/IP/chat người chơi, không có danh sách plugin, không có tên world hay world seed, không có nội dung `server.properties` / `ulyxspigot.yml`, không có đường dẫn thư mục hay biến môi trường/tài khoản hệ thống (`user.name`, `user.dir`, `user.home`).

---

## 4. Bằng chứng Chạy `MetricsRegression` & `PerformanceConfigRegression` trên GitHub Actions

Cả hai bài kiểm thử hồi quy được biên dịch và chạy tự động trong `test.py:8-16` (với cờ `-Dulyxspigot.metrics.test=true` trong thư mục tạm cô lập `tempfile.TemporaryDirectory()`) ở bước **Test** của workflow `.github/workflows/ci.yml:50-51` trên `ubuntu-latest` (Java `21.0.13+2` Temurin) tại commit `HEAD` `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`:

1. **Run CI `51842619742` (`push` trên `main`, commit `b654e3cf0867`, kết quả `success`):**
   - URL: `https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51842619742`
   - Trích log thực tế:
     ```text
     2026-12-25T20:21:35.0580998Z PASS: 71 performance keys changed and restored runtime config state individually
     2026-12-25T20:21:40.1174449Z [20:21:40 INFO]: [STDOUT]: PASS: behavior flags, kill credit clamp and entity setup filters
     2026-12-25T20:22:06.6550555Z PASS: bStats test mode, opt-out precedence, config preservation and metrics toggle
     ```

2. **Run CI `51849245357` (`workflow_dispatch` mới nhất trên `main`, commit `b654e3cf0867`, kết quả `success` lúc `2026-12-25T21:19:00Z`):**
   - URL: `https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51849245357`
   - Trích log thực tế:
     ```text
     2026-12-25T21:18:18.6776429Z PASS: 71 performance keys changed and restored runtime config state individually
     2026-12-25T21:18:24.3035480Z [21:18:24 INFO]: [STDOUT]: PASS: behavior flags, kill credit clamp and entity setup filters
     2026-12-25T21:18:52.8075200Z PASS: bStats test mode, opt-out precedence, config preservation and metrics toggle
     ```

### Đối chiếu độ phủ của `tools-sv/MetricsRegression.java` và `tools-sv/PerformanceConfigRegression.java`
- `tools-sv/MetricsRegression.java:11-80`: kiểm tra `TEST_PROPERTY`, `SERVICE_ID == 36282`, đường dẫn `plugins/bStats/config.yml`, bảng chân trị 4 tổ hợp của `resolveEnabled(...)`, tính no-op & idempotent của `start()`/`shutdown()` ở test mode, tạo mới `plugins/bStats/config.yml`, bảo toàn `enabled: false` + `serverUuid` khi gọi lại `loadOrCreateConfig(..., true)`, bảo toàn `enabled: true` + tính ổn định của `serverUuid` khi gọi lại `loadOrCreateConfig(..., false)`, và đọc/ghi/reload `metrics.enabled` trong `ulyxspigot/ulyxspigot.yml`.
- `tools-sv/PerformanceConfigRegression.java:27-78`: kiểm tra độc lập từng khóa trong `71` khóa `performance.*` của `configurations/ulyxspigot.yml` (đảm bảo đổi giá trị làm thay đổi state runtime và khôi phục không rò rỉ state), cùng các cờ `behavior.*`, giới hạn `ticksBeforeKillerReset >= 0`, và bộ lọc `skipMobSetup`.

---

## 5. Ghi chú Phòng thủ Bổ sung (Mức `LOW`, Không Chặn Phát hành)

1. **`LOW` — Hành vi khi `plugins/bStats/config.yml` bị lỗi cú pháp YAML (`UlyxMetrics.java:141, 166-178`):**
   `YamlConfiguration.loadConfiguration(file)` (`paper-api/.../YamlConfiguration.java:305-320`) bắt `InvalidConfigurationException`, log `SEVERE` rồi trả về đối tượng `YamlConfiguration` rỗng thay vì ném lỗi. Nếu người quản trị sửa tay `plugins/bStats/config.yml` để tắt metrics nhưng gõ sai cú pháp YAML, `loadOrCreateConfig` sẽ thấy `!config.isSet("enabled")` và `serverUuid == null`, rồi ghi đè lại file với `enabled: true` và UUID mới (cùng hành vi với `bstats-bukkit` chuẩn, nhưng dùng `config.load(file)` trực tiếp để fail-closed vào `catch (Throwable)` của `start()` sẽ an toàn hơn nữa cho quyền riêng tư).
2. **`LOW` — Cây tham chiếu `paper-server/src/minecraft/java/net/minecraft/server/MinecraftServer.java`:**
   Theo `OPTIMIZATIONS.md:22-25` và `PROVENANCE.md:10-15`, bản build thực tế (`source-build.py` + `tools-sv/materialize.py`) sinh `work/generated/net/minecraft/server/MinecraftServer.java` từ Paper `#133` và áp `paper-server/patches/sources/net/minecraft/server/MinecraftServer.java.patch` (có đầy đủ cả `UlyxMetrics.start()` lẫn `UlyxMetrics.shutdown()`), trong khi tệp tham chiếu không tham gia build `paper-server/src/minecraft/.../MinecraftServer.java:1061-1071, 1264-1270` là bản nhập cũ chưa có hai dòng gọi `UlyxMetrics`. Điều này đúng thiết kế pipeline hiện tại nhưng đáng lưu ý để tránh nhầm khi đọc cây tham chiếu.
