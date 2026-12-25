# S16 — Probe Runtime TCP Bot (1.21.11 Protocol 774): F3 `minecraft:brand`, In-Game `/version` & Kiểm Thử Movement S20 Có Đối Chứng Âm

- **Agent thực hiện:** `S16` (`S16-Brand-Movement-Probe` trong chuỗi `S9 -> S10 -> S16 -> S11 -> S12 -> S19`, hợp nhất thêm nhánh `S20`)
- **Nhánh thực thi:** `agent/p9-probe`
  - Tách từ `origin/agent/p9-evidence` @ `4bbcbc5bdaae24e5f865380c2f54c72c532e8958` (`S10`)
  - Merge sạch 100% (`ort` strategy, 0 xung đột) với `origin/agent/s20-movement` @ `0b1615ff8388ba8f15a856bada182461f4b25add` (`S20`) tại merge commit `fa00434`
- **Commit mã probe & chạy GitHub Actions:** `b06e3389c649d39d439d42eefce2a8a81db48b13` (**không** sửa `tools-sv/BrandOutput.java`, `SpigotConfig.java`, `tools-sv/sources.txt`, `test.py`, hay bất kỳ patch/source server/API nào)
- **GitHub Actions — Workflow `Bootstrap evidence`:** Run [`51858552849`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51858552849) (Job `160327869088`, `ubuntu-latest`, Temurin JDK `21.0.13.1+2-LTS`, Python `3.12`, trạng thái: **`success`**)
- **GitHub Actions — Workflow `CI` (`Build and test`):** Run [`51859254840`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51859254840) (Job `160330133765`, toàn bộ 12 regression suites gồm cả `MovementDefaultsRegression`, trạng thái: **`success`**)
- **Artifact đã tải & kiểm chứng:** `bootstrap-evidence-b06e3389c649d39d439d42eefce2a8a81db48b13` → lưu tại `scratch/p9-probe/`
- **JAR được kiểm thử:** `UlyxSpigot-0.1.0.jar` (`58,642,165` bytes) — SHA-256: `e1607044a1a558bc2b116b4f504e8d28f6506253f7a58866a41425948f8e8b24`
- **Phiên bản kỳ vọng (`VERSION`):** `0.1.0` — `A-version.txt`: **`0.1.0` (`PASS`)**

---

## 1. Danh Mục Tệp Đã Tạo / Sửa Trên `agent/p9-probe`

| STT | Tệp | Thao tác | Vai trò kỹ thuật |
| ---: | --- | --- | --- |
| 1 | `tools-sv/brand_probe/BrandMovementProbeClient.java` | Tạo mới | TCP socket client thực (`java.net.Socket` kết nối `127.0.0.1:<port>`) nói đúng giao thức Minecraft `1.21.11` (`protocol = 774`) bằng chính `StreamCodec` và bảng ID `ProtocolInfo.Details` (`HandshakeProtocols`, `LoginProtocols`, `ConfigurationProtocols`, `GameProtocols`, zlib compression threshold `256`) từ `work/source.jar` + `smoke/libraries` (có fallback `<server_dir>/versions` + `libraries`). Thực hiện đầy đủ pha `Handshake -> Login -> Configuration -> Play`: bắt gói `ClientboundCustomPayloadPacket(BrandPayload)` (`minecraft:brand` cho màn hình F3), gửi `ServerboundChatCommandPacket("version")` từ phía người chơi in-game để thu mọi `ClientboundSystemChatPacket`, phản hồi `ClientboundPlayerPositionPacket` bằng `ServerboundAcceptTeleportationPacket` + `ServerboundPlayerLoadedPacket`, và thực thi các bước di chuyển đơn gói `ServerboundMovePlayerPacket.Pos` + `ServerboundClientTickEndPacket`. |
| 2 | `tools-sv/brand_probe/FailMoveProbePlugin.java` | Tạo mới | Helper plugin Paper `1.21.11` gọn nhẹ (`41` dòng, `plugin.yml` `api-version: '1.21'`) lắng nghe `io.papermc.paper.event.player.PlayerFailMoveEvent` ở `EventPriority.MONITOR` và ghi log chuẩn `FAIL_MOVE_EVENT_FIRED: player=... reason=... allowed=... logWarning=... from=(...) to=(...)`. **Chỉ cài đặt trong thư mục tạm riêng biệt của Kịch bản Đối Chứng Âm S20**, tuyệt đối không cài vào Kịch bản D để giữ log khởi động Kịch bản D nguyên bản 100% (`Initialized 0 plugins`). |
| 3 | `tools-sv/brand_probe/run_probe.py` | Tạo mới | Entrypoint hook `tools-sv/brand_probe/run_probe.py` tương thích trực tiếp với `resolve_brand_probe_hook()` của `S9`/`S10`: biên dịch `BrandMovementProbeClient.java` (có cache `.class` giữa Kịch bản D và Đối chứng âm) và đóng gói `FailMoveProbe.jar` cho Kịch bản Đối chứng âm. |
| 4 | `tools-sv/bootstrap_evidence.py` | Sửa | Đồng bộ hai chiều không race-condition giữa `proc.stdin`/`proc.stdout` của server và TCP bot `UlyxProbe` trong Kịch bản D (`op UlyxProbe` -> `/version` in-game -> `forceload`/`fill`/`gamemode survival`/`deop`/`tp` -> nhảy 60 block trong 1 packet -> đặt `minecraft:stone` trên mặt đất và đi lệch xuyên qua block -> truy vấn `data get entity UlyxProbe Pos`); bổ sung `run_s20_negative_control(...)` trong `tempfile.TemporaryDirectory()` độc lập với `spigot.yml` đặt `0.0625` / `10.0` + `ulyxspigot-migrations.*: true` + `FailMoveProbe.jar`; xuất báo cáo kiểm chứng đầy đủ ra `evidence/D-movement.txt`; đưa `D-brand.txt` và `D-ingame-version.txt` vào diện quét bắt buộc của `paper-hits.tsv` và `SUMMARY.md`. |
| 5 | `audits/2026-12-26/S16-runtime-brand-movement-probe.md` | Tạo mới | Báo cáo bằng chứng runtime F3 `minecraft:brand`, in-game `/version`, kiểm thử S20 hai chiều (mặc định + đối chứng âm), và bảng tổng hợp toàn bộ 11 bề mặt output bàn giao cho `S11`. |

