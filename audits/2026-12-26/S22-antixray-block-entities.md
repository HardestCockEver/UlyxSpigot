# Báo cáo kiểm toán & triển khai S22 — `BlockEntityShield` (Chống lộ BlockEntity khi chunk được obfuscate)

- **Vai trò:** S22 (`agent/ax-block-entities`)
- **Phiên bản mục tiêu:** UlyxSpigot `0.1.0` (Minecraft Java `1.21.11`, Paper `#133`)
- **Trạng thái mặc định phát hành:** `anti-xray.block-entities.enabled: false` (opt-in hoàn toàn, không thay đổi hành vi mặc định)

---

## 1. Kiểm chứng lỗ hổng trên mã thật của Paper 1.21.11 (#133)

Trước khi viết mã, toàn bộ chuỗi tạo gói chunk và Anti-Xray của Paper 1.21.11 (#133) đã được đối chiếu trực tiếp trên `ChunkPacketBlockControllerAntiXray.java`, `ClientboundLevelChunkPacketData.java`, `ClientboundLevelChunkWithLightPacket.java`, `WorldConfiguration.java`, `Level.java` và `ChunkHolder.java`:

### 1.1. Bằng chứng mã nguồn (`file:line`)

1. **`ClientboundLevelChunkPacketData` gửi 100% `BlockEntity` không qua bất kỳ bộ lọc Anti-Xray nào:**
   - Tại `net/minecraft/network/protocol/game/ClientboundLevelChunkPacketData.java:66-79` (base Paper #133; tương ứng `ClientboundLevelChunkPacketData.java.patch:55-71` trước bản vá S22), hàm khởi tạo lặp vô điều kiện qua toàn bộ `BlockEntity` của chunk:
     - Với `++totalTileEntities <= BLOCK_ENTITY_LIMIT` (mặc định `750`), mọi `BlockEntity` đều được đóng gói thành `BlockEntityInfo(packedXZ, y, type, tag)` và thêm thẳng vào `this.blockEntitiesData`.
     - Với `++totalTileEntities > BLOCK_ENTITY_LIMIT`, nếu `blockEntity.getUpdatePacket() != null` (ví dụ `SpawnerBlockEntity`, `TrialSpawnerBlockEntity`, `VaultBlockEntity`), gói `ClientboundBlockEntityDataPacket` được thêm thẳng vào `this.extraPackets`.
2. **`ChunkPacketBlockControllerAntiXray` chỉ ghi đè palette `BlockState` của section, hoàn toàn bỏ ngỏ `blockEntitiesData` và `extraPackets`:**
   - `ChunkPacketBlockControllerAntiXray.java:162-165` (`shouldModify`): kiểm tra quyền `!usePermission || !player.getBukkitEntity().hasPermission("paper.antixray.bypass")`.
   - `ChunkPacketBlockControllerAntiXray.java:167-171` (`getChunkPacketInfo`), `173-191` (`modifyBlocks`) và `203-391` (`obfuscate`): chỉ thu thập con trỏ mảng `byte[] buffer` cùng bảng `Palette<BlockState>` của từng `LevelChunkSection` dưới `maxBlockHeight`, rồi ghi đè ID `BlockState` trong mảng bit-packed của section. Không có bất kỳ dòng mã nào đọc hay lọc `ClientboundLevelChunkPacketData.blockEntitiesData` hoặc `extraPackets`.
3. **Lỗ hổng thực tế theo từng `EngineMode` của Paper:**
   - **`EngineMode.HIDE` (`engine-mode: 1`, `ChunkPacketBlockControllerAntiXray.java:67-80` & `WorldConfiguration.java:108-133`):**
     Danh sách `hiddenBlocks` mặc định của Paper có chứa `Blocks.CHEST` (`WorldConfiguration.java:122`) và `Blocks.ENDER_CHEST` (`WorldConfiguration.java:131`). Khi một rương hoặc ender chest bị chôn kín sau 6 mặt đá dưới `maxBlockHeight`, Paper ghi đè `BlockState` trong buffer section thành `stone`/`deepslate`, **nhưng ngay trong cùng gói `ClientboundLevelChunkWithLightPacket` đó vẫn phát nguyên vẹn phần tử `BlockEntityInfo(packedXZ, y, type=minecraft:chest, tag)` trong `blockEntitiesData` (và gói tràn trong `extraPackets`)**. Client vanilla bỏ qua `BlockEntityInfo` không khớp `BlockState` nên người chơi thường không thấy lỗi, nhưng mọi mod ChestESP / StorageESP / BaseFinder đọc trường `blockEntitiesData` hoặc `extraPackets` trên wire đều thu được chính xác 100% toạ độ `(x, y, z)` và loại `BlockEntityType` của kho ngầm, dungeon và spawner.
   - **`EngineMode.OBFUSCATE` / `OBFUSCATE_LAYER` (`engine-mode: 2` & `3`, `ChunkPacketBlockControllerAntiXray.java:81-91`):**
     Tại dòng `87` (`if (!(block instanceof EntityBlock))`), Paper chủ động loại mọi `EntityBlock` khỏi nhánh nạp `hiddenBlocks` vào `toObfuscate` và `presetBlockStateList`. Đồng thời, các khối lưu trữ/căn cứ/dungeon khác (`barrel`, `trapped_chest`, `shulker_box`, `furnace`, `blast_furnace`, `smoker`, `hopper`, `spawner`, `trial_spawner`, `vault`) đều không nằm trong `hiddenBlocks` hay `replacementBlocks` mặc định (`WorldConfiguration.java:108-134`), nên toàn bộ metadata toạ độ và NBT `BlockEntityInfo` / `extraPackets` bị lộ hoàn toàn.
4. **Lỗ hổng đồng bộ NBT khi đào lộ `BlockEntity` bị chôn kín (`ChunkPacketBlockControllerAntiXray.java:665-671`):**
   - Trong `ChunkPacketBlockControllerAntiXray.updateBlock(Level, BlockPos)` (`lines 665-671`), Paper chỉ gọi `((ServerLevel) level).getChunkSource().blockChanged(blockPos)` khi `obfuscateGlobal[id] == true`.
   - Nếu `BlockEntity` bị lọc khỏi gói chunk ban đầu để chống ESP (chẳng hạn `mob_spawner`, `trial_spawner`, `vault`, `barrel`, `shulker_box`, hoặc `chest` ở mode 2/3) không nằm trong `obfuscateGlobal` của Paper, thì khi người chơi đào vỡ vách đá ngay sát nó, Paper sẽ **không** gọi `blockChanged` cho vị trí `BlockEntity` đó. Hệ quả là `ChunkHolder.broadcastChanges` không phát lại `ClientboundBlockEntityDataPacket` (`BlockEntity#getUpdatePacket()`), làm lồng `mob_spawner` / `trial_spawner` hoặc `vault` trên client bị rỗng NBT hiển thị.
   - Kiểm chứng toàn bộ 43 `BlockEntityType` trong `1.21.11` (`BlockEntity.java` và các lớp con): mọi `BlockEntity` tĩnh có dữ liệu `getUpdateTag` không rỗng cho client (`SpawnerBlockEntity`, `TrialSpawnerBlockEntity`, `VaultBlockEntity`, `SignBlockEntity`, `BannerBlockEntity`, `SkullBlockEntity`, `DecoratedPotBlockEntity`, `CampfireBlockEntity`, `ShelfBlockEntity`, `BrushableBlockEntity`, `BeaconBlockEntity`, `ConduitBlockEntity`, `CreakingHeartBlockEntity`, ...) đều override `getUpdatePacket()` trả về `ClientboundBlockEntityDataPacket`. Khi `ChunkHolder.broadcastChanges` (`ChunkHolder.java:267-318`) xử lý một vị trí được đánh dấu `blockChanged`, nó luôn phát gói cập nhật `BlockState` (`ClientboundBlockUpdatePacket` hoặc `ClientboundSectionBlocksUpdatePacket`) **trước**, sau đó gọi `broadcastBlockEntityIfNeeded` phát `blockEntity.getUpdatePacket()` (`ClientboundBlockEntityDataPacket`) **sau**.

---

## 2. Thiết kế & Triển khai `BlockEntityShield`

### 2.1. Cấu hình `ulyxspigot.yml` & `UlyxConfig.java`
- Tạo nhánh cấu hình cha `anti-xray.block-entities` với mặc định `enabled: false`:
  ```yaml
  anti-xray:
    block-entities:
      enabled: false
      types:
      - chest
      - trapped_chest
      - barrel
      - mob_spawner
      - ender_chest
      - shulker_box
      - trial_spawner
      - vault
      - hopper
      - furnace
      - blast_furnace
      - smoker
  ```
- Đã đối chiếu trực tiếp `net/minecraft/world/level/block/entity/BlockEntityType.java:22-246` trên Minecraft `1.21.11`: cả 12 khoá registry trên khớp chính xác 100% với `BuiltInRegistries.BLOCK_ENTITY_TYPE` (lưu ý block `Blocks.SPAWNER` đăng ký `BlockEntityType` với khoá `mob_spawner` tại `BlockEntityType.java:97`).
- Hỗ trợ cả tên ngắn (`chest`) lẫn tên có namespace (`minecraft:chest`), cache bảng tra `IdentityHashMap` theo snapshot cấu hình (O(1), không cấp phát bộ nhớ trên luồng gửi gói, tự động làm mới khi `/ulyx reload`, cảnh báo log rõ ràng nếu admin nhập sai tên registry).

### 2.2. Lọc gói chunk (`ClientboundLevelChunkPacketData.java.patch` & `BlockEntityShield.java`)
- **Bảo toàn 100% cho người có quyền bypass và thế giới tắt Anti-Xray:**
  `BlockEntityShield.shouldShieldChunk(levelChunk, chunkPacketInfo)` chỉ trả về `true` khi `UlyxConfig.isAntiXrayBlockEntitiesEnabled() && chunkPacketInfo != null && chunk != null`. Khi thế giới tắt Paper Anti-Xray hoặc người nhận có quyền `paper.antixray.bypass` với `use-permission: true`, `shouldModify(player, chunk)` trả về `false` nên `chunkPacketInfo == null` -> không lọc bất kỳ phần tử nào.
- **Lọc đồng thời cả `blockEntitiesData` VÀ `extraPackets`:**
  Trong `ClientboundLevelChunkPacketData`, nhánh `if (shieldBlockEntities && BlockEntityShield.shouldHide(levelChunk, blockEntity)) continue;` đặt trước `if (++totalTileEntities > BLOCK_ENTITY_LIMIT)`, đảm bảo `BlockEntity` bị chôn kín bị loại sạch khỏi cả danh sách inline `blockEntitiesData` lẫn danh sách gói tràn `extraPackets`, đồng thời không chiếm hạn ngạch `750` inline của các `BlockEntity` nhìn thấy được.
- **Điều kiện ẩn nghiêm ngặt (không bao giờ ẩn vật thể đang nhìn thấy):**
  1. `blockEntity` chưa bị xoá và `blockEntity.getType()` thuộc tập `anti-xray.block-entities.types` (các vật trang trí như `sign`, `hanging_sign`, `banner`, `skull`... không bao giờ bị ẩn theo mặc định).
  2. `pos.getY() < BlockEntityShield.maxBlockHeight(level)` (căn chỉnh `maxBlockHeight >> 4 << 4` khớp chính xác với `ChunkPacketBlockControllerAntiXray.java:61`).
  3. **Bao kín hoàn toàn 6 mặt trực giao (`isFullyEnclosedBySolidBlocks`):** Cả 6 ô kề (`DOWN`, `UP`, `NORTH`, `SOUTH`, `WEST`, `EAST`, kiểm tra xuyên biên section và xuyên biên chunk) đều phải nằm trong chiều cao hợp lệ của chunk, thuộc chunk đã nạp (`getChunkIfLoaded`), và có `state.isSolidRender() == true` (hoặc `Blocks.LAVA.defaultBlockState()` khi thế giới bật `lava-obscures: true`). Nếu bất kỳ mặt nào là không khí, kính, lá cây, slab đơn, cầu thang, nước, rương, hàng rào, hoặc nằm sát biên một chunk chưa nạp (`neighborChunk == null`), `shouldHide` lập tức trả về `false`.

### 2.3. Hook reveal khi phá / thay đổi khối đặc kề bên (`Level.java.patch`)
- Để không đụng chạm và không gây xung đột merge với `io/papermc/paper/antixray/*` (thuộc phạm vi S21) hay `ServerPlayerGameMode` (thuộc phạm vi cảnh báo đào mỏ), hook 1 dòng được đặt tại `Level.notifyAndUpdatePhysics` (`paper-server/patches/sources/net/minecraft/world/level/Level.java.patch`) ngay sau `this.sendBlockUpdated(pos, oldState, newState, flags)`:
  ```java
  this.sendBlockUpdated(pos, oldState, newState, flags);
  org.ulyxspigot.ulyxspigot.antixray.BlockEntityShield.onBlockChange(this, pos, oldState, newState);
  ```
- **Ưu điểm kỹ thuật:**
  - Chỉ kích hoạt khi thay đổi block thực sự đã vượt qua mọi sự kiện Bukkit (`captureBlockStates` đã commit, không bị cancel bởi `BlockBreakEvent` / `BlockPlaceEvent`) và có cờ thông báo tới client (`(flags & 2) != 0`).
  - Khi một khối che khuất (`isObscuring(oldState) == true`) chuyển thành không che khuất (`isObscuring(newState) == false`) trên `ServerLevel` đang bật `chunkPacketBlockController`, `BlockEntityShield.onBlockChange` kiểm tra 6 hướng kề dưới `maxBlockHeight` (không cấp phát `BlockPos` nếu chunk kề không chứa `BlockEntity` nào) và gọi `serverLevel.getChunkSource().blockChanged(neighborPos)` cho mọi `BlockEntity` thuộc `types`.
  - Khi `ChunkHolder.broadcastChanges` phát cập nhật của tick đó, client luôn nhận gói cập nhật `BlockState` (`ClientboundSectionBlocksUpdatePacket` khi cùng section, hoặc `ClientboundBlockUpdatePacket` khi khác section/chunk) **trước**, rồi nhận `ClientboundBlockEntityDataPacket` (`blockEntity.getUpdatePacket()`) **ngay sau đó**, đảm bảo client khởi tạo `BlockEntity` từ `BlockState` rồi nạp đủ NBT hiển thị và mở container bình thường.

---

## 3. Kiểm thử hồi quy mức Wire-Level (`tools-sv/BlockEntityShieldRegression.java`)

Đã bổ sung `tools-sv/BlockEntityShieldRegression.java` vào `test.py` (chạy tự động trong CI) với bộ kiểm chứng trực tiếp trên luồng byte `RegistryFriendlyByteBuf` của giao thức 1.21.11:

1. **Mặc định cấu hình & Registry 1.21.11:** Xác minh `anti-xray.block-entities.enabled` mặc định `false`, đủ 12 khoá `types` mặc định tồn tại thật trong `BuiltInRegistries.BLOCK_ENTITY_TYPE`, và các loại hiển thị (`SIGN`, `HANGING_SIGN`, `BANNER`, `SKULL`) không nằm trong diện lọc.
2. **Giải mã byte-stream thực của `ClientboundLevelChunkPacketData`:** Đọc trực tiếp từng byte từ `ClientboundLevelChunkPacketData#write(RegistryFriendlyByteBuf)` (bỏ qua map heightmap + mảng byte section, đọc chính xác `unsignedByte packedXZ`, `short y` kể cả toạ độ âm `y = -32`, `VarInt typeId`, và anonymous network `CompoundTag tag`, kiểm tra `readableBytes() == 0` và xoá sạch `PublicBukkitValues`):
   - Khi `enabled: false`: đủ 7/7 `BlockEntity` có mặt trên wire với đúng `packedXZ`, `y`, `type`, `tag`.
   - Khi `enabled: true` và `modifyBlocks: true`: lọc sạch cả 3 `BlockEntity` bị chôn kín dưới `maxBlockHeight` (`Chest` tại `0x37, y=20`, `MobSpawner` tại `0xB4, y=-32`, `Vault` sát biên chunk tại `0x08, y=16` khi chunk kề có tường đá); bảo toàn nguyên vẹn 4/4 trường hợp hợp lệ gồm `Chest` có không khí phía trên (`0x55, y=20`), `Barrel` đặt sau kính (`0x77, y=20`), `Sign` không thuộc danh sách lọc (`0x22, y=20`), và `Furnace` nằm từ `maxBlockHeight` trở lên (`0xE1, y=72`).
   - Khi `enabled: true` nhưng người nhận có quyền bypass (`modifyBlocks: false` -> `chunkPacketInfo == null`): nhận đủ 7/7 `BlockEntity` (100%).
   - Khi chunk kề ở biên Tây chưa nạp: `Vault` sát biên (`localX = 0`) được bảo toàn an toàn (không ẩn mù).
3. **Lọc danh sách tràn `extraPackets` (`> Paper.excessiveTELimit`):** Khi vượt ngưỡng inline, `SpawnerBlockEntity` bị chôn kín bị loại sạch khỏi **cả** `blockEntitiesData` lẫn `extraPackets`, trong khi `VaultBlockEntity` tiếp xúc không khí ở vị trí tràn vẫn được phát đầy đủ qua `extraPackets` (`ClientboundBlockEntityDataPacket`).
4. **Thứ tự gói trên wire khi đào lộ vách đá kề bên (`ChunkHolder#broadcastChanges`):**
   - Cùng section: gói #0 là `ClientboundSectionBlocksUpdatePacket` (chứa cả ô tường vỡ `-> AIR` và ô `-> SPAWNER`), gói #1 ngay sau là `ClientboundBlockEntityDataPacket` (khớp `pos`, `BlockEntityType.MOB_SPAWNER`, và NBT `minecraft:zombie` sau khi round-trip qua `STREAM_CODEC`).
   - Khác section (`Y=15` vỡ làm lộ spawner tại `Y=16`): `ClientboundBlockUpdatePacket` của vị trí spawner luôn đi ngay trước `ClientboundBlockEntityDataPacket`.
   - Đổi khối đặc sang khối đặc khác (`STONE -> COBBLESTONE`): không phát gói reveal thừa.

---

## 4. Danh sách tệp đã tạo/sửa & Bằng chứng CI GitHub Actions

### Các tệp trên nhánh `agent/ax-block-entities`
- `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/antixray/BlockEntityShield.java` (mới)
- `paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkPacketData.java.patch`
- `paper-server/patches/sources/net/minecraft/world/level/Level.java.patch`
- `paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java`
- `paper-server/src/main/resources/configurations/ulyxspigot.yml`
- `tools-sv/sources.txt`
- `tools-sv/BlockEntityShieldRegression.java` (mới)
- `test.py`

### Kết quả GitHub Actions CI (`ci.yml`)
- **Commit code:** `b14abf2409f043e641d1ea22646521169819b49e` (`b14abf2409f0`)
- **Workflow Run:** [`51853216489`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51853216489) (`Build and test`, Job ID `160310697451`)
- **Kết quả:** `success` (1m37s, 12/12 bài regression đều `PASS`, biên dịch sạch `154 server sources and SIMD API`, áp toàn bộ patch với `patch -s --batch --fuzz=0`)
- **Artifact:** `UlyxSpigot-0.1.0-b14abf2409f0` (ID `17875230614`, `58,578,241` bytes, `jar_sha256=db7442644cc424ca93cd6a55cda5582cffc0e8e9a588c3cb822586130b35216f`)
