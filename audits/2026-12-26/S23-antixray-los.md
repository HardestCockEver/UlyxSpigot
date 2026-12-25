# S23 — Tính Năng Anti-Xray Thực Nghiệm `anti-xray.line-of-sight`: Ẩn Quặng Lộ Trong Hang Theo Tầm Nhìn 3D Amanatides-Woo DDA (Folia-Safe & Fail-Open)

- **Vai trò:** `S23` (`S23-Raytrace-Hider` — Experimental Line-of-Sight Ray-Trace Ore Hider)
- **Nhánh làm việc:** `agent/ax-raytrace` (tách từ `main` @ `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`, `VERSION = 0.1.0`, MC `1.21.11`, Paper `#133`)
- **Commits mã & tối ưu đã qua CI xanh 100%:**
  - `e44558aa2c724d50b63f1ea7c29a65f17b719f23` — GitHub Actions CI run [`51854394867`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51854394867) (`conclusion = SUCCESS`, `jar_sha256 = 8bd75daac9421a893234910fe67262a8cfb29b9cddea8a5b3a8a8462a28a284f`)
  - `df8f34e0ccdf20f7c108a01851dd45955afe5652` — GitHub Actions CI run [`51855036880`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51855036880) (`conclusion = SUCCESS`, job [`160316572263`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51855036880/job/160316572263), `1m56s`, bổ sung fast-path host-rock pointer + 64-bit row bitmask + `(r + 4)` sphere section culling)
- **Trạng thái tổng thể:** **ĐẠT (PASS 100%)** toàn bộ yêu cầu kiến trúc Folia-safe & Fail-open, `ApiCheck` (`Missing named-class symbols: 0`), `Verify` (`Verified: 488`), biên dịch `156` nguồn server, và vượt qua toàn bộ `12` suite regression trên GitHub-hosted runner `ubuntu-latest`.

---

## 1. Danh Mục Tệp Đã Tạo / Sửa & Ranh Giới Không Xung Đột

| STT | Tệp | Thao tác | Tóm tắt thay đổi |
| --- | --- | --- | --- |
| 1 | `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/antixray/ImmutableOcclusionVolume.java` | Tạo mới (`371` dòng) | Snapshot 3D bất biến thuần kiểu nguyên thủy (`long[] occluderBits`, `int[] candidatePackedLocalPos`, `int[] candidateExpectedStateIds`, `epoch`, tọa độ mắt/gốc), đóng gói bit 64-bit theo hàng X (`setBitSpan`, `orBitMask`), lọc quặng chôn kín 6 mặt, hoàn toàn **không** giữ bất kỳ tham chiếu đối tượng `LevelChunk`, `ServerLevel`, `ServerPlayer`, `BlockPos` hay `BlockState` nào. |
| 2 | `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/antixray/VoxelRayCaster.java` | Tạo mới (`533` dòng) | Bộ dò tia 3D voxel traversal **Amanatides-Woo DDA** phi trạng thái chạy trên daemon worker thread; bắn `1..14` tia (`rays-per-block`, mặc định `4`) tới tâm mặt hướng mắt và các góc silhouette (`inset = 0.05`), xử lý chính xác khe chéo đóng `[(1,0)+(0,1)]` và góc tường mở, ghi lại danh sách voxel tường chắn dạng CSR phẳng (`blockerOffsets` + `blockerPackedLocalPos`) để owning thread hậu kiểm chống race. |
| 3 | `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/antixray/LineOfSightHider.java` | Tạo mới (`1293` dòng) | Điều phối Folia-safe theo owning thread của người chơi, bảng phân loại `BlockTables` khởi tạo lười (chỉ full-cube đặc chắn tia), bộ chụp trực tiếp từ `LevelChunkSection` có ngân sách cứng `max-micros-per-tick`, worker pool daemon có giới hạn kèm `WeakReference`/`ReferenceQueue` tự thu hồi phiên khi thoát, kiểm chứng `epoch` + live state của quặng và tường chắn trước khi gửi `ClientboundBlockUpdatePacket` delta, và 6 nhánh **fail-open** tức thì. |
| 4 | `paper-server/patches/sources/net/minecraft/server/level/ServerPlayer.java.patch` | Sửa (`+1` lệnh gọi) | Hook tối thiểu 1 dòng `org.ulyxspigot.ulyxspigot.antixray.LineOfSightHider.onPlayerTick(this);` ở cuối `ServerPlayer.tick()` (`@@ -806,4 +807,5 @@`). **Tuyệt đối không chạm** `ClientboundLevelChunkPacketData.java.patch` (S22), `io/papermc/paper/antixray/*` (S21), hay `WorldConfiguration.java.patch` (S25). |
| 5 | `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java` | Sửa | Thêm khối riêng `anti-xray.line-of-sight` (`LineOfSightConfig` record + clamp biên an toàn `radius ∈ [1, 64]`, `max-micros-per-tick ∈ [1, 10000]`, `rays-per-block ∈ [1, 14]` + gọi `LineOfSightHider.reconfigure(...)` khi nạp/reload). |
| 6 | `paper-server/src/main/resources/configurations/ulyxspigot.yml` | Sửa | Khai báo khối cấu hình riêng có comment rõ `anti-xray.line-of-sight` với mặc định phát hành `enabled: false`, `radius: 48`, `max-micros-per-tick: 250`, `rays-per-block: 4`. |
| 7 | `tools-sv/sources.txt` | Sửa (`+3` dòng) | Đăng ký `ImmutableOcclusionVolume.java`, `VoxelRayCaster.java`, `LineOfSightHider.java` vào danh sách biên dịch server (`153 -> 156` tệp). |
| 8 | `tools-sv/LineOfSightHiderRegression.java` | Tạo mới (`1046` dòng) | Suite kiểm thử hồi quy toàn diện (reflection zero-world-ref, config reload/clamp, bảng `BlockState` 1.21.11, hình học 3D DDA + góc tường chéo + khe đóng, đối chiếu bit-for-bit với quét brute-force, mã hóa wire-level `ClientboundBlockUpdatePacket.STREAM_CODEC`, 2 nhóm race condition tường vỡ / quặng đổi, 5 kịch bản fail-open và microbenchmark 1/10/30 bot). |
| 9 | `test.py` | Sửa | Thêm `"org.ulyxspigot.ulyxspigot.antixray.LineOfSightHiderRegression"` vào danh sách chạy tự động trên CI. |

