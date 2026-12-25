# Báo cáo kiểm toán an toàn vận hành KingHost (Prompt 3 — S3)

- **Nhánh thực thi:** `agent/p3-kinghost` (tách từ `main` @ `b654e3c`)
- **Phạm vi file được kiểm toán & cứng hoá:**
  - `tools-sv/kinghost_deploy_test.py`
  - `.github/workflows/kinghost-test.yml`
- **Cam kết bảo mật báo cáo:** Báo cáo này không chứa bất kỳ giá trị bí mật, ID máy chủ KingHost, địa chỉ IP/cổng node hay trích đoạn log riêng nào của máy chủ.

---

## 1. Đối chiếu nguyên tắc vận hành hiện hành (giữ nguyên, không đảo ngược)

| Nguyên tắc bắt buộc (Prompt 3 & kế hoạch đã duyệt) | Thực trạng sau cứng hoá | Vị trí mã nguồn (`agent/p3-kinghost`) |
|---|---|---|
| **KHÔNG backup / khôi phục `server.jar`**; `deploy_test` thay `server.jar` bằng bản mới và để nguyên sau test | Giữ nguyên 100%; không tạo bản sao lưu và không khôi phục JAR cũ | `tools-sv/kinghost_deploy_test.py:553-560, 766` |
| **Chỉ đổi `level-name` sang world tạm `ulyxci-<run-id>`**; không di chuyển plugins, config hay world gốc | Giữ nguyên; thêm chốt chặn `validate_temp_world_targets` cấm tuyệt đối mọi thao tác xoá ngoài tiền tố `ulyxci-` hoặc trùng `original_level` | `tools-sv/kinghost_deploy_test.py:309-320, 504, 565-570` |
| **Server phải `offline` trước khi `dry_run` / `deploy_test`**; nếu đang chạy phải từ chối ngay, **tuyệt đối không tự tắt** | Giữ nguyên 100% ở cả `dry_run` và `deploy_test` (`state != "offline"` dừng ngay ở bước preflight chỉ đọc) | `tools-sv/kinghost_deploy_test.py:512-514` |
| **Chế độ thủ công riêng `stop`** (`--mode stop --confirm stop-server` / workflow `action=stop`) | Đã bổ sung tách biệt hoàn toàn với `deploy_test`; mặc định workflow vẫn là `dry_run`; khi chọn `stop` thì bỏ qua bước cài JDK/apt/build/test JAR và chỉ dừng server về `offline` (không chạm file) | `.github/workflows/kinghost-test.yml:6-15, 32-96`; `tools-sv/kinghost_deploy_test.py:446-455, 480-494` |
| **Vòng đời dọn dẹp sau `Done (` (hoặc khi lỗi):** dừng server → trả `level-name` về gốc → xoá riêng 3 thư mục `<w>`, `<w>_nether`, `<w>_the_end` → trạng thái cuối `offline` | Thực thi trong khối `try / finally` nhiều tầng bảo vệ, có retry xoá từng thư mục lẻ, đọc kiểm chứng lại `level-name` và báo cáo đầy đủ mọi hạng mục còn tồn | `tools-sv/kinghost_deploy_test.py:552-764` |

---

## 2. Kiểm tra kích hoạt workflow, quyền hạn và chống lộ bí mật

1. **Kích hoạt & mặc định an toàn (`.github/workflows/kinghost-test.yml:3-21`):**
   - Chỉ kích hoạt thủ công qua `on: workflow_dispatch` (không có `push`, `pull_request` hay `schedule`).
   - `inputs.action` có `default: dry_run`, `required: true`, kiểu `choice` gồm `dry_run`, `deploy_test`, `stop`.
   - Quyền hạn tối thiểu: `permissions: contents: read`.
   - `concurrency: group: kinghost-deploy-test` với `cancel-in-progress: false` — ngăn hai lượt chạy đè lên cùng một máy chủ KingHost và không bao giờ huỷ ngang một lượt `deploy_test` đang ở pha dọn dẹp world tạm / khôi phục `server.properties`.
   - Không có bước `actions/upload-artifact` nào trong workflow nên log/cấu hình KingHost không bao giờ bị đóng gói thành artifact tải công khai.
