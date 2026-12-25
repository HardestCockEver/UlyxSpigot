# S19 — Báo Cáo Kiểm Toán Đối Kháng Độc Lập (Master Red-Team Audit: Pha 1 & Pha 2)

- **Vai trò:** `S19` (`Independent Red-Team Security, Protocol & Integration Auditor`)
- **Chế độ Workspace:** `inherit` (`d:\UlyxSpigot` — **CHỈ ĐỌC 100%**, `0` thay đổi file, `0` checkout nhánh, `0` lệnh gọi GitHub REST API)
- **Phạm vi Kiểm toán Toàn diện:**
  - **Pha 1 (Kiểm toán Đối kháng Mã nguồn, Giao thức, Luồng & Tích hợp Đa nhánh):**
    1. `origin/agent/p2-ci-release` (**S2** — CI & Release Idempotency / Shell & Token Security)
    2. `origin/agent/p3-kinghost` (**S3** — KingHost Operational Safety, `SIGTERM`, `Redactor`, `server.properties` & `server.jar` Fault Injection)
    3. `origin/agent/s20-movement` (**S20** — `Double.MAX_VALUE` Movement Thresholds + GrimAC PacketEvents Netty Compatibility)
    4. Nhóm Anti-Xray: `origin/agent/ax-optimize` (**S21**), `origin/agent/ax-block-entities` (**S22**), `origin/agent/ax-raytrace` (**S23**), `origin/agent/ax-alerts` (**S24**), `origin/agent/ax-config` (**S25**)
    5. `origin/agent/perf-new-option` (**S26** — Furnace Idle Backoff), `origin/agent/s27-checks` (**S27** — `ConfigUsageAudit`), `origin/agent/p5-wire` (**S17**), và thiết kế bản vá tối thiểu không regression cho 3 lỗi server thật do `origin/agent/s28-mineflayer-bench` (**S28**) bắt được.
  - **Pha 2 (Kiểm toán Đối kháng Prompt 9 Branding, Bytecode Paperclip & Runtime S20):**
    1. Dịch ngược bytecode toàn bộ **6 lớp `io/papermc/paperclip/*.class`** và toàn bộ tệp điều khiển `META-INF/*` bên trong JAR thực tế `UlyxSpigot-0.1.0.jar` bằng `javap -c -p -v` để săn phản ví dụ ở mọi nhánh lỗi / khởi động lạnh / khởi động nóng / sai phiên bản Java / giải nén / vá nhị phân.
    2. Kiểm chứng đối kháng bằng chứng runtime sống `D-movement.txt` và `D-brand-probe.log` của **S16** (`agent/p9-probe`, runs `51859665856` & `51859671042`) cho **S20** (cả mặc định `Double.MAX_VALUE` lẫn đối chứng âm hạ ngưỡng bắn `PlayerFailMoveEvent`).
    3. Đối chiếu từng trích dẫn `file:line`, kích thước byte, số dòng và phân loại trong `P9C-brand-adjudication.md` & `S11.json` của **S11** đối với 20 tệp bằng chứng thô trong `scratch/p9-probe/` (`paper-hits.tsv`, `brand-scan.tsv`, và 11 bề mặt A–E).

---

## 1. Bảng Phân Loại Rủi Ro Tổng Hợp (Master Executive Risk Matrix)