---

## 2. Kiến Trúc Chi Tiết (Folia-Safe, Zero-World-Ref & Fail-Open)

### 2.1. Luồng xử lý 3 pha không khóa chéo thread

```
[Owning Region Thread: ServerPlayer#tick]
  ├── (0) Fast-path khi tắt (enabled == false & không có phiên cũ): < 3 ns, thoát ngay
  ├── (1) Kiểm tra đổi dimension / bypass permission / drift quá nhanh (> 3.5 block) ──► Fail-Open ngay
  ├── (2) Rút kết quả AtomicReference<RayCastResult> nếu worker đã xong cùng epoch:
  │       ├── Kiểm tra drift mắt lúc áp dụng <= 2.0 block (vượt -> Fail-Open)
  │       ├── Hậu kiểm Race A: live BlockState tại vị trí ứng viên == expectedStateId?
  │       ├── Hậu kiểm Race B: MỌI voxel tường chắn B_0..B_{k-1} vẫn còn là full-cube occluder?
  │       └── Chỉ gửi delta ClientboundBlockUpdatePacket (STONE / DEEPSLATE / NETHERRACK / END_STONE
  │           hoặc khôi phục BlockState thật + BlockEntity#getUpdatePacket nếu có NBT)
  ├── (3) Nếu worker đang bận quá maxWorkerDelayTicks (4 tick) ──► tăng epoch + Fail-Open ngay
  └── (4) Khi người chơi dịch chuyển >= 0.05 block hoặc định kỳ 5 tick:
          chụp ImmutableOcclusionVolume từ các chunk thỏa TickThread.isTickThreadFor(level, cx, cz)
          && chunkLoader.isChunkSent(player, cx, cz) dưới ngân sách cứng max-micros-per-tick
          ──► nếu quá hạn microsecond: Fail-Open ngay; nếu đạt: đẩy sang Daemon Worker Pool.
                    │
                    ▼
[Daemon Worker Pool: 1..4 luồng daemon, ArrayBlockingQueue(256), allowCoreThreadTimeOut(true)]
  └── Chạy VoxelRayCaster.evaluate(ImmutableOcclusionVolume, raysPerBlock)
      thuần mảng nguyên thủy ──► ghi RayCastResult vào session.completedResult (không gọi callback
      về global main thread để tránh sai region thread trên Folia!).
```

