# Kiểm toán tích hợp Purpur & tách nhánh theo phiên bản — 27/12/2026

## Tổng quan

UlyxSpigot được chuyển đổi từ bố cục đa thư mục (`1.21.11/` & `26.2/` trên `main` dựa trên Paper) sang mô hình **một nhánh cho một phiên bản Minecraft** (giống `PurpurMC/Purpur`), đồng thời rebase trực tiếp lên **Purpur** (giấy phép MIT):

- **`ver/1.21.11`**: Purpur `#2568` (JDK `21`, protocol `774`, Spigot `config-version: 12`, Purpur `config-version: 47`).
- **`ver/26.2`**: Purpur `#2633` (JDK `25`, protocol `776`, Spigot `config-version: 13`, Purpur `config-version: 49`).
- **`main`**: nhánh điều hướng nhẹ & tài liệu chung (không chứa thư mục nguồn `1.21.11/`, `26.2/`, `src/`, `patches/`, `api-src/` và `0` tệp `.jar`).

## Thông số upstream đã ghim

| Trường | `ver/1.21.11` | `ver/26.2` |
| --- | --- | --- |
| Upstream Purpur | `PurpurMC/Purpur@ver/1.21.11` `#2568` | `PurpurMC/Purpur@ver/26.2` `#2633` |
| Purpur commit | `f57bd8659b5c3cbaf03984ee5a8ecdcc0849040a` | `3f5d9c0e80b56812c1694e014d44fabf540a4cad` |
| Paper base tương ứng | `#133` (`STABLE`, `55000b168182ade302b22cdcd118e8d11547fb89`) | `#135` (`STABLE`, `e4d6dfd1597968e78a3d405dce73d1d1f14a4b81`) |
| API v2 URL | `https://api.purpurmc.org/v2/purpur/1.21.11/2568/download` | `https://api.purpurmc.org/v2/purpur/26.2/2633/download` |
| Clip JAR | `purpur-1.21.11-2568.jar` | `purpur-26.2-2633.jar` |
| Clip SHA-256 | `ee199511bf0a970ee8459fe3a351703fec37293f00bc2de1c5cb746c7e4acc34` | `41f7c0535c1cec47ede48d25c8d9bd7f053d4dc44f87293e5a007314dbcfc32c` |
| Clip MD5 | `b8d5402ef8e38bf60cabc6eeddb3fa18` | `3f3c933f2d518af98571c7461fa42278` |
| Server JAR SHA-256 | `34ad0d95aa1210df89def3b344bd57d09a2fe497156876772103baea96d8df21` | `acfc5161cbc9badbe5666fef28f8e9958ef987b553f06b2c05a383c0b4e627d1` |
| Vineflower | `1.11.2` (`vf1112.jar`) | `1.12.0` (`vf1120.jar`) |
| Số patch / nguồn server / API | `122` / `170` (`42` `src/main/java/`) / `5` | `122` / `169` (`42` `src/main/java/`) / `5` (+ `13` `test-src/`) |
| Output JAR | `UlyxSpigot-1.21.11-0.1.0.jar` | `UlyxSpigot-26.2-0.1.0.jar` |
| Release tag format | `ulyxspigot-1.21.11-0.1.0-<shortsha>` (3 assets) | `ulyxspigot-26.2-0.1.0-<shortsha>` (3 assets) |

## Các thay đổi tích hợp chính

