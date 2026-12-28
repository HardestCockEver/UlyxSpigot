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

## Cập nhật 28/12/2026 — Wave 4: Ghi công upstream, giấy phép & kiểm toán chọn lọc

Wave 4 tích hợp có chọn lọc các tối ưu hiệu năng và bản vá sửa lỗi từ hệ sinh thái Paper/Leaf trên nhánh `ver/1.21.11` (`151` patch tại `patches/sources/`, `45` tệp Java trong `src/main/java/`, `5` tệp API trong `api-src/main/java/`, `202` dòng `lists/sources.txt` gồm `124` `paper.list` + `33` `extra.list`) và nhánh chị em `ver/26.2` (`148` patch, `45` tệp Java `src/main/java/`, `5` tệp API, `198` dòng `lists/sources.txt` gồm `123` `paper.list` + `30` `extra.list`). `lists/paper.list` giữ nguyên không chỉnh sửa; `0` tệp `.jar` được theo dõi trong Git.

### Commit tham chiếu cục bộ của `Leaf` (chỉ đọc)

| Nhánh `Winds-Studio/Leaf` | Commit SHA | Ngày / Mô tả |
| --- | --- | --- |
| `origin/ver/1.21.11` | `d2ef60bf2ee05bac90637280f30273a8308a6b3a` | `2026-12-26` — `Backport redundant spawn list check optimization from 26.3 (#1032)` |
| `origin/ver/26.2` | `9bf45eba62cca9de42136ba7c27e82867631b0f1` | `2026-12-19` — `[Port] Sync changes to 26.2 (#1023)` |
| `ver/26.3` | `551302c55a744c1cd0880d3848fa57762a8093f2` | `2026-12-26` — `[ci skip] Update contribution related docs (#1039)` (bao gồm PR `#1034` commit `80b75b0e`: `Reuse chunk data for per-player mob caps (#1034)`) |

### Bảng ghi công & giấy phép Wave 4

| Nguồn upstream | Giấy phép | Phạm vi tích hợp trong Wave 4 |
| --- | --- | --- |
| **Leaf** (`Winds-Studio/Leaf`) | GPL-3.0-only / MIT theo từng patch | Tham chiếu `origin/ver/1.21.11`, `origin/ver/26.2` và `ver/26.3` (kể cả PR `#1034` `80b75b0e`): `BinaryGoalSet`, `EvictingRingList` (`MC-301114`), `ClientboundLightUpdatePacketData`, `SortedArraySet`, `Sensing`, `SynchedEntityData`, `SWMRNibbleArray`, `ThreadedTicketLevelPropagator`, `PalettedContainer`, `LevelChunk`, `LevelTicks`, `SerializableChunkData`, `ClientboundLevelChunkPacketData`, `ClientboundCommandsPacket`, `New/OldMinecartBehavior` listener guard, `ServerDebugSubscribers`, `Entity.EMPTY_PASSENGERS`, `PaperConfigurationTask` virtual threads, `NaturalSpawner`, và `EventLoopGroupHolder` (giữ kiểm tra fallback `IO_URING` an toàn). |
| **Gale / Velocity** | GPL-3.0-only / MIT | `VarInt`/`VarLong` unrolled (bảo toàn `VarInt.writeOld` trên `1.21.11` và `VarInt.writeSlow` trên `26.2`), `PlayerList.sendAllPlayerInfoBuckets`, `Commands` `PlayerCommandSendEvent`, `EntityGetter` tối ưu bình phương khoảng cách, `EnderMan` `getChunkIfLoaded`, và `ServerEntity` kiểm tra tham chiếu `deltaMovement != lastSentMovement` (Airplane). |
| **SparklyPaper** | GPL-3.0-only | `BlockEntityTickersList` (tương ứng Paper PR `#9970`), `Level` `canSee` fast-path, `MapItem` bỏ qua cập nhật khi không có `CraftMapRenderer`, và `ServerEntity` bỏ qua `distanceToSqr` thừa. |
| **Paper PRs & backports** | GPL-3.0-only | Paper PR `#10172` (`Connection` Netty `lazyExecute` cho gói không flush, opt-in), Paper PR `#11398` (ticket `RegionizedPlayerChunkLoader.PLAYER_JOIN` khi đăng nhập), Paper PR `#14001` (`ItemStack` sửa `captureTreeGeneration` trong `finally` trên `1.21.11`), commit `7e34fba076` (`ServerWaypointManager.locatorBarEnabled` cache trên `1.21.11`), và commit `c39822ae08` (`KeepAlive.copyForListenerHandoff` trên `1.21.11`). |
| **Purpur** (`PurpurMC/Purpur`) | MIT | `ReduceUselessEntityMovePackets` (`ServerEntity`) — đã sửa lỗi kiểm tra góc tuyệt đối `Rot(0, 0)` (xem mục dưới). |
| **Canvas** | GPL-3.0-only | `FilterClientboundSetEntityMotionPacket` (`ServerEntity`, opt-in) — bảo toàn `ItemEntity`, `EyeOfEnder`, `Squid`, `ShulkerBullet`, và `FishingHook`. |
| **VMP** | MIT | `LocalMobCapCalculator` dùng `int[]` thay `Object2IntOpenHashMap`, và `ChunkMap.entityMap` dùng `Int2ObjectLinkedOpenHashMap`. |
| **HaHaWTH** | GPL-3.0-only (§7(b)) | `CollisionUtil` (`reduce PalettedContainer lookup in collisions`, tham chiếu Leaf `0303`): giữ nguyên thông báo ghi công theo GNU GPLv3 điều khoản bổ sung §7(b): `Original patch by HaHaWTH <102713261+HaHaWTH@users.noreply.github.com>`. *(Lưu ý red-team: dòng chú thích hiện tại trên `ver/1.21.11` ghi `Original patch idea by HaHaWTH ...`, nên rút chữ `idea` để khớp nguyên văn như `ver/26.2`.)* |

