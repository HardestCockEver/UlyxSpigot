# S20 — Đặt Mặc Định Hai Giá Trị Movement Của Spigot Lên `Double.MAX_VALUE`, Migration Một Lần & Vá Kết Hợp Phải IEEE-754

- **Vai trò:** `S20` (Movement Defaults, One-Time Config Migration & Bytecode/IEEE-754 Regression)
- **Nhánh làm việc:** `agent/s20-movement` (tách từ `main` @ `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`, `VERSION = 0.1.0`, MC `1.21.11`, Paper `#133`)
- **Commit mã & test đã qua CI xanh 100%:** `122fad5b1c3a5c3766909ef998cf87212f0114f2` — GitHub Actions CI run [`51852688354`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51852688354) (`jar_sha256 = e19ce9024457b64914ecafe54fd426e8a13a427cbbe97d5412f542d2d7ea210c`)
- **Trạng thái tổng thể:** **ĐẠT (PASS 100%)** toàn bộ yêu cầu kỹ thuật, kiểm chứng ASM bytecode với Paper `#133`, `ApiCheck` (`Missing named-class symbols: 0`), `Verify` (`Verified: 474`), và toàn bộ 12 regression tests trên GitHub-hosted runner.

---

## 1. Danh Mục Tệp Đã Tạo / Sửa

| STT | Tệp | Thao tác | Tóm tắt thay đổi |
| --- | --- | --- | --- |
| 1 | `paper-server/src/main/java/org/spigotmc/SpigotConfig.java` | Sửa | Đổi mặc định `settings.moved-wrongly-threshold` (`0.0625D` -> `Double.MAX_VALUE`) và `settings.moved-too-quickly-multiplier` (`10.0D` -> `Double.MAX_VALUE`); thêm helper `private static void ulyxRaiseMovementDefault(String, double)` migrate một lần có marker `ulyxspigot-migrations.<key>`; bọc null-safe inline cho logger khi `Bukkit.getServer() == null` mà không thêm non-private symbol hay helper method phụ. |
| 2 | `paper-server/patches/sources/net/minecraft/server/network/ServerGamePacketListenerImpl.java.patch` | Sửa *(Phương án A đã được điều phối phê duyệt)* | Đổi `SpigotConfig.movedTooQuicklyMultiplier * i * speed` thành `SpigotConfig.movedTooQuicklyMultiplier * (i * speed)` tại đúng 2 vị trí kiểm tra `movedTooQuicklyMultiplier` (vehicle `@@ -693,5 +699,5 @@` và player `@@ -1546,5 +1568,5 @@`) để triệt tiêu `(+Infinity) * 0.0 == NaN` khi `i >= 2 && speed == 0.0`. Giữ nguyên cây tham chiếu `paper-server/src/minecraft/java/...` theo đúng `PROVENANCE.md`. |
| 3 | `tools-sv/sources.txt` | Sửa (`+1` dòng) | Thêm đúng 1 dòng `paper-server/src/main/java/org/spigotmc/SpigotConfig.java` ở dòng `154` (nâng tổng nguồn server biên dịch từ `153` lên `154`). |
| 4 | `tools-sv/MovementDefaultsRegression.java` | Tạo mới | Kiểm chứng ASM bytecode của `org/spigotmc/SpigotConfig.class` và `net/minecraft/server/network/ServerGamePacketListenerImpl.class` đối chiếu giữa `work/latest.jar` và `work/source.jar`, kiểm thử đầy đủ 4 trạng thái migration `spigot.yml` khi `Bukkit.getServer() == null` (kể cả bắt log `INFO`) và kiểm chứng ma trận toán học IEEE-754 trên mọi `speed ∈ {0.0, 0.1, 1.0, 10.0}`, `i ∈ {1, 5, 1000}`. |
| 5 | `test.py` | Sửa | Thêm `"MovementDefaultsRegression"` vào danh sách `tests` (tổng 12 suite regression). |
| 6 | `audits/2026-12-26/S20-movement-defaults.md` | Tạo mới | Báo cáo kiểm toán kỹ thuật, chứng minh IEEE-754, bảng đối chiếu bytecode ASM và bằng chứng CI. |

