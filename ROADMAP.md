# UlyxSpigot — kế hoạch và điểm tiếp tục

Cập nhật 26/12/2026. Mốc tracker đã kiểm thử tham chiếu: [`1bfa398`](https://github.com/HardestCockEver/UlyxSpigot/commit/1bfa3983da1b7eb8ac2cb200e886e8ccaa67322d); đợt sau mốc đó gồm import cây cha, bStats 36282 và CI/release/KingHost trên GitHub Actions (lấy SHA hiện tại từ `git log`). Giữ **0.1.0** trong `VERSION`; phân biệt các lần build bằng commit. Minecraft Java 1.21.11, Paper #133.

## Bắt đầu lại sau compact

1. Kiểm tra `git status -sb` và `git log -3 --oneline` ở clone `UlyxSpigot-git`, nhánh `main`. Nếu HEAD đã đổi, đối chiếu thay đổi từ các mốc trên trước khi làm tiếp.
2. **Việc tiếp theo ngay:** CI và Release đã xanh từ commit `21e5188` (release `ulyxspigot-0.1.0-21e51886a8b5` với asset `UlyxSpigot-0.1.0.jar` + checksum; release cũ `universespigot-1.21.11-hmm` giữ nguyên). Secrets `KINGHOST_API_TOKEN`/`KINGHOST_SERVER_ID` đã cấu hình và `dry_run` xác thực được API, server đã được tắt qua API theo uỷ quyền; `deploy_test` lần đầu fail vì KingHost trả 405 cho `DELETE /files/delete` (đã sửa sang POST sau khi kiểm chứng trên file probe và xoá sạch dấu vết probe), `deploy_test` sau đó đã pass vòng đời chính (JAR mới ở lại làm `server.jar`, log đạt `Done`, server offline, `level-name` đã trả về `world`) nhưng để sót hai thư mục chiều `<world>_nether`/`_the_end` — đã xoá qua API và sửa script xoá cả ba thư mục của world tạm; đã chạy lại `deploy_test` và xác nhận sạch hoàn toàn (không còn thư mục `ulyxci-*` nào kể cả `_nether`/`_the_end`; `server.jar` trên KingHost là bản CI mới nhất, server để offline). Điện thoại chỉ sửa mã, điều phối và nhận file; mọi build/test nặng chạy trên GitHub-hosted runners. VPS cũ đã chết, không dùng nữa.
3. Cách test KingHost hiện tại: **không backup/khôi phục**. `server.jar` được thay bằng bản mới và để nguyên sau test; chỉ đổi `level-name` sang world tạm, chạy tới `Done` rồi dừng server, xoá riêng world tạm và trả `level-name` về cũ, cuối cùng server offline. Plugins, config và world gốc không di chuyển. Server phải đang offline trước khi test; nếu đang chạy thì dừng lại và báo cáo. **Không áp dụng cấu hình benchmark vào mặc định hoặc server chính.**
4. Sau khi hạ tầng ở mục 2 ổn định, quay lại **mục 3, đo chi phí sao chép chunk trước khi sửa.** Khi đo lại tracker, thử nhiều mật độ và di chuyển xuyên chunk để hiệu chỉnh ngưỡng.
5. Sau mỗi đợt, cập nhật file này với commit đã đo, kết quả, lỗi còn mở và việc tiếp theo. Không lưu khóa, thông tin đăng nhập, world, JAR hoặc log riêng vào Git.

## Thứ tự ưu tiên

- [x] **Import cây cha chọn lọc.** Đã nhập cây nguồn Paper đầy đủ, `fork/` (đồng bộ sang 0.1.0), `scripts/`, `test-plugin/`, `sv-source/` (decompile tham chiếu, ngoài build) và metadata Gradle; loại `smoke/`, `work/`, JAR runtime, `.github/` của cha và patch stack upstream. Xem [PROVENANCE.md](PROVENANCE.md) và [OPTIMIZATIONS.md](OPTIMIZATIONS.md).
- [x] **bStats 36282.** `UlyxMetrics` chạy trên thread daemon của bStats, opt-out bằng `metrics.enabled` và/hoặc `plugins/bStats/config.yml`, test mode không gửi mạng, có `MetricsRegression`.
- [x] **CI/release trên GitHub Actions.** Workflow CI build+test và upload artifact; workflow release từ `main` tạo release theo commit, không ghi đè release cũ.
- [x] **Workflow KingHost thủ công.** Chỉ chạy bằng tay, `dry_run` mặc định, `deploy_test` theo cơ chế thay JAR + world tạm ở mục Bắt đầu lại (secrets đã cấu hình; `deploy_test` đã chạy thật thành công, lần chạy lại xác nhận xoá sạch cả thư mục chiều của world tạm).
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

## Prompt đào sâu cho agent khác (dùng nguyên văn, mỗi prompt một phiên)

Cách dùng: sao chép đúng một khối prompt bên dưới vào phiên của agent khác. Mọi prompt đều giả định các ràng buộc chung này: điện thoại chỉ sửa mã/điều phối, build và test nặng chỉ chạy trên GitHub-hosted runners, VPS cũ không còn dùng, `VERSION` cố định `0.1.0` và phân biệt build bằng commit, không bao giờ ghi đè release cũ `universespigot-1.21.11-hmm`, không in hay commit bí mật, và không áp cấu hình benchmark vào mặc định phát hành. Về branding bootstrap: nếu lúc khởi động còn hiện chữ "Paper" thì phải sửa (xem Prompt 9); nếu kiểm tra kỹ bằng log thực tế mà không còn thì phải trả lời thẳng rằng người dùng nhầm ở điểm đó và dẫn bằng chứng, không tự sửa một vấn đề không tồn tại.

### Prompt 1 — Rà soát import và clean-build từ clone sạch

```prompt
Bạn là agent rà soát độc lập repo UlyxSpigot (Minecraft Java 1.21.11, Paper #133, VERSION cố định 0.1.0, nhận dạng build bằng Git commit).
Mục tiêu: chứng minh một clone sạch build được đúng như tài liệu mô tả, và mọi cây mã đã nhập đều có nguồn gốc rõ ràng.
Đọc đầu tiên: README.md, PROVENANCE.md, OPTIMIZATIONS.md, .gitignore, tools-sv/materialize.py, tools-sv/sources.txt, source-build.py.
Kiểm tra: (1) các cây đã nhập — paper-api/paper-server đầy đủ, sv-source (decompile tham chiếu, không phải nguồn chính thức, không vào build), fork/ (chỉ là bản gương, đã đồng bộ chưa), patches/sources (đang có bao nhiêu patch và có khớp sources.txt không); (2) .gitignore có giữ lại gradle/wrapper/gradle-wrapper.jar nhưng loại smoke/, work/, *.jar runtime, world và log hay không; (3) đường build phụ thuộc gì (JDK 21, Python, curl, patch) và có tự động tải đúng SHA đã ghim không, kể cả bstats-base 3.2.1.
Thực thi: kích hoạt workflow CI trên GitHub Actions từ clone sạch và báo cáo kết quả từng bước build/test, không build nặng trên điện thoại.
Đầu ra: bảng ba cột Đã khớp / Chưa khớp / Cần sửa, mỗi dòng kèm file:line; chỉ đề xuất sửa tối thiểu kèm lý do, không sửa hàng loạt.
```

### Prompt 2 — Cứng hoá CI và release

```prompt
Bạn là agent hạ tầng cho repo UlyxSpigot. Đọc .github/workflows/ci.yml và .github/workflows/release.yml cùng README.md mục GitHub Actions.
Ràng buộc cứng: release chỉ được tạo từ nhánh main (push hoặc workflow_dispatch thủ công từ main); tag theo commit dạng ulyxspigot-0.1.0-<short-sha>; tên asset giữ cố định UlyxSpigot-0.1.0.jar kèm .sha256 và build-info.txt; VERSION luôn là 0.1.0; tuyệt đối không ghi đè release đã tồn tại, kể cả universespigot-1.21.11-hmm (nếu tag đã có release thì bỏ qua êm).
Kiểm tra: quyền contents tối thiểu từng job, concurrency (CI huỷ lượt cũ, release xếp hàng không huỷ), timeout, upload-artifact khi thiếu file phải fail, release-notes có commit đầy đủ và checksum, và các đường chạy lại workflow (rerun) giữ nguyên tính idempotent.
Đầu ra: danh sách vấn đề kèm file:line và mức độ, rồi một diff tối thiểu để sửa; chạy workflow dispatch thử trên nhánh không phải main để xác minh nó bị chặn.
```

### Prompt 3 — Kiểm toán an toàn workflow KingHost

```prompt
Bạn là agent an toàn vận hành cho UlyxSpigot. Đọc tools-sv/kinghost_deploy_test.py và .github/workflows/kinghost-test.yml.
Nguyên tắc vận hành hiện tại (đừng đề xuất đổi ngược): KHÔNG backup/khôi phục KingHost. deploy_test thay server.jar bằng bản mới và để nguyên bản đó sau test; chỉ đổi level-name sang world tạm ulyxci-<run-id>; chạy tới khi log có Done ( rồi dừng server; xoá riêng world tạm; trả level-name về giá trị gốc; trạng thái cuối cùng của panel phải offline. Plugins, config và world gốc không được di chuyển hay ghi đè (ngoại trừ việc server tự ghi log/config khi khởi động). Server phải offline trước khi test — nếu đang chạy phải dừng lại báo cáo ngay, tuyệt đối không tự tắt máy chủ đang chạy thật.
Kiểm tra: workflow chỉ kích hoạt thủ công với dry_run mặc định; token/id chỉ qua secrets KINGHOST_API_TOKEN và KINGHOST_SERVER_ID, không bao giờ xuất hiện trong log hay artifact; các đường lỗi (mất mạng, upload fail, không thấy Done, stop chậm, xoá world fail, không trả được level-name) có để lại server ở trạng thái an toàn và báo rõ phần còn tồn không.
Đầu ra: bảng rủi ro file:line, mức ảnh hưởng, và sửa tối thiểu; kết thúc bằng checklist dry_run trước deploy_test cho người vận hành.
```

### Prompt 4 — Kiểm toán tích hợp bStats 36282

```prompt
Bạn là agent kiểm toán quyền riêng tư/hiệu năng cho tính năng metrics của UlyxSpigot (bStats service 36282).
Đọc: paper-server/src/main/java/org/ulyxspigot/ulyxspigot/metrics/UlyxMetrics.java, UlyxConfig.java, ulyxspigot.yml (mục metrics), patch MinecraftServer.java.patch, tools-sv/materialize.py (ghim SHA), source-build.py (nhúng lớp org.bstats) và licenses/BSTATS-LICENSE.txt.
Yêu cầu phải kiểm chứng từng ý: (1) opt-out hai lớp — metrics.enabled:false trong ulyxspigot.yml và enabled:false trong plugins/bStats/config.yml đều tắt được, và việc tạo file lần đầu không bao giờ ghi đè enabled:false hay serverUuid đã có; (2) UUID ổn định qua các lần khởi động; (3) thuộc tính -Dulyxspigot.metrics.test=true làm start() thành no-op hoàn toàn, không tạo MetricsBase và không có kết nối mạng; (4) dữ liệu được thu thập/gửi trên thread daemon của bStats (submitTaskConsumer null) chứ không qua Bukkit scheduler hay tick thread; (5) không sửa chu kỳ 30 phút và delay ngẫu nhiên khởi tạo của thư viện; (6) mọi lỗi metrics đều bị bắt và không làm hỏng quá trình khởi động hay tắt server.
Trình bày kết quả kiểm chứng kèm file:line, chạy MetricsRegression và PerformanceConfigRegression trên GitHub Actions, và nêu dữ liệu nào thực sự được gửi theo mã nguồn (không suy đoán).
```

### Prompt 5 — Đo và tối ưu sao chép chunk snapshot

```prompt
Bạn là agent tối ưu cho mục 3 của ROADMAP: chi phí sao chép chunk trước khi sửa, với nguyên tắc đo trước khi đụng mã.
Đọc: PERFORMANCE.md, codec liên quan tới ClientboundLevelChunkPacketData/ClientboundLevelChunkWithLightPacket trong các patch sources, và UlyxConfig các khoá liên quan chunks-sending.
Thiết kế phép đo A/B xen kẽ ABBA sau khi làm nóng JVM, cùng seed, cùng JAR, cùng plugin và tham số RAM, world tạm riêng: đo byte mã hoá của từng section (rỗng, trùng lặp, có dữ liệu), chi phí ánh sáng, NBT, anti-xray theo người chơi, thứ tự packet khi unload, và hành vi teleport/xuyên biên chunk. Ghi MSPT, số tick >50ms và GC theo từng đoạn.
Chỉ khi số đo chỉ ra điểm nghẽn mới đề xuất sửa nhỏ nhất; nêu rõ test hồi quy cần thêm cho từng trường hợp (section rỗng bị loại có an toàn với client không, ánh sáng có đúng sau sửa không).
Đầu ra: bảng số đo gốc, giả thuyết, phương án, và điều kiện để xoá cờ thực nghiệm; không áp cấu hình benchmark vào mặc định.
```

### Prompt 6 — Redstone và observer: đúng trước nhanh sau

```prompt
Bạn là agent phụ trách mục 4 của ROADMAP (redstone và observer) cho UlyxSpigot, với nguyên tắc không đổi độ chính xác farm để lấy TPS.
Đọc PERFORMANCE.md, WORLD-TICKING.md, các limiter trong org.ulyxspigot.ulyxspigot.limiters và các khoá redstone/hopper trong ulyxspigot.yml.
Lập kế hoạch đo riêng từng nhóm: cập nhật hàng xóm (neighbor updater), piston đẩy/kéo, observer phát xung, hopper đầy và hopper rảnh. Mỗi phép đo phải kiểm chứng đồng thời: thứ tự tín hiệu, cooldown, sự kiện plugin phát ra, và bảo toàn số lượng item sau restart (dùng lại integration test hiện có trong tools-sv/integration nếu phù hợp).
Trình bày ma trận bật/tắt từng cờ, kết quả kỳ vọng và cách phát hiện sai lệch (ví dụ lệch vị trí piston, mất xung observer, thất thoát item).
Đầu ra: kế hoạch đo, điểm nghẽn nghi ngờ kèm bằng chứng mã nguồn, và phương án sửa tối thiểu cho từng nhóm; giữ mọi cờ thực nghiệm ở mặc định tắt cho tới khi có số liệu.
```

### Prompt 7 — Kế hoạch sâu: async pathfinding và tick song song theo world

```prompt
Bạn là kiến trúc sư cho hai mục còn lại khó nhất của ROADMAP: mục 5 async pathfinding và mục 6 parallel world ticking của UlyxSpigot.
Đọc trước: WORLD-TICKING.md, UNIVERSE.md, PERFORMANCE.md, các lớp trong org.ulyxspigot.ulyxspigot.async (đặc biệt UlyxAsyncPathfinding và UlyxAsyncWorldTicking) và cách chúng hiện được bật/tắt trong UlyxConfig.
Với async pathfinding, hãy thiết kế: lời gọi nào được phép trả kết quả trễ, cách chụp địa hình có giới hạn trên tick thread, cách huỷ yêu cầu cũ khi mục tiêu đổi, kiểm tra lại đường đi trước khi dùng, và vì sao các API cần kết quả ngay vẫn phải chạy đồng bộ.
Với parallel world ticking, hãy tách rõ: trạng thái hopper và activation, quyền sở hữu chunk, Bukkit event, portal, unload, lưu dữ liệu và shutdown, đặc biệt với nhiều world cùng lúc.
Đầu ra cho mỗi hạng mục: phạm vi an toàn của đợt đầu tiên, tên cờ cấu hình mới (mặc định tắt), invariants phải giữ, test race/đúng hành vi cần viết, và tiêu chí đo được phép đề xuất bật mặc định. Không viết mã ngay ở prompt này; chỉ lập kế hoạch để duyệt.
```

### Prompt 8 — Soát bí mật, nguồn gốc và điều kiện trước release

```prompt
Bạn là agent soát trước phát hành cho UlyxSpigot. Nhiệm vụ: xác minh bản commit sắp phát hành sạch và đúng nguồn gốc, trước khi CI tạo release.
Kiểm tra: (1) quét toàn bộ file sẽ commit để tìm secret/token/khoá thật bị lưu nhầm, phân biệt rõ false positive (ví dụ tên biến Gradle trong settings.gradle.kts, chuỗi test rỗng) với giá trị thật kèm file:line; (2) git ls-files không chứa smoke/, work/, world, log, JAR runtime hay thư mục cấu hình riêng, nhưng có giữ gradle/wrapper/gradle-wrapper.jar; (3) đối chiếu PROVENANCE.md với thực tế — sv-source chỉ là decompile tham chiếu không phải nguồn chính thức và không vào build, fork/ chỉ là bản gương đã đồng bộ, patches/sources là nguồn sự thật của bản build tuỳ chỉnh; (4) VERSION vẫn là 0.1.0, tag release mới theo commit và không đụng release cũ universespigot-1.21.11-hmm; (5) README/ROADMAP không còn nhắc VPS cũ hay quy trình backup/khôi phục KingHost đã bỏ.
Đầu ra: checklist đạt/chưa đạt kèm bằng chứng, và danh sách file phải loại khỏi commit nếu có; không tự ý xoá file thuộc cây nguồn đã nhập nếu chưa có xác nhận.
```

### Prompt 9 — Bootstrap còn hiện chữ "Paper" không: kiểm chứng rồi mới sửa (hoặc bác bỏ)

```prompt
Bạn là agent phụ trách branding khởi động của UlyxSpigot. Người dùng báo rằng bootstrap vẫn hiện chữ "Paper" — nhiệm vụ của bạn là KIỂM CHỨNG bằng bằng chứng rồi mới kết luận, không mặc định người dùng đúng cũng không mặc định sai.
Thu thập bằng chứng trước khi sửa bất cứ thứ gì: chạy server từ JAR do CI build (hoặc môi trường integration tạm) và lưu toàn bộ log khởi động từ dòng đầu tiên tới Done, output `java -jar <file> --version`, và mô phỏng `/version` trong server nếu làm được. Quét mọi xuất hiện của chuỗi "Paper" trong những output người dùng nhìn thấy: bootstrap/Paperclip, khối thông báo first-start, version command, server list ping/F3 brand name, và thông điệp lỗi ở giai đoạn khởi động.
Đọc trước khi kết luận: tools-sv/BrandOutput.java (cách nó đổi nhãn hiển thị và các lớp nó chạm tới), paper-server/patches/sources/net/minecraft/server/MinecraftServer.java.patch (đặc biệt getServerModName/isDebugging), UlyxConfig.getServerBrandNameDisplay, và đoạn README nói về việc giữ nguyên metadata/định danh tương thích upstream.
Phân loại từng vị trí tìm thấy: (1) chữ "Paper" hiển thị cho người dùng còn sót — sửa bằng cách mở rộng BrandOutput.display(...) hoặc patch tương ứng, nêu rõ lớp/hunk đã chạm và cách kiểm chứng sau sửa; (2) "Paper" nằm trong package, class, namespace plugin, saved-data key hay chuỗi phiên bản Bukkit phục vụ tương thích — giữ nguyên có chủ đích, giải thích vì sao không được đổi; (3) không tìm thấy "Paper" nào trong output người dùng nhìn thấy — kết luận rõ ràng rằng người dùng nhầm ở điểm này, dẫn chứng các đoạn log/version đã kiểm tra và nêu đã tìm ở những đâu; tuyệt đối không tự chế một "fix" cho vấn đề không tồn tại.
Đầu ra: bảng từng vị trí (trích dẫn log kèm vị trí), quyết định sửa/giữ/bác bỏ cho từng vị trí, và nếu có sửa mã thì kèm điều kiện nghiệm thu: build lại trên GitHub Actions, log khởi động và --version không còn chữ Paper ở các vị trí đã sửa, đồng thời --version//version vẫn báo đúng 0.1.0 và không phá định danh tương thích.
```

## Kiểm tra trước khi công bố

CI trên GitHub Actions tự chạy `python3 build.py` và `python3 test.py` (11 regression, gồm cả `MetricsRegression` cho bStats ở chế độ test không gửi mạng) cho mọi push và pull request; integration test `tools-sv/integration/test_transfers.py /path/to/eula.txt` chỉ chạy thủ công khi cần theo [README.md](README.md). Mốc tracker cũ đã biên dịch 152 nguồn server, xác minh 471 class, thử cấu hình 71 khóa performance, tracker, mob cap, codec chunk, Netty, bộ lọc âm thanh/hạt, teleport và bảo toàn 16 kim cương + 12 thỏi vàng sau restart. Đọc được khóa cấu hình không đồng nghĩa đã xác minh toàn bộ hành vi trong game.