### Các bản vá cố ý TỪ CHỐI

- **Leaf `0055` (`0055-Skip-entity-move-if-movement-is-zero.patch`)**: KHÔNG port — rủi ro lệch vật lý/va chạm và tương tác plugin/anticheat.
- **Leaf `0226` (`0226-Optimise-player-movement-checks.patch`)**: KHÔNG port — rủi ro ảnh hưởng kiểm tra di chuyển phía server và độ chính xác với plugin bảo mật/di chuyển.

### Các lỗi upstream đã SỬA khi port vào Wave 4

1. **Leaf `BinaryGoalSet.java`**: bản gốc tìm `gap` cuối nhóm cùng priority nhưng lại chèn vào `left`, làm đảo ngược thứ tự FIFO của Vanilla. UlyxSpigot chèn tại `gap` trên cả hai nhánh.
2. **Leaf `0279` (`0279-optimize-entity-in-fluid.patch`) trong `LivingEntity.travel`**: bản gốc gọi `this.level().getFluidState(blockPos);` nhưng bỏ rơi giá trị trả về, truyền `null` vào `shouldTravelInFluid(...)` gây NPE. UlyxSpigot `1.21.11` gán lại `ulyxFluid = this.level().getFluidState(ulyxPos);`; nhánh `26.2` bỏ qua patch này và giữ nguyên mã gốc an toàn.
3. **Leaf `0197` (`0197-Rewrite-ClientboundLightUpdatePacketData.patch`)**: bản gốc cố định `ThreadLocal<byte[][]>` kích thước `256` và không xóa tham chiếu trong `finally`. UlyxSpigot tự động mở rộng mảng khi `sectionCount > buffer.length` và gọi `Arrays.fill(..., null)` trong `finally` trên cả hai nhánh.
4. **Purpur / Leaf `0165` (`0165-Dont-send-useless-entity-packets.patch`)**: bản gốc so `getYRot() == 0 && getXRot() == 0` (góc tuyệt đối bằng `0`), khiến packet quay về `(0, 0)` bị đánh rơi và không đồng bộ cờ đã gửi. UlyxSpigot so với `Mth.unpackDegrees(this.lastSentYRot)` / `Mth.unpackDegrees(this.lastSentXRot)` và đặt lại `flag3/flag4` (`sentPosition/sentRotation`) thành `false` khi hủy gói.
5. **Leaf `0196` (`0196-Make-removeIf-slightly-faster.patch`)**: bản gốc bỏ `Arrays.fill(backingArray, lastIndex, len, null);` trong `SortedArraySet.removeIf`, có thể giữ tham chiếu rác cho GC. UlyxSpigot giữ nguyên `Arrays.fill` trên cả hai nhánh (`1.21.11` trong patch, `26.2` giữ nguyên `removeIf` gốc).
6. **Leaf `EvictingRingList.tableSizeFor(1)`**: bản gốc dựa vào hành vi wrap `(-1 >>> 32)` của Java (mask bit dịch mod 32) để rớt về nhánh `n < 0`. UlyxSpigot bổ sung guard rõ ràng `if (cap <= 1) { return 1; }` trên cả hai nhánh.
7. **`EventLoopGroupHolder` (`io_uring`)**: không thêm phụ thuộc compile-time `io.netty.channel.uring`; nhánh `1.21.11` không tham chiếu lớp này và fallback thẳng kèm cảnh báo 1 lần, nhánh `26.2` chỉ kiểm tra chuỗi tên lớp bằng `Class.forName("io.netty.channel.uring.IoUring", false, ...)` và fallback an toàn sang `EPOLL`/`KQUEUE`/`NIO`.

---

## Phụ thuộc metrics & giấy phép

- **Purpur** (`PurpurMC/Purpur`) — MIT License.
- **Paper** (`PaperMC/Paper`), Bukkit, CraftBukkit, Spigot, Moonrise & **Pufferfish** — GPLv3 / MIT theo từng tác giả (xem [`LICENSE.md`](LICENSE.md), [`licenses/MIT.md`](licenses/MIT.md), [`licenses/GPL.md`](licenses/GPL.md)).
- **bStats** (`org.bstats:bstats-base:3.2.1`) — ghim theo SHA-256 trong `tools-sv/materialize.py`, nhúng nguyên trạng (không relocate) vào server JAR với `skipRelocateCheck=true`. Giấy phép MIT nằm trong [`licenses/BSTATS-LICENSE.txt`](licenses/BSTATS-LICENSE.txt) và được nhúng cùng JAR.
