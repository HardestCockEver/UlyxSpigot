# Báo cáo S24 — Cảnh báo Đào Quặng Bất Thường (Anti-Xray Mining Pattern Alerts)

- **Vai trò:** S24 (Mining Pattern Alerts & `/ulyx antixray` Staff UX)
- **Nhánh làm việc:** `agent/ax-alerts` (không đụng `main`, giữ nguyên `VERSION = 0.1.0`, không đụng release lịch sử `universespigot-1.21.11-hmm`)
- **Mốc gốc (`main`):** `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`

---

## 1. Tổng quan thiết kế & Nguyên tắc an toàn

`MiningPatternAlerts` bổ sung lớp quan sát hành vi đào ngầm theo thời gian thực cho đội ngũ vận hành mà **không thay đổi cơ chế mô phỏng game** và **tuyệt đối không tự phạt / kick / ban người chơi**:

1. **Mặc định tắt hoàn toàn (`anti-xray.mining-alerts.enabled: false`):**
   - Trên đường nóng `ServerLevel#levelEvent`, khi `type != LevelEvent.PARTICLES_DESTROY_BLOCK` (`2001`) hoặc `enabled == false`, hàm thoát ngay chỉ sau phép so sánh số nguyên và 1 lần đọc `volatile` (`MiningAlertsPolicy`), không cấp phát bộ nhớ, không tra cứu registry hay map.
2. **Bộ lọc miễn trừ chính xác:**
   - Bỏ qua hoàn toàn người chơi ở chế độ **Creative** hoặc **Spectator** (`player.isCreative() || player.isSpectator()`).
   - Bỏ qua người chơi có quyền `ulyxspigot.antixray.bypass` (được đăng ký mặc định `PermissionDefault.FALSE` để OP khi tự test ở Survival không bị miễn trừ ngầm ngoài ý muốn, trong khi `ulyxspigot.antixray.notify` có `PermissionDefault.OP`).
   - Chỉ ghi nhận các block đào tại độ cao `y <= maxBlockHeight` (lấy từ `level.paperConfig().anticheat.antiXray.maxBlockHeight`, mặc định `64`).

---

## 2. Chi tiết thuật toán chấm điểm & Chống báo động giả