2. **Bảo vệ `KINGHOST_API_TOKEN` và `KINGHOST_SERVER_ID` (lưu ý repo đang ở chế độ `PUBLIC`):**
   - Đã gỡ bỏ tham số CLI `--server-id` để cả token lẫn server ID chỉ được truyền qua biến môi trường từ GitHub Actions secrets (`KINGHOST_API_TOKEN`, `KINGHOST_SERVER_ID`), không xuất hiện trong đối số tiến trình.
   - Ở tầng shell (`.github/workflows/kinghost-test.yml:65-78`): bật `set +x`, cắt bỏ khoảng trắng/xuống dòng thừa ở hai đầu secret và phát lệnh `::add-mask::` cho giá trị đã cắt (tránh trường hợp secret lưu trong GitHub có dấu cách/newline ở cuối làm lệch bộ lọc mặc định của runner).
   - Ở tầng Python (`tools-sv/kinghost_deploy_test.py:38-97`): lớp `Redactor` tự động đăng ký và che (`[REDACTED]` + `::add-mask::` khi `GITHUB_ACTIONS=true`) cho:
     - `KINGHOST_API_TOKEN` và `KINGHOST_SERVER_ID` (bản gốc, bản `.strip()`, và bản URL-encoded).
     - `uuid` / `identifier` nội bộ của server trả về từ API metadata.
     - Địa chỉ IP public trong `allocation` (không còn in `ip:port` ra dòng `Preflight PASS` trên log public của repo).
     - Chuỗi `Bearer <token>`, token dạng `ptlc_...`, và query token ký số (`?token=...`) trong URL upload của node Wings.
   - Mọi ngoại lệ mạng/HTTP đều dùng `raise ... from None` và chỉ giữ tên lớp lỗi hoặc nội dung đã qua `Redactor.redact(...)`, kể cả ở trình bắt lỗi mức cao nhất (`__main__` dòng `770-775`).

---

## 3. Bảng rủi ro `file:line`, mức ảnh hưởng và sửa tối thiểu

*(Cột "Vị trí gốc" tham chiếu commit nền `b654e3c` trên `main`; cột "Vị trí sau sửa" tham chiếu nhánh `agent/p3-kinghost`.)*

