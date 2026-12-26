# Nguồn gốc cây mã đã nhập (provenance)

## Cập nhật 27/12/2026 — Tái cấu trúc đa phiên bản (`1.21.11/` & `26.2/`) và dọn gọn tối đa

Để tách bạch từng phiên bản Minecraft, cập nhật Paper tự động và giảm mạnh dung lượng repo, toàn bộ cây mã được tái tổ chức trực tiếp tại gốc thành:

- **`1.21.11/`** — Paper `1.21.11` `#133` (`STABLE`, JDK `21`, Vineflower `1.11.2`): `version.json`, `lists/{paper.list, extra.list, sources.txt}`, `patches/sources/` (`122` patch), `src/main/java/` (`41` tệp server tùy chỉnh), `src/main/resources/configurations/{ulyxspigot.yml, pufferfish.yml}`, `api-src/main/java/` (`5` tệp API SIMD/Map).
- **`26.2/`** — Paper `26.2` `#135` (`STABLE`, JDK `25`, Vineflower `1.12.0`, SHA-256 `1dfcfe974395734fa467ce620661c7623d05ba83670de0529b1fbd63ff548b9d`, protocol `776`): cùng cấu trúc `122` patch, `41` tệp server tùy chỉnh, `5` tệp API SIMD/Map và thư mục `test-src/` cho các override test đặc thù `26.2`.
- **`tools-sv/`** — hạ tầng build/test/verify/branding/probe dùng chung cho mọi phiên bản.
- **`update-paper.py`** — tự động truy vấn bản Paper mới qua PaperMC Fill v3 (`https://fill.papermc.io/v3/projects/paper/...`).

**Đã gỡ bỏ hoàn toàn khỏi Git** (giảm từ `5.806` tệp theo dõi trên `main` xuống `277` tệp sau Phase 1 và `0` tệp `.jar` được theo dõi):
- `sv-source/` (bản decompile tham chiếu không đi vào build)
- `fork/` (bản gương cũ)
- Cây nguồn `paper-api/` và `paper-server/` đầy đủ không tham gia build tùy chỉnh
- `paper-generator/`, `build-data/`, `test-plugin/`, `scripts/`, `gradle/` wrapper cùng `gradle/wrapper/gradle-wrapper.jar` (đã xóa ngoại lệ trong `.gitignore`), `CONTRIBUTING.md`, `README-Paper.md`, `SECURITY.md`

---

## Lịch sử nhập ban đầu (26/12/2026)

Ngày 26/12/2026, repo này được bổ sung chọn lọc từ cây fork cha `/storage/emulated/0/UlyxSpigot` (đường dẫn cục bộ, không nằm trong Git). Nguyên tắc: giữ nguyên mọi tệp mới hơn của repo `0.1.0` khi trùng lặp, chỉ sao chép phần còn thiếu, và không đưa bí mật hay dữ liệu runtime vào Git.

## Những gì cố ý không đưa vào Git

- `smoke/`, `work/`, `evidence*` (thư mục runtime/build sinh tự động)
- Mọi tệp `*.jar` (`git ls-files "*.jar"` phải luôn rỗng)
- Bí mật, khóa API, `server_id`, địa chỉ IP, `eula.txt`, world, log và dữ liệu người dùng.

## Phụ thuộc metrics

bStats được dùng ở dạng artifact chính thức `org.bstats:bstats-base:3.2.1`, ghim theo SHA-256 trong `tools-sv/materialize.py`, nhúng nguyên trạng (không relocate) vào server JAR với `skipRelocateCheck=true`. Giấy phép MIT của bStats nằm trong [`licenses/BSTATS-LICENSE.txt`](licenses/BSTATS-LICENSE.txt) và được nhúng cùng JAR.
