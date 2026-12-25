# Báo cáo S17 — Hồi Quy Wire-Level Cho Chunk Codec, Snapshot `deferSections` & Hook Anti-Xray (`ChunkPacketInfo`)

- **Vai trò**: `S17` (Mục 3 `ROADMAP.md` / Prompt 5 — Hồi quy wire-level cho Chunk Codec & Anti-Xray Hook)
- **Nhánh**: `agent/p5-wire`
- **Tệp tạo/sửa trong repo**:
  - `tools-sv/ChunkWireRegression.java` (mới — bộ kiểm thử hồi quy wire-level 4 trụ cột trên Vanilla Registry & `RegistryFriendlyByteBuf` thật)
  - `test.py` (thêm `"net.minecraft.network.protocol.game.ChunkWireRegression"` vào danh sách `tests`, nâng tổng số suite CI lên 12)
  - `audits/2026-12-26/S17-chunk-wire.md` (báo cáo kiểm toán & bằng chứng CI)
- **Commit mã nguồn đã xác minh trên CI**: `3d02c3a01924adada6e9ddf285db36a72f0d6cf8` (`3d02c3a01924`)
- **GitHub Actions CI Run**: [`CI` #51854265581](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51854265581) — **PASS** (`1m36s`, toàn bộ 12 suite trong `test.py` xanh 100%)
- **Artifact Server**: `UlyxSpigot-0.1.0.jar` (`VERSION = 0.1.0`, `SHA-256 = 4909c7b290893c55e54659c046e6eb7efc30e2050d63e2c665dcb9d70a823014`)
- **Môi trường Runner**: GitHub-hosted `ubuntu-latest` (Eclipse Temurin OpenJDK `21.0.13`, Python `3.12.16`)
- **Tuân thủ ràng buộc chung**:
  - Toàn bộ biên dịch và chạy test thực hiện trên GitHub-hosted runners (`ci.yml`), không chạy build/test nặng cục bộ.
  - Giữ nguyên `VERSION = 0.1.0`, không thay đổi mặc định phát hành (`ulyxspigot.yml`, `UlyxConfig.java`), không chạm nhánh `main`, không đụng tới bất kỳ release nào.

---

## 1. Đối chiếu khoảng trống với `tools-sv/ChunkRegression.java` hiện có

[`tools-sv/ChunkRegression.java`](../../tools-sv/ChunkRegression.java) hiện kiểm tra ở mức khói (smoke-level) trên một chunk tối giản gồm **1 section duy nhất** (`y = 0..15`, chỉ có `AIR` + 1 khối `STONE` và 2 biome), **1 heightmap** (`MOTION_BLOCKING`), **2 `CHEST` tại `y = 0`** với `Paper.excessiveTELimit = 1`, và chỉ kiểm tra `Arrays.equals` tổng thể kèm `controller.info.getBuffer() == sectionData.array()` & `isWritten(0)`.

Để bảo vệ tuyệt đối Mục 3 `ROADMAP.md` (*Chunk Snapshot Optimization* — giảm chi phí sao chép section rỗng/trùng mà không làm hỏng giao thức client 1.21.11 hay Anti-Xray theo người chơi), [`tools-sv/ChunkWireRegression.java`](../../tools-sv/ChunkWireRegression.java) bổ sung đầy đủ các bất biến **wire-level (mức từng bit và từng byte)** còn thiếu:

| Nhóm bất biến Wire-Level | `ChunkRegression.java` (cũ) | `ChunkWireRegression.java` (mới — S17) |
|---|---|---|
| Giải mã ngược toàn bộ stream `ClientboundLevelChunkPacketData#write` | Không tách stream; chỉ so mảng byte tổng của cả gói | Đọc ngược thủ công từng trường từ byte đầu tiên tới byte cuối cùng (`readableBytes() == 0`): `HEIGHTMAPS_STREAM_CODEC` -> `VarInt(sectionBytes.length)` -> từng `LevelChunkSection` -> `BlockEntityInfo.LIST_STREAM_CODEC`, kèm round-trip qua constructor đọc & chốt chặn `TWO_MEGABYTES` (`2.097.152` byte) |
| Lọc & đóng gói `HEIGHTMAPS_STREAM_CODEC` | Chỉ gắn 1 heightmap `MOTION_BLOCKING` (`rawData[0] = 1L`) | Gắn đủ **6 `Heightmap.Types`** (`WORLD_SURFACE_WG`, `WORLD_SURFACE`, `OCEAN_FLOOR_WG`, `OCEAN_FLOOR`, `MOTION_BLOCKING`, `MOTION_BLOCKING_NO_LEAVES`), chứng minh chỉ đúng **3 loại `sendToClient() == true`** (`id = 1, 4, 5`) xuất hiện trên wire với đúng `32` từ `long` (`ceillog2(128 + 1) = 8` bit/cột) và 3 loại server/worldgen (`0, 2, 3`) bị loại bỏ hoàn toàn |
| Đa dạng chế độ `PalettedContainer` của `LevelChunkSection` & kiểm chứng `getReadBuffer()` | Chỉ 1 section `4`-bit (`2` trạng thái), không gọi `LevelChunkSection#read` | Chunk **8 section** (`y = -64..63`, `32.768` ô block + `512` ô biome) phủ trọn mọi nhánh codec 1.21.11: section rỗng `100% AIR` (`0`-bit `SingleValuePalette` + `ZeroBitStorage`), section đồng nhất `100% DEEPSLATE` (`nonEmptyBlockCount = 4096`, `0`-bit), `4`-bit `LinearPalette` (`3` & `15` mục), `5`-bit `HashMapPalette` (`25` mục, `12` mục/`long` + kiểm tra 4 bit đệm MSB bằng `0`), `8`-bit `HashMapPalette` (`160` mục), `15`-bit `GlobalPalette` (`300` mục, **0 byte palette trên wire**), section kép `AIR + CAVE_AIR` (`4`-bit nhưng `nonEmptyBlockCount == 0`), và biome `0/1/2/3`-bit + `4`-bit `GlobalPalette`. Giải mã ngược bằng cả parser độc lập lẫn `LevelChunkSection#read(getReadBuffer())` khớp tuyệt đối `sectionBytes.length` (**0 byte thừa, 0 byte thiếu**) |
| Tương đương từng byte `deferSections = false` vs `true` & cổng `UlyxAsyncChunkSend` | Chỉ gọi `withDeferredSections` trực tiếp với 1 worker đơn | Kiểm chứng toàn bộ ma trận 4 cổng của `UlyxAsyncChunkSend#createPacket` (`asyncChunkSendingEnabled`, `TickThread.isTickThreadFor`, `!connection.isMemoryConnection()` với `EmbeddedChannel` vs `LocalChannel`, và `ChunkPacketBlockController`), khoá cứng truy cập live (`allowLiveAccess = false`) sau khi chụp snapshot, mutate toàn diện (ép nâng cấp palette `0 -> 4 -> 5 -> 15` bit, đổi biome/heightmap/light/NBT lồng nhau), rồi gọi đồng thời `write()` + `getReadBuffer()` trên **4 luồng song song** để chứng minh tính idempotent của `synchronized encodeSectionSnapshots()`, giải phóng `sectionSnapshots == null` và khớp tuyệt đối từng byte |
| Wire codec `BlockEntityInfo.LIST_STREAM_CODEC` & biên `BLOCK_ENTITY_LIMIT` | Chỉ 2 `CHEST` tại `y = 0`, 1 khoá `int` đơn giản | Kiểm chứng trực tiếp ở mức byte: `packedXZ = (localX << 4) | localZ` ở toạ độ chunk âm `(-3, 5)` gồm cả biên bit cao `0xFF` (`(byte) -1` tại `(15, 15)` kiểm tra an toàn mở rộng dấu `>> 4`), `short y` âm/dương (`-2032, -64, -1, 0, 63, 319, 2031`), `VarInt` ID của **6 `BlockEntityType` thật**, `sanitizeSentNbt` xoá `"PublicBukkitValues"` (kể cả trường hợp xoá xong thành rỗng -> `null` -> byte `0x00` `TAG_END` thay vì `0x0A` `TAG_COMPOUND`), cô lập deep-copy `CompoundTag` lồng nhau/`int[]`/`ListTag` khi `deferSections = true`, tách `extraPackets` (`ClientboundBlockEntityDataPacket`) khi vượt `BLOCK_ENTITY_LIMIT = 4`, và nhánh fallback inline khi `getUpdatePacket() == null` |
| Hook `ChunkPacketInfo<BlockState>` cho Anti-Xray theo người chơi | Chỉ kiểm tra `info.getBuffer() == array` & `isWritten(0)` | Kiểm chứng trên **6 section** có `presetValues` (`predefinedObjects`) qua đủ `0`-bit `SingleValuePalette`, `4`-bit `LinearPalette` (`EngineMode.HIDE`), `5`-bit & `8`-bit `HashMapPalette` (`EngineMode.OBFUSCATE`), và `15`-bit `GlobalPalette`: chứng minh `getIndex(s)` trỏ **chính xác tới byte đầu tiên của mảng `BitStorage.getRaw()`** sau `short nonEmptyBlockCount + byte bits + paletteBytes`, mọi `presetValues` đã được chèn sẵn vào palette trên wire, đối chiếu `BitStorageReader` với phép dịch bit big-endian 64-bit trên đủ `4.096` vị trí, ghi đè tại chỗ bằng `BitStorageWriter` vắt qua biên từ 64-bit (`idx = 11` & `idx = 12` ở `5` bit/mục) mà không làm lệch `sectionBytes.length` hay hỏng biome phía sau, và cô lập tuyệt đối giữa gói người chơi bị obfuscate, người chơi bypass và chunk sống trên server |

---

## 2. Phân tích kiến trúc Wire-Level & Bằng chứng mã nguồn

### 2.1. Cấu trúc dòng byte `ClientboundLevelChunkPacketData#write(RegistryFriendlyByteBuf)` (Minecraft 1.21.11)

Đối chiếu [`ClientboundLevelChunkPacketData.java.patch:120-162`](../../paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkPacketData.java.patch) và bytecode của `LevelChunkSection` / `PalettedContainer$Data` trên Paper 1.21.11 `#133`:

1. **`HEIGHTMAPS_STREAM_CODEC`** (`ByteBufCodecs.map(EnumMap::new, Heightmap.Types.STREAM_CODEC, ByteBufCodecs.LONG_ARRAY)`):
   - Ghi `VarInt` số lượng mục (`copyHeightmaps` lọc `Types#sendToClient()`, giữ đúng `WORLD_SURFACE`=`1`, `MOTION_BLOCKING`=`4`, `MOTION_BLOCKING_NO_LEAVES`=`5`).
   - Mỗi mục ghi `VarInt typeId`, `VarInt longCount` (`ceil(256 / floor(64 / ceillog2(height + 1)))`), và `longCount * 8` byte big-endian.
2. **Mảng `sectionBytes`**:
   - Ghi `VarInt(sections.length)` (bắt buộc `<= 2.097.152` khi giải mã ở constructor đọc) theo sau bởi đúng `sections.length` byte thô ghép nối liên tiếp của mọi `LevelChunkSection` từ `minSectionY` tới `maxSectionY - 1`.
   - Mỗi `LevelChunkSection` ghi tuần tự:
     - `short nonEmptyBlockCount` (2 byte big-endian).
     - `states` (`PalettedContainer<BlockState>`, 4.096 mục theo thứ tự `((y << 4) | z) << 4 | x`):
       - `byte bitsPerEntry` (`0` cho `SingleValuePalette`; `4` cho `LinearPalette` / compact `HashMapPalette`; `5..8` cho `HashMapPalette`; `ceillog2(BLOCK_STATE_REGISTRY.size()) = 15` cho `GlobalPalette`).
       - Palette: `bits == 0` ghi **1 `VarInt` duy nhất** (không có độ dài); `1 <= bits <= 8` ghi `VarInt size` + `size` `VarInt` ID toàn cục; `bits >= 9` (`GlobalPalette`) ghi **0 byte**.
       - Dữ liệu bit: từ Minecraft 1.21.5+ / 1.21.11, `PalettedContainer$Data#write` dùng **`FriendlyByteBuf#writeFixedSizeLongArray(storage.getRaw())`** — **không còn tiền tố `VarInt` độ dài mảng `long[]`**, mà ghi thẳng `longCount * 8` byte (`0` byte khi `bits == 0`; `ceil(4096 / floor(64 / bits)) * 8` byte khi `bits > 0`, không vắt mục qua ranh giới hai từ `long`, các bit dư ở đầu MSB của mỗi từ `long` bằng `0`).
     - `biomes` (`PalettedContainer<Holder<Biome>>`, 64 mục theo thứ tự `((by << 2) | bz) << 2 | bx`): `byte bitsPerEntry` (`0` -> `SingleValuePalette`, `1..3` -> `LinearPalette`, `>= 4` -> `GlobalPalette` 0 byte palette) + `writeFixedSizeLongArray`.
3. **`BlockEntityInfo.LIST_STREAM_CODEC`**:
   - Ghi `VarInt count` các block entity inline, mỗi mục gồm `byte packedXZ = ((x & 15) << 4) | (z & 15)`, `short y` (có dấu), `VarInt` ID trong `BuiltInRegistries.BLOCK_ENTITY_TYPE`, và network NBT không tên gốc (`0x00` `TAG_END` nếu `tag == null`, hoặc `0x0A` `TAG_COMPOUND`...`0x00`).

### 2.2. Đường `deferSections = true` (`UlyxAsyncChunkSend`) & Ba phát hiện kỹ thuật quan trọng cho Mục 3 `ROADMAP.md`

1. **Không tồn tại bitmask bỏ qua section rỗng trong giao thức 1.21.11 (Trả lời câu hỏi an toàn protocol của Prompt 5)**:
   - Khác với giao thức 1.17 trở về trước (vốn có `primaryBitMask`), `ClientboundLevelChunkPacketData` của 1.21.11 **không có bitmask section**: phía client lặp cố định qua toàn bộ chiều cao world và gọi `LevelChunkSection#read(FriendlyByteBuf)` cho đủ mọi section từ dưới lên trên.
   - Ngay cả một section rỗng hoàn toàn (`100% AIR`, 1 biome) vẫn chiếm tối thiểu **6 byte** trên wire (`2` byte `short 0` + `1` byte `bits=0` + `1` byte `VarInt 0` + `1` byte `biomeBits=0` + `1` byte `VarInt biomeId`).
   - **Hệ quả bắt buộc cho Mục 3 (`Chunk Snapshot Optimization`)**: Tuyệt đối **không được cắt bỏ** byte của section rỗng khỏi `sectionBytes` (làm vậy sẽ gây trượt con trỏ đọc hoặc `IndexOutOfBoundsException` ở client). Mọi tối ưu hoá giảm sao chép section rỗng/đồng nhất khi `deferSections = true` chỉ được phép tránh `LevelChunkSection#copy()` sâu (ví dụ dùng bản chụp bất biến / ghi thẳng khung 0-bit từ giá trị đơn của `SingleValuePalette`), và đầu ra cuối cùng trên wire vẫn phải bảo toàn chính xác từng byte của cả 8/24 section như `ChunkWireRegression` đang khoá cứng.
2. **Đặc tính bảng băm `Object2ObjectOpenHashMap` trong `CompoundTag#copy()`**:
   - Trong `ClientboundLevelChunkPacketData$BlockEntityInfo.create(BlockEntity, boolean copyTag)` ([`ClientboundLevelChunkPacketData.java.patch:243-249`](../../paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkPacketData.java.patch)): nhánh `deferSections = false` giữ `copyTag = false` (dùng trực tiếp `CompoundTag` mới do `BlockEntity#getUpdateTag` tạo ra, vốn khởi tạo `new Object2ObjectOpenHashMap(8, 0.8f)` có **16 bucket**), còn nhánh `deferSections = true` gọi `updateTag.copy()` (khởi tạo `new Object2ObjectOpenHashMap(tags.size(), 0.8f)` — có **8 bucket** nếu `2 <= size <= 6`, và **16 bucket** nếu `7 <= size <= 12`).
   - Với `CompoundTag` có `2..6` khoá dùng chung tham chiếu, việc co bảng băm từ 16 xuống 8 bucket chỉ đổi thứ tự duyệt khoá nội bộ của `TAG_Compound` (vốn là map không thứ tự theo đặc tả NBT), giữ nguyên **100% độ dài byte trên wire** và `CompoundTag#equals`, đồng thời cô lập hoàn toàn mảng `int[]`, `ListTag` và `CompoundTag` con khỏi mọi đột biến sau thời điểm chụp snapshot (đã kiểm chứng tường minh tại `ChunkWireRegression.java:632-666`). Với `1` khoá hoặc `7..12` khoá không va chạm bucket (như fixture chính 8 section), toàn bộ mảng byte của cả gói `ClientboundLevelChunkWithLightPacket` khớp tuyệt đối **100% từng byte (`Arrays.equals == true`)** giữa `deferSections = false` và `deferSections = true`.
3. **Cơ chế căn chỉnh bit/byte của `ChunkPacketInfo<BlockState>` cho Anti-Xray**:
   - Khi `Level#chunkPacketBlockController != NO_OPERATION_INSTANCE`, cả `UlyxAsyncChunkSend#createPacket` ([`UlyxAsyncChunkSend.java:20-27`](../../paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxAsyncChunkSend.java)) lẫn `ClientboundLevelChunkWithLightPacket#withDeferredSections` ([`ClientboundLevelChunkWithLightPacket.java.patch:72-79`](../../paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkWithLightPacket.java.patch)) đều chủ động nhường toàn bộ đường tuần tự chuẩn của Paper để controller nắm quyền `chunkPacketInfo.getBuffer()`, palette metadata và cờ `ready`.
   - Tại `PalettedContainer$Data#write`, `chunkPacketInfo.setIndex(sectionIdx, buf.writerIndex())` được ghi ngay sau khi xuất palette và ngay trước `buf.writeFixedSizeLongArray(storage.getRaw())`, trong khi `LevelChunkSection#write` truyền `null` khi ghi `biomes` để không ghi đè metadata của `states`. Nhờ `PalettedContainer#onResize` cộng thêm dung lượng `presetValues` ngay khi rời `SingleValuePalette` (`EngineMode.HIDE` 1 preset giữ `4`-bit `LinearPalette`; `EngineMode.OBFUSCATE` nhiều preset nâng lên `5`-bit `HashMapPalette`), `BitStorageWriter` có thể ghi đè trực tiếp ID của `presetValues` vào `chunkPacketInfo.getBuffer()` mà không bao giờ đổi kích thước palette hay làm lệch `sectionBytes.length`.

---

## 3. Kết quả kiểm thử trên GitHub Actions CI

Toàn bộ 12 regression suite trong [`test.py`](../../test.py) (gồm `ChunkRegression` cũ và `ChunkWireRegression` mới) đã biên dịch sạch và vượt qua 100% trên GitHub Actions run [`#51854265581`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51854265581) ở commit `3d02c3a01924adada6e9ddf285db36a72f0d6cf8`:

```text
2026-12-25T22:01:25.4625150Z PASS: opt-in Netty flush consolidation, FIFO writes, control flushes and callback boundaries
2026-12-25T22:01:29.8144571Z [22:01:29 INFO]: [STDOUT]: PASS: deferred chunk snapshot, codec parity, overflow block entities and anti-xray controller handoff
2026-12-25T22:01:34.2668070Z [22:01:34 INFO]: [STDOUT]: PASS: sound and particle packets, both filter modes, spawn boundaries, and mixed bundles
2026-12-25T22:01:35.5951708Z PASS: 71 performance keys changed and restored runtime config state individually
2026-12-25T22:01:39.6708734Z [22:01:39 INFO]: [STDOUT]: PASS: behavior flags, kill credit clamp and entity setup filters
2026-12-25T22:01:43.8872772Z [22:01:43 INFO]: [STDOUT]: PASS: same-tick mob caps, immutable snapshots, spawn charges and owner-thread updates
2026-12-25T22:01:43.8880000Z [22:01:43 INFO]: [STDOUT]: PASS: async tracker snapshot, vertical limit, movement and view changes
2026-12-25T22:01:43.8901478Z [22:01:43 INFO]: [STDOUT]: PASS: viewer and tick isolation, metadata changes, movement cadence, AI load and queue progress
2026-12-25T22:01:46.4819687Z PASS: warming and ready map caches; 8192 to 128 lookups on stripes
2026-12-25T22:01:46.6836660Z PASS: autosave progress, fairness, Paper cap and roster change
2026-12-25T22:01:47.2340503Z PASS: item schedule, 1001 ordered saves, cross-player progress, drain
2026-12-25T22:01:51.8933060Z [22:01:51 INFO]: [STDOUT]: PASS: 20000 Paper distance comparisons, forced and ambient range policies
2026-12-25T22:01:51.9129027Z [22:01:51 INFO]: [STDOUT]: PASS: scheduled tick retention, priorities, due times, limiter recovery
2026-12-25T22:02:00.8840719Z [22:02:00 INFO]: [STDOUT]: PASS: hopper backoff deadlines, wake and cooldown isolation, and live double-chest and loot checks
2026-12-25T22:02:01.3073425Z PASS: bStats test mode, opt-out precedence, config preservation and metrics toggle
2026-12-25T22:02:06.0754266Z PASS: chunk wire layout, reverse section decode, deferred snapshot byte parity, BlockEntityInfo wire codec and anti-xray ChunkPacketInfo offsets
```

Metadata đóng gói từ bước `Package build info`:

```text
project=UlyxSpigot
version=0.1.0
commit=3d02c3a01924adada6e9ddf285db36a72f0d6cf8
short_commit=3d02c3a01924
ref=refs/heads/agent/p5-wire
run=https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51854265581
jar_sha256=4909c7b290893c55e54659c046e6eb7efc30e2050d63e2c665dcb9d70a823014
built_utc=2026-12-25T22:02:06Z
```