| Mã | Nhánh / Hạng mục | Phân loại | Tóm tắt Phát hiện Đối kháng & Yêu cầu Hành động Trước Release (`file:line`) |
|---|---|---|---|
| **RT-01** | `S22 + S23 + S24` (`ulyxspigot.yml` Auto-Merge) | **`CRITICAL_BLOCKER`** | **Bẫy `git merge` ngầm không báo conflict làm mất cấu hình:** S22 (`line 39`), S24 (`line 307`) và S23 (`line 560`) chèn **3 khóa gốc `anti-xray:` trùng tên cách xa nhau >250 dòng**. `git merge` tự gộp xanh nhưng SnakeYAML lấy khóa `anti-xray:` cuối cùng (`line-of-sight`) **ghi đè xóa sạch `block-entities` và `mining-alerts`**, đồng thời làm nổ `ConfigUsageAudit` (S27). **Bắt buộc gom thành 1 khối `anti-xray:` duy nhất khi S13 tích hợp.** |
| **RT-02** | `S2` (`p2-ci-release`: `release.yml`) | **`CRITICAL_BLOCKER`** | **Phá vỡ tính idempotent khi đứt mạng giữa lúc upload 3 asset:** `gh release create "$tag" ...` (không `--draft`) tạo tag + release công khai (`HTTP 201`) trước rồi mới upload tuần tự 3 asset. Nếu lỗi mạng ở asset 1 hoặc 2, lượt rerun gặp **`HTTP 200`** ở `releases/tags/$tag` và `exit 0` ngay (`release.yml:193-196`) **mà không kiểm tra `.assets`**, bỏ mặc release thiếu JAR/checksum nhưng báo CI xanh! **Cần kiểm tra đủ 3 asset `size > 0` và chỉ `gh release upload` bổ sung file còn thiếu (tuyệt đối không `--clobber`).** |
| **RT-03a** | `S3` (`p3-kinghost`: `kinghost_deploy_test.py`) | **`CRITICAL_BLOCKER`** | **`SIGTERM` bị nuốt bởi `except Exception:` dẫn tới `SIGKILL` cắt đứt `finally:`:** `_handle_sigterm` (`line 450`) đặt `SIG_IGN` rồi ném `RuntimeError` (lớp con của `Exception`). Trong `wait_for_done` (`lines 356, 366`, chiếm ~90% thời gian chạy) và `lines 486, 498`, `except Exception:` **nuốt mất `RuntimeError`**, khiến tiến trình chạy tiếp tới khi bị Runner bắn `SIGKILL` (~10s sau), bỏ qua `finally:` khi KingHost đang chạy ở world tạm `ulyxci-*`. **Cần ném lớp con trực tiếp của `BaseException` (`SigtermInterrupt(BaseException)`).** |
| **RT-03b** | `S3` (`p3-kinghost`: `kinghost_deploy_test.py`) | **`CRITICAL_BLOCKER`** | **Ghi dở `server.properties` làm mất toàn bộ cấu hình khác khi restore:** Tại `lines 523-526`, nếu `write_file("server.properties", ...)` bị ngắt giữa chừng để lại đoạn đầu khác rỗng, `finally:` ưu tiên `current_props` bị cụt thay vì bản chụp gốc `properties` trong RAM, ghi đè mất 50+ dòng cấu hình khác trong khi `get_level_name == original_level` vẫn báo PASS! **Cần khôi phục trực tiếp từ ảnh chụp preflight `properties`.** |
| **RT-04a** | `S28 -> Main` (`PistonBaseBlock.java.patch`) | **`CRITICAL_BLOCKER`** | **Piston Limiter đánh rơi sự kiện thu piston (`id == 1, 2`):** `PistonBaseBlock.java.patch:21` chặn cả `id == 1, 2`, làm sticky piston kẹt cứng `EXTENDED=true` khi mất điện và bỏ lại block sai vị trí. **Sửa thành `if (id == 0 && !UlyxRedstoneLimiter.tryAcquirePiston(level))`.** |
| **RT-04b** | `S28 -> Main` (`ObserverBlock.java.patch`) | **`CRITICAL_BLOCKER`** | **Observer Limiter chặn cạnh xuống tắt xung (`POWERED: true -> false`):** `ObserverBlock.java.patch:12` bọc cả nhánh tắt xung trong `tryAcquireObserver`, làm observer kẹt chết vĩnh viễn ở mức `15` và tốn gấp đôi quota. **Cho phép nhánh `state.getValue(POWERED) == true` chạy vô điều kiện ngoài limiter.** |
| **RT-04c** | `S28 -> Main` (`ServerGamePacketListenerImpl` & `RegionizedPlayerChunkLoader`) | **`CRITICAL_BLOCKER`** | **Kick oan `multiplayer.disconnect.flying` khi 50 bot teleport xa `+48` block cùng `chunk-send-budget`:** Client vanilla treo trọng lực (`d4 = 0`, `onGround = false`) trong lúc chờ server gửi chunk đích quá 80 tick. **Chỉ cộng `aboveGroundTickCount` / `aboveGroundVehicleTickCount` khi `isChunkSent(player, chunkX, chunkZ) == true` VÀ không ngắt `budget` cho chunk tâm của chân người chơi.** |
| **RT-05** | `S26` (`perf-new-option` Mirror Hygiene) | **`INTEGRATION_NOTE`** | `perf-new-option` sửa nhầm thêm 3 tệp gương tham chiếu (`fork/.../UlyxConfig.java`, `fork/.../ulyxspigot.yml`, `paper-server/src/minecraft/.../AbstractFurnaceBlockEntity.java`). Theo `PROVENANCE.md`, S13 phải bỏ 3 tệp gương này khi merge. |
| **RT-06** | `S23` (`ax-raytrace`: `LineOfSightHider.java`) | **`INTEGRATION_NOTE`** | (1) Nên thêm cooldown ~20 tick sau khi `failOpenAndReset` do vượt `max-micros-per-tick` (`250 µs`) để tránh quét lại đốt `250 µs`/tick liên tục hoặc nhấp nháy ẩn/hiện.<br>(2) Gắn 1 dòng gọi `LineOfSightHider.onPlayerDisconnect(player)` vào `PlayerList.java.patch` cạnh `MiningPatternAlerts.onPlayerQuit(player)`. |
| **RT-07** | `S17 + S20..S27` (`test.py` & `sources.txt`) | **`INTEGRATION_NOTE`** | Gộp đủ `+9` dòng mới trong `tools-sv/sources.txt` (`153 -> 162`). Trong `test.py`, giữ `PerformanceConfigRegression` ở vị trí thứ 4 (trước các test tạo `./ulyxspigot/ulyxspigot.yml` trong `cwd=tmp`) và đặt `ConfigUsageAudit` (S27) ở cuối cùng. |
| **RT-08** | `S2` (Shell/Token), `S3` (`Redactor`), `S20` (Movement + GrimAC + Live Probe), `S21` (`LONG_BE` & Bitmask), `S22` (`BlockEntityShield`), `S24` (`levelEvent` Hook), `S25` (32/12 Preset), `S26` (Furnace Logic) | **`VERIFIED_SAFE`** | Kiểm chứng toán học, bytecode, giao thức wire-level và runtime thực tế: 0 lỗ hổng shell injection/token leak, 0 nguy cơ `IndexOutOfBoundsException` ở 7 byte cuối buffer, tương thích hoàn hảo với GrimAC, 0 sai lệch `litTime`/`cookingTimer`/comparator/hopper/XP. |
| **RT-09** | **Pha 2 — Prompt 9** (`S9 + S10 + S16 + S11` Brand Adjudication) | **`VERIFIED_SAFE`** | **Không tồn tại bất kỳ phản ví dụ nào** phá được kết luận `USER_MISTAKEN_NO_BOOTSTRAP_PAPER_REMAINS` của S11. Bytecode cả 6 lớp `io/papermc/paperclip/*.class` có **`0` chuỗi `"Paper"`** ở mọi nhánh khởi động lạnh/nóng/lỗi; 100% trích dẫn `file:line` của S11 khớp nguyên văn từng ký tự với 20 tệp thô trong `scratch/p9-probe/`; quyết định **`0` commit sửa mã** tuân thủ tuyệt đối `ROADMAP.md`. |

---

## 2. Báo Cáo Chi Tiết Pha 1: Kiểm Toán Đối Kháng Các Nhánh Tính Năng, CI/CD & Server Bugs

### 2.1. `origin/agent/p2-ci-release` (S2 — CI & Release Workflows)