1. **Giữ trọn vẹn `purpur.yml` & Purpur API**: `PurpurConfig` + `PurpurWorldConfig` sinh `purpur.yml` tại gốc server (`settings.server-mod-name` lấy mặc định từ `ServerBuildInfo.buildInfo().brandName()` = `UlyxSpigot`), cùng `/purpur`, `/tpsbar` và các lệnh Purpur khác; tương thích đồng thời với `ulyxspigot/ulyxspigot.yml`, `pufferfish.yml`, `spigot.yml`, và `config/paper-world-defaults.yml`.
2. **`PurpurVersionFetcher` override**: `src/main/java/org/purpurmc/purpur/PurpurVersionFetcher.java` giữ nguyên interface `VersionFetcher`, trả về `distance() == -2` và trỏ cập nhật về repo UlyxSpigot (không truy vấn upstream Purpur).
3. **Hạ tầng build/đóng gói/quét brand & updater**: `tools-sv/package.py`, `tools-sv/BrandScan.java`, `source-build.py` nhận diện `/purpur-api/`; `tools-sv/jdk_util.py` hỗ trợ `version.json` đơn phiên bản tại gốc; `update-purpur.py` dùng Purpur API v2.
4. **Kiểm tra `ROADMAP.md`**: cả `9/9` khối ```` ```prompt ```` nguyên văn đã được xác minh khớp byte-for-byte với `main` trước đó (cũng được khóa tự động trong `.github/workflows/main-docs-check.yml`).

## Kết quả xác minh (điền sau khi hoàn tất local & CI)

| Hạng mục | `ver/1.21.11` | `ver/26.2` | `main` |
| --- | --- | --- | --- |
| Final commit SHA | `868662384243ca1ef22de90a1e4db556a3989536` | `b26109b0f215760fb0b36bd544fcee15165a870e` | committed on `main` (docs-only) |
| Local `build.py` (`ApiCheck`, `Verify`) | PASS (`Missing named-class symbols: 0` on server & `purpur-api`, `Verified: 529`, `--version = 0.1.0`) | PASS (`Missing named-class symbols: 0` on server & `purpur-api`, `Verify` PASS, `--version = 0.1.0`) | N/A |
| Output JAR size & SHA-256 | `61,587,545 B` local (`fed6275b...31ae`) / `61,588,292 B` CI release | `72,118,192 B` local (`549d4c02...493d`) / `72,118,675 B` CI release | N/A |
| Local `test.py` (`24` suites) | `24/24 PASS` (`PurpurIntegrationRegression`: `123` leaf keys, `FurnaceRegression`: `5.37x` speedup) | `24/24 PASS` (`PurpurIntegrationRegression`: `124` leaf keys) | N/A |
| `update-purpur.py --check` | `UP_TO_DATE` (`#2568`, `SUCCESS`) | `UP_TO_DATE` (`#2633`, `SUCCESS`) | N/A |
| GitHub Actions CI run ID & status | `CI` `52095455537` (`success`), `Bootstrap` `52095470678` (`success`), `Multi-World` `52095478042` (`success`), `Anti-Xray` `52095485217` (`success`) | `CI` `52095460840` (`success`), `Bootstrap` `52095474078` (`success`), `Multi-World` `52095481730` (`success`) | `main-docs-check.yml` triggered on push |
| Release tag & 3 verified assets | `ulyxspigot-1.21.11-0.1.0-868662384243` (`Release` `52095455585`, 3 assets) | `ulyxspigot-26.2-0.1.0-b26109b0f215` (`Release` `52095460886`, 3 assets) | N/A |

## Bảo toàn release lịch sử & điều kiện an toàn

- `VERSION` cố định `0.1.0`.
- `git ls-files "*.jar"` rỗng (`0` tệp) trên cả ba nhánh (`ver/1.21.11`, `ver/26.2`, `main`).
- Không ghi đè bất kỳ release lịch sử nào (`universespigot-1.21.11-hmm`, `ulyxspigot-0.1.0-c1ab584d9dcf`, `ulyxspigot-0.1.0-cf9ea71e517e`, ...).
- Live disposable boot verification: `ver/1.21.11` sinh `D-purpur.yml` (`60,445 B`, `2,002` dòng, `server-mod-name: UlyxSpigot`, `tps-catchup: true`, `config-version: 47`), `0` `\bPaper\b` hit, `MultiWorldParallelProbe` PASS (`parallelTicks=88`, `barrierOps=352`, `lastBarrierUs=16.4`); `ver/26.2` sinh `D-purpur.yml` (`64,235 B`, `2,179` dòng, `server-mod-name: UlyxSpigot`, `tps-catchup: true`, `config-version: 49`), `0` `\bPaper\b` hit, `MultiWorldParallelProbe` PASS (`parallelTicks=88`, `barrierOps=352`, `lastBarrierUs=9.3`).