---

## 2. Phát Hiện Quan Trọng Về IEEE-754 Left-Associativity & Sửa Triệt Để (Phương Án A)

### 2.1. Phân tích bytecode gốc Paper `#133` (`work/latest.jar`)

Trong `ServerGamePacketListenerImpl` của Paper `#133`:
- **Vehicle (`handleMoveVehicle`, `src/minecraft` dòng `702` / `base-paper` dòng `695`):**
  ```java
  if (d7 - d6 > Math.max(100.0, Mth.square(SpigotConfig.movedTooQuicklyMultiplier * i * speed)) && !this.isSingleplayerOwner())
  ```
- **Player (`handleMovePlayer`, `src/minecraft` dòng `1571` / `base-paper` dòng `1548`):**
  ```java
  float f2 = isFallFlying ? 300.0F : 100.0F;
  if (d7 - d6 > Math.max((double)f2, Mth.square(SpigotConfig.movedTooQuicklyMultiplier * i * speed)))
  ```

Khi dịch ngược bytecode gốc `work/latest.jar` (`javap -p -c` tại offset `721..738` của `handleMoveVehicle` và `949..966` của `handleMovePlayer`) và quét ASM trong `MovementDefaultsRegression`:
```text
getstatic org/spigotmc/SpigotConfig.movedTooQuicklyMultiplier:D
iload     48                  // i (số gói di chuyển kể từ lần đồng bộ tick trước)
i2f
f2d
dmul                          // BƯỚC 1: (movedTooQuicklyMultiplier * (double)((float)i))
dload     49                  // speed
dmul                          // BƯỚC 2: ((movedTooQuicklyMultiplier * i) * speed)
invokestatic net/minecraft/util/Mth.square:(D)D
invokestatic java/lang/Math.max:(DD)D
dcmpl
ifle      <allow>
```

Nếu chỉ nâng `SpigotConfig.movedTooQuicklyMultiplier = Double.MAX_VALUE` (`1.7976931348623157E308`) mà giữ nguyên thứ tự nhân kết hợp trái:
1. Với `i == 1` và `speed == 0.0`: `(Double.MAX_VALUE * 1.0) * 0.0 = Double.MAX_VALUE * 0.0 = 0.0` -> `Math.max(100.0, 0.0) = 100.0` (an toàn).
2. **Với MỌI `i >= 2` (trong vận hành thực tế `i` thường xuyên đạt `2..5` khi 2–5 packet move đến trong cùng 1 tick hoặc tới `20` theo `allowedPlayerTicks`, và trong tập test yêu cầu `i ∈ {5, 1000}`) kết hợp `speed == 0.0`** (ví dụ plugin đóng băng người chơi bằng `setWalkSpeed(0f)` / `setFlySpeed(0f)`):
   - Bước 1: `Double.MAX_VALUE * 5.0` tràn biên hữu hạn IEEE-754 thành **`Double.POSITIVE_INFINITY`**.
   - Bước 2: `Double.POSITIVE_INFINITY * 0.0` sinh **`Double.NaN`**.
   - `Mth.square(Double.NaN)` = **`Double.NaN`**.
   - `Math.max(100.0, Double.NaN)` (hoặc `Math.max(300.0, Double.NaN)`) trả về **`Double.NaN`** theo đặc tả `java.lang.Math.max(double, double)`.
   - Lệnh JVM `dcmpl` khi gặp `NaN` đẩy `-1` lên stack (`-1 <= 0` thỏa `ifle`), làm **mất hoàn toàn sàn bảo vệ vanilla `100.0` / `300.0`** khi `speed == 0.0` và vi phạm bất biến không sinh `NaN`.