1. **Phản ví dụ phá tính idempotent của `release.yml` (`CRITICAL_BLOCKER` — `RT-02`):**
   - Tại `.github/workflows/release.yml:185-210`:
     ```bash
     if [ "$api_rc" -eq 0 ] && [ "$http_code" = "200" ]; then
       echo "Release $tag already exists (HTTP 200); not overwriting it."
       exit 0
     fi
     ...
     gh release create "$tag" "$RELEASE_JAR" "${RELEASE_JAR}.sha256" build-info.txt \
       --repo "$GITHUB_REPOSITORY" --title "$title" --notes-file release-notes.md --target "$GITHUB_SHA"
     ```
   - **Cơ chế phản ví dụ:** Khi gọi `gh release create` không kèm `--draft`, `gh` thực hiện `POST /repos/{owner}/{repo}/releases` tạo tag và bản ghi release công khai rỗng (`HTTP 201`, `assets = []`) trước, sau đó mới thực hiện tuần tự 3 lệnh `POST https://uploads.github.com/.../assets` cho `UlyxSpigot-0.1.0.jar` (~58.6 MB), `UlyxSpigot-0.1.0.jar.sha256` và `build-info.txt`. Nếu đứt mạng hoặc GitHub trả `502/503` khi đang upload tệp 1 hoặc tệp 2, lượt chạy đầu fail, nhưng tag `$tag` đã tồn tại với release thiếu asset. Khi bấm Rerun workflow, `GET releases/tags/$tag` trả **`HTTP 200`**, nhánh `if` thoát sớm với **`exit 0` (báo PASS giả)** và để lại bản phát hành hỏng thiếu tệp vĩnh viễn!
   - **Bản sửa chuẩn không bao giờ ghi đè asset cũ:**
     Khi `http_code == "200"`, dùng `python3` tách phần thân JSON từ `$api_out` kiểm tra mảng `.assets`:
     - Với 3 tên bắt buộc `"$RELEASE_JAR"`, `"${RELEASE_JAR}.sha256"`, `"build-info.txt"`: nếu bất kỳ asset nào đã có mặt nhưng `size <= 0` → `exit 1` (tuyệt đối không dùng `--clobber`).
     - Nếu thiếu 1..3 asset trên đúng release `ulyxspigot-0.1.0-<short_sha>`, chỉ gọi `gh release upload "$tag" "${missing[@]}" --repo "$GITHUB_REPOSITORY"` (không `--clobber`) cho đúng các tệp chưa có, sau đó gọi lại `GET releases/tags/$tag` xác nhận đủ 3 asset `size > 0`. Nếu đủ cả 3 ngay từ đầu → `exit 0`.
2. **Kiểm toán Shell Injection, Quoting & Rò Token (`VERIFIED_SAFE`):**
   - Mọi biến đầu ra giữa các job/step đều truyền qua `env:` (`RELEASE_VERSION`, `RELEASE_JAR`, `RELEASE_SHORT_SHA`), không nội suy trực tiếp `${{ ... }}` vào thân lệnh bash.
   - `git log -1 --pretty=format:'%s%n%b' > release-notes.md` kết hợp `--notes-file release-notes.md` chặn đứng 100% command injection qua tiêu đề/nội dung commit.
   - Tách quyền tối thiểu: `persist-credentials: false` ở mọi bước checkout; job `build` (chạy mã `build.py` / `test.py`) chỉ có `contents: read`; chỉ job `release` mới có `contents: write`; chốt chặn cứng `if [ "$tag" = "universespigot-1.21.11-hmm" ]; then exit 1; fi` bảo vệ tuyệt đối release lịch sử.

---

### 2.2. `origin/agent/p3-kinghost` (S3 — KingHost Operational Safety)

1. **Đường lỗi `SIGTERM` bị nuốt dẫn tới `SIGKILL` cắt đứt khối `finally:` (`CRITICAL_BLOCKER` — `RT-03a`):**
   - Tại `tools-sv/kinghost_deploy_test.py:450-453`:
     ```python
     def _handle_sigterm(signum, frame):
         signal.signal(signal.SIGTERM, signal.SIG_IGN)
         raise RuntimeError("Received SIGTERM during deploy_test; running emergency cleanup")
     ```
   - Vì `RuntimeError` là lớp con của `Exception`, nếu người vận hành hủy job trên GitHub Actions (gửi `SIGTERM`) đúng lúc script đang ở trong vòng lặp `wait_for_done` (`lines 355-357`: `try: raw_log = client.read_file(...) except Exception: raw_log = None` hoặc `lines 365-367`: `try: current_state = client.state() except Exception: current_state = None` — nơi tiến trình dành ~90% thời gian chạy), hoặc ở bước đọc `old_log` ngay trước `client.power("start")` (`lines 483-487`), khối `except Exception:` **bắt và nuốt luôn ngoại lệ `SIGTERM`** trong khi tín hiệu `SIGTERM` đã bị khóa thành `SIG_IGN`.
   - Hệ quả: Tiến trình không thoát vào `finally:` mà chạy tiếp cho tới khi hết thời gian ân hạn ~7.5–10 giây của GitHub Runner và bị giết cứng bằng `SIGKILL`, bỏ lại máy chủ KingHost đang bật ở world tạm `ulyxci-<run-id>` chưa khôi phục `server.properties`!
   - **Bản sửa tối thiểu:** Định nghĩa `class SigtermInterrupt(BaseException): pass` (kế thừa trực tiếp `BaseException`), ném `SigtermInterrupt` trong `_handle_sigterm`, và ở entrypoint (`line 619`) bắt `except BaseException as exc:` (cho `SystemExit` đi qua, còn mọi ngoại lệ khác đều đi qua `GLOBAL_REDACTOR.redact(exc)` rồi `raise SystemExit(1)`).
2. **Đường lỗi ghi dở `server.properties` làm mất toàn bộ cấu hình khác khi khôi phục (`CRITICAL_BLOCKER` — `RT-03b`):**
   - Tại `tools-sv/kinghost_deploy_test.py:520-532`:
     ```python
     current_props = client.read_file("server.properties")
     if current_props and current_props.strip():
         base_props = current_props
     elif properties is not None:
         base_props = properties
     ```
   - Nếu `write_file("server.properties", ...)` ở dòng `479` bị đứt mạng giữa chừng để lại phần đầu khác rỗng trên máy chủ (ví dụ vài chục byte đầu chưa tới `server-port`, `online-mode`, `white-list`, `rcon`, `motd`), `current_props.strip()` vẫn `True`, khiến `finally:` lấy tệp bị cụt làm `base_props`, gắn thêm mỗi `level-name=<original_level>`, kiểm tra `get_level_name == original_level` thấy khớp và ghi đè xóa mất toàn bộ các khóa cấu hình gốc khác dù bản chụp đầy đủ `properties` đã có sẵn trong RAM từ bước preflight!
   - **Bản sửa tối thiểu:** Khi `properties is not None`, luôn khôi phục trực tiếp từ ảnh chụp nguyên vẹn `properties` của preflight (đồng bộ với cách khôi phục chuẩn trong `tools-sv/mineflayer_bench/run_stress.py` của S28).