---

## 2. Bằng Chứng Runtime F3 `minecraft:brand` & Lệnh `/version` In-Game (Prompt 9)

### 2.1. Chuỗi F3 `minecraft:brand` Nhận Qua TCP Socket Thật (`evidence/D-brand.txt`)

- **Phiên kết nối thực tế (`D-console.log:69-71`, `D-brand-probe.log:4-10`):**
  - Cổng TCP server Kịch bản D: `127.0.0.1:49037` (`protocol = 774`, `compressionThreshold = 256`).
  - Tài khoản bot offline-mode: `UlyxProbe` (`UUID = 76f45ef7-e146-3f00-8cb8-9c9aebfe530a`, `entity id = 1`, spawn tại `(-1.5, -60.0, 2.5)`).
  - Ngay khi bước vào pha `Configuration` (`ServerConfigurationPacketListenerImpl.startConfiguration`), server gửi gói `ClientboundCustomPayloadPacket` mang `BrandPayload` trên kênh `minecraft:brand` lấy từ `MinecraftServer.getServerModName()` → `UlyxConfig.getServerBrandNameDisplay()`.
- **Nội dung nguyên văn `evidence/D-brand.txt` (`11` bytes, `1` dòng):**
  ```text
  UlyxSpigot
  ```
- **Kết quả quét `paper-hits.tsv` trên `D-brand.txt`:** `0` hit `(?i)paper`, `0` hit `\bPaper\b`. Màn hình F3 của người chơi hiển thị đúng `"UlyxSpigot"` (client ghép `"\"UlyxSpigot\" server"`), hoàn toàn không còn chữ `"Paper"`.

### 2.2. Output Lệnh `/version` Gửi Từ Client In-Game Sau Khi Cấp OP (`evidence/D-ingame-version.txt`)

- **Trình tự thực thi (`D-console.log:72-73`, `D-brand-probe.log:11-20`):**
  1. Sau khi `UlyxProbe` hoàn tất vào pha `Play` và gửi `ServerboundAcceptTeleportationPacket` + `ServerboundPlayerLoadedPacket`, console server thực thi `op UlyxProbe` (`[22:39:34 INFO]: Made UlyxProbe a server operator`).
  2. Từ phía client TCP, `UlyxProbe` xóa thông báo join trước đó và gửi gói `ServerboundChatCommandPacket("version")` (`[22:39:34 INFO]: UlyxProbe issued server command: /version`).
  3. Client thu nguyên văn mọi dòng `ClientboundSystemChatPacket` (`overlay = false`) mà người chơi nhận được trong khung chat in-game.
