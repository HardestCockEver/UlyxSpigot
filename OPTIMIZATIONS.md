# UlyxSpigot — điểm tích hợp và pipeline bản vá (Đa phiên bản)

Cập nhật 27/12/2026. Nguồn sự thật hiện tại là từng thư mục phiên bản (`1.21.11/` và `26.2/`) cùng bộ công cụ dùng chung `tools-sv/`.

## Cách bản build tùy chỉnh hoạt động

1. `build.py` / `source-build.py --mc <1.21.11|26.2|all>` đọc `<mc>/version.json` để xác định Paper build, JDK yêu cầu (`21` cho `1.21.11`, `25` cho `26.2`) và Vineflower tương ứng (`1.11.2` / `1.12.0`).
2. `tools-sv/materialize.py` tải các phụ thuộc đã ghim SHA-256 (Vineflower, `checker-qual`, `annotations`, `jsr305`, `bstats-base` 3.2.1), giải nén đúng các lớp trong `<mc>/lists/paper.list` + `<mc>/lists/extra.list`, rồi áp toàn bộ `<mc>/patches/sources/*.patch` (`122` patch mỗi phiên bản) với `patch --fuzz=0 --binary`.
3. `source-build.py` biên dịch các nguồn trong `<mc>/lists/sources.txt` (`169` lớp server cho `1.21.11`, `168` lớp server cho `26.2` — bỏ `CraftItemStack` chưa patch trên `26.2`, cộng `5` lớp API SIMD/Map mỗi phiên bản), chạy `ApiCheck` (`0` thiếu symbol), `BrandOutput` (tự động bỏ qua các lớp đã bị Paper xóa như `PluginRemapper` trên `26.2`), `Verify` (`520` lớp trên `1.21.11`, `506` lớp trên `26.2`), trộn `org.bstats` kèm giấy phép MIT, và đóng gói thành `UlyxSpigot-<mc>-0.1.0.jar`.

Thư mục `work/<mc>/` và `smoke/<mc>/` là đầu ra sinh tự động và bị `.gitignore` loại bỏ.

## Các hệ thống tùy chỉnh và mặc định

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
| Virtual threads (`performance.virtual-threads.*`) | bật một phần | Xem `ulyxspigot.yml` của từng phiên bản. |

Không bao giờ đặt cấu hình benchmark vào mặc định phát hành. Xem [PERFORMANCE.md](PERFORMANCE.md) để biết phạm vi từng khóa, [UNIVERSE.md](UNIVERSE.md) để đối chiếu UniverseSpigot, và [WORLD-TICKING.md](WORLD-TICKING.md) cho kiến trúc tick song song.

## Điểm khác biệt chính giữa `1.21.11` và `26.2`

- **6 lớp đổi tên trên `26.2`:** `MSPTCommand → PaperMSPTCommand` (chuyển sang Brigadier), `criterion/SimpleCriterionTrigger → triggers/SimpleCriterionTrigger`, `monster/Slime → monster/cubemob/Slime`, `FarmBlock → FarmlandBlock`, `SpreadingSnowyDirtBlock → SpreadingSnowyBlock`, `EndDragonFight → EnderDragonFight`.
- **`ChunkPos` là `record`:** dùng `.x()`, `.z()`, `ChunkPos.pack(x, z)`.
- **`SavedDataStorage` / `ChunkMap`:** `DimensionDataStorage` đổi thành `SavedDataStorage` (khởi tạo trong `MinecraftServer.createLevel`), `trackerEntities` chuyển từ `ServerEntityLookup` sang `ChunkMap` (mở qua `ulyx$trackerEntities()`).
- **`MinecraftServer.fatalException`:** Paper `26.2` bỏ `fatalException` tĩnh và thay bằng `chunkSystemCrash`; UlyxSpigot bổ sung lại `fatalException`/`managedBlock` kiểm tra cả hai để worker crash đánh thức coordinator ngay lập tức.
- **Spigot `config-version`:** `1.21.11` giữ `12`, `26.2` giữ `13`.
- **Protocol:** `1.21.11` = `774`, `26.2` = `776`.
- **`CraftItemStack`:** bỏ khỏi `26.2/lists/` để giữ nguyên `.class` gốc của Paper `26.2` (không có patch).
- **`BlockEntityInfo`:** `private static class` trong `26.2` (truy cập qua reflection trong `26.2/test-src/ChunkWireRegression.java`).

## Vòng đời metrics

`UlyxMetrics.start()` được gọi ngay sau dòng `Done (...)` trong `MinecraftServer.runServer()`, và `UlyxMetrics.shutdown()` được gọi trong `stopServer()` cùng `UlyxParallelWorldTicker.shutdown(...)` và các worker async khác. Mọi lỗi metrics đều bị bắt, ghi cảnh báo và không làm hỏng khởi động/tắt server.
