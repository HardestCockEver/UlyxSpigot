# Nguồn gốc cây mã đã nhập (provenance)

## Cập nhật 27/12/2026 — Chuyển nền sang Purpur `#2568` & nhánh đơn phiên bản `ver/1.21.11`

Từ ngày **2026-12-27**, UlyxSpigot chuyển sang mô hình **một nhánh cho một phiên bản Minecraft** (giống `PurpurMC/Purpur`) và rebase trực tiếp lên **Purpur**. Nhánh `ver/1.21.11` đặt toàn bộ cấu trúc của Minecraft `1.21.11` ngay tại gốc repo (`version.json`, `lists/`, `patches/sources/`, `src/`, `api-src/`, `tools-sv/`, `build.py`, `source-build.py`, `test.py`, `update-purpur.py`).

### Thông số upstream Purpur (`ver/1.21.11`)

| Trường | Giá trị |
| --- | --- |
| Upstream | [PurpurMC/Purpur@ver/1.21.11](https://github.com/PurpurMC/Purpur/tree/ver/1.21.11) (giấy phép **MIT**) |
| Purpur build | `#2568` |
| Purpur commit | `f57bd8659b5c3cbaf03984ee5a8ecdcc0849040a` |
| Paper gốc tương ứng | `#133` (`STABLE`, commit `55000b168182ade302b22cdcd118e8d11547fb89`) |
| Minecraft / Protocol | `1.21.11` / protocol `774` |
| JDK yêu cầu | `21` |
| API v2 download URL | `https://api.purpurmc.org/v2/purpur/1.21.11/2568/download` |
| Clip JAR | `purpur-1.21.11-2568.jar` |
| Clip SHA-256 | `ee199511bf0a970ee8459fe3a351703fec37293f00bc2de1c5cb746c7e4acc34` |
| Clip MD5 | `b8d5402ef8e38bf60cabc6eeddb3fa18` |
| Inner server JAR | `versions/1.21.11/purpur-1.21.11.jar` |
| Inner server SHA-256 | `34ad0d95aa1210df89def3b344bd57d09a2fe497156876772103baea96d8df21` |
| Vineflower | `1.11.2` (`vf1112.jar`, SHA-256 `e1e2415e7f78b34960402c4beddfc88e033d7842a23ecd132a8ec2eadd54f6bf`) |
| Quy mô mã nguồn | `122` patch (`patches/sources/`), `42` tệp Java (`src/main/java/`), `5` tệp API (`api-src/main/java/`), `170` dòng `lists/sources.txt` (`124` `paper.list` + `5` `extra.list`) |

### Tích hợp Purpur & branding

- **`src/main/java/org/purpurmc/purpur/PurpurVersionFetcher.java`**: giữ nguyên hợp đồng `VersionFetcher` của Purpur, trả về `distance() == -2` và hiển thị thông điệp trỏ tới `https://github.com/HardestCockEver/UlyxSpigot` thay vì truy vấn bản build Purpur upstream.
- **`purpur.yml` (`PurpurConfig` `config-version: 47` + `PurpurWorldConfig`)**: được sinh ngay tại gốc server cùng các lệnh Purpur (`/purpur`, `/tpsbar`, v.v.); `settings.server-mod-name` lấy mặc định từ `ServerBuildInfo.buildInfo().brandName()` (`UlyxSpigot`).
- **`tools-sv/package.py` & `tools-sv/BrandScan.java`**: nhận diện cả `/purpur-api/` lẫn `/paper-api/` trong `META-INF/libraries/`.
- **`tools-sv/jdk_util.py`**: hỗ trợ đọc trực tiếp `version.json` tại gốc cho nhánh đơn phiên bản.
- **Công cụ cập nhật**: `update-purpur.py` truy vấn Purpur API v2 (`https://api.purpurmc.org/v2/purpur/1.21.11/...`).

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