| # | Vị trí gốc (`main` @ `b654e3c`) | Mức ảnh hưởng | Mô tả rủi ro phát hiện khi kiểm toán | Sửa tối thiểu đã áp dụng (`agent/p3-kinghost`) |
|---:|---|---|---|---|
| R1 | `tools-sv/kinghost_deploy_test.py:339-342` | **Nghiêm trọng (Critical)** | `if failure is not None: raise failure` chạy trước `if cleanup_errors:`, làm **nuốt hoàn toàn danh sách lỗi dọn dẹp** khi pha chính gặp lỗi (ví dụ timeout chờ `Done (` hoặc đứt mạng rồi xoá world / trả `level-name` cũng thất bại). Người vận hành không hề biết server còn online hay `level-name` vẫn trỏ vào `ulyxci-*`. | Đưa toàn bộ dọn dẹp vào khối `try / finally` (`552-740`); hợp nhất `failure`, `cleanup_errors` và danh sách `REMAINING ITEMS REQUIRING OPERATOR ATTENTION` vào cùng một thông báo lỗi cuối (`746-764`). |
| R2 | `tools-sv/kinghost_deploy_test.py:63-65, 123-127, 220, 268, 337` | **Nghiêm trọng (Critical)** | Chưa có lớp lọc secret trong Python: `err.read(240)` khi HTTP lỗi, `logs/latest.log` tail, hoặc `URLError`/`OSError` không được bắt trong `upload_file()` có thể in ra `KINGHOST_SERVER_ID`, `KINGHOST_API_TOKEN`, URL upload ký số `?token=<JWT>`, hoặc `allocation={ip}:{port}` trên log Actions công khai. | Thêm `Redactor` (`38-97`), lọc toàn bộ HTTP detail / log tail / top-level error; bắt đầy đủ `(URLError, TimeoutError, OSError, HTTPException)` trong cả `_request` (`154-169`) và `upload_file` (`236-249`) với `from None`; thay `ip:port` ở `Preflight PASS` bằng `allocation=configured\|default` (`521-528`). |
| R3 | `tools-sv/kinghost_deploy_test.py:205-220, 297-299` | **Cao (High)** | Log4j2 của Paper chỉ xoay `logs/latest.log` khi JVM mới khởi động chứ không xoay khi tắt. Trong vài giây đầu sau `power("start")` (hoặc khi JAR mới crash ở tầng bootstrap trước Log4j2), `read_file("logs/latest.log")` đọc nhầm `latest.log` của phiên chạy thật trước đó vốn đã có sẵn `"Done ("` → **báo PASS giả** hoặc in 30–40 dòng log riêng của server thật lên CI khi fail; đồng thời kiểm tra `state == "offline"` ở giây thứ 3 dễ thoát sớm trước khi Wings kịp chuyển sang `starting`. | Chụp `pre_start_log_sha` (chỉ đọc) trước `power("start")` (`572-578`); trong `wait_for_done` (`382-429`) bỏ qua log có SHA-256 trùng log cũ, bắt buộc thấy tên world tạm `ulyxci-<run-id>` (từ dòng `Preparing level "ulyxci-..."` ở `DedicatedServer.java:364`) trước `"Done ("`, thêm cửa sổ ân hạn khởi động 20s cho Wings và không bao giờ in log cũ nếu `latest.log` chưa được cập nhật. |
| R4 | `tools-sv/kinghost_deploy_test.py:290-295, 329-334` | **Cao (High)** | (1) `properties_written = True` đặt *sau* `write_file("server.properties", ...)`: nếu POST đã ghi trên KingHost nhưng timeout lúc nhận phản hồi, cờ vẫn `False` khiến bước khôi phục `level-name` bị bỏ qua. (2) Khi khôi phục, nếu `read_file("server.properties")` trả rỗng `b""` do crash ghi dở, `set_level_name(b"", ...)` sẽ ghi đè mất toàn bộ cấu hình khác (port, motd, view-distance...). (3) Không đọc lại để xác nhận `level-name` đã thực sự về giá trị gốc. | Đặt `properties_dirty = True` *trước* khi ghi (`565`); khi khôi phục (`620-656`) nếu file hiện tại rỗng/lỗi đọc thì fallback về bản `properties` đã đọc lúc preflight, retry `write_file` 1 lần khi lỗi mạng thoáng qua, và đọc lại kiểm chứng `get_level_name(...) == original_level`. |
| R5 | `tools-sv/kinghost_deploy_test.py:185-202` | **Cao (High)** | `wait_for_state()` không chịu được 1 lỗi mạng/502 thoáng qua khi đang chờ 90s tắt server, làm `stop_server()` văng lỗi sớm mà **không gửi lệnh dự phòng `power("kill")`**. Ngoài ra nếu `power("stop")` trả lỗi HTTP (ví dụ 409 khi đang `stopping`), hàm cũng không chuyển sang chờ hoặc `kill`. | Bọc lỗi đọc trạng thái thoáng qua trong `wait_for_state` (`323-338`); cứng hoá `stop_server` (`341-377`) để luôn thử đủ chu trình `stop` (90s) → `kill` (45s) rồi mới kết luận lỗi kèm trạng thái thực tế. |
| R6 | `tools-sv/kinghost_deploy_test.py:266, 317-328` | **Trung bình – Cao (Medium-High)** | (1) Preflight chỉ kiểm tra trùng tên `level_name` mà không kiểm tra `<level_name>_nether` và `<level_name>_the_end` (dễ va chạm nếu rerun cùng `GITHUB_RUN_ID`). (2) Khi xoá batch 3 thư mục thất bại vì 1 thư mục bị khoá, script bỏ cuộc luôn không xoá lẻ 2 thư mục còn lại và không liệt kê chính xác thư mục nào còn sót. | Preflight kiểm tra cả 3 thư mục trong `world_dirs` (`518-520`); bước dọn dẹp (`658-702`) thêm chốt `validate_temp_world_targets`, nếu xoá batch lỗi hoặc còn sót thì nghỉ 1s rồi thử xoá lẻ từng thư mục và đối chiếu lại `client.names("/")` để báo chính xác tên các thư mục còn tồn. |
| R7 | `tools-sv/kinghost_deploy_test.py:281-285` | **Trung bình (Medium)** | Vì chủ trương không backup/restore, `server.jar` cũ bị xoá trước khi `upload_file`. Nếu upload đứt giữa chừng hoặc lệch SHA-256, `server.jar` bị thiếu hoặc hỏng nhưng thông báo lỗi cũ không cảnh báo rõ tình trạng `server.jar` cho người vận hành. | Theo dõi `jar_deleted` / `jar_uploaded` và kiểm tra thực tế `server.jar` trong `finally` (`704-723`), báo rõ `server.jar=MISSING` hoặc `server.jar=FINGERPRINT_MISMATCH` trong mục hạng mục còn tồn nếu upload chưa hoàn tất. |
| R8 | `tools-sv/kinghost_deploy_test.py:234, 240` & `.github/workflows/kinghost-test.yml:54-68` | **Trung bình (Medium)** | CLI từng cho phép `--server-id`; bash workflow chưa `::add-mask::` trên giá trị secret đã trim khoảng trắng; chưa có chế độ thủ công `stop` riêng để tắt server về `offline` mà không phải build JAR hoặc chạy script ngoài. | Xoá `--server-id` khỏi CLI; trim + `::add-mask::` trong `.github/workflows/kinghost-test.yml:65-78`; thêm mode `stop` (`--mode stop --confirm stop-server` / `inputs.action: stop`) bỏ qua toàn bộ bước build/test JAR khi chỉ cần dừng server. |
| R9 | `tools-sv/kinghost_deploy_test.py:41, 61` & xử lý tín hiệu OS | **Trung bình (Medium)** | `_request` chưa bắt `http.client.HTTPException` / `OSError` khi `response.read()` đứt kết nối và chưa retry HTTP 429/502/503/504 cho lệnh `GET`; khi runner gửi `SIGTERM` (huỷ job / hết timeout), Python mặc định thoát ngay không chạy `finally`. | Bắt thêm `OSError`, `HTTPException`, retry `GET` trên mã 429/502/503/504 (`31, 118-169`); cài handler `SIGTERM` trong vùng `deploy_test` (`540-550, 594-598`) để kích hoạt dọn dẹp khẩn cấp trước khi thoát. |