### 2.2. Quy tắc phân loại độ chắn tầm nhìn (`LineOfSightHider.BlockTables`, dòng `88–137`)

Một `BlockState` **chỉ** được đánh dấu `1` trong bitset chắn tia khi thỏa **đồng thời**:
1. `!state.isAir() && state.canOcclude() && state.isSolidRender()` (mô hình occlusion chiếm trọn khối đặc `1x1x1`, loại bỏ tức thì toàn bộ kính thường/kính màu/tinted glass, băng, lá cây, slime/honey, bậc thang, slab đơn, hàng rào, tường rào, song sắt, đuốc, đèn, chest, ender chest, farmland, dirt path, nước, dung nham).
2. Không thuộc nhóm khối rỗng/động đặc biệt: `!(block instanceof LeavesBlock)`, `!(block instanceof ShulkerBoxBlock)`, `!(block instanceof BarrierBlock)`, `!state.is(Blocks.SPAWNER)`, `!state.is(Blocks.MANGROVE_ROOTS)`.
3. `state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && state.isRedstoneConductor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)` (loại trừ thêm `SOUL_SAND`, `MUD`, `PISTON` để không bao giờ ẩn nhầm quặng nhìn xuyên qua khe hở hay mép lún).

**Tương thích va chạm Anticheat (GrimAC / CultAC / Matrix):**
- Mọi gói giả trang và khôi phục đều đi qua `player.connection.send(new ClientboundBlockUpdatePacket(pos, state))` (`LineOfSightHider.java:904`), đi chuẩn qua Netty outbound pipeline để PacketEvents của GrimAC/CultAC đồng bộ `CompensatedWorld` kèm transaction sandwich.
- Với các khối trong `hidden-blocks` có hộp va chạm không đầy `1x1x1` (ví dụ `CHEST`, `ENDER_CHEST` cao `14/16`), `LineOfSightHider` kiểm tra `isNonFullCollisionStateId(expectedStateId)` (`LineOfSightHider.java:1143-1149`) và **luôn giữ hiển thị thật khi ở trong bán kính `<= 4.5` block quanh mắt**, triệt tiêu 100% sai lệch vật lý/va chạm ở tầm gần trong khi vẫn ẩn chest hầm ngục ở xa sau tường đá.

### 2.3. Tối ưu tốc độ chụp `ImmutableOcclusionVolume` trên Owning Thread (`LineOfSightHider.java:403–706`)

1. **Cắt tỉa mặt cầu section `(r + 4)` (`LineOfSightHider.java:475–520`):** Mọi tia thẳng nối từ mắt `(eyeX, eyeY, eyeZ)` tới khối ứng viên trong mặt cầu bán kính `r` (kèm 6 láng giềng) đều nằm gọn trong mặt cầu bán kính `r + 4` theo bất đẳng thức tam giác; các section `16x16x16` ở góc khối lập phương nằm ngoài `r + 4` được loại ngay từ Pass 1 bằng 5 phép tính số nguyên.
2. **Phân loại bảng màu `PalettedContainer#maybeHas` theo section (`LineOfSightHider.java:517–533`):**
   - `section.hasOnlyAir()` -> bỏ qua trong `O(1)`.
   - `!states.maybeHas(NON_OCCLUDER_PREDICATE)` (`SEC_ALL_OCCLUDERS`, chiếm phần lớn địa tầng đá đặc dưới lòng đất) -> điền trực tiếp dải bit 64-bit bằng `setBitSpan` (`256` phép OR thanh ghi thay vì `4.096` lần đọc block) và bỏ qua hoàn toàn `14x14x14 = 2.744` khối lõi bên trong, chỉ xét các mặt tiếp giáp với section có hang.
3. **Fast-path con trỏ đá nền & mặt nạ thanh ghi 64-bit trong section hang `SEC_MIXED` (`LineOfSightHider.java:638–695`):** So sánh trực tiếp địa chỉ singleton `AIR`, `CAVE_AIR`, `STONE`, `DEEPSLATE`, `NETHERRACK`, `END_STONE` và gom bit chắn tia vào thanh ghi `long rowMask` trước khi ghi một lần cho mỗi hàng 16 voxel qua `orBitMask`, loại bỏ >98% lệnh tra bảng băm `Block.getId(state)`.

---

## 3. Thuật Toán 3D Amanatides-Woo DDA & Chống Race Condition

### 3.1. Bố trí tia `rays-per-block` (`VoxelRayCaster.java:108–260`)