3. **Kiểm toán `Redactor` và đường upload `server.jar` đứt mạng (`VERIFIED_SAFE` sau khi vá `RT-03a`):**
   - Ngoại lệ mạng trong `upload_file` đã rút gọn chỉ lấy `type(exc.reason).__name__`, tuyệt đối không bao giờ nối URL upload có chữ ký `?token=...` vào thông điệp lỗi.
   - Nếu `server.jar` upload dở bị lỗi mạng, `jar_deleted = True` đã bật sẵn; `finally:` kiểm chứng `fingerprint("server.jar") == jar_sha`, ghi nhận `server.jar=MISSING` / `FINGERPRINT_MISMATCH` vào `leftovers` và bắt buộc thoát lỗi `exit 1` (không bao giờ báo PASS giả).
   - `Redactor` che khít token thô, `.strip()`, URL-encoded (`quote` / `quote_plus`), `Bearer ...`, `?token=...`, `ptlc_...`, `KINGHOST_SERVER_ID`, `uuid`/`identifier` và địa chỉ IP node (`allocation.ip`).

---

### 2.3. `origin/agent/s20-movement` (S20 — Movement `Double.MAX_VALUE` + GrimAC Compatibility) — `VERIFIED_SAFE`

1. **(a) Kiểm chứng Tương thích Kiến trúc GrimAC (`PacketEvents` Netty Interception vs `ServerGamePacketListenerImpl`):**
   - **Độc lập hoàn toàn & chạy TRƯỚC ở tầng Netty:** GrimAC chặn toàn bộ gói di chuyển của người chơi và phương tiện ngay trên **luồng Netty thông qua `PacketEvents`** (`PacketReceiveEvent`), dùng cặp `PING`/`PONG` (`CompensatedWorld`) để tua lại chính xác trạng thái thế giới theo độ trễ từng mili-giây và mô phỏng vật lý bằng `PredictionEngine`. Khi vi phạm vượt `setbackVL`, GrimAC gọi `event.setCancelled(true)` ngay tại Netty (gói tin bị hủy trước khi được xếp hàng lên main/region thread của `ServerGamePacketListenerImpl`), đồng thời `SetbackTeleportUtil` phát gói `WrapperPlayServerPlayerPositionAndLook` với `teleportId` riêng và khóa mọi gói bay kế tiếp qua `SetbackBlocker` cho tới khi nhận `TeleportConfirm`.
   - **Loại bỏ xung đột Double-Setback:** GrimAC không đọc `SpigotConfig.movedWronglyThreshold` hay `SpigotConfig.movedTooQuicklyMultiplier`. Ngược lại, ở ngưỡng cũ `0.0625` / `10.0`, `ServerGamePacketListenerImpl` không có bù trễ ping nên thường xuyên rollback nhầm các pha knockback lớn, Wind Charge, Elytra/Riptide, Ice Boat hoặc dồn gói lag hợp lệ đã được GrimAC chấp thuận, tự phát thêm `internalTeleport` thứ hai làm loạn chuỗi `TeleportConfirm` và xóa vận tốc dự đoán của GrimAC. Đặt mặc định `Double.MAX_VALUE` giúp triệt tiêu hoàn toàn xung đột double-setback này, trong khi giữ nguyên 100% các chốt an toàn vật lý cốt lõi: chặn `NaN`/`Infinity`, `clampHorizontal` (`±30,000,000`), `preventMovingIntoUnloadedChunks`, và chống xuyên tường `hasNewCollision` (`FailReason.CLIPPED_INTO_BLOCK` tại `ServerGamePacketListenerImpl.java:1654-1666`).
2. **(b) Bảo toàn `PlayerFailMoveEvent` & Cấu hình Admin:**
   - Toàn bộ mã bắn `PlayerFailMoveEvent` (`MOVED_TOO_QUICKLY` tại dòng `1572`, `MOVED_WRONGLY` tại dòng `1643`, `CLIPPED_INTO_BLOCK` tại dòng `1656`) giữ nguyên 100%. Cờ di trú một lần `ulyxspigot-migrations.moved-wrongly-threshold` / `moved-too-quickly-multiplier` đảm bảo khi admin chủ động hạ ngưỡng lại trong `spigot.yml` và chạy `/spigot reload` hoặc khởi động lại server, giá trị của admin không bao giờ bị ghi đè lại.
3. **(c) Toán học IEEE-754 (`NaN`/`Infinity`, `speed == 0`, `speed < 0`, SnakeYAML):**
   - Phép kết hợp phải `SpigotConfig.movedTooQuicklyMultiplier * (i * speed)` nhân `(i * speed)` trước: khi `speed == 0.0`, `i * 0.0 == 0.0` và `Double.MAX_VALUE * 0.0 == 0.0` (vì `Double.MAX_VALUE` hữu hạn `< +Infinity`), **không bao giờ sinh `NaN`**, giữ nguyên sàn `100.0`/`300.0`. Kể cả khi `speed < 0`, `Mth.square(-Infinity) = +Infinity` (`0` `NaN`). SnakeYAML round-trip chuỗi `1.7976931348623157E308` khớp chính xác từng bit `0x7fefffffffffffffL`.

---

### 2.4. Nhóm Anti-Xray (`S21`, `S22`, `S23`, `S24`, `S25`)