---

## 4. Ma trận kiểm chứng các đường lỗi trong `deploy_test`

| Đường lỗi | Hành vi xử lý của `try / finally` | Trạng thái để lại & thông tin báo cho người vận hành |
|---|---|---|
| **Server đang chạy trước khi test (`state != offline`)** | Dừng ngay ở preflight chỉ đọc trước khối `try` | Không chạm `server.jar`, `server.properties` hay world; server tiếp tục chạy bình thường; báo rõ `KingHost server must be offline before the test (state=...)`. |
| **Mất mạng (`URLError` / `TimeoutError` / `OSError` / HTTP 5xx)** | `GET` tự retry 3 lần; nếu đứt mạng trong lúc test, `finally` vẫn tuần tự thử độc lập từng bước: `stop_server` → khôi phục `level-name` (có retry) → xoá 3 thư mục world tạm → kiểm tra `server.jar` | Không bước dọn dẹp nào làm sập bước kế tiếp; mọi hạng mục không thể xác minh do mất mạng hoàn toàn đều được liệt kê tường minh (`panel_state=unknown`, `level-name=unknown`, `temp_world_dirs=...`, `server.jar=unverified`) và đã lọc sạch secret. |
| **Upload `server.jar` thất bại hoặc sai SHA-256** | Chưa ghi `server.properties` và chưa bật server (`properties_dirty=False`); `finally` xác nhận panel `offline` và kiểm tra sự tồn tại + fingerprint của `server.jar` | Panel chắc chắn `offline`, `level-name` và world gốc nguyên vẹn; báo rõ `REMAINING ITEMS REQUIRING OPERATOR ATTENTION: server.jar=MISSING` (hoặc `FINGERPRINT_MISMATCH`) để người vận hành chạy lại `deploy_test` trước khi bật server. |
| **Không thấy `Done (` (timeout hoặc crash sớm)** | Phân biệt rõ crash về `offline` với hết thời gian chờ; không bao giờ đọc nhầm hay in nhầm `latest.log` cũ; `finally` gọi `stop_server`, trả `level-name`, xoá cả 3 thư mục world tạm | In log tail đã che secret của phiên test mới (nếu có); nếu dọn dẹp thành công sẽ xác nhận `cleanup verified safe state (panel=offline, level-name=..., remaining_temp_worlds=none, server.jar=ok...)`. |
| **Stop chậm / treo khi tắt** | `stop_server` gửi `stop` và chờ tối đa 90s (bỏ qua lỗi mạng thoáng qua khi poll); nếu chưa `offline` thì tự gửi `kill` và chờ thêm 45s; vẫn tiếp tục khôi phục `level-name` và dọn world tạm | Nếu `kill` đưa được về `offline`: hoàn tất an toàn. Nếu vẫn kẹt sau `stop` + `kill`: báo rõ `panel_state=<trạng thái> (expected offline; stop server manually in KingHost panel)`. |
| **Xoá 1 trong 3 thư mục world tạm lỗi** (`<w>`, `<w>_nether`, `<w>_the_end`) | Sau khi xoá batch lỗi hoặc còn sót, nghỉ 1s rồi xoá lẻ từng thư mục; quét lại `client.names("/")` | Xoá sạch tối đa các thư mục không lỗi; liệt kê **đúng tên những thư mục thực sự còn sót** trong `temp_world_dirs=... (verify/delete at root in KingHost panel)`. |
| **Không trả được `level-name` về gốc** | Fallback về `properties` gốc nếu file hiện tại rỗng/lỗi đọc, retry `write_file` 1 lần, đọc lại đối chiếu `get_level_name` | Nếu vẫn lỗi hoặc lệch giá trị: báo rõ `server.properties level-name=<hiện tại> (expected <gốc>; restore manually before starting server)` — không bao giờ bị che khuất bởi lỗi chính của bài test. |