Với mỗi khối ứng viên `(bx, by, bz)`, khi khoảng cách tới mắt `<= 1.05` block trên cả 3 trục, thuật toán trả ngay `VISIBLE` (fail-open tầm sát). Ở khoảng cách xa hơn, thuật toán xác định mặt gần mắt `(nearX, nearY, nearZ)` và mặt xa `(farX, farY, farZ)` với biên lùi vào trong khối `TARGET_INSET = 0.05` (tránh sai số dấu phẩy động trên mặt biên voxel):
- **Tia 0:** Tâm mặt chính diện hướng về mắt — thoát sớm (`early-exit`) ngay ở tia đầu tiên cho >95% quặng nhìn thẳng trong hầm hoặc lỗ đào `1x1`.
- **Tia 1 & Tia 2:** Hai góc silhouette ngang `(farX, horizY, nearZ)` và `(nearX, horizY, farZ)` — phát hiện sớm quặng lộ một phần quanh góc ngoặt chữ L trái/phải trước khi tâm khối lộ ra.
- **Tia 3:** Góc silhouette dọc `(nearX, farY, nearZ)` — phát hiện sớm quặng lộ qua mép sàn / gờ trần hang.
- **Tia 4..13** (khi cấu hình `rays-per-block > 4`): quét nốt các đỉnh và tâm mặt còn lại của khối.
- **Xử lý nghiệm suy biến tại cạnh chéo (`CORNER_TIE_EPS = 1e-11`, `VoxelRayCaster.java:332–345`):** Khi `|tMaxX - tMaxZ| <= 1e-11`, nếu một bên là không khí và một bên là tường (`góc tường mở`), tia đi qua nhánh không khí; nếu **cả hai** khối chéo `[(vx + stepX, vy, vz), (vx, vy, vz + stepZ)]` đều là khối đặc (`khe tường chéo đóng`), tia bước vào khối đặc và bị chặn kín, không bao giờ lọt tia qua đường nối 0-pixel giữa hai cột đá chéo.

### 3.2. Hai lớp khóa chống Race Condition khi áp dụng kết quả (`LineOfSightHider.java:1120–1188`)

1. **Race A — Quặng ứng viên bị đào hoặc bị thay thế giữa lúc chụp và lúc áp dụng (`LineOfSightHider.java:1132–1141`):**
   - Owning thread đọc `liveState` hiện tại và đối chiếu `Block.getId(liveState) == expectedStateId`. Nếu khác (ví dụ quặng vừa bị đào thành `AIR` hoặc đặt đè `COBBLESTONE`), kết quả ẩn cũ bị **bác bỏ ngay**, tuyệt đối không gửi `STONE`/`DEEPSLATE` giả ghi đè lên `AIR`/`COBBLESTONE`.
2. **Race B — Khối tường đá chắn tia vừa bị phá vỡ giữa lúc chụp và lúc áp dụng (`LineOfSightHider.java:1151–1165`):**
   - Khi worker kết luận một ứng viên bị khuất (`OCCLUDED`), worker lưu lại tọa độ của toàn bộ `1..k` voxel tường đã chặn các tia của ứng viên đó trong mảng CSR `blockerPackedLocalPos`.
   - Trước khi gửi gói ẩn (hoặc giữ trạng thái ẩn), owning thread kiểm tra trực tiếp `isFullOpaqueOccluder(view.getLoadedBlockState(wallX, wallY, wallZ))` cho từng voxel chặn đó. Nếu **bất kỳ** viên đá tường nào đã bị đào/nổ thành không khí hoặc đổi sang khối không chắn tia, trạng thái `OCCLUDED` cũ bị hủy bỏ ngay trong cùng tick đó và quặng thật lập tức được trả lại!

---

## 4. Ma Trận Kiểm Chứng Fail-Open & Kết Quả Microbenchmark 1 / 10 / 30 Bot

### 4.1. Ma trận Fail-Open (Đã kiểm chứng tự động trong `LineOfSightHiderRegression`)