### 2.2. Bản vá kết hợp phải `SpigotConfig.movedTooQuicklyMultiplier * (i * speed)`

Trong `paper-server/patches/sources/net/minecraft/server/network/ServerGamePacketListenerImpl.java.patch` (`@@ -693,5 +699,5 @@` và `@@ -1546,5 +1568,5 @@`), biểu thức được đặt ngoặc kết hợp phải:
```java
SpigotConfig.movedTooQuicklyMultiplier * (i * speed)
```
Bytecode thực tế trong `work/source.jar` (đã được assert trực tiếp bằng ASM trong `MovementDefaultsRegression.verifyMovementListenerBytecode`):
```text
getstatic org/spigotmc/SpigotConfig.movedTooQuicklyMultiplier:D
iload     <i_slot>
i2d
dload     <speed_slot>
dmul                          // BƯỚC 1: ((double)i * speed) được tính TRƯỚC
dmul                          // BƯỚC 2: movedTooQuicklyMultiplier * ((double)i * speed)
invokestatic net/minecraft/util/Mth.square:(D)D
invokestatic java/lang/Math.max:(DD)D
```

### 2.3. Bảng chân trị IEEE-754 sau khi vá (`movedTooQuicklyMultiplier = Double.MAX_VALUE`, `movedWronglyThreshold = Double.MAX_VALUE`)

| `speed` | `i` | `i * speed` | `MAX_VALUE * (i * speed)` | `Mth.square(...)` | `Math.max(f2, sq)` (`f2 = 100 / 300`) | Kết quả `d7 - d6 > limit` (ví dụ 100 block/tick -> `10_000.0`) |
| --- | --- | --- | --- | --- | --- | --- |
| `0.0` | `1, 5, 1000` | `0.0` | `0.0` *(không `NaN`)* | `0.0` | **`100.0` / `300.0`** *(giữ nguyên sàn vanilla)* | `<= 100.0` (`300.0`): `false`; `> 100.0` (`300.0`): **`true`** |
| `0.1` | `1` | `0.1` | `1.7976931348623158E307` | `+Infinity` | `+Infinity` *(không `NaN`)* | **`false`** (không kích hoạt với mọi `d7 - d6` hữu hạn) |
| `0.1` | `5` | `0.5` | `8.988465674311579E307` | `+Infinity` | `+Infinity` *(không `NaN`)* | **`false`** |
| `0.1` | `1000` | `100.0` | `+Infinity` | `+Infinity` | `+Infinity` *(không `NaN`)* | **`false`** |
| `1.0` | `1, 5, 1000` | `1.0, 5.0, 1000.0` | `MAX_VALUE` hoặc `+Infinity` | `+Infinity` | `+Infinity` *(không `NaN`)* | **`false`** |
| `10.0` | `1, 5, 1000` | `10.0, 50.0, 10000.0` | `+Infinity` | `+Infinity` | `+Infinity` *(không `NaN`)* | **`false`** |

Đối với kiểm tra `moved wrongly!` tại dòng `731` (vehicle) và `1638` (player):
- Biểu thức `d7 > SpigotConfig.movedWronglyThreshold` với `movedWronglyThreshold = Double.MAX_VALUE` trả `false` cho mọi sai lệch vị trí hữu hạn sau va chạm `d7 <= Double.MAX_VALUE` (bao gồm `0.0626`, `10_000.0`, `1.0E100`, `Double.MAX_VALUE`) và không bao giờ sinh `NaN`.

---

## 3. Thiết Kế Migration Một Lần & An Toàn Reflection / Null-Server Trong `SpigotConfig.java`

### 3.1. Chống gọi nhầm qua reflection của `SpigotConfig.readConfig`

