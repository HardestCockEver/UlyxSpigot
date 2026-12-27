# UlyxSpigot — điểm tích hợp và pipeline bản vá (`ver/1.21.11`)

Cập nhật 27/12/2026. Nhánh đơn phiên bản `ver/1.21.11` đặt toàn bộ nguồn sự thật tại gốc repo (`version.json`, `lists/`, `patches/sources/`, `src/`, `api-src/`) cùng bộ công cụ dùng chung `tools-sv/`.

## Cách bản build tùy chỉnh hoạt động

1. `build.py` / `source-build.py` đọc `version.json` tại gốc để xác định upstream **Purpur `#2568`** (`f57bd8659b5c3cbaf03984ee5a8ecdcc0849040a`, Paper `#133`), JDK yêu cầu (`21`), và Vineflower `1.11.2`.
2. `tools-sv/materialize.py` tải các phụ thuộc đã ghim SHA-256 (Vineflower, `checker-qual`, `annotations`, `jsr305`, `bstats-base` 3.2.1), giải nén đúng các lớp trong `lists/paper.list` (`124` lớp) + `lists/extra.list` (`5` lớp), rồi áp toàn bộ `patches/sources/*.patch` (`122` patch) với `patch --fuzz=0 --binary`.
3. `source-build.py` biên dịch các nguồn trong `lists/sources.txt` (`170` nguồn server gồm `41` lớp UlyxSpigot + `src/main/java/org/purpurmc/purpur/PurpurVersionFetcher.java`, cộng `5` lớp API SIMD/Map), chạy `ApiCheck` (`0` thiếu symbol), `BrandOutput`, `Verify` (`-Xverify:all`), trộn `org.bstats` kèm giấy phép MIT, và đóng gói thành `UlyxSpigot-1.21.11-0.1.0.jar`.

Thư mục `work/1.21.11/` và `smoke/1.21.11/` là đầu ra sinh tự động và bị `.gitignore` loại bỏ.

## Tối ưu & cấu hình Purpur (`purpur.yml`)

Trên nền Purpur `#2568`, toàn bộ các tùy chọn tối ưu hóa và tinh chỉnh gameplay của Purpur (`PurpurConfig` `config-version: 47` và `PurpurWorldConfig`) có sẵn tại **`purpur.yml`** ở thư mục gốc server, song song với `ulyxspigot/ulyxspigot.yml`, `pufferfish.yml`, `spigot.yml` (`config-version: 12`), và `config/paper-world-defaults.yml`. `settings.server-mod-name` lấy mặc định từ `ServerBuildInfo.buildInfo().brandName()` (`UlyxSpigot`).

## Các hệ thống tùy chỉnh UlyxSpigot và mặc định

| Hệ thống | Mặc định | Ghi chú |
| --- | --- | --- |
| `asynchronous.data-saving` | bật | Nén/ghi snapshot người chơi độc lập theo thứ tự UUID trên worker có thứ tự. Đây là hệ thống async duy nhất bật mặc định. |
| `experimental.parallel-world-ticking.enabled` | tắt | Tick nhiều world song song theo mô hình Dynamic Per-Tick World Lease (`UlyxParallelWorldTicker`, `UlyxWorldTickThread`, `CrossWorldBarrierQueue`) kèm cô lập scratch state theo world. Xem [WORLD-TICKING.md](WORLD-TICKING.md). |
| `asynchronous.tracker`, `mob-spawning`, `packet-sending`, `chunks-sending`, `pathfinding`, `inventory-updates`, `world-ticking` | tắt | Thực nghiệm; `asynchronous.world-ticking.*` là khóa cũ đã ngừng sử dụng, thay bằng `experimental.parallel-world-ticking.*`. |
| `performance.collect-world-mspt` | tắt | Chỉ thu thập số đo MSPT theo world cho `/ulyx mspt world` (không kích hoạt song song hóa). |
| `anti-xray.*` (`block-entities`, `line-of-sight`, `mining-alerts`) | tắt | Ba lớp mở rộng Anti-Xray tùy chọn; engine Anti-Xray có sẵn được tối ưu bit-identical (`0 B` cấp phát trong `obfuscate`). |
| `performance.idle-furnace-backoff.enabled` | tắt | Backoff lũy thừa tới `max-ticks: 40` cho lò rảnh/kẹt với 12 cổng đánh thức `0-tick`. |
| `metrics.enabled` (bStats `36282`) | bật | Gửi ẩn danh mỗi 30 phút từ daemon thread của bStats; tắt bằng `metrics.enabled: false`, `plugins/bStats/config.yml`, hoặc `-Dulyxspigot.metrics.test=true`. |
| Giới hạn redstone/vật phẩm (`limiters.*`) | phần lớn tắt | Chỉ bật khi đã đo với farm thật. |
| Virtual threads (`performance.virtual-threads.*`) | bật một phần | Xem `src/main/resources/configurations/ulyxspigot.yml`. |

Không bao giờ đặt cấu hình benchmark vào mặc định phát hành. Xem [PERFORMANCE.md](PERFORMANCE.md) để biết phạm vi từng khóa, [UNIVERSE.md](UNIVERSE.md) để đối chiếu UniverseSpigot, và [WORLD-TICKING.md](WORLD-TICKING.md) cho kiến trúc tick song song.

## Ghi chú riêng nhánh `ver/1.21.11`

- **Spigot `config-version`:** `12` · **Purpur `config-version`:** `47` · **Protocol:** `774`.
- **`PurpurVersionFetcher`:** override tại `src/main/java/org/purpurmc/purpur/PurpurVersionFetcher.java` (`distance() == -2`, không truy vấn build Purpur upstream).
- **Regression:** `python3 test.py` chạy `24` suite (gồm `PurpurIntegrationRegression`).
- Nhánh chị em [`ver/26.2`](https://github.com/HardestCockEver/UlyxSpigot/tree/ver/26.2) quản lý toàn bộ khác biệt API/mapping của Minecraft `26.2` (Purpur `#2633`, JDK `25`, protocol `776`, Spigot `config-version: 13`, Purpur `config-version: 49`).

## Vòng đời metrics

`UlyxMetrics.start()` được gọi ngay sau dòng `Done (...)` trong `MinecraftServer.runServer()`, và `UlyxMetrics.shutdown()` được gọi trong `stopServer()` cùng `UlyxParallelWorldTicker.shutdown(...)` và các worker async khác. Mọi lỗi metrics đều bị bắt, ghi cảnh báo và không làm hỏng khởi động/tắt server.