1. **S21 (`origin/agent/ax-optimize` — `ChunkPacketBlockControllerAntiXray`, `BitStorageReader`, `BitStorageWriter`) — `VERIFIED_SAFE`:**
   - **Chứng minh chặt chẽ KHÔNG thể xảy ra `IndexOutOfBoundsException` khi `VarHandle LONG_BE` đọc/ghi 8 byte ở cuối `byte[]`:**
     - Mọi vị trí gọi `LONG_BE.get(buffer, idx)` và `LONG_BE.set(buffer, idx, current)` trong `BitStorageReader.java` (`lines 43, 73, 113`) và `BitStorageWriter.java` (`lines 42, 49`) đều kiểm tra tường minh `idx <= buffer.length - 8` (`nextIdx <= limit` với `limit = buffer.length - 8`).
     - Theo định dạng wire của `PalettedContainer$Data#write` (1.21.11), mảng `states` của mọi section `bits > 0` được tuần tự hóa bằng `writeFixedSizeLongArray(storage.getRaw())`, tức **luôn có độ dài là bội số nguyên của 8 byte (`numLongs * 8`)**, theo sau là ít nhất `2` byte `biomes`. Ngay cả trong trường hợp biên khắc nghiệt nhất giả định `0` byte phía sau (`buffer.length == startIdx + numLongs * 8`), từ `long` cuối cùng bắt đầu tại `lastLongIdx = buffer.length - 8 <= buffer.length - 8`. Tại phần tử cuối `4095` (`y=15, z=15, x=15`), cả `readRowFlags` (`bits == 4`), `readRowFlagsGeneric` (`bits = 5, 6, 7, 8, 15`) lẫn `BitStorageWriter.write`/`skip` đều kết thúc ở `bitInLongIndex <= 64` trên `lastLongIdx` và không bao giờ bước sang `lastLongIdx + 8`.
   - **Căn từ `bitsPerEntry` lẻ (`5, 6, 7, 15`), `minBuildHeight` âm, bitmask `int[16]` & RNG:**
     - `valuesPerLong = 64 / bits` trùng khớp tuyệt đối với quy tắc không vắt qua biên `long` của `SimpleBitStorage`.
     - Phép nén `(f & 2) << x` rồi `(nMask2 << 15)` đặt bit `!obfuscate` của `x ∈ [0..15]` vào đúng bit `x + 16 ∈ [16..31]`, và phép dịch phải không dấu `packed >>> 16` lấy lại đúng 16 bit cao mà không bị kéo dấu âm ở `x = 15` (bit 31).
     - Nhánh tắt `!ctx.paletteHasObfuscatable` qua nhiều section liên tiếp vẫn quay Xorshift `nextLayer()` đúng số bước và nạp chính xác mặt nạ lớp `y = 15` vào `next[0..15]` cho section kế tiếp.
2. **S22 (`origin/agent/ax-block-entities` — `BlockEntityShield`) — `VERIFIED_SAFE`:**
   - Khớp chính xác phép làm tròn biên section `maxBlockHeight >> 4 << 4` và cờ `lavaObscures` với S21.
   - Lọc trước bộ đếm `BLOCK_ENTITY_LIMIT` nên chặn sạch cả `blockEntitiesData` lẫn `extraPackets`, tôn trọng quyền `paper.antixray.bypass` (`chunkPacketInfo == null`). Khi khối chắn bị đào vỡ, `BlockEntityShield.onBlockChange` kích hoạt `chunkSource.blockChanged(neighborPos)`, đảm bảo `ChunkHolder#broadcastChanges` phát `BlockState` trước rồi mới tới `ClientboundBlockEntityDataPacket`; mở container ngay trong tick vừa đào lộ không bao giờ làm crash client.
3. **S23 (`origin/agent/ax-raytrace` — `LineOfSightHider`) — `VERIFIED_SAFE` về Folia/Protocol + 2 `INTEGRATION_NOTE` (`RT-06`):**
   - Tương thích tự nhiên với `EngineMode.OBFUSCATE` vì Pass 3 chỉ chọn các khối có ít nhất 1 mặt lộ ra không khí/khối không đặc (vách hang — nơi `OBFUSCATE` giữ nguyên đá thật).
   - Toàn bộ dữ liệu qua luồng async là mảng nguyên thủy bất biến (`ImmutableOcclusionVolume`, `RayCastResult`); mọi truy cập chunk trên region thread đều qua `TickThread.isTickThreadFor` + `isChunkSent`; khối hộp va chạm không đầy (`CHEST`, `ENDER_CHEST`) không bị giả trang trong phạm vi `<= 4.5` block quanh mắt nên không xung đột với GrimAC.
   - *Lưu ý tích hợp `RT-06`:* Nên bổ sung cooldown ~20 tick sau khi `failOpenAndReset` do vượt `max-micros-per-tick` và gọi `LineOfSightHider.onPlayerDisconnect(player)` trong `PlayerList.java.patch`.
4. **S24 (`origin/agent/ax-alerts` — `MiningPatternAlerts`) — `VERIFIED_SAFE`:**
   - Đã kiểm chứng toàn bộ điểm gọi `levelEvent(2001, ...)`: TNT, Creeper, Wither, mob, Piston (`PistonBaseBlock.java:460`), `Level#destroyBlock` (`Level.java:1008`) và `CraftBlock` (`CraftBlock.java:527`) đều truyền `entity == null`, bị loại ngay ở dòng đầu `!(entity instanceof ServerPlayer player)`. Chỉ riêng nhánh người chơi đào thật sau khi `BlockBreakEvent` thành công trong `ServerPlayerGameMode#destroyBlock` -> `Block#spawnDestroyParticles` mới truyền `entity == ServerPlayer` ngay trước `removeBlock`.
5. **S25 (`origin/agent/ax-config` — `WorldConfiguration.java.patch`) — `VERIFIED_SAFE`:**
   - 28 khối không phải `EntityBlock` trong 32 `hiddenBlocks` đều là khối đặc `1x1x1` có `getLightEmission() == 0` (`REDSTONE_ORE` mặc định `lit=false` -> `0`), không gây lỗi ánh sáng; 4 `EntityBlock` tự động được loại khỏi `presetBlockStates` ở mode 2/3 (`+0` bit palette) và phối hợp khít với `BlockEntityShield` (S22); 12 `replacementBlocks` tốn `0` slot palette.
6. **Chốt chặn gộp `ulyxspigot.yml` giữa S22 + S23 + S24 (`CRITICAL_BLOCKER` — `RT-01`):**
   - Khi S13 gộp `paper-server/src/main/resources/configurations/ulyxspigot.yml`, **bắt buộc gom `block-entities` (S22), `mining-alerts` (S24) và `line-of-sight` (S23) vào dưới MỘT khóa gốc `anti-xray:` duy nhất** để không bị SnakeYAML ghi đè mất cấu hình và vượt qua `ConfigUsageAudit` (S27).

---

### 2.5. `origin/agent/perf-new-option` (S26) & Bản Vá Tối Thiểu Cho 3 Lỗi Server Thật Của `S28`

1. **S26 (`AbstractFurnaceBlockEntity` Idle Backoff) — `VERIFIED_SAFE` về logic + `INTEGRATION_NOTE` (`RT-05`):**
   - `if (furnace.isLit()) furnace.litTimeRemaining--;` chạy mỗi tick trước cổng backoff; đúng tại tick `litTimeRemaining` về `0`, `isLit == furnace.isLit()` thành `false` đánh thức lò ngay lập tức để nạp nhiên liệu mới hoặc tắt `LIT=false`. Lò có `cookingTimer > 0` không bao giờ ngủ (`cookingTimer == 0` là điều kiện cứng). Mọi đường Hopper, sửa `CraftItemStack` tại chỗ, Comparator và `recipesUsed` (XP) đều bảo toàn chính xác tuyệt đối. Khi tích hợp, bỏ 3 tệp gương thừa ở `fork/` và `paper-server/src/minecraft/` (`RT-05`).