---

## 5. Bằng chứng kiểm chứng

1. **Biên dịch cú pháp cục bộ:**
   - `python -B -m py_compile tools-sv/kinghost_deploy_test.py` → `exit code 0`.
2. **Kiểm thử đơn vị mô phỏng toàn bộ đường lỗi & lọc bí mật (13/13 bài test PASS):**
   - Kiểm chứng `dry_run` chỉ đọc, không rò rỉ token / server ID / UUID / IP node.
   - Kiểm chứng `deploy_test` từ chối chạy và không tắt server khi `state=running`.
   - Kiểm chứng preflight phát hiện thư mục chiều còn sót (`ulyxci-<id>_nether`).
   - Kiểm chứng `--mode stop` bắt buộc `--confirm stop-server`, chạy được khi không có JAR cục bộ, xử lý cả trường hợp đã `offline` lẫn `stop` → fallback `kill`.
   - Kiểm chứng vòng đời chuẩn `deploy_test`, chống PASS giả / chống rò log cũ từ `logs/latest.log` của phiên trước, lỗi upload báo `server.jar=MISSING`, lỗi kép `timeout` + lỗi xoá 1/3 world tạm (`_the_end`) + lỗi trả `level-name` báo đủ mọi hạng mục còn tồn, fallback khi `server.properties` bị cắt rỗng, mất mạng toàn diện trong `finally`, và phát `::add-mask::` khi `GITHUB_ACTIONS=true`.
3. **Kiểm chứng thực tế trên GitHub Actions (`action=dry_run`, chạy đúng 1 lần trên nhánh `agent/p3-kinghost`):**
   - Lệnh kích hoạt: `gh workflow run kinghost-test.yml --ref agent/p3-kinghost -f action=dry_run --repo HardestCockEver/UlyxSpigot`
   - Run URL: `https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51851141236` (Job ID `160304035656`, commit `fa80e2e`)
   - Kết quả: **PASS (`conclusion: success`, thời lượng `2m1s`)**
     - Build JAR `UlyxSpigot-0.1.0.jar` (`sha256=047077cfa3ba5a3f3f49a34615bc15bba333020259fd8d36b1e629538ffe8924`, `58,641,923` bytes) và vượt qua toàn bộ 11 bài regression test trong `test.py`.
     - Bước preflight xác nhận `Preflight PASS: state=offline allocation=configured original_level=world test_level=ulyxci-51851141236` và `Nothing was changed.` — hoàn toàn không lộ token, server ID, UUID hay địa chỉ IP:port trên log công khai.

