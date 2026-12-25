# UlyxSpigot — điểm tích hợp và pipeline bản vá

Tài liệu này thay cho bản đồ điểm tích hợp cũ ở thư mục cha (chỉ liệt kê
`custom class → file đích`). Nguồn sự thật hiện tại là các tệp vá trong
`paper-server/patches/sources/` cộng với mã Java tùy chỉnh trong
`paper-server/src/main/java/org/ulyxspigot/ulyxspigot/` (và bản gương
`fork/src/main/java/`). Khi một hook đổi chỗ, hãy sửa patch tương ứng thay
vì sửa danh sách tĩnh ở đây.

## Cách bản build tùy chỉnh hoạt động

1. `tools-sv/materialize.py` tải các phụ thuộc đã ghim theo SHA-256 (gồm
   Vineflower, checker-qual, annotations, jsr305 và `bstats-base` 3.2.1),
   giải nén (decompile) đúng các lớp liệt kê trong `tools-sv/paper.list` và
   `tools-sv/extra.list` từ JAR Paper #133 đã ghim, rồi áp dụng từng patch
   `paper-server/patches/sources/<class>.java.patch` với `patch --fuzz=0`.
2. `source-build.py` biên dịch các nguồn trong `tools-sv/sources.txt`
   (hạng mục đã sinh ra từ bước 1 cộng Java tùy chỉnh trực tiếp), chạy
   `BrandOutput` để đổi nhãn hiển thị, trộn các lớp `org.bstats` đã biên
   dịch sẵn vào server JAR kèm giấy phép MIT, rồi đóng gói bằng
   `tools-sv/package.py`.
3. Toàn bộ cây nguồn Paper đầy đủ trong `paper-api/src` và
   `paper-server/src` chỉ là tham chiếu/bản ghi metadata Gradle. Bản build
   tùy chỉnh **không** biên dịch toàn bộ cây đó; nó giữ nguyên các lớp chưa
   sửa từ bản phát hành Paper đã ghim.

Thư mục `work/` và `smoke/` là đầu ra sinh tự động, bị loại khỏi Git và được
tạo lại ở mỗi lần build (trên GitHub Actions khi làm CI).

## Các hệ thống tùy chỉnh và mặc định

| Hệ thống | Mặc định | Ghi chú |
| --- | --- | --- |
| `asynchronous.data-saving` | bật | Nén/ghi snapshot người chơi độc lập theo thứ tự UUID trên worker có thứ tự. Đây là hệ thống async duy nhất bật mặc định. |
| `asynchronous.tracker`, `mob-spawning`, `packet-sending`, `chunks-sending`, `pathfinding`, `inventory-updates`, `world-ticking` | tắt | Thực nghiệm; chỉ tính toán trên snapshot, các sự kiện và thay đổi trạng thái vẫn ở thread tick. Bật riêng lẻ sau khi đo. |
| `metrics.enabled` (bStats 36282) | bật | Gửi ẩn danh mỗi 30 phút từ thread daemon của bStats; thoát bằng `metrics.enabled: false` hoặc `enabled: false` trong `plugins/bStats/config.yml`. Thuộc tính hệ thống `ulyxspigot.metrics.test=true` tắt hoàn toàn. |
| Giới hạn redstone/vật phẩm (`limiters.*`) | phần lớn tắt | Chỉ bật khi đã đo với farm thật. |
| Virtual threads cho scheduler/chat | bật một phần | Xem `performance.virtual-threads.*` trong `ulyxspigot.yml`. |

Không bao giờ đặt cấu hình benchmark vào mặc định phát hành. Xem
[PERFORMANCE.md](PERFORMANCE.md) để biết phạm vi từng khóa,
[UNIVERSE.md](UNIVERSE.md) để đối chiếu UniverseSpigot, và
[WORLD-TICKING.md](WORLD-TICKING.md) cho quyền sở hữu tick theo world.

## Vòng đời metrics

`UlyxMetrics.start()` được gọi ngay sau dòng `Done (...)` trong
`MinecraftServer.runServer()` (patch `MinecraftServer.java.patch`), và
`UlyxMetrics.shutdown()` được gọi trong `stopServer()` cùng các worker async
khác. Việc khởi tạo không bao giờ được làm hỏng quá trình khởi động: mọi lỗi
đều bị bắt, ghi log cảnh báo và tắt metrics.

## Bản gương `fork/`

`fork/src/main/java` là bản sao phục vụ đối chiếu của mã tùy chỉnh. Nó không
tham gia bản build tùy chỉnh. Khi sửa tệp gốc trong `paper-server/src`, hãy
đồng bộ lại các tệp tương ứng trong `fork/` (gồm cả `UlyxMetrics.java` và
`ulyxspigot.yml`).