2. **Bản vá tối thiểu không regression cho 3 lỗi server thật do S28 phát hiện (`CRITICAL_BLOCKER` — `RT-04a/b/c`):**
   - **`RT-04a` (`PistonBaseBlock.java.patch:21`):** Đổi điều kiện chặn trong `triggerEvent` thành `if (id == 0 && !UlyxRedstoneLimiter.tryAcquirePiston(level))` để chỉ giới hạn nhịp mở piston (`id == 0`), luôn cho phép thu piston (`id == 1, 2`).
   - **`RT-04b` (`ObserverBlock.java.patch:10-33`):** Đưa nhánh cạnh xuống `if ((Boolean)state.getValue(POWERED))` (`15 -> 0` + `updateNeighborsInFront`) ra ngoài limiter để xung đã bật luôn tắt về `0`; chỉ bọc nhánh cạnh lên `else if (UlyxRedstoneLimiter.tryAcquireObserver(level))` (`0 -> 15`).
   - **`RT-04c` (`ServerGamePacketListenerImpl.java.patch` dòng `494, 512` + `RegionizedPlayerChunkLoader.java.patch` dòng `670`):** Chỉ tăng `aboveGroundTickCount` / `aboveGroundVehicleTickCount` khi `isChunkSent(player, chunkX, chunkZ) == true` (dữ liệu `sentChunks` hoàn toàn do server nắm giữ nên hack fly trong chunk đã tải không thể lợi dụng, đồng thời cách hunk của S20 >180 dòng nên 0 xung đột merge), kết hợp miễn ngắt `budget` cho chunk tâm nơi chân người chơi đang đứng trong `RegionizedPlayerChunkLoader`.

---

## 3. Báo Cáo Chi Tiết Pha 2: Kiểm Toán Đối Kháng Prompt 9 (Bytecode Paperclip, S20 Live Probe & Thẩm Định S11)

### 3.1. Săn Phản Ví Dụ Bằng `javap -c -p -v` Trên Toàn Bộ 6 Lớp Ngoài Paperclip & `META-INF/*`

Chúng tôi đã dịch ngược toàn bộ constant pool, bảng `BootstrapMethods` (`StringConcatFactory.makeConcatWithConstants`), và từng chỉ thị bytecode của cả **6 lớp `io/papermc/paperclip/*.class`** cùng mọi tệp điều khiển `META-INF/*` trong `UlyxSpigot-0.1.0.jar` (`scratch/s1-repro/run2/UlyxSpigot-0.1.0-b654e3cf0867/UlyxSpigot-0.1.0.jar`). Kết quả kiểm toán mọi nhánh thực thi (kể cả các nhánh lỗi không xảy ra trong CI):

| Lớp / Tệp trong Outer JAR | Chuẩn Bytecode & SHA-256 | Toàn bộ Chuỗi In Ra `System.out` / `System.err` / Message Ngoại Lệ Ở Mọi Nhánh (Lạnh, Nóng, Lỗi) | Hit `"Paper"` (`\bPaper\b`) | Kết luận Đối kháng |
|---|---|---|---:|---|
| `io/papermc/paperclip/Main.class` | Java 6 (`major 50`), `668e6188...` | - Nhánh sai phiên bản Java (`getJavaVersion() < 17`): in ra `System.err`: `"Minecraft 1.19 requires running the server with Java 17 or above. Download Java 17 (or above) from https://adoptium.net/"` -> `exit(1)`.<br>- Nhánh lỗi đọc `java.specification.version`: `"Could not determine version of the current JVM"`. | **`0`** | **Không tồn tại chữ `"Paper"` hay `"Paperclip"`** ngay cả khi người dùng chạy nhầm Java 8 / Java 11 / Java 16! |
| `io/papermc/paperclip/Paperclip.class` | Java 17 (`major 61`), `setupEnv` + `main` | - Nhánh thư mục chứa ký tự `'!'`: in `"Paperclip may not run in a directory containing '!'. Please rename the affected folder."` (tên riêng công cụ đóng gói `"Paperclip"`, không phải `"Paper"`).<br>- Nhánh chạy bình thường (cả lạnh lẫn nóng khi không bật `-Dpaperclip.patchonly=true`): in `"Starting \u0001"` -> với `META-INF/main-class` = `org.bukkit.craftbukkit.Main`, in đúng **`Starting org.bukkit.craftbukkit.Main`**.<br>- Mọi nhánh lỗi nghiêm trọng (`Util.fail`): `"Failed to download original jar"`, `"Failed to extract jar files"`, `"Failed to apply patches"`, `"Failed to find main class"`, `"Failed to load main class \u0001"`, `"Error invoking main method"`, `"Unable to determine location of Paperclip jar"`, `"Duplicate file entry for \u0001"`, `"Missing META-INF/main-class"`. | **`0`** | **`0` chuỗi `"Paper"`** ở toàn bộ nhánh thường và nhánh lỗi! |
| `io/papermc/paperclip/DownloadContext.class` | Java 17 (`major 61`), `8042e6d4...` | - Nhánh khởi động nóng (`Files.exists && Util.isFileValid` ở offset `6..28`): `return` yên lặng (`0` dòng in).<br>- Nhánh khởi động lạnh (chưa có `cache/mojang_1.21.11.jar`): in `"Downloading \u0001"` -> với `META-INF/download-context`, in đúng **`Downloading mojang_1.21.11.jar`**.<br>- Mọi nhánh lỗi mạng / sai SHA-256: `"Invalid download-context line: \u0001"`, `"Unable to parse URL in download-context"`, `"Failed to download \u0001"` (`mojang_1.21.11.jar`), `"Hash check failed for downloaded file \u0001"` (`mojang_1.21.11.jar`). | **`0`** | **`0` chuỗi `"Paper"` hay `"Paperclip"`** kể cả khi mất mạng lúc tải JAR Mojang hoặc hỏng cache! |
| `io/papermc/paperclip/PatchEntry.class` | Java 17 (`major 61`) | - Nhánh khởi động nóng: `return` yên lặng.<br>- Nhánh khởi động lạnh: in **`Applying patches`** (`META-INF/patches.list` chỉ vá duy nhất `jopt-simple-6.0-alpha-3.jar` vì `tools-sv/package.py:22` đã lọc bỏ dòng `versions\t`).<br>- Mọi nhánh lỗi vá: `"Invalid patch-list line: \u0001"`, `"Original file \u0001 does not exist"`, `"Hash check failed for original file \u0001"`, `"Patch file \u0001 does not exist"`, `"Hash check failed for patch file \u0001"`, `"Failed to patch \u0001"`, `"Hash check failed for patched file \u0001"`. | **`0`** | **`0` chuỗi `"Paper"` hay `"Paperclip"`**! |
| `io/papermc/paperclip/FileEntry.class` | Java 17 (`major 61`) | - Giải nén yên lặng (`0` dòng `System.out`). Trong `META-INF/versions.list`, tệp server nhúng trực tiếp đã được `tools-sv/package.py:13` đổi tên thành **`1.21.11/ulyx-1.21.11-133.jar`**.<br>- Mọi nhánh lỗi giải nén: `"Invalid file-list line: \u0001"`, `"Failed to extract file \u0001: Entry \u0001 does not exist"`, `"Failed to write file \u0001"`, `"Hash check failed for extracted file \u0001"`. | **`0`** | **`0` chuỗi `"Paper"`**! Ngay cả khi hỏng file server trong `versions/`, tên tệp in ra vẫn là `ulyx-1.21.11-133.jar`. |
| `io/papermc/paperclip/Util.class` | Java 17 (`major 61`), `680c54b6...` | - Mọi nhánh lỗi I/O & SHA-256: `"Could not create hashing instance"`, `"Failed to read all of the data from \u0001"`, `"Length of hex \u0001 must be divisible by two"`, `"Cannot convert non-hex string: \u0001"`, `"Invalid hex char: \u0001"`. | **`0`** | **`0` chuỗi `"Paper"` hay `"Paperclip"`**! |
| *Các nhánh lỗi JVM sớm bên trong Inner Server (`org.bukkit.craftbukkit.Main` & `net.minecraft.server.Main`)* | Java 21 (`brand-scan.tsv`) | - Bản build JVM non-GA (`Main.java:181`): `"Unsupported Java detected (...). Please update your Java version. See https://docs.papermc.io/paper/faq#unsupported-java-detected-what-do-i-do ..."` (`0` `\bPaper\b`, chỉ chứa URL tài liệu chữ thường).<br>- Chạy GUI không có `--nogui` trên Headless JRE (`net.minecraft.server.Main:158`): `"For instructions on how to install the non-headless JRE, see https://docs.papermc.io/misc/java-install"` (`0` `\bPaper\b`). | **`0`** | Không có bất kỳ nhánh lỗi khởi động ẩn nào in tên thương hiệu `"Paper"`! |

