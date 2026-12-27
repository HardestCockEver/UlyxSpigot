# Nguồn gốc cây mã đã nhập (provenance)

## Cập nhật 27/12/2026 — Chuyển nền sang Purpur `#2633` & nhánh đơn phiên bản `ver/26.2`

Từ ngày **2026-12-27**, UlyxSpigot chuyển sang mô hình **một nhánh cho một phiên bản Minecraft** (giống `PurpurMC/Purpur`) và rebase trực tiếp lên **Purpur**. Nhánh `ver/26.2` đặt toàn bộ cấu trúc của Minecraft `26.2` ngay tại gốc repo (`version.json`, `lists/`, `patches/sources/`, `src/`, `api-src/`, `test-src/`, `tools-sv/`, `build.py`, `source-build.py`, `test.py`, `update-purpur.py`).

### Thông số upstream Purpur (`ver/26.2`)

| Trường | Giá trị |
| --- | --- |
| Upstream | [PurpurMC/Purpur@ver/26.2](https://github.com/PurpurMC/Purpur/tree/ver/26.2) (giấy phép **MIT**) |
| Purpur build | `#2633` |
| Purpur commit | `3f5d9c0e80b56812c1694e014d44fabf540a4cad` |
| Paper gốc tương ứng | `#135` (`STABLE`, commit `e4d6dfd1597968e78a3d405dce73d1d1f14a4b81`) |
| Minecraft / Protocol | `26.2` / protocol `776` |
| JDK yêu cầu | `25` |
| API v2 download URL | `https://api.purpurmc.org/v2/purpur/26.2/2633/download` |
| Clip JAR | `purpur-26.2-2633.jar` |
| Clip SHA-256 | `41f7c0535c1cec47ede48d25c8d9bd7f053d4dc44f87293e5a007314dbcfc32c` |
| Clip MD5 | `3f3c933f2d518af98571c7461fa42278` |
| Inner server JAR | `versions/26.2/purpur-26.2.jar` |
| Inner server SHA-256 | `acfc5161cbc9badbe5666fef28f8e9958ef987b553f06b2c05a383c0b4e627d1` |
| Vineflower | `1.12.0` (`vf1120.jar`, SHA-256 `1dfcfe974395734fa467ce620661c7623d05ba83670de0529b1fbd63ff548b9d`) |
| Quy mô mã nguồn | `122` patch (`patches/sources/`), `42` tệp Java (`src/main/java/`), `5` tệp API (`api-src/main/java/`), `13` test override (`test-src/`), `169` dòng `lists/sources.txt` (`123` `paper.list` + `5` `extra.list`) |

### Tích hợp Purpur & branding

- **`src/main/java/org/purpurmc/purpur/PurpurVersionFetcher.java`**: giữ nguyên hợp đồng `VersionFetcher` của Purpur, trả về `distance() == -2` và hiển thị thông điệp trỏ tới `https://github.com/HardestCockEver/UlyxSpigot` thay vì truy vấn bản build Purpur upstream.
- **`purpur.yml` (`PurpurConfig` `config-version: 49` + `PurpurWorldConfig`)**: được sinh ngay tại gốc server cùng các lệnh Purpur (`/purpur`, `/tpsbar`, v.v.); `settings.server-mod-name` lấy mặc định từ `ServerBuildInfo.buildInfo().brandName()` (`UlyxSpigot`).
- **`tools-sv/package.py` & `tools-sv/BrandScan.java`**: nhận diện cả `/purpur-api/` lẫn `/paper-api/` trong `META-INF/libraries/`.
- **`tools-sv/jdk_util.py`**: hỗ trợ đọc trực tiếp `version.json` tại gốc cho nhánh đơn phiên bản.
- **Công cụ cập nhật**: `update-purpur.py` truy vấn Purpur API v2 (`https://api.purpurmc.org/v2/purpur/26.2/...`).

---

## Lịch sử trước đó (27/12/2026 — Tái cấu trúc đa phiên bản & dọn gọn)

Trước khi tách sang hai nhánh đơn phiên bản `ver/1.21.11` và `ver/26.2`, repo từng tổ chức tạm dưới `1.21.11/` và `26.2/` (Paper `#133` / `#135`, Fill v3 `update-paper.py`) và đã gỡ bỏ hoàn toàn khỏi Git (`0` tệp `.jar` theo dõi, giảm từ `5.806` tệp trên `main` xuống `277` tệp sau Phase 1):
- `sv-source/` (bản decompile tham chiếu không đi vào build)
- `fork/` (bản gương cũ)
- Cây nguồn `paper-api/` và `paper-server/` đầy đủ không tham gia build tùy chỉnh
- `paper-generator/`, `build-data/`, `test-plugin/`, `scripts/`, `gradle/` wrapper cùng `gradle/wrapper/gradle-wrapper.jar` (đã xóa ngoại lệ trong `.gitignore`), `CONTRIBUTING.md`, `README-Paper.md`, `SECURITY.md`

## Lịch sử nhập ban đầu (26/12/2026)

Ngày 26/12/2026, repo này được bổ sung chọn lọc từ cây fork cha `/storage/emulated/0/UlyxSpigot` (đường dẫn cục bộ, không nằm trong Git). Nguyên tắc: giữ nguyên mọi tệp mới hơn của repo `0.1.0` khi trùng lặp, chỉ sao chép phần còn thiếu, và không đưa bí mật hay dữ liệu runtime vào Git.

## Những gì cố ý không đưa vào Git

- `smoke/`, `work/`, `evidence*` (thư mục runtime/build sinh tự động)
- Mọi tệp `*.jar` (`git ls-files "*.jar"` phải luôn rỗng)
- Bí mật, khóa API, `server_id`, địa chỉ IP, `eula.txt`, world, log và dữ liệu người dùng.

## Phụ thuộc metrics & giấy phép

- **Purpur** (`PurpurMC/Purpur`) — MIT License.
- **Paper** (`PaperMC/Paper`), Bukkit, CraftBukkit, Spigot, Moonrise & **Pufferfish** — GPLv3 / MIT theo từng tác giả (xem [`LICENSE.md`](LICENSE.md), [`licenses/MIT.md`](licenses/MIT.md), [`licenses/GPL.md`](licenses/GPL.md)).
- **bStats** (`org.bstats:bstats-base:3.2.1`) — ghim theo SHA-256 trong `tools-sv/materialize.py`, nhúng nguyên trạng (không relocate) vào server JAR với `skipRelocateCheck=true`. Giấy phép MIT nằm trong [`licenses/BSTATS-LICENSE.txt`](licenses/BSTATS-LICENSE.txt) và được nhúng cùng JAR.