| Cơ chế | Triển khai (`MiningPatternAlerts.java`) | Lý do kỹ thuật & Chống false-positive |
| --- | --- | --- |
| **Cửa sổ trượt thread-safe** | `ConcurrentHashMap<UUID, PlayerMiningWindow>`; mỗi `PlayerMiningWindow` đồng bộ cục bộ (`synchronized (this)`) trên `ArrayDeque<MiningEvent>` theo `window-seconds` (mặc định `300s`). | Không có khóa toàn cục giữa các người chơi; an toàn tuyệt đối khi nhiều region thread (Folia) hoặc lệnh `/ulyx antixray` truy cập đồng thời. |
| **Phân loại block nền vs quặng quý** | `BlockSets` (lazy holder, an toàn thứ tự `Bootstrap`): đếm nhóm đá nền (`stone`, `deepslate`, `tuff`, `granite`, `diorite`, `andesite`, `calcite`, `dripstone_block`, `netherrack`, `basalt`, `blackstone`, `end_stone`...) và nhóm quặng quý (`antiXray.hiddenBlocks` khi `antiXray.enabled` — loại trừ `EntityBlock` như `CHEST`/`ENDER_CHEST` và tự bổ sung `ANCIENT_DEBRIS` ở Nether — hoặc tập quặng quý mặc định gồm `diamond`, `ancient_debris`, `emerald`, `gold`, `lapis`). | Đập rương trong kho ngầm hoặc đào than/đồng thông thường khi `antiXray.enabled == false` không bao giờ làm nhiễu tỉ lệ quặng quý. |
| **Gom nhóm mạch quặng (`VEIN_DEDUP_RADIUS = 2`)** | Chuẩn hóa họ quặng (`oreFamilyKey`: gộp `DIAMOND_ORE` + `DEEPSLATE_DIAMOND_ORE`, v.v.) và kiểm tra khoảng cách Chebyshev `max(|dx|, |dy|, |dz|) <= 2` với mọi ô quặng cùng họ còn hiệu lực trong cửa sổ trượt. | Một mạch 8 viên kim cương (kể cả nằm vắt ngang ranh giới `Y = 0` giữa Stone và Deepslate) chỉ tính là **1 mạch duy nhất** (`veinsFound = 1`), không làm lệch cả tử số lẫn mẫu số (`sampledBlocks = stoneBlocks + veinsFound`). |
| **Điểm thưởng mạch chôn kín (`buried-vein-weight: 2.0`)** | Khi phát hiện mạch mới, kiểm tra 6 mặt kề bằng `level.getBlockStateIfLoaded` (không bao giờ nạp chunk chưa tải): nếu chạm `CAVE_AIR`/`VOID_AIR` hoặc chạm `AIR` có sẵn mà **không nằm trong lịch sử ô hầm người chơi đó vừa đào tới** (`activeMinedCounts`), mạch được tính là lộ thiên (`1.0x`); ngược lại tính là chôn kín (`buried-vein-weight`, mặc định `2.0x`). | Xử lý chính xác cả hầm 1x1 lẫn hầm đứng 1x2 (nơi người chơi vừa đập cả ô đá phía trước và ô đá phía trên viên quặng), đồng thời loại trừ chuẩn xác quặng lộ thiên trên vách hang tự nhiên phẳng (vốn cũng chỉ tiếp xúc 1 mặt không khí hang!). |
| **Ngưỡng & Cooldown chống spam** | Chỉ phát cảnh báo **ngay tại thời điểm phát hiện mạch quặng quý mới** (`newVeinDiscovered == true`) khi `sampledBlocks >= min-stone-blocks` (`40`), `weightedRatio >= ore-ratio-threshold` (`0.18`), và đã qua `alert-cooldown-seconds` (`30s`) tính bằng `hasAlerted` + `System.nanoTime()`. | Đào đá thường sau khi hết cooldown không bao giờ bắn lại cảnh báo cũ; khi staff bấm `[TP]`, tọa độ luôn trỏ đúng mạch quặng quý vừa bị đào trúng. |

---

## 3. Điểm tích hợp tối thiểu & Khả năng ghép nhánh không xung đột (S20–S25)

Đã rà soát toàn bộ 119 tệp vá trong `paper-server/patches/sources/` trước khi đặt hook:

1. **`paper-server/patches/sources/net/minecraft/server/level/ServerLevel.java.patch` (`levelEvent`):**
   - Trong `ServerPlayerGameMode#destroyBlock`, sau khi `BlockBreakEvent` đã chạy qua toàn bộ plugin và không bị hủy, đồng thời vượt qua kiểm tra `blockActionRestricted`, server gọi `Block#playerWillDestroy` -> `ServerLevel#levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state))` **ngay trước khi** `level.removeBlock(pos, false)` xóa block khỏi chunk.
   - Đặt đúng 1 dòng `org.ulyxspigot.ulyxspigot.antixray.MiningPatternAlerts.onLevelEvent(this, entity, type, pos, data);` ngay đầu `ServerLevel#levelEvent` (trước bộ lọc `UlyxPacketFilters.levelEventPacket`, đảm bảo hoạt động cả khi `particles.disableBlockBreakParticles: true` và miễn nhiễm với các `BlockBreakEvent` giả do plugin tự gọi để dò quyền).
2. **`paper-server/patches/sources/net/minecraft/server/players/PlayerList.java.patch` (`remove`):**
   - Đặt đúng 1 dòng `org.ulyxspigot.ulyxspigot.antixray.MiningPatternAlerts.onPlayerQuit(player.getUUID());` khi người chơi rời server để giải phóng ngay trạng thái `UUID`.