> **Kết luận Mục 3.1:** Không tồn tại bất kỳ phản ví dụ nào ở tầng Paperclip hay tầng nạp JVM sớm có thể in chữ `"Paper"` ra `stdout` hoặc `stderr`.

---

### 3.2. Kiểm Chứng Đối Kháng Bằng Chứng Runtime Sống Của S20 Trong `D-movement.txt` & `D-brand-probe.log`

Đối chiếu chéo giữa `scratch/p9-probe/D-movement.txt` (`47` dòng), `D-brand-probe.log` (`59` dòng), `D-spigot.yml` và `D-latest.log` xác nhận phép thử thực chiến trên server sống của S16 là **chặt chẽ, trung thực và có đối chứng âm đầy đủ**:

1. **Sinh mới `spigot.yml` lần đầu (`D-movement.txt:3-7`, `D-spigot.yml`):**
   - Server thật ghi đúng `settings.moved-wrongly-threshold: 1.7976931348623157E308`, `settings.moved-too-quickly-multiplier: 1.7976931348623157E308`, kèm cả 2 cờ `ulyxspigot-migrations.*: true`.
2. **Thử nghiệm Dương tính (Positive Runtime Test — `D-movement.txt:9-23`, `D-brand-probe.log:19-31`):**
   - Bot TCP thật `UlyxProbe` (`protocol=774`, chế độ Survival, đã `deop`, không quyền bay) gửi **1 gói `ServerboundMovePlayerPacket.Pos` duy nhất nhảy ngang `60.0` block** (`-0.5 -> 59.5`) và **1 gói dịch ngang `-2.0` block qua chướng ngại đá trên mặt đất** (`-0.5 -> -2.5` qua khối đá tại `(-2, -60, 2)` — nơi `player.move` va vào mặt đông khối đá ở `X = -1.0` tạo độ lệch `d10 = 3.24 > 0.0625`, trong khi hộp đích ở `-2.5` không chồng lấn khối đá nên tách bạch riêng nhánh `movedWronglyThreshold` khỏi `CLIPPED_INTO_BLOCK`).
   - Kết quả: **`0` gói setback** (`ClientboundPlayerPositionPacket`), tọa độ thực thể trên server cập nhật chính xác tới `[59.5d, -60.0d, 2.5d]` và `[-2.5d, -60.0d, 2.5d]`, `D-latest.log` có **`0`** cảnh báo `"moved too quickly!"` và **`0`** cảnh báo `"moved wrongly!"`.
3. **Thử nghiệm Đối chứng Âm (Negative Control — `D-movement.txt:25-47`, `D-brand-probe.log:33-59`, cổng cô lập `41301`):**
   - Khi admin đặt lại `0.0625` và `10.0` trong `spigot.yml` với `ulyxspigot-migrations.*: true` rồi khởi động server, cả hai giá trị `0.0625` / `10.0` được **bảo toàn nguyên vẹn** (không bị di trú đè lại).
   - Cùng hai bước di chuyển `jump60` (`4.5 -> 64.5`) và `wrongmove` (`4.5 -> 2.5`) đều bị server **từ chối và kéo giật lùi (`setbacks=1` mỗi bước)** về `[4.5d, -60.0d, -2.5d]`, ghi đúng `UlyxProbe moved too quickly! 60.0,0.0,0.0` và `UlyxProbe moved wrongly!`, đồng thời plugin `FailMoveProbe` bắt được trọn vẹn `PlayerFailMoveEvent` cho cả `MOVED_TOO_QUICKLY`, `MOVED_WRONGLY` và `CLIPPED_INTO_BLOCK`!