`SpigotConfig.readConfig(Class<?>, Object)` (`SpigotConfig.java:82-103`) duyệt toàn bộ `clazz.getDeclaredMethods()` và tự động gọi mọi phương thức thỏa `Modifier.isPrivate(mod) && method.getParameterTypes().length == 0 && method.getReturnType() == Void.TYPE`.
- Helper mới được khai báo là:
  ```java
  private static void ulyxRaiseMovementDefault(String path, double oldDefault)
  ```
  Vì có 2 tham số `(Ljava/lang/String;D)V`, `readConfig` bỏ qua hoàn toàn helper này khi quét reflection; nó chỉ được gọi chủ động từ `movedWronglyThreshold()` và `movedTooQuicklyMultiplier()` trước lời gọi `getDouble(path, Double.MAX_VALUE)`.

### 3.2. Logic marker một lần & bảo toàn cấu hình của quản trị viên

Với `marker = "ulyxspigot-migrations." + path.substring(path.indexOf('.') + 1)`:
1. **Đã có marker `true` (`config.getBoolean(marker, false) == true`):** thoát ngay (`return;`). Nếu sau khi nâng cấp admin chủ động đặt lại `0.0625` hoặc `10.0` trong `spigot.yml`, các lần khởi động lại hoặc `/spigot reload` tiếp theo giữ nguyên 100% giá trị của admin.
2. **Chưa có marker:**
   - Vì `ulyxRaiseMovementDefault` chạy **trước** `getDouble` (`config.addDefault`), `config.isSet(path)` chỉ trả `true` khi khóa thực sự tồn tại trong tệp `spigot.yml` trên đĩa.
   - Chỉ khi `config.isSet(path) && Double.compare(config.getDouble(path), oldDefault) == 0`, giá trị mới được nâng lên `Double.MAX_VALUE` kèm đúng 1 dòng log `INFO` nêu rõ giá trị cũ và cách hoàn nguyên.
   - Giá trị tùy chỉnh khác `oldDefault` (ví dụ `0.5` và `25.0`) được giữ nguyên tuyệt đối, không ghi log migrate.
   - Cuối cùng đặt `config.set(marker, true)` để `readConfig` ghi xuống `CONFIG_FILE` ở bước `config.save(CONFIG_FILE)`. `config-version` giữ nguyên là `12`.

### 3.3. Null-safety khi `Bukkit.getServer() == null`

Trong unit test độc lập gọi `SpigotConfig.init(tempFile)` mà chưa khởi tạo `CraftServer` (`Bukkit.getServer() == null`), `Bukkit.getLogger()` (`return server.getLogger()`) sẽ ném `NullPointerException` không chỉ ở `ulyxRaiseMovementDefault` mà còn ngay trong `nettyThreads()` (`SpigotConfig.java:202`) và `playerSample()` (`SpigotConfig.java:239`).
- Mọi điểm ghi log trong `SpigotConfig.java` đều kiểm tra `Bukkit.getServer() != null ? Bukkit.getLogger() : Logger.getLogger("SpigotConfig")` trực tiếp tại chỗ (inline), **không sinh thêm bất kỳ method hay field phụ nào**, đảm bảo:
  - Khi chạy server thật (`Bukkit.getServer() != null`): hành vi giống hệt Paper `#133` 100%.
  - Khi chạy unit test (`Bukkit.getServer() == null`): `SpigotConfig.init(tempFile)` chạy sạch không `NPE` và phát log qua `java.util.logging.Logger.getLogger("SpigotConfig")` để test bắt và đối chiếu trực tiếp.

---

## 4. Kiểm Chứng Khớp Bytecode ASM Với Paper `#133`

`tools-sv/MovementDefaultsRegression.java` mở trực tiếp `work/latest.jar` (Paper `#133` gốc) và `work/source.jar` (sau khi biên dịch `SpigotConfig.java` và chạy `BrandOutput`) bằng ASM `ClassReader` và xác nhận:

1. **Không phát sinh inner/anonymous class:** không có `org/spigotmc/SpigotConfig$*.class` trong cả hai JAR.
2. **Header & toàn bộ 36 trường (`FieldSig`):** `version` (`65`, Java 21), `access` (`ACC_PUBLIC | ACC_SUPER`), `superName`, `interfaces`, và danh sách 36 trường khai báo (tên, descriptor, `access`, generic `Signature`, `ConstantValue`) khớp **100%** giữa `work/latest.jar` và `work/source.jar`.
3. **Toàn bộ phương thức:**
   - Không mất bất kỳ phương thức nào trong 34 phương thức gốc của Paper `#133`, và toàn bộ `(access, signature, exceptions)` của 34 phương thức gốc khớp tuyệt đối (`ApiCheck` báo `Missing named-class symbols: 0`).
   - Phương thức mới duy nhất là `ulyxRaiseMovementDefault(Ljava/lang/String;D)V` với cờ `ACC_PRIVATE | ACC_STATIC`.
4. **Tương thích `BrandOutput`:**
   - Trong `work/latest.jar`, `SpigotConfig.init(Ljava/io/File;)V` nạp chuỗi `"This is the Spigot configuration file for Paper.\n..."`.
   - Trong `work/source.jar`, `BrandOutput` đã viết lại `ldc` trong `init(Ljava/io/File;)V` thành `"This is the Spigot configuration file for UlyxSpigot.\n..."` và `"questions related to UlyxSpigot,"`, không còn sót `"for Paper."` hay `"related to Paper,"`.
5. **Thứ tự lệnh nhân trong `ServerGamePacketListenerImpl.class`:**
   - Xác nhận đủ 2 vị trí `GETSTATIC SpigotConfig.movedTooQuicklyMultiplier:D` chuyển từ thứ tự kết hợp trái (`firstDmul < DLOAD < lastDmul`) trong `work/latest.jar` sang đúng chuỗi `[ILOAD, I2D, DLOAD, DMUL, DMUL, INVOKESTATIC Mth.square(D)D, INVOKESTATIC Math.max(DD)D]` trong `work/source.jar`, và đủ 2 vị trí `GETSTATIC SpigotConfig.movedWronglyThreshold:D` theo sau bởi `DCMPL`.

---

## 5. Bằng Chứng Thực Thi CI Trên GitHub Actions

- **Workflow:** `.github/workflows/ci.yml` (`workflow_dispatch` trên nhánh `agent/s20-movement`)
- **Run ID:** [`51852688354`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51852688354) — Kết quả: **`success`** (`1m45s`)
- **Commit kiểm chứng:** `122fad5b1c3a5c3766909ef998cf87212f0114f2` (`short_commit = 122fad5b1c3a`)
- **Artifact sinh ra:** `UlyxSpigot-0.1.0-122fad5b1c3a` (`jar_sha256 = e19ce9024457b64914ecafe54fd426e8a13a427cbbe97d5412f542d2d7ea210c`, `built_utc = 2026-12-25T21:48:13Z`)

Trích log thực tế từ runner `ubuntu-latest`:
```text
2026-12-25T21:47:21.3211136Z Missing named-class symbols: 0
2026-12-25T21:47:21.4634024Z Missing named-class symbols: 0
2026-12-25T21:47:23.4409799Z Verified: 474
2026-12-25T21:47:26.0529120Z Compiled 154 server sources and SIMD API
...
2026-12-25T21:48:07.9732838Z PASS: bStats test mode, opt-out precedence, config preservation and metrics toggle
2026-12-25T21:48:13.3016305Z [21:48:13 INFO]: [STDOUT]: PASS: SpigotConfig ASM parity, ServerGamePacketListenerImpl (i * speed) bytecode, 4 spigot.yml migration states and IEEE-754 movement math
2026-12-25T21:48:13.4932262Z short_commit=122fad5b1c3a
2026-12-25T21:48:13.4933384Z jar_sha256=e19ce9024457b64914ecafe54fd426e8a13a427cbbe97d5412f542d2d7ea210c
```