3. **Không xung đột với các nhánh song song:**
   - Không chạm `ChunkPacketBlockController*`, `ClientboundLevelChunk*`, `WorldConfiguration`, `ServerEntity`, hay `ServerGamePacketListenerImpl` (vùng của S20, S21, S22, S23, S25).

---

## 4. UX Thông báo Staff, Lệnh `/ulyx antixray` & Tính tương thích Folia

- **Thông báo Adventure `Component` (`MiningPatternAlerts#buildAlertComponent`):**
  - Hiển thị màu sắc phân tách rõ người chơi, số mạch phát hiện, số mạch chôn kín, tổng block mẫu và tỉ lệ trọng số `%`, kèm nhãn `[TP]`.
  - **Hover (`HoverEvent.showText`):** hiển thị tên world, tọa độ `x, y, z` + tên quặng, thống kê cửa sổ (`veins / sampledBlocks`, `base`, `rawOre`), số mạch chôn kín + hệ số nhân, và tỉ lệ `%` so với ngưỡng.
  - **Click (`ClickEvent.suggestCommand`):** gợi ý sẵn `/tp <x> <y> <z>` trên khung chat của staff.
  - **Gửi Folia-safe:** duyệt `PlayerList.players` (`CopyOnWriteArrayList<ServerPlayer>`); nếu đang ở cùng region thread (`TickThread.isTickThreadFor(staff)`), kiểm tra quyền `ulyxspigot.antixray.notify` và gửi trực tiếp; nếu khác region trên Folia, chuyển về đúng region sở hữu của từng staff qua `staff.getBukkitEntity().taskScheduler.schedule(..., null, 1L)`.
  - **Server Logger:** ghi đúng 1 dòng cảnh báo gọn bằng `logger.warning(...)`.
- **Lệnh `/ulyx antixray [status|inspect <player>|reset <player>]` (`UlyxCommand.java`):**
  - Hỗ trợ đầy đủ `/ulyx antixray` (mặc định `status`), `/ulyx antixray status`, `/ulyx antixray inspect <player>`, `/ulyx antixray reset <player>`.
  - **Tab-complete đầy đủ:** gợi ý subcommand cấp 1 (`reload`, `mspt`, `antixray`) theo đúng quyền của người gửi (khắc phục việc `CommandUtil.getListMatchingLast` cũ kiểm tra nhầm quyền `bukkit.command.paper`), subcommand cấp 2 (`status`, `inspect`, `reset`), và tên người chơi đang online + đang có cửa sổ theo dõi cho `inspect`/`reset`.
  - **An toàn offline/null player:** phân giải theo thứ tự `getPlayerExact` -> `MiningPatternAlerts.findTrackedUuidByName` -> `getOfflinePlayerIfCached` -> `UUID.fromString`; tuyệt đối không gọi `Bukkit.getOfflinePlayer(String)` gây nghẽn HTTP Mojang trên tick thread.

---

## 5. Danh sách tệp tạo/sửa

1. `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/antixray/MiningPatternAlerts.java` (mới)
2. `tools-sv/sources.txt` (đăng ký biên dịch `MiningPatternAlerts.java`)
3. `paper-server/src/main/resources/configurations/ulyxspigot.yml` (khối `anti-xray.mining-alerts`)
4. `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java` (`MiningAlertsPolicy`, nạp cấu hình và dọn cửa sổ khi tắt qua `/ulyx reload`)
5. `paper-server/src/main/java/io/papermc/paper/command/UlyxCommand.java` (`/ulyx antixray [status|inspect <player>|reset <player>]` + tab-complete)
6. `paper-server/patches/sources/net/minecraft/server/level/ServerLevel.java.patch` (hook 1 dòng tại `levelEvent`)
7. `paper-server/patches/sources/net/minecraft/server/players/PlayerList.java.patch` (hook 1 dòng dọn state tại `remove`)
8. `tools-sv/MiningPatternRegression.java` (mới) & `test.py` (đăng ký chạy trong bộ 12 bài regression trên CI)

---

## 6. Kiểm thử hồi quy & Bằng chứng GitHub Actions CI