---

## 6. Checklist `dry_run` trước `deploy_test` cho người vận hành

Trước mỗi lần chạy `deploy_test` trên GitHub Actions (`KingHost deploy test`), người vận hành thực hiện tuần tự các bước sau:

- [ ] **1. Xác nhận máy chủ thật đã ngừng phục vụ chủ động:** Kiểm tra không còn người chơi hay tác vụ bảo trì nào đang diễn ra trên KingHost. Nếu server đang bật và đã được phép tắt để test, có thể tắt trên KingHost Panel hoặc chạy workflow `KingHost deploy test` với `action = stop` (chờ job báo `PASS: KingHost server stopped cleanly (..., current_state=offline)`).
- [ ] **2. Kiểm tra secrets trên GitHub Repository:** Đảm bảo `KINGHOST_API_TOKEN` và `KINGHOST_SERVER_ID` đã được cấu hình trong *Settings → Secrets and variables → Actions* (không truyền qua file cấu hình hay commit).
- [ ] **3. Chạy bắt buộc `action = dry_run` trên đúng nhánh/commit định test:**
  - Mở tab **Actions → KingHost deploy test → Run workflow**, chọn đúng nhánh/ref cần kiểm thử, giữ nguyên mặc định `action = dry_run`.
  - Chờ toàn bộ các bước `Build exact JAR to test`, `Test exact JAR to test` và `Run KingHost preflight...` hoàn tất xanh.
- [ ] **4. Đối chiếu 4 chỉ báo trong log bước `dry_run`:**
  - Dòng `Local JAR: UlyxSpigot-0.1.0.jar sha256=<hash> bytes=<size>` xuất hiện và khớp bản build vừa qua 11 bài regression test.
  - Dòng `Preflight PASS: state=offline allocation=configured original_level=<world_gốc> test_level=ulyxci-<run_id>` xuất hiện (`state=offline`, `original_level` đúng tên world chính của server, không có cảnh báo trùng thư mục `ulyxci-*`).
  - Dòng `Dry run only: ... Nothing was changed.` xuất hiện ở cuối.
  - Không có bất kỳ chuỗi token/ID thật nào hiện rõ trong log.
- [ ] **5. Chỉ khi `dry_run` PASS hoàn toàn mới kích hoạt `action = deploy_test`:**
  - Theo dõi tới dòng cuối: `PASS: JAR left in place as server.jar, test world deleted, level-name restored, server offline`.
  - Lưu ý: Sau `deploy_test`, `server.jar` mới **được giữ nguyên trên KingHost** và server **ở trạng thái `offline`** (đúng thiết kế không backup/restore).
- [ ] **6. Quy trình xử lý nếu `deploy_test` báo FAIL:**
  - Đọc dòng `Post-test state:` và phần `REMAINING ITEMS REQUIRING OPERATOR ATTENTION:` ở cuối log.
  - Nếu log ghi `cleanup verified safe state (panel=offline, level-name=<world_gốc>, remaining_temp_worlds=none, server.jar=ok ...)`: máy chủ đã được tự động đưa về trạng thái an toàn `offline`, chỉ cần xem `test failed:` / `KingHost test log tail` để sửa lỗi mã nguồn.
  - Nếu có bất kỳ mục nào trong `REMAINING ITEMS REQUIRING OPERATOR ATTENTION`:
    - `panel_state!=offline` → chạy `action = stop` hoặc tắt thủ công trên KingHost Panel trước tiên.
    - `server.properties level-name!=<world_gốc>` → mở `server.properties` trên Panel, sửa lại `level-name=<world_gốc>` trước khi bật lại server.
    - `temp_world_dirs=ulyxci-...` → xoá đúng các thư mục có tiền tố `ulyxci-` được liệt kê ở thư mục gốc `/` trên Panel (tuyệt đối không xoá thư mục world gốc).
    - `server.jar=MISSING` hoặc `FINGERPRINT_MISMATCH` → **không khởi động server** cho tới khi chạy lại thành công `deploy_test` hoặc tải lại `server.jar` hợp lệ lên Panel.