- **Nội dung nguyên văn `evidence/D-ingame-version.txt` (`206` bytes, `3` dòng):**
  ```text
  [Server: Made UlyxProbe a server operator]
  This server is running UlyxSpigot version 0.1.0 (Implementing API version 1.21.11-R0.1-SNAPSHOT)
  UlyxSpigot updates: https://github.com/HardestCockEver/UlyxSpigot
  ```
- **Kết quả quét `paper-hits.tsv` trên `D-ingame-version.txt`:** `0` hit `(?i)paper`, `0` hit `\bPaper\b`, báo đúng phiên bản `0.1.0` và URL repository `UlyxSpigot`.

---

## 3. Kiểm Chứng Runtime S20 Movement Defaults (`Double.MAX_VALUE`) & Kịch Bản Đối Chứng Âm (`0.0625` / `10.0`)

### 3.1. Xác Nhận Cấu Hình Sinh Mới `evidence/D-spigot.yml`

Trích nguyên văn `evidence/D-spigot.yml` (`5,037` bytes, `185` dòng) sinh mới lần đầu trong Kịch bản D:
- Header (`D-spigot.yml:1-6`, đã được `BrandOutput` viết lại):
  ```yaml
  # This is the Spigot configuration file for UlyxSpigot.
  ...
  # If you need help with the configuration or have any questions related to UlyxSpigot,
  ```
- Khóa ngưỡng di chuyển (`D-spigot.yml:26-27`):
  ```yaml
  settings:
    moved-wrongly-threshold: 1.7976931348623157E308
    moved-too-quickly-multiplier: 1.7976931348623157E308
  ```
- Marker migration một lần (`D-spigot.yml:183-185`, `config-version: 12` tại dòng `166`):
  ```yaml
  ulyxspigot-migrations:
    moved-wrongly-threshold: true
    moved-too-quickly-multiplier: true
  ```

### 3.2. Bảng Đối Chiếu Kết Quả Thực Nghiệm Hai Chiều (`evidence/D-movement.txt`)

Cả hai kịch bản đều chạy bot `UlyxProbe` ở chế độ **Survival, đã `deop` (không có quyền OP, không bay `mayfly = false`)**, các chunk dọc hành lang kiểm thử đã được nạp đầy đủ (`forceload add` + `fill`) để loại trừ nhiễu `MOVED_INTO_UNLOADED_CHUNK`, và kiểm chứng tọa độ thực thể từ chính server qua lệnh `data get entity UlyxProbe Pos`:

| Hạng mục kiểm chứng | Kịch bản D — Mặc định UlyxSpigot (`Double.MAX_VALUE`) | Đối chứng âm — Admin hoàn nguyên Spigot (`0.0625` / `10.0`, markers `true`, + `FailMoveProbe`) |
| --- | --- | --- |
| Cổng TCP & môi trường | `127.0.0.1:49037` (0 plugin) | `127.0.0.1:39541` (`tempfile.TemporaryDirectory()` riêng + `FailMoveProbe.jar`) |
| `spigot.yml` sau khi khởi động | `1.7976931348623157E308` / `1.7976931348623157E308` (markers `true`) | **Giữ nguyên `0.0625` / `10.0`** (markers `true` ngăn ghi đè lại `Double.MAX_VALUE`) |
| Vị trí xuất phát chuẩn hóa | `(-1.500, -60.000, 2.500)` | `(1.500, -60.000, -2.500)` |
| **Bước A: Nhảy ngang `+60.0` block trong 1 gói `Pos`** (`d7 = 3600.0`) | Đích `(58.500, -60.000, 2.500)` → **`0` setback**, server `Pos = [58.5d, -60.0d, 2.5d]` (**CHẤP NHẬN**) | Đích `(61.500, -60.000, -2.500)` → **`1` setback** (`tp id=3`), server kéo về `Pos = [1.5d, -60.0d, -2.5d]` (**TỪ CHỐI & KÉO VỀ**) |
| **Bước B: Đi ngang `-2.0` block xuyên qua 1 khối `minecraft:stone` đặt trên mặt đất** (`d7_speed = 4.0 <= 100`, `d7_wrongly = (-1.8)^2 = 3.24 > 0.0625`) | Khối đá tại `(-3, -60, 2)`, đích `(-3.500, -60.000, 2.500)` → **`0` setback**, server `Pos = [-3.5d, -60.0d, 2.5d]` (**CHẤP NHẬN**) | Khối đá tại `(0, -60, -3)`, đích `(-0.500, -60.000, -2.500)` → **`1` setback** (`tp id=5`), server kéo về `Pos = [1.5d, -60.0d, -2.5d]` (**TỪ CHỐI & KÉO VỀ**) |
| Cảnh báo `moved too quickly!` trong `logs/latest.log` | **`0` dòng** | **`1` dòng:** `[22:39:57] [Server thread/WARN]: UlyxProbe moved too quickly! 60.0,0.0,0.0` |
| Cảnh báo `moved wrongly!` trong `logs/latest.log` | **`0` dòng** | **`1` dòng:** `[22:39:58] [Server thread/WARN]: UlyxProbe moved wrongly!` |
| Sự kiện `PlayerFailMoveEvent` ghi nhận | Không bắn | `reason=MOVED_TOO_QUICKLY` (`from=(1.500,-60.000,-2.500) to=(61.500,-60.000,-2.500)`) & `reason=MOVED_WRONGLY` (`from=(1.500,-60.000,-2.500) to=(-0.500,-60.000,-2.500)`, theo sau bởi `CLIPPED_INTO_BLOCK` tại `ServerGamePacketListenerImpl.java:1658`) |