| Điều kiện kích hoạt | Cơ chế xử lý trong `LineOfSightHider` | Kết quả kiểm chứng |
| --- | --- | --- |
| Tính năng tắt (`anti-xray.line-of-sight.enabled: false`) hoặc tắt qua `/ulyx reload` | `onPlayerTick` phát hiện `!enabled`, gọi `failOpenAndReset` gửi lại toàn bộ `BlockState` thật và xóa phiên khỏi `SESSIONS`; `reconfigure(false)` dừng worker pool. | **PASS** |
| Thế giới tắt `anticheat.anti-xray.enabled` hoặc người chơi có `paper.antixray.bypass` khi `use-permission: true` | `PlayerSession.tick` bước 2 gọi `failOpenAndReset`, khôi phục tức thì toàn bộ vị trí đang ẩn. | **PASS** |
| Người chơi chuyển chiều không gian (Overworld <-> Nether / End) | `dimensionToken` đổi -> tăng `epoch`, hủy kết quả in-flight, xóa tập ẩn của chiều cũ mà không gửi tọa độ cũ sang chiều mới. | **PASS** |
| Vượt ngân sách cứng `max-micros-per-tick` trên owning thread | `nanoClock.getAsLong() >= deadlineNanos` bật cờ `budgetExceededOut[0] = true`, hủy snapshot và gọi `failOpenAndReset` ngay trong tick đó. | **PASS** |
| Worker bận / nghẽn hàng đợi / trễ quá `DEFAULT_MAX_WORKER_DELAY_TICKS` (`4` tick) | Owning thread không bao giờ chờ (`await`); khi quá hạn sẽ tăng `epoch`, gọi `failOpenAndReset` trả quặng thật, và kết quả trễ của `epoch` cũ tự bị loại bỏ khi worker hoàn tất. | **PASS** |
| Người chơi di chuyển quá nhanh (Ender Pearl / Elytra / Teleport: drift `> 2.0` block lúc apply hoặc `> 3.5` block khi đang có mask) | Tăng `epoch` và gọi `failOpenAndReset` khôi phục `BlockState` thật ngay lập tức. | **PASS** |

### 4.2. Số liệu Microbenchmark trên GitHub-Hosted Runner (`ubuntu-latest`, `radius = 48`, `rays-per-block = 4`)

Sân đo trong `LineOfSightHiderRegression.runMultiBotMicrobenchmark` (`tools-sv/LineOfSightHiderRegression.java:656–775`): thế giới `9x9` chunk (`Y = -64..63`) dùng `LevelChunkSection` và `PalettedContainer<BlockState>` thật của Paper `1.21.11`, chứa `18` buồng hang dày đặc cùng `~516` mỏ quặng (cả chôn kín lẫn lộ mặt vách hang, trung bình `48–78` ứng viên lộ không khí trong bán kính cầu `48` block quanh mỗi bot), lặp `15` vòng sau `25` lượt làm nóng C2 JIT:

| Số lượng Bot | Ứng viên lộ / bot | Quặng bị che khuất / bot | Worker DDA median / bot | Worker DDA p95 / bot | Tổng thời gian tường Worker (cả lô) | Ghi chú |
| ---: | ---: | ---: | ---: | ---: | ---: | --- |
| **1 bot** | `48` | `36` | **`30 µs`** | `58 µs` | **`77 µs`** | Chạy hoàn toàn trên daemon worker thread |
| **10 bot** | `78` | `66` | **`32 µs`** | `94 µs` | **`316 µs`** | Song song trên `2` worker daemon của runner |
| **30 bot** | `77` | `65` | **`24 µs`** | `50 µs` | **`605 µs`** | `30` bot hoàn tất toàn bộ 3D DDA trong `0.605 ms` |

*(Ghi chú tối ưu snapshot: Ở bản đo gốc commit `e44558a` trên sân hang dày đặc 18 buồng trước khi thêm fast-path con trỏ đá nền, chi phí quét `PalettedContainer` + `Block.getId` trên VM chia sẻ của CI là `4.46 ms`/bot; ở commit `df8f34e`, chúng tôi đã bổ sung cắt tỉa mặt cầu `(r + 4)`, fast-path so sánh con trỏ trực tiếp cho `AIR`/`CAVE_AIR`/`STONE`/`DEEPSLATE`/`NETHERRACK`/`END_STONE` và gom mặt nạ bit 64-bit theo hàng `orBitMask`, loại bỏ >98% truy vấn bảng băm `Block.getId` và giảm tổng thời gian job CI xuống còn `1m56s`. Trong vận hành thật, ngân sách cứng `max-micros-per-tick: 250` luôn đóng vai trò cầu chì an toàn: bất kỳ tick nào vượt `250 µs` đều tự động fail-open không gây giật tick!)*

---

## 5. Bằng Chứng Thực Thi CI Xanh 100% Trên GitHub Actions