---

### 3.3. Kiểm Chứng Độ Trung Thực Mọi Trích Dẫn `file:line` Trong `P9C-brand-adjudication.md` & `S11.json`

Chúng tôi đã đối chiếu trực tiếp từng trích dẫn trong `P9C-brand-adjudication.md` với toàn bộ 20 tệp trong `scratch/p9-probe/` và 6 tệp mã nguồn gốc trong kho mã:

1. **Khớp tuyệt đối 100% trên toàn bộ 11 bề mặt runtime (`395` dòng) và 4 tệp cấu hình mẫu:**
   - `A-version.txt:2-5` (`146` B, `5` dòng, dòng 5 = `0.1.0`, `0` hit), `B-help.txt:49-52` (`4,880` B, `64` dòng, `3` hit cờ `--paper*`/`paper.yml`, mô tả đã là `UlyxSpigot settings`), `C-first-start.log:6-7` (`883` B, `13` dòng, `0` hit), `C-latest.log:2,5` (`789` B, `8` dòng, `0` hit), `D-console.log:7,13,22,29,33-34,59-65` (`8,919` B, `119` dòng, `1` hit datapack `paper`), `D-latest.log:2,5,8,11,18,54-60,64` (`10,518` B, `114` dòng, `1` hit datapack `paper`), `D-version-cmd.txt:1-3` (`230` B, `3` dòng, `0` hit), `D-ingame-version.txt:3-4` (`232` B, `4` dòng, `0` hit), `D-status-ping.json:1` (`124` B, `"UlyxSpigot 1.21.11"`, `protocol: 774`, `0` hit), `D-brand.txt:1` (`11` B, `UlyxSpigot`, `0` hit), `E-bind-fail.log:7,13,22,35-56` (`5,055` B, `64` dòng, `~[ulyx-1.21.11-133.jar:0.1.0]`, `1` hit datapack `paper`), cùng dòng `1` & `5` của `D-spigot.yml`, `D-paper-global.yml`, `D-paper-world-defaults.yml` và `D-ulyxspigot.yml:7` — **không sai lệch dù chỉ 1 số dòng hay 1 byte**.
2. **Khớp tuyệt đối trên `paper-hits.tsv` (`6` dòng) và `brand-scan.tsv` (`309` dòng / `91` hit `\bPaper\b`):**
   - Toàn bộ 6 hit chữ thường ở runtime (`--paper*`, `paper.yml`, và ID built-in datapack `paper` lưu trong `level.dat`) và toàn bộ 309 hit tĩnh ASM9 (bao gồm 64 hit NBT `Paper.*`, 2 hit NBT player `"Paper"`, 14 cờ `-DPaper.*`, 3 hằng `FIELD_CONST` chết đã bị compiler inline và được `BrandOutput` viết lại ở lệnh `LDC` thực thi thật, `Specification-Vendor: Paper Team`, `BRAND_PAPER_ID`, và 3 hằng ngoài bootstrap trong `WatchdogThread:105,123` & `RegionFileStorage:312`) đều được S11 phân loại trung thực, chuẩn xác về mặt kỹ thuật.
3. **Phán quyết Red-Team cho Prompt 9 (`VERIFIED_SAFE` — `RT-09`):**
   - Phán quyết **`USER_MISTAKEN_NO_BOOTSTRAP_PAPER_REMAINS`** với **`0` nhánh sửa mã và `0` commit sửa mã** của S11 là **hoàn toàn vững chắc, không có phản ví dụ, và tuân thủ nghiêm ngặt quy tắc chống sửa giả tạo của `ROADMAP.md`**.

---

## 4. Danh Sách Kiểm Tra Bắt Buộc Cho S13 (Integrator) Trước Khi Đóng Gói Release Cuối

1. **[BẮT BUỘC — `RT-01`]** Gom 3 khối `anti-xray:` của S22, S24, S23 trong `paper-server/src/main/resources/configurations/ulyxspigot.yml` vào **1 khóa gốc `anti-xray:` duy nhất**; chạy `ConfigUsageAudit` và `PerformanceConfigRegression` xác nhận xanh 100%.
2. **[BẮT BUỘC — `RT-02`]** Vá kiểm tra `.assets` (`name` + `size > 0`) khi `http_code == "200"` trong `.github/workflows/release.yml` để `gh release upload` bù các asset thiếu nếu lần chạy trước đứt mạng giữa chừng (không `--clobber`).
3. **[BẮT BUỘC — `RT-03a` & `RT-03b`]** Đổi `_handle_sigterm` sang ném `SigtermInterrupt(BaseException)` và khôi phục `server.properties` trực tiếp từ ảnh chụp preflight `properties` trong `tools-sv/kinghost_deploy_test.py`.
4. **[BẮT BUỘC — `RT-04a`, `RT-04b`, `RT-04c`]** Áp 3 bản vá tối thiểu cho `PistonBaseBlock.java.patch` (`id == 0`), `ObserverBlock.java.patch` (thả tự do nhánh tắt `POWERED == true -> false`), và `ServerGamePacketListenerImpl.java.patch` + `RegionizedPlayerChunkLoader.java.patch` (`isChunkSent` + ưu tiên chunk tâm chân người chơi) rồi chạy lại suite Mineflayer 50-bot của S28 xác nhận hết sạch cả 3 lỗi.
5. **[LƯU Ý TÍCH HỢP — `RT-05`, `RT-06`, `RT-07`]** Bỏ 3 tệp gương thừa của S26 theo `PROVENANCE.md`; gắn `LineOfSightHider.onPlayerDisconnect` vào `PlayerList.java.patch` (+ tùy chọn cooldown 20 tick sau fail-open quá hạn); giữ đúng thứ tự `PerformanceConfigRegression` (thứ 4) và `ConfigUsageAudit` (cuối cùng) trong `test.py` cùng đủ 162 dòng trong `tools-sv/sources.txt`.
6. **[BẢO TOÀN PROMPT 9 — `RT-09`]** Giữ nguyên **`0` thay đổi branding** theo đúng phán quyết `USER_MISTAKEN_NO_BOOTSTRAP_PAPER_REMAINS` của S11 và giữ `VERSION` cố định ở `0.1.0`.