`tools-sv/MiningPatternRegression.java` kiểm chứng định lượng toàn bộ các kịch bản:
- Mặc định `anti-xray.mining-alerts.enabled == false` và hành vi nạp lại cấu hình `UlyxConfig.reload()` (tự xóa cửa sổ cũ khi tắt).
- Bỏ qua Creative/Spectator, quyền `ulyxspigot.antixray.bypass`, block trên `maxBlockHeight`, và loại trừ `EntityBlock` (`CHEST`).
- Đào strip-mine 1x2 hợp lệ kết hợp đào quặng lộ thiên trong hang `CAVE_AIR` -> **0 cảnh báo**.
- Đào hầm xuyên đá thẳng tới 5 mạch quặng chôn kín liên tiếp vượt ngưỡng `>= 40` block và `>= 18.0%` -> **báo động đúng 1 lần**, xác minh đầy đủ nội dung chat, `HoverEvent.Action.SHOW_TEXT` và `ClickEvent.Action.SUGGEST_COMMAND` (`/tp 0 -54 39`).
- Chống spam trong thời gian `alert-cooldown-seconds` (`30s`), báo động tiếp khi phát hiện mạch mới sau cooldown, và **không bao giờ báo động giả khi đào đá thường** sau cooldown.
- Gom nhóm mạch 8 viên kim cương liên thông (`DIAMOND_ORE` + `DEEPSLATE_DIAMOND_ORE`) trong bán kính Chebyshev `<= 2` thành đúng `1` mạch; phân biệt đúng quặng khác loại sát bên và mạch cùng loại ngoài bán kính `2`.
- Tự động hết hạn từng phần và toàn phần theo cửa sổ trượt `window-seconds`.
- Dọn sạch trạng thái `UUID` khi `onPlayerQuit` và khi chạy `/ulyx antixray reset <player>`; kiểm chứng tab-complete theo quyền và xử lý êm người chơi offline trên `UlyxCommand`.

### Bằng chứng CI trên GitHub-hosted runner
- **Workflow run (mã nguồn đã xác minh xanh 100%):** [`51853100658`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51853100658) (Job `160310333807`, nhánh `agent/ax-alerts`, commit `1e908719f678072580fc2bec234d11058d46ce10`)
- **Kết quả biên dịch & kiểm tra nhị phân:** `Compiled 154 server sources and SIMD API`, `Missing named-class symbols: 0` (cả server và API), `Verified: 484`, `--version` trả đúng `0.1.0`.
- **Kết quả `python3 test.py`:** Toàn bộ **12/12** regression suite (11 bài hiện có + `MiningPatternRegression`) đều `PASS` 100%.
- **Artifact phát sinh:** `UlyxSpigot-0.1.0-1e908719f678` (`jar_sha256=e9888886aa72aa978a38b4bbd99713944c8bd57cb75d2934de71a8fb10a19c63`).

### Checklist rà soát cuối cùng
- [x] API đúng phiên bản Minecraft Java 1.21.11 / Paper #133 (`Identifier`, Adventure 4.26.1, Moonrise `TickThread` & `EntityScheduler`)
- [x] Folia-safe 100% (`ConcurrentHashMap` + khóa theo từng `PlayerMiningWindow`, `getBlockStateIfLoaded` không nạp chunk, chuyển tiếp thông báo khác region qua `EntityScheduler`)
- [x] Xử lý đầy đủ null / offline player / biên độ cao / `System.nanoTime() == 0`
- [x] Không tạo hay can thiệp packet container/protocol wire-level; hoàn toàn tương thích với GrimAC / Matrix / Intave / CultAC
- [x] Regression test `MiningPatternRegression` đã viết và pass 100% trên GitHub Actions CI
- [x] Cấu hình `ulyxspigot.yml` mặc định tắt (`enabled: false`), có chú thích rõ ràng, không áp cấu hình thử nghiệm vào mặc định
- [x] UX thông báo Adventure Component và lệnh `/ulyx antixray` kèm tab-complete rõ ràng, không spam