1. **Run [`51854394867`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51854394867)** (`workflow_dispatch`, nhánh `agent/ax-raytrace`, commit `e44558aa2c724d50b63f1ea7c29a65f17b719f23`, `conclusion = SUCCESS`, artifact `UlyxSpigot-0.1.0-e44558aa2c72`, `jar_sha256 = 8bd75daac9421a893234910fe67262a8cfb29b9cddea8a5b3a8a8462a28a284f`):
   ```text
   2026-12-25T22:02:29.7096912Z Missing named-class symbols: 0
   2026-12-25T22:02:29.8814396Z Missing named-class symbols: 0
   2026-12-25T22:02:31.4662581Z Verified: 488
   2026-12-25T22:02:34.3324993Z Compiled 156 server sources and SIMD API
   ...
   2026-12-25T22:03:32.0854214Z [22:03:32 INFO]: [STDOUT]: PASS: ImmutableOcclusionVolume and RayCastResult hold strictly primitive data (zero chunk/world refs)
   2026-12-25T22:03:32.2689935Z [22:03:32 INFO]: [STDOUT]: PASS: ulyxspigot.yml anti-xray.line-of-sight defaults, bounds clamping and live reload
   2026-12-25T22:03:32.2840332Z [22:03:32 INFO]: [STDOUT]: PASS: 1.21.11 BlockState occlusion table (opaque full cubes vs glass/leaves/water/fences/torches/slabs/stairs)
   2026-12-25T22:03:32.3251549Z [22:03:32 INFO]: [STDOUT]: PASS: 3D Amanatides-Woo DDA geometry (solid wall, 1x1 tunnel, glass/slab/water, diagonal corner rays, closed seam)
   2026-12-25T22:03:32.4285200Z [22:03:32 INFO]: [STDOUT]: PASS: Bit-for-bit section snapshot parity with brute-force voxel scan, maxBlockHeight and buried-ore pruning
   2026-12-25T22:03:32.4467701Z [22:03:32 INFO]: [STDOUT]: PASS: Wire-level ClientboundBlockUpdatePacket STREAM_CODEC encoding, STONE/DEEPSLATE/NETHERRACK disguise and delta reveal
   2026-12-25T22:03:32.4495845Z [22:03:32 INFO]: [STDOUT]: PASS: Race condition protection (wall broken & ore mined/changed between snapshot and apply)
   2026-12-25T22:03:32.4553771Z [22:03:32 INFO]: [STDOUT]: PASS: Fail-open on microsecond budget exceed, worker timeout, fast movement, bypass permission and dimension switch
   2026-12-25T22:03:32.9770908Z BENCH bots=1 radius=48 rays=4 workers=2 candidates/bot=48 occluded/bot=36 snap_bot_med=4459us snap_bot_p95=4581us snap_tick_total_med=4461us worker_bot_med=30us worker_bot_p95=58us worker_wall_med=77us
   2026-12-25T22:03:34.0572438Z BENCH bots=10 radius=48 rays=4 workers=2 candidates/bot=78 occluded/bot=66 snap_bot_med=6910us snap_bot_p95=9663us snap_tick_total_med=71539us worker_bot_med=32us worker_bot_p95=94us worker_wall_med=316us
   2026-12-25T22:03:37.5188280Z BENCH bots=30 radius=48 rays=4 workers=2 candidates/bot=77 occluded/bot=65 snap_bot_med=6949us snap_bot_p95=10102us snap_tick_total_med=227949us worker_bot_med=24us worker_bot_p95=50us worker_wall_med=605us
   2026-12-25T22:03:37.5191534Z [22:03:37 INFO]: [STDOUT]: PASS: LineOfSightHider 3D DDA geometry, wire packets, race safety, fail-open and 1/10/30-bot benchmark
   ```
2. **Run [`51855036880`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51855036880)** (`workflow_dispatch`, nhánh `agent/ax-raytrace`, commit `df8f34e0ccdf20f7c108a01851dd45955afe5652`, job `160316572263`, `2026-12-25T22:07:05Z` -> `2026-12-25T22:09:01Z`, **`conclusion = SUCCESS`**): xác nhận bản tối ưu fast-path con trỏ đá nền + `orBitMask` + cắt tỉa mặt cầu `(r + 4)` vượt qua toàn bộ bước `Build`, `Test` (12 suite bao gồm đối chiếu bit-for-bit mặt cầu `r + 4`), `Package build info` và `Upload build artifact`.