---

## 4. Tổng Hợp Toàn Bộ 11 Tệp Output Người Dùng Nhìn Thấy Đã Quét Trong `paper-hits.tsv` (Bàn Giao Cho `S11`)

Với sự bổ sung `D-brand.txt` và `D-ingame-version.txt` vào `scan_paper_hits`, bộ artifact `bootstrap-evidence-<sha>` hiện bao phủ đầy đủ **100% mọi góc quan sát runtime và tĩnh** theo yêu cầu Prompt 9:

| # | Tệp bằng chứng | Góc quan sát người dùng | Bytes | Dòng | Đã quét `paper-hits.tsv` | Hit `(?i)paper` | Hit `\bPaper\b` |
| ---: | --- | --- | ---: | ---: | :---: | ---: | ---: |
| 1 | `A-version.txt` | CLI Paperclip bootstrap + `--version` (`0.1.0`) | 146 | 5 | `yes` | **0** | **0** |
| 2 | `B-help.txt` | CLI `--help` (mô tả tùy chọn dòng lệnh) | 4,880 | 64 | `yes` | **3** *(cờ `--paper*` / `paper.yml` chữ thường)* | **0** |
| 3 | `C-first-start.log` | Khởi động lần đầu chưa có `eula.txt` (console stdout/stderr) | 881 | 13 | `yes` | **0** | **0** |
| 4 | `C-latest.log` | Khởi động lần đầu chưa có `eula.txt` (`logs/latest.log`) | 787 | 8 | `yes` | **0** | **0** |
| 5 | `D-console.log` | Full boot tới `Done`, khối first-start, phiên người chơi thật (console) | 8,916 | 119 | `yes` | **1** *(`data pack paper` chữ thường)* | **0** |
| 6 | `D-latest.log` | Full boot tới `Done`, khối first-start, phiên người chơi thật (`latest.log`) | 10,515 | 114 | `yes` | **1** *(`data pack paper` chữ thường)* | **0** |
| 7 | `D-version-cmd.txt` | Lệnh `version` gõ từ console server | 230 | 3 | `yes` | **0** | **0** |
| 8 | `D-status-ping.json` | Gói TCP Server List Ping JSON (`"UlyxSpigot 1.21.11"`, `protocol=774`) | 124 | 1 | `yes` | **0** | **0** |
| 9 | `D-brand.txt` | Gói `custom_payload` kênh `minecraft:brand` cho màn hình F3 (`UlyxSpigot`) | 11 | 1 | `yes` | **0** | **0** |
| 10 | `D-ingame-version.txt` | Lệnh `/version` do người chơi gửi từ client in-game | 206 | 3 | `yes` | **0** | **0** |
| 11 | `E-bind-fail.log` | Lỗi khởi động `FAILED TO BIND TO PORT` + stacktrace JAR | 5,053 | 64 | `yes` | **1** *(`data pack paper` chữ thường)* | **0** |
| — | **Tổng cộng 11 tệp output** | **Toàn bộ bề mặt runtime CLI / Console / Log / Ping / F3 / In-game** | **31,749** | **395** | **11/11 tệp** | **6** | **0** |

Đi kèm trong cùng artifact `scratch/p9-probe/`:
- `brand-scan.tsv` (`88,798` bytes, `310` dòng = `309` hit tĩnh ASM toàn bộ 3 tầng JAR từ `BrandScan.java`);
- `D-movement.txt` (`3,297` bytes, `47` dòng) & `D-brand-probe.log` (`5,942` bytes, `59` dòng);
- Snapshot cấu hình sinh mới: `D-spigot.yml`, `D-paper-global.yml`, `D-paper-world-defaults.yml`, `D-ulyxspigot.yml`.
