# Nguồn gốc cây mã đã nhập (provenance)

Ngày 26/12/2026, repo này được bổ sung chọn lọc từ cây fork cha
`/storage/emulated/0/UlyxSpigot` (đường dẫn cục bộ trên điện thoại, không nằm
trong Git). Nguyên tắc: giữ nguyên mọi tệp mới hơn của repo 0.1.0 khi trùng
lặp, chỉ sao chép phần còn thiếu, và không đưa bí mật hay dữ liệu runtime vào
Git. Repo chính thức vẫn là repo này; thư mục cha không còn là nguồn chuẩn.

## Những gì đã nhập

- **Toàn bộ cây nguồn Paper** (`paper-api/src`, `paper-server/src`,
  `paper-generator`, `build-data`, Gradle metadata) làm tham chiếu và metadata
  của dự án. Bản build tùy chỉnh không biên dịch toàn bộ cây này: nó dùng
  `tools-sv/paper.list` + `tools-sv/extra.list`, giải nén từ JAR Paper #133
  đã ghim và áp patch trong `paper-server/patches/sources/` (xem
  [OPTIMIZATIONS.md](OPTIMIZATIONS.md)).
- **`fork/`** — bản gương cũ của mã tùy chỉnh. 16 tệp khác bản hiện tại đã
  được đồng bộ sang mã 0.1.0 của repo (gồm `UlyxConfig`, các lớp async,
  bộ giới hạn, bộ lọc gói tin, dispatcher virtual thread và
  `ulyxspigot.yml`, nay thêm cả `metrics/UlyxMetrics.java`). `fork/` chỉ để
  đối chiếu, không phải nguồn chuẩn và không tham gia bản build.
- **`scripts/` và `test-plugin/`** — script phụ trợ và plugin kiểm tra mẫu từ
  cây cha, giữ nguyên để tham chiếu/kiểm thử thêm.
- **`sv-source/`** — mã đã giải nén (decompile) từ một JAR tham chiếu
  (API loader/server). Đây **không phải** mã nguồn chính thức của
  UniverseSpigot và không mang thương hiệu đó. Nó dùng để đối chiếu hành vi,
  bị loại khỏi bản build, và quyền vẫn thuộc các tác giả gốc. Không phát hành
  lại như nguồn chính thức.
- **Tài liệu gốc của Paper** (`CONTRIBUTING.md`, `README-Paper.md`,
  `SECURITY.md`, các tệp `build.gradle.kts`, `.editorconfig`,
  `.gitattributes`) từ cây cha.

## Những gì cố ý không nhập

- `smoke/` và `work/` (thư mục runtime/build sinh tự động, hàng trăm MB):
  bị `.gitignore` loại và được tạo lại khi build.
- JAR/ZIP ở gốc và mọi `*.jar` sinh từ build. Ngoại lệ duy nhất là
  `gradle/wrapper/gradle-wrapper.jar` được giữ lại qua ngoại lệ trong
  `.gitignore`.
- `.github/` của thư mục cha (workflow CI upstream của Paper): repo này dùng
  workflow riêng trong `.github/workflows/` (CI, release, KingHost).
- Toàn bộ patch stack upstream của cây cha (`patches/features`,
  `patches/resources`, `patches/ulyx/hooks.patch`): bản build tùy chỉnh chỉ
  áp các patch per-file trong `paper-server/patches/sources/` với
  `--fuzz=0`, nên đưa thêm patch stack upstream sẽ áp dụng trùng/không khớp.
  Hai lớp `DebugCommand` và `BrewingStandMenu` nằm trong `tools-sv/paper.list`
  và được biên dịch từ bản giải nén gốc chưa patch — có chủ đích.
- Bí mật, khóa API, world, log và dữ liệu người dùng. Quét sơ bộ không tìm
  thấy thông tin đăng nhập nào trong phần mới nhập; các kết quả khớp kiểu
  `password` trong `settings.gradle.kts` chỉ là tên biến/thuộc tính Gradle
  đọc từ môi trường, không chứa giá trị.

## Phụ thuộc metrics

bStats được dùng ở dạng artifact chính thức `org.bstats:bstats-base:3.2.1`,
ghim theo SHA-256 trong `tools-sv/materialize.py`, nhúng nguyên trạng
(không relocate) vào server JAR với `skipRelocateCheck=true`. Giấy phép MIT
của bStats nằm trong `licenses/BSTATS-LICENSE.txt` và được nhúng cùng JAR.
