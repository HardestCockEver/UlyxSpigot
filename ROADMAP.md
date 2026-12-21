# UlyxSpigot — kế hoạch và điểm tiếp tục

Cập nhật 21/12/2026. Mốc mã đã kiểm thử: [`66cb578`](https://github.com/HardestCockEver/UlyxSpigot/commit/66cb578578b0c2bcf967c0f600c61df455e26f0b). Giữ **0.1.0** trong `VERSION`; phân biệt các lần build bằng commit. Minecraft Java 1.21.11, Paper #133.

## Bắt đầu lại sau compact

1. Kiểm tra `git status -sb` và `git log -3 --oneline` ở clone `UlyxSpigot-git`, nhánh `main`. Nếu HEAD đã đổi, đối chiếu thay đổi từ mốc trên trước khi làm tiếp.
2. **Tiếp theo: mục 3, đo chi phí sao chép chunk trước khi sửa.** Khi đo lại tracker, thử nhiều mật độ và di chuyển xuyên chunk để hiệu chỉnh ngưỡng. Điện thoại chỉ sửa mã, điều phối và nhận file; VPS build, test và chạy bot, KingHost chạy server benchmark.
3. Sửa mã trên điện thoại, build và chạy test nặng trên VPS. Đo tải thực trên KingHost bằng world tạm. Tại lần kiểm tra cuối, host đã khôi phục JAR cũ, 14 plugin, 16 tệp cấu hình/dữ liệu và trạng thái offline. Kiểm tra lại trước lần thử mới. **Không áp dụng cấu hình benchmark vào mặc định hoặc server chính.**
4. Sau mỗi đợt, cập nhật file này với commit đã đo, kết quả, lỗi còn mở và việc tiếp theo. Không lưu khóa, thông tin đăng nhập, world, JAR hoặc log riêng vào Git.

## Thứ tự ưu tiên

- [x] **1. Shared Tracker Snapshot.** Ngoài chia sẻ theo danh sách đã có, mỗi người chơi chỉ chụp một lần trong mỗi lượt của world. Kiểm tra lại điều kiện sau event. Worker chỉ nhận dữ liệu hình học.
- [x] **2. Adaptive Async Threshold.** Ngưỡng thử 5.625 cặp entity–viewer từ sân 75 bot; bỏ qua tải nhỏ, worker bận và nghỉ 20 lượt khi dưới nửa số cặp có kết quả đúng hạn. Không chờ worker. Đây chưa phải ngưỡng tối ưu đã chứng minh.
- [ ] **3. Chunk Snapshot Optimization.** Giảm sao chép section rỗng/trùng; kiểm tra byte mã hóa, ánh sáng, NBT, anti-xray theo người chơi, thứ tự packet khi unload, teleport và đổi giao thức.
- [ ] **4. Redstone và observer.** Đo cập nhật hàng xóm, piston, hopper đầy/rảnh; giữ thứ tự tín hiệu, cooldown, sự kiện plugin và số lượng item sau restart. Không đổi độ chính xác farm để lấy TPS.
- [ ] **5. Async Pathfinding.** Chọn lời gọi cho phép trả kết quả trễ. Chụp địa hình có giới hạn trên tick thread, hủy yêu cầu cũ, kiểm tra lại đường trước khi dùng. API cần kết quả ngay vẫn chạy đồng bộ.
- [ ] **6. Parallel World Ticking.** Theo [WORLD-TICKING.md](WORLD-TICKING.md): tách trạng thái hopper và activation, xử lý quyền sở hữu chunk, Bukkit event, portal, unload, lưu và shutdown. Thử nhiều world trước khi mở tùy chọn. `collect-world-mspt` chỉ đo thời gian.
- [ ] **7. Đối chiếu UniverseSpigot.** Xem [UNIVERSE.md](UNIVERSE.md) và [PERFORMANCE.md](PERFORMANCE.md). Ưu tiên sai lệch tái hiện được. Kiểm tra thêm giới hạn stack potion, offhand, cache cấu hình world và cache rail. Mỗi khóa phải có nơi dùng và test hành vi.
- [ ] **8. Benchmark từng thay đổi.** Áp dụng ngay từ mục 1. Lặp A/B xen kẽ sau khi làm nóng JVM, giữ cùng seed, JAR, plugin, tham số RAM và tải. Đo thêm khi người chơi đi qua biên chunk. Tăng tới 100 khi giữ được đủ client; không coi số kết nối yêu cầu là số người chơi thực.

## Tracker — 21/12/2026, sau 63fd91b

KingHost, cùng sân như dưới, bật/tắt riêng worker bằng `reconfigure` theo thứ tự A/B/B/A, mỗi lượt 360 tick đi bộ + 360 tick farm. Bản đo CTBase trước sửa: 2–3 danh sách/tick, 150–225 snapshot người xem, khoảng 97,6% phép kiểm tra dùng kết quả worker. CTShared có bộ đếm tạm: 75 snapshot/lượt gửi với hai danh sách; chi phí chụp + submit ở các pha nóng khoảng 44–73 µs/tick so với 32–39 µs/tick trước sửa. MSPT farm bật/tắt 13,42/12,53. Không tính các lượt chủ động bỏ qua là worker trễ.

CTFinal2 (JAR SHA-256 `92c60129bea8a03cc22f455ce1a1c5a9e7b0559822a6bad7b396a7759598d4a6`, bỏ bộ đếm, đổi tra cứu identity): 75 bot đủ 8 pha, 19,96–20 TPS. Tắt/bật: đi bộ 11,904/11,864 MSPT; farm 14,276/13,578; tick >50 ms 5/1; GC 115/108 ms. p95 farm tắt 23,602 và 22,750, bật 22,710 và 18,361; p99 tắt 52,089 và 33,441, bật 35,911 và 37,618 ms. Kết quả dao động giữa các lượt, giữ mặc định tắt. Hủy tracking, ghép lại, hide/show, teleport armor stand và kiểm tra vị trí piston đều qua. VPS xác minh 473 class, regression và bảo toàn item qua restart.

## Mốc so sánh đã có

Mineflayer, 75 client trong cùng chunk, di chuyển có vật lý và đổi hướng ngẫu nhiên trên sân phẳng, view 6, simulation 4, nén mạng 256 trong bài thử. World riêng, không chạy 14 plugin thật. Mỗi cấu hình có 2 đoạn di chuyển và 2 đoạn vừa di chuyển vừa chạy farm, mỗi đoạn 360 tick. Farm: 128 sticky piston, 128 observer, 128 hopper.

| Lượt | Mã | Cấu hình tạm | Đi bộ (MSPT) | Đi bộ + farm (MSPT) | Tick >50 ms / 1.440 |
|---|---|---|---:|---:|---:|
| CA3 | `8333ba0` | Đối chứng | 11,98 | 13,97 | 2 |
| CV1 | `8333ba0` | Bật toàn bộ virtual threads, prestart và `experimental.reduceChunkMidTickTaskExecution` | 11,35 | 13,33 | 5 |
| CVS2 | `8333ba0` | CV1 + lọc tiếng piston và hạt gần spawner | 11,88 | 13,90 | 3 |
| CVSX3 | `66cb578` | CVS2 + tracker, mob-spawning, chunks-sending, packet-sending | 13,30 | 14,70 | 1 |

Đạt khoảng 20 TPS. Mỗi đoạn farm ghi nhận 3.840 lần đẩy, 3.840 lần kéo, 7.680 xung observer, không phát hiện sai vị trí block. Khác build và nhiều tùy chọn thay đổi cùng lúc nên chưa thể quy nguyên nhân tăng MSPT cho riêng tracker. Mốc ổn định là **75**, chưa xác nhận 100. Cần kiểm tra riêng tác động với plugin thật trên bản sao.

## Kiểm tra trước khi công bố

Chạy `python3 build.py`, `python3 test.py`, rồi `python3 tools-sv/integration/test_transfers.py /path/to/eula.txt` theo [README.md](README.md). Mốc trên đã biên dịch 152 nguồn server, xác minh 471 class, thử cấu hình 71 khóa performance, tracker, mob cap, codec chunk, Netty, bộ lọc âm thanh/hạt, teleport và bảo toàn 16 kim cương + 12 thỏi vàng sau restart. Đọc được khóa cấu hình không đồng nghĩa đã xác minh toàn bộ hành vi trong game.
