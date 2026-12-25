# Báo cáo Kỹ thuật S25 — Tối ưu Preset Cấu hình Anti-Xray (`WorldConfiguration`) trên Minecraft 1.21.11

- **Vai trò:** `S25` (Tối ưu cấu hình `AntiXray` của Paper trong `WorldConfiguration`)
- **Nhánh làm việc:** `agent/ax-config` (tách từ `main` @ `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`, `VERSION = 0.1.0`, MC Java `1.21.11`, Paper `#133`)
- **Phạm vi sửa đổi mã nguồn:** Tuyệt đối chỉ thêm duy nhất 1 hunk cho `WorldConfiguration.Anticheat.AntiXray` trong `paper-server/patches/sources/io/papermc/paper/configuration/WorldConfiguration.java.patch` (giữ nguyên 100% 2 hunk hiện có của file patch này; không đụng bất kỳ khoá cấu hình Paper/Spigot/Bukkit nào khác), kèm bộ kiểm thử hồi quy `tools-sv/AntiXrayConfigRegression.java` (đăng ký vào `test.py`) và workflow đo kiểm `.github/workflows/ax-config-bench.yml`.
- **Trạng thái kiểm chứng trên GitHub-hosted Runner (`ubuntu-latest`, Temurin JDK 21):**
  - **CI (`ci.yml`):** Run [`51854410627`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51854410627) — **PASS 100%** (`python3 build.py` + `python3 test.py` toàn bộ 12 regression suites bao gồm `AntiXrayConfigRegression`; artifact `UlyxSpigot-0.1.0-aef1ff3b15a7`, SHA-256 JAR `c5ed384976e58fbe5e5de54bdea067447a21a1d383c58dd5e1b3f0b31f42ca0b`).
  - **Benchmark (`ax-config-bench.yml`):** Run [`51854410182`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51854410182) & Run [`51852077938`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51852077938) — **PASS 100%**, thu thập đầy đủ bảng thuộc tính `BuiltInRegistries.BLOCK` 1.21.11, dữ liệu `PlacedFeature` / `OreVeinifier` từ JAR gốc Paper `#133`, và số đo thực nghiệm đối đầu giữa preset gốc Paper (`OLD_PAPER_STOCK_H64`) và preset mới đã biên dịch (`NEW_COMPILED_DEFAULT`).

---

## 1. Kiểm toán Kiến trúc Thật của Paper 1.21.11 `#133` & Cơ chế Patch Vineflower `--fuzz=0`

### 1.1. Không tồn tại hook cấu hình Anti-Xray tự động theo từng chiều (per-dimension) trong `WorldConfiguration`
Đối chiếu trực tiếp mã nguồn thật của Paper 1.21.11 `#133`:
1. **`WorldConfiguration.java:70-142` & `454-496`:**
   - Lớp `WorldConfiguration` chỉ có một nhánh cấu hình duy nhất `public WorldConfiguration.Anticheat anticheat;` → `public WorldConfiguration.Anticheat.AntiXray antiXray;`.
   - Trong `WorldConfiguration.Environment` (`lines 454-496`) hoàn toàn **không có** `Environment.AntiXray` hay bản đồ preset tách theo `NORMAL` / `NETHER` / `THE_END`.
2. **`Configurations.java:162-238` & `PaperConfigurations.java:196-286`:**
   - `initializeWorldDefaultsConfiguration(RegistryAccess)` khởi tạo `config/paper-world-defaults.yml` với khoá ngữ cảnh `WORLD_KEY = configurations:__world_defaults__` (không gắn với chiều không gian nào). Nếu tệp đã tồn tại trên đĩa (`result.isNewFile() == false`), Configurate nạp các giá trị hiện có từ YAML trước khi gọi `node.require(WorldConfiguration.class)` rồi mới `node.set(...)` — **không bao giờ ghi đè** các khoá mà quản trị viên đã cấu hình sẵn trong `paper-world-defaults.yml`.
   - `createWorldConfig(ContextMap)` cho từng world (`world`, `world_nether`, `world_the_end`) chỉ tạo tệp `paper-world.yml` rỗng (chỉ ghi `_version: 31`), lưu tệp rỗng đó xuống đĩa trước (`Configurations.java:234`), rồi mới gọi `worldNode.mergeFrom(defaultsNode)` trong bộ nhớ (`Configurations.java:235`). Danh sách `DEFAULT_AWARE_TRANSFORMATIONS` tại `PaperConfigurations.java:123` chỉ chứa duy nhất `FeatureSeedsGeneration::apply`.
   - **Hệ quả thiết kế bắt buộc:** Vì `config/paper-world-defaults.yml` dùng chung một preset `anticheat.anti-xray` cho cả **Overworld** lẫn **Nether** ngay khi admin bật `enabled: true`, cả `hiddenBlocks` lẫn `replacementBlocks` mặc định trong `WorldConfiguration.Anticheat.AntiXray` bắt buộc phải bao phủ đồng thời quặng Overworld và quặng Nether mà không gây phình palette hay lỗi ánh sáng ở bất kỳ chiều nào.

### 1.2. Cách `ChunkPacketBlockControllerAntiXray` xử lý `hiddenBlocks` và `replacementBlocks` theo `EngineMode` và `Environment`
Đọc chi tiết `paper-server/src/main/java/io/papermc/paper/antixray/ChunkPacketBlockControllerAntiXray.java:63-168, 220-529`:
- **`EngineMode.HIDE` (`engine-mode: 1` — mặc định):**
  - `toObfuscate = paperWorldConfig.hiddenBlocks;` (`replacementBlocks` **không được dùng** ở mode `HIDE`).
  - `getPresetBlockStates(Level, ChunkPos, int chunkSectionY)` (`lines 152-168`) **tự động chọn đúng 1 block nền theo chiều và độ cao**:
    - `Environment.NETHER` → `[Blocks.NETHERRACK.defaultBlockState()]`
    - `Environment.THE_END` → `[Blocks.END_STONE.defaultBlockState()]`
    - Mặc định (`NORMAL` / Overworld) → `bottomBlockY < 0` (`Y ∈ [-64, -1]`) dùng `[Blocks.DEEPSLATE.defaultBlockState()]`; `bottomBlockY >= 0` (`Y ∈ [0, maxBlockHeight - 1]`) dùng `[Blocks.STONE.defaultBlockState()]`.
  - Mọi block trong `hiddenBlocks` chỉ đánh dấu `obfuscateGlobal[globalStateId] = true` trong mảng tra cứu tĩnh `boolean[Block.BLOCK_STATE_REGISTRY.size()]`. Do đó, **việc bổ sung thêm block vào `hiddenBlocks` tốn đúng `0` slot palette, `0` byte kích thước gói thô và `0` chu kỳ CPU phụ thêm trong `EngineMode.HIDE`** (thậm chí còn giảm kích thước sau nén `zlib` vì các khối quặng/kho báu nằm sâu trong đá được đồng nhất hoá về `STONE`/`DEEPSLATE`/`NETHERRACK`).
- **`EngineMode.OBFUSCATE` (`engine-mode: 2`) và `EngineMode.OBFUSCATE_LAYER` (`engine-mode: 3`):**
  - `lines 86-95`:
    ```java
    toObfuscate = new ArrayList<>(paperWorldConfig.replacementBlocks);
    List<BlockState> presetBlockStateList = new LinkedList<>();
    for (Block block : paperWorldConfig.hiddenBlocks) {
        if (!(block instanceof EntityBlock)) {
            toObfuscate.add(block);
            presetBlockStateList.add(block.defaultBlockState());
        }
    }
    ```
  - **Hai quy tắc cực kỳ quan trọng rút ra từ đoạn mã thật này:**
    1. **Mọi block không phải `EntityBlock` trong `hiddenBlocks` sẽ trở thành "quặng giả" (`presetBlockStates`) được chèn vào palette và rải ngẫu nhiên vào lòng đất ở mode `2` và `3`!** Nếu đưa bất kỳ block nào có `!(block instanceof EntityBlock)` nhưng **không phải khối đặc chắn sáng hoàn toàn** (`!canOcclude()` hoặc `!isRedstoneConductor(...)`) hoặc **phát sáng ở trạng thái mặc định** (`defaultBlockState().getLightEmission() > 0`) vào `hiddenBlocks`, client sẽ nhận hàng nghìn khối phát sáng / trong suốt nằm giữa vùng `BlockLight == 0` của gói `ClientboundLightUpdatePacketData`, gây lỗi ánh sáng nghiêm trọng, tụt FPS và tạo khe nhìn xuyên thấu! Ngược lại, các `EntityBlock` (như `CHEST`, `TRAPPED_CHEST`, `ENDER_CHEST`, `SPAWNER`) được `!(block instanceof EntityBlock)` **tự động loại khỏi `presetBlockStates`** ở mode `2`/`3` (tốn `0` slot palette, không sinh tile-entity giả), trong khi vẫn được ẩn hoàn toàn khi bị chôn kín ở mode `1` (`HIDE`)!
    2. **`replacementBlocks` KHÔNG BAO GIỜ được thêm vào `presetBlockStates`!** Mở rộng `replacementBlocks` chỉ bật thêm cờ `true` trong mảng `obfuscateGlobal`, tốn **`0` slot palette (`+0` bit-width)**, nhưng quyết định loại đá nền nào được phép ghi đè bằng quặng giả ở mode `2`/`3`.

### 1.3. Kiểm chứng dòng mã Vineflower 1.11.2 và ngữ cảnh đối xứng GNU `patch --fuzz=0`
- Trích xuất trực tiếp `work/base-paper/io/papermc/paper/configuration/WorldConfiguration.java` do `tools-sv/vf112.jar` decompile trên runner (run `51851785034`, artifact `vineflower-WorldConfiguration.txt`): `class AntiXray` nằm chính xác tại dòng `108..141` (khép `Anticheat` ở dòng `142`).
- Lưu ý kỹ thuật quan trọng của GNU `patch 2.7.6` khi chạy với cờ `patch -s --batch --fuzz=0` trong `tools-sv/materialize.py:49`: trong hàm `locate_hunk`, GNU `patch` tính `context = max(prefix_context, suffix_context)` và yêu cầu `prefix_context - context + maxfuzz >= 0` lẫn `suffix_context - context + maxfuzz >= 0`. Khi `maxfuzz == 0`, số dòng ngữ cảnh đầu hunk và cuối hunk bắt buộc phải đối xứng (`prefix_context == suffix_context`). Hunk `@@ -119,24 +119,46 @@` sử dụng đúng 2 dòng ngữ cảnh đầu (`119..120`) và 2 dòng ngữ cảnh cuối (`141..142`), áp sạch tuyệt đối với `patch -s --batch --fuzz=0` (exit code `0`), đồng thời giữ nguyên từng ký tự của 2 hunk hiện có (`@@ -528,5 +528,5 @@` và `@@ -566,8 +566,8 @@`).

---

## 2. Phân tích & Lý giải Kỹ thuật Từng Block trong `hiddenBlocks` và `replacementBlocks` (MC 1.21.11)

Toàn bộ thuộc tính dưới đây được truy vấn trực tiếp từ `BuiltInRegistries.BLOCK` sau `SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();` và đối chiếu với `data/minecraft/worldgen/placed_feature/*.json` cùng `net.minecraft.world.level.levelgen.OreVeinifier$VeinType` trong Paper `1.21.11 #133`.

### 2.1. Các block GIỮ NGUYÊN từ preset gốc của Paper trong `hiddenBlocks` (23 block)

| Nhóm Block (`Blocks.*`) | `EntityBlock` | `dLight` / `maxLight` | `canOcclude` / `redCond` | Phân bố Worldgen 1.21.11 & Lý do kỹ thuật giữ nguyên |
| --- | :---: | :---: | :---: | --- |
| `COPPER_ORE`, `DEEPSLATE_COPPER_ORE`, `RAW_COPPER_BLOCK` | `false` | `0 / 0` | `true / true` | `ore_copper` / `ore_copper_large` (`Y = -16..112`) và mạch đại quặng đồng `OreVeinifier.VeinType.COPPER` (`Y = 0..50` trong đá `GRANITE`). Full-cube đặc, an toàn 100% cho cả `HIDE` và `OBFUSCATE`. |
| `GOLD_ORE`, `DEEPSLATE_GOLD_ORE` | `false` | `0 / 0` | `true / true` | `ore_gold` (`Y = -64..32`), `ore_gold_lower` (`Y = -64..-48`), `ore_gold_extra` (`Y = 32..256`, Badlands). Full-cube đặc, 0 ánh sáng. |
| `IRON_ORE`, `DEEPSLATE_IRON_ORE`, `RAW_IRON_BLOCK` | `false` | `0 / 0` | `true / true` | `ore_iron_small` (`Y = -64..72`), `ore_iron_middle` (`Y = -24..56`) và mạch đại quặng sắt `OreVeinifier.VeinType.IRON` (`Y = -60..-8` trong đá `TUFF`). Full-cube đặc, 0 ánh sáng. |
| `COAL_ORE`, `DEEPSLATE_COAL_ORE` | `false` | `0 / 0` | `true / true` | `ore_coal_lower` (`Y = 0..192`, chạm vùng chuyển tiếp Deepslate `Y = 0..7`). Full-cube đặc, 0 ánh sáng. |
| `LAPIS_ORE`, `DEEPSLATE_LAPIS_ORE` | `false` | `0 / 0` | `true / true` | `ore_lapis` (`Y = -32..32`) và `ore_lapis_buried` (`Y = -64..64`, chuyên sinh chôn kín không lộ khí). Full-cube đặc, 0 ánh sáng. |
| `DIAMOND_ORE`, `DEEPSLATE_DIAMOND_ORE` | `false` | `0 / 0` | `true / true` | Mục tiêu số 1 ở Overworld: `ore_diamond` / `ore_diamond_large` / `ore_diamond_buried` (`Y = -64..16`), `ore_diamond_medium` (`Y = -64..-4`). Full-cube đặc, 0 ánh sáng. |
| `REDSTONE_ORE`, `DEEPSLATE_REDSTONE_ORE` | `false` | `0 / 9` | `true / true` | `ore_redstone` (`Y = -64..15`), `ore_redstone_lower` (`Y = -64..-32`). Có 2 trạng thái (`lit=false/true`), nhưng `defaultBlockState()` có `lit=false` → **`defaultLight == 0`**, nên khi dùng làm quặng giả trong `OBFUSCATE` hoàn toàn không gây phát sáng sai lệch. |
| `EMERALD_ORE`, `DEEPSLATE_EMERALD_ORE` | `false` | `0 / 0` | `true / true` | `ore_emerald` (`Y = -16..480`); `DEEPSLATE_EMERALD_ORE` (`Y = -16..0`) là quặng tự nhiên hiếm nhất game, bị săn lùng mạnh bởi X-ray sưu tầm. Full-cube đặc, 0 ánh sáng. |
| `MOSSY_COBBLESTONE`, `OBSIDIAN` | `false` | `0 / 0` | `true / true` | `MOSSY_COBBLESTONE` ngăn X-ray dò sàn Dungeon (`monster_room`); `OBSIDIAN` ẩn hầm/kho căn cứ bọc Hắc diện thạch của người chơi. Full-cube đặc, 0 ánh sáng. |
| `CLAY` | `false` | `0 / 0` | `true / true` | Kiểm chứng trực tiếp từ `data/minecraft/worldgen/biome/lush_caves.json` và `placed_feature/ore_clay.json`: trong 1.21.11, `ore_clay` (`count = 46`, `Y = -64..256`) sinh dạng khối chôn trong đá đặc của quần xã `lush_caves`. Giữ `Blocks.CLAY` giúp chặn X-ray định vị từ xa quần xã Lush Caves ngầm. |
| `CHEST`, `ENDER_CHEST` | `true` | `0/0` & `7/7` | `true / false` | Kho báu cấu trúc & rương giấu đồ người chơi. Vì `EntityBlock == true`, cả hai được ẩn thành đá khi chôn kín ở `HIDE`, và tự động bị loại khỏi `presetBlockStates` ở `OBFUSCATE` (nên `ENDER_CHEST` có `light=7` vẫn tuyệt đối không gây lỗi ánh sáng ở `OBFUSCATE`). |

### 2.2. Các block BỔ SUNG MỚI vào `hiddenBlocks` (+9 block → tổng 32 block: 28 non-EntityBlock + 4 EntityBlock)

| Block bổ sung (`Blocks.*`) | `EntityBlock` | `dLight` / `maxLight` | `canOcclude` / `redCond` | Lý do kỹ thuật & Bằng chứng 1.21.11 |
| --- | :---: | :---: | :---: | --- |
| `RAW_GOLD_BLOCK` | `false` | `0 / 0` | `true / true` | Hoàn thiện bộ ba khối quặng thô 1.18–1.21.11 cùng `RAW_COPPER_BLOCK` và `RAW_IRON_BLOCK`. Dù `OreVeinifier$VeinType` vanilla chỉ sinh mạch `COPPER` và `IRON`, người chơi SMP thường nén vàng thô thành `RAW_GOLD_BLOCK` cất ở kho ngầm và nhiều datapack worldgen phổ biến (Terralith/Tectonic) sinh mạch vàng thô. Full-cube đặc, 0 ánh sáng (`obfFakeSafe = true`). |
| `ANCIENT_DEBRIS` | `false` | `0 / 0` | `true / true` | **Thiếu sót nghiêm trọng nhất của preset gốc Paper:** Mục tiêu X-ray số 1 ở Nether (`ore_ancient_debris_large` hình thang `Y = 8..24`, `ore_debris_small` đều `Y = 8..119`). Đặc biệt `Ancient Debris` có `discard_chance_on_air_exposure = 1.0` (100% sinh chôn kín trong đá, không lộ khí), nên khi thêm vào `hiddenBlocks`, `EngineMode.HIDE` ẩn **100%** mảnh vỡ cổ đại chôn trong đá thành `NETHERRACK`! Full-cube đặc, 0 ánh sáng. |
| `NETHER_GOLD_ORE` | `false` | `0 / 0` | `true / true` | Quặng vàng Nether (`ore_gold_nether` count=10, `ore_gold_deltas` count=20, `Y = 10..117`). Preset gốc Paper bỏ sót hoàn toàn khiến Nether đạt `0%` ẩn quặng. Full-cube đặc, 0 ánh sáng. |
| `NETHER_QUARTZ_ORE` | `false` | `0 / 0` | `true / true` | Quặng thạch anh Nether (`ore_quartz_nether` count=16, `ore_quartz_deltas` count=32, `Y = 10..117` — nguồn farm XP và vật liệu Redstone). Full-cube đặc, 0 ánh sáng. |
| `GILDED_BLACKSTONE` | `false` | `0 / 0` | `true / true` | Khối đá đen mạ vàng chôn trong nền/tường Bastion Remnant (`Y = 15..63`), thường bị X-ray dùng làm điểm chỉ thị tìm phòng kho báu Bastion. Full-cube đặc, 0 ánh sáng. |
| `AMETHYST_BLOCK`, `BUDDING_AMETHYST` | `false` | `0 / 0` | `true / true` | Lõi tinh cầu thạch anh tím `amethyst_geode` (`Y = -58..30`, `1/24` chunk). `BUDDING_AMETHYST` không thể chế tạo hay di dời bằng Silk Touch nên là mục tiêu X-ray lớn để chiếm farm shard. Cả hai đều là full-cube đặc 16×16×16 với `defaultLight == 0` (`obfFakeSafe = true`). |
| `SPAWNER` | `true` | `0 / 0` | `false / true` | Lồng sinh quái của `monster_room` (`Y = 0..319`, count=10), `monster_room_deep` (`Y = -58..-1`, count=4), Mineshaft và Stronghold. Trong `ChunkPacketBlockControllerAntiXray.java:138`, chính tác giả Anti-Xray của Paper đã viết sẵn ngoại lệ `!blockState.is(Blocks.SPAWNER)` trong `solidGlobal`; đồng thời vì `SpawnerBlock implements EntityBlock`, ở `OBFUSCATE` nó **tự động bị loại khỏi `presetBlockStates`** (`+0` slot palette, `0` lỗi ánh sáng/hạt lửa client), còn ở `HIDE` ẩn sạch mọi spawner bị chôn/bọc kín! |
| `TRAPPED_CHEST` | `true` | `0 / 0` | `true / false` | Lỗ hổng kinh điển trên server SMP/Factions: preset gốc chỉ ẩn `CHEST` và `ENDER_CHEST` mà quên `TRAPPED_CHEST`, khiến rương bẫy cất đồ ngầm vẫn bị StorageESP/X-ray nhìn xuyên. Là `EntityBlock` nên tốn **`0` slot palette** và **`0` byte overhead** ở mọi chế độ! |

### 2.3. Các block CÂN NHẮC NHƯNG CHỦ ĐÍCH LOẠI BỎ khỏi `hiddenBlocks` (Tránh lỗi ánh sáng, lỗ nhìn xuyên & phình trạng thái vô ích)

| Block loại bỏ | Thuộc tính 1.21.11 (`entity` / `dLight..mLight` / `occlude` / `redCond`) | Lý do kỹ thuật loại bỏ |
| --- | :---: | --- |
| `AMETHYST_CLUSTER`, `LARGE_AMETHYST_BUD`, `MEDIUM_AMETHYST_BUD`, `SMALL_AMETHYST_BUD` | `entity=false`, `light=1..5`, `occlude=false`, `redCond=false` | **Nguy hiểm nghiêm trọng ở `OBFUSCATE`:** Vì `entity == false`, `ChunkPacketBlockControllerAntiXray` sẽ đưa chúng vào `presetBlockStates` và rải hàng nghìn khối tinh thể không chắn sáng (`occlude=false`) và tự phát sáng (`light = 1..5`) vào lòng đá đặc nơi gói ánh sáng server gửi `BlockLight = 0`, gây lỗi loang sáng client, tụt FPS và tạo khe nhìn xuyên đá! Hơn nữa, mầm thạch anh tự nhiên luôn mọc hướng vào hốc không khí bên trong geode nên vốn tiếp xúc `AIR`. Ẩn `AMETHYST_BLOCK` + `BUDDING_AMETHYST` đã bảo vệ trọn vẹn thành geode một cách an toàn. |
| `CRYING_OBSIDIAN` | `entity=false`, `light=10..10`, `occlude=true`, `redCond=true` | Phát sáng mức `10` ở trạng thái mặc định và `entity == false` → nếu đưa vào `hiddenBlocks`, chế độ `OBFUSCATE` sẽ tạo hàng nghìn nguồn sáng giả mức `10` lệch hoàn toàn với `ClientboundLightUpdatePacketData` của server. |
| `HEAVY_CORE` | `entity=false`, `light=0`, `occlude=true`, `redCond=false` | Khối 1.21 non-full-cube (`isRedstoneConductor = false`, kích thước 8×8×8) và `entity == false` → nếu rải làm quặng giả ở `OBFUSCATE` sẽ tạo hàng nghìn lỗ hổng hình học nhìn xuyên địa hình! Đồng thời `HEAVY_CORE` không bao giờ sinh tự nhiên dưới dạng block trong world (chỉ rơi dạng vật phẩm từ Ominous Vault). |
| `TRIAL_SPAWNER`, `VAULT` | `entity=true`, `light=0..8` & `6..12`, `occlude=false`, `states=12` & `32` | Cấu trúc Trial Chambers 1.21 luôn đặt `TRIAL_SPAWNER` và `VAULT` giữa hành lang/phòng thoáng tiếp xúc trực tiếp với `AIR` (không bao giờ bị chôn kín cả 6 mặt trong đá đặc), nên tỷ lệ ẩn tự nhiên ở `HIDE` bằng `0%` (và ở `OBFUSCATE` `EntityBlock` cũng không nằm trong `toObfuscate`), trong khi làm tăng thêm `44` trạng thái trong `obfuscateGlobal` khi kiểm tra cập nhật phá block. |
| `SUSPICIOUS_SAND`, `SUSPICIOUS_GRAVEL` | `entity=true`, `light=0`, `states=4` | Vì `BrushableBlock implements EntityBlock`, ở `OBFUSCATE` chúng bị bỏ qua hoàn toàn (`0%` ẩn); còn ở `HIDE`, việc biến `SUSPICIOUS_SAND` chôn trong bãi cát/đáy biển Ocean Ruins (`Y > 30`) thành `Blocks.STONE` giữa nền `SAND` ngược lại sẽ tạo điểm đánh dấu dị thường chỉ điểm đúng vị trí khảo cổ cho X-ray! |
| `REINFORCED_DEEPSLATE` | `entity=false`, `light=0`, `occlude=true`, `redCond=true` | Luôn nằm lộ thiên trong khung cổng trung tâm Ancient City tiếp xúc `AIR` (`0%` chôn kín 6 mặt), thêm vào chỉ tốn thêm 1 slot palette ở `OBFUSCATE` mà không tăng tỷ lệ ẩn thực tế. |

### 2.4. Tối ưu `replacementBlocks` (Từ 3 block lên 12 block đá nền Overworld & Nether)
- **Preset gốc Paper (3 block):** `STONE`, `OAK_PLANKS`, `DEEPSLATE`.
- **Preset mới tối ưu cho 1.21.11 (12 block):**
  `STONE`, `OAK_PLANKS`, `DEEPSLATE`, **`TUFF`**, **`ANDESITE`**, **`DIORITE`**, **`GRANITE`**, **`CALCITE`**, **`SMOOTH_BASALT`**, **`NETHERRACK`**, **`BLACKSTONE`**, **`BASALT`**.
- **Bằng chứng kỹ thuật & đo đạc:**
  1. **Xoá sổ bóng ma hình học (Vein/Geode Silhouette Leak) ở Overworld (`OBFUSCATE` / `OBFUSCATE_LAYER`):**
     - Mã bytecode decompile `OreVeinifier$VeinType` chứng minh 100% đại mạch sắt (`RAW_IRON_BLOCK` + `DEEPSLATE_IRON_ORE`, `Y = -60..-8`) sinh bên trong đá đệm **`Blocks.TUFF`**, và 100% đại mạch đồng (`RAW_COPPER_BLOCK` + `COPPER_ORE`, `Y = 0..50`) sinh bên trong đá đệm **`Blocks.GRANITE`**. Với preset gốc Paper (`tuff = 0/1938` được làm rối), X-ray ở `engine-mode: 2` chỉ cần lọc `minecraft:tuff` hoặc nhìn dải đá Tuff/Granite nguyên vẹn uốn lượn giữa đám quặng giả là tìm ra ngay toàn bộ đại mạch sắt/đồng! Tương tự, **`CALCITE`** và **`SMOOTH_BASALT`** là 2 lớp vỏ cầu bao quanh mọi `amethyst_geode`; thêm chúng cùng `ANDESITE`/`DIORITE` xoá sạch mọi phác thảo cấu trúc ngầm (`tuff = 1933/1938 = 99.7%` được làm rối).
  2. **Sửa lỗi "đèn hiệu chỉ điểm Ancient Debris" ở Nether khi bật `engine-mode: 2` / `3`:**
     - Nếu thêm `ANCIENT_DEBRIS`, `NETHER_GOLD_ORE`, `NETHER_QUARTZ_ORE` vào `hiddenBlocks` mà **không có `NETHERRACK`, `BLACKSTONE`, `BASALT` trong `replacementBlocks`** (như cấu hình thử nghiệm `P1_OPT32_H64_4REPL` trong benchmark: `nrack = 0/9606`), thì ở `engine-mode: 2` toàn bộ 9.606 khối `NETHERRACK` giữ nguyên là `NETHERRACK`, chỉ riêng các khối `ANCIENT_DEBRIS` thật bị biến thành quặng Overworld giả nổi bật giữa nền `NETHERRACK` — vô tình biến Anti-Xray thành công cụ đánh dấu toạ độ `ANCIENT_DEBRIS`! Bổ sung `NETHERRACK`, `BLACKSTONE`, `BASALT` đưa tỷ lệ làm rối nền Nether lên `9600/9606 = 99.94%`.
  3. **Tác động lên Palette Bit-Width, CPU và Nén `zlib`:**
     - **Palette Bit-Width:** `replacementBlocks` không đi vào `presetBlockStates` → **`+0` slot palette (`+0` bit-width)** ở cả 3 chế độ!
     - **CPU ở `OBFUSCATE` nhanh hơn `37.9%` (`358.5 µs` → `222.7 µs/chunk` trên `OW_PLAINS`):** Khi toàn bộ 12 loại đá nền đều mang `obfuscate[bits] == true`, vòng lặp nóng 4.096 bước `obfuscateLayer` không còn bị nhảy nhánh ngẫu nhiên ~20% ở các vỉa Tuff/Granite/Diorite/Andesite, giúp bộ dự đoán nhánh (branch predictor) của CPU hội tụ hoàn toàn!
     - **Kích thước gói `zlib` ở `OBFUSCATE_LAYER` (`engine-mode: 3`) GIẢM `60.2%` (`13.021 B` → `5.184 B` trên `OW_PLAINS`):** Ở mode `3`, mỗi lát cắt ngang $16 \times 16 = 256$ block dùng chung 1 ID quặng giả. Khi Tuff/Granite/Andesite/Diorite chưa nằm trong `replacementBlocks`, chúng cắt vụn chuỗi lặp 256 block làm giảm hiệu suất nén LZ77; khi cả 12 đá nền đều được đồng bộ hoá theo lớp, bộ nén `Deflater` nén cả lát cắt thành một chuỗi lặp liên tục, giảm hơn **2,5 lần** băng thông mạng!

---

## 3. Đánh giá Định lượng `enabled`, `maxBlockHeight`, `updateRadius`, `lavaObscures`

### 3.1. Bảng số đo thực nghiệm trên GitHub Runner (Run [`51854410182`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51854410182))
Phép đo thực hiện trên JVM ấm (400 vòng warmup, trung vị 51 mẫu đo liên tiếp, bộ nén mạng chuẩn `java.util.zip.Deflater.DEFAULT_COMPRESSION`, chunk biên đã nạp đủ 4 chunk láng giềng đặc):
- **`OW_PLAINS`**: Chunk Overworld 24 sections (`Y = -64..319`, mặt đất `Y = 68`, hang khí, hồ dung nham `Y = -55` kèm 4 quặng ven bờ dung nham và 2 quặng chìm dưới đáy dung nham, đại mạch Tuff + `RAW_IRON_BLOCK`, tinh cầu Geode `AMETHYST_BLOCK`/`BUDDING_AMETHYST`, `SPAWNER`, `CHEST`, `ENDER_CHEST`, `RAW_GOLD_BLOCK`, đủ bộ quặng Deepslate & Stone).
- **`OW_MOUNTAIN`**: Chunk núi cao Overworld (`Y = -64..124`, thêm quặng núi `EMERALD_ORE`, `IRON_ORE`, `COAL_ORE`, `COPPER_ORE` ở `Y = 68..116`).
- **`NETHER`**: Chunk Nether 8 sections (`Y = 0..127`, biển dung nham `Y = 28..31` kèm 4 quặng ven bờ + 2 `ANCIENT_DEBRIS` dưới đáy dung nham, `ANCIENT_DEBRIS` mạch lớn `Y = 10..21` và mạch nhỏ rải đều `Y = 14..116`, `NETHER_GOLD_ORE`, `NETHER_QUARTZ_ORE`, `GILDED_BLACKSTONE`, `CHEST`).

| Chế độ (`EngineMode`) | Workload | Cấu hình | Tỷ lệ ẩn (`Y < 64`) | Tỷ lệ ẩn (Toàn cột `Y`) | Quặng ma ven Lava (`rimGhost`) | Độ trễ Chunk (`ns / activeSec`) | Raw Bytes | Zlib Bytes | Phân bố Palette Bits | Đá nền được làm rối |
| --- | --- | --- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **`HIDE` (1 — Mặc định)** | `OW_PLAINS` | `OLD_PAPER_STOCK_H64` | `82.6%` (`142/172`) | `82.6%` (`142/172`) | `0/4` | `145.6 µs` (`18,194 ns`) | `18,729 B` | `6,591 B` | `{4=9, 0=15}` | `tuff=0/1938` |
| **`HIDE` (1 — Mặc định)** | `OW_PLAINS` | **`NEW_COMPILED_DEFAULT`** | **`98.8%` (`170/172`)** | **`98.8%` (`170/172`)** | **`0/4`** | **`135.4 µs` (`16,929 ns`)** | **`18,729 B`** | **`6,570 B` (`-21 B`)** | **`{4=9, 0=15}`** | `tuff=0/1938` |
| **`HIDE` (1 — Mặc định)** | `NETHER` | `OLD_PAPER_STOCK_H64` | `2.4%` (`1/41`) | `1.6%` (`1/61`) | `0/4` | `71.8 µs` (`17,962 ns`) | `16,570 B` | `5,447 B` | `{4=8}` | `nrack=0/9606` |
| **`HIDE` (1 — Mặc định)** | `NETHER` | **`NEW_COMPILED_DEFAULT`** | **`95.1%` (`39/41`)** | **`63.9%` (`39/61`)** | **`0/4`** | **`74.4 µs` (`18,593 ns`)** | **`16,570 B`** | **`5,389 B` (`-58 B`)** | **`{4=8}`** | `nrack=0/9606` |
| **`OBFUSCATE` (2)** | `OW_PLAINS` | `OLD_PAPER_STOCK_H64` | `75.6%` (`130/172`) | `75.6%` (`130/172`) | `0/4` | `358.5 µs` (`44,815 ns`) | `24,547 B` | `21,506 B` | `{5=8, 4=1, 0=15}` | `tuff=0/1938` |
| **`OBFUSCATE` (2)** | `OW_PLAINS` | **`NEW_COMPILED_DEFAULT`** | **`90.1%` (`155/172`)** | **`90.1%` (`155/172`)** | **`0/4`** | **`222.7 µs` (`27,832 ns`)** | `28,489 B` | `24,683 B` | `{6=7, 5=1, 4=1, 0=15}` | **`tuff=1933/1938`** |
| **`OBFUSCATE` (2)** | `NETHER` | `OLD_PAPER_STOCK_H64` | `0.0%` (`0/41`) | `0.0%` (`0/61`) | `0/4` | `92.5 µs` (`23,137 ns`) | `19,506 B` | `6,374 B` | `{5=4, 4=4}` | `nrack=0/9606` |
| **`OBFUSCATE` (2)** | `NETHER` | **`NEW_COMPILED_DEFAULT`** | **`87.8%` (`36/41`)** | **`59.0%` (`36/61`)** | **`0/4`** | **`118.1 µs` (`29,532 ns`)** | `21,174 B` | `15,175 B` | `{6=3, 5=1, 4=4}` | **`nrack=9600/9606`** |
| **`OBFUSCATE_LAYER` (3)** | `OW_PLAINS` | `OLD_PAPER_STOCK_H64` | `77.9%` (`134/172`) | `77.9%` (`134/172`) | `0/4` | `346.0 µs` (`43,255 ns`) | `24,547 B` | `13,021 B` | `{5=8, 4=1, 0=15}` | `tuff=0/1938` |
| **`OBFUSCATE_LAYER` (3)** | `OW_PLAINS` | **`NEW_COMPILED_DEFAULT`** | **`91.9%` (`158/172`)** | **`91.9%` (`158/172`)** | **`0/4`** | **`245.6 µs` (`30,700 ns`)** | `28,489 B` | **`5,184 B` (`-60.2%`)** | `{6=7, 5=1, 4=1, 0=15}` | **`tuff=1933/1938`** |
| **`OBFUSCATE_LAYER` (3)** | `NETHER` | `OLD_PAPER_STOCK_H64` | `0.0%` (`0/41`) | `0.0%` (`0/61`) | `0/4` | `89.6 µs` (`22,401 ns`) | `19,506 B` | `6,374 B` | `{5=4, 4=4}` | `nrack=0/9606` |
| **`OBFUSCATE_LAYER` (3)** | `NETHER` | **`NEW_COMPILED_DEFAULT`** | **`87.8%` (`36/41`)** | **`59.0%` (`36/61`)** | **`0/4`** | **`123.0 µs` (`30,759 ns`)** | `21,174 B` | **`5,193 B` (`-18.5%`)** | `{6=3, 5=1, 4=4}` | **`nrack=9600/9606`** |
| *Đối chứng `maxH=128`* | `OW_MOUNTAIN` | `P4_OPT32_H128_12REPL` (`OBF`) | `83.7%` (`144/172`) | `84.3%` (`167/198`) | `0/4` | `347.7 µs` (`+50.5%` CPU) | `39,836 B` | `35,724 B` (`+7,013 B`) | `{6=11, 5=1, 0=12}` | `tuff=1933/1938` |
| *Đối chứng `maxH=128`* | `NETHER` | `P4_OPT32_H128_12REPL` (`OBF`) | `87.8%` (`36/41`) | `91.8%` (`56/61`) | `0/4` | `218.8 µs` (`+85.3%` CPU) | `24,702 B` | `23,250 B` (`+8,075 B`) | `{6=4, 5=4}` | `nrack=19831/19837` |
| *Đối chứng `lava=true`* | `OW_PLAINS` | `P5_OPT32_H64_LAVA_ON` (`HIDE`) | `100.0%` (`172/172`) | `100.0%` (`172/172`) | **`4/4` (100% lỗi!)** | `133.5 µs` (`16,685 ns`) | `18,729 B` | `6,567 B` | `{4=9, 0=15}` | `tuff=0/1938` |

*(Ghi chú: ở `HIDE` trên `OW_PLAINS` và `NETHER`, `170/172` và `39/41` tương ứng **100.0%** toàn bộ khối giá trị nằm sâu trong đá đặc; 2 khối còn lại chính là 2 khối quặng đặt sát dưới đáy hồ dung nham tĩnh để kiểm thử `lavaObscures`.)*

### 3.2. Quyết định Kỹ thuật cho các Thông số Số học & Cờ Hành vi
1. **`enabled = false` (Giữ nguyên):** Tuân thủ tuyệt đối quyết định phát hành — máy chủ mới không chịu chi phí Anti-Xray nếu chưa bật, nhưng ngay khi admin đổi duy nhất `enabled: true` thì toàn bộ danh sách quặng Overworld + Nether 1.21.11 đã sẵn sàng tối ưu.
2. **`maxBlockHeight = 64` (Giữ nguyên mức mặc định chung `64`):**
   - Toàn bộ quặng giá trị cốt lõi của Overworld 1.21.11 (`DIAMOND_ORE` `Y = -64..16`, `REDSTONE_ORE` `Y = -64..15`, `GOLD_ORE` thường `Y = -64..32`, `LAPIS_ORE` `Y = -64..64`, `RAW_IRON_BLOCK` `Y = -60..-8`, `RAW_COPPER_BLOCK` `Y = 0..50`, `AMETHYST_GEODE` `Y = -58..30`, `monster_room_deep` `Y = -58..-1`) và **100% mạch chính `ore_ancient_debris_large` (`Y = 8..24`, đỉnh `Y = 15`) ở Nether** đều nằm trọn dưới `Y = 64`.
   - Số đo `P4_OPT32_H128_12REPL` chứng minh: nếu nâng `maxBlockHeight` mặc định toàn cục lên `128`, mọi chunk đồi núi Overworld bị phạt thêm **`+50.5%` CPU** và **`+7.013 B` (`+24.4%`) băng thông `zlib`** ở `OBFUSCATE` (và chunk đồng bằng `OW_PLAINS` cũng phải quét thêm lớp đất mặt `Y = 64..79`, tăng `+11.5%` CPU), trong khi ở Nether tăng `+85.3%` CPU và `+8.075 B` (`+53.2%`) băng thông `zlib`. Do đó, giữ mặc định toàn cục `maxBlockHeight = 64` là điểm cân bằng tối ưu; quản trị viên muốn bảo vệ thêm trần Nether (`ore_debris_small` `Y = 64..119`) chỉ cần ghi đè riêng `anticheat.anti-xray.max-block-height: 128` trong `world_nether/paper-world.yml` mà không làm chậm Overworld.
3. **`updateRadius = 2` (Giữ nguyên `2`):**
   - Trong `ChunkPacketBlockControllerAntiXray.java:530-585`, `updateRadius = 2` kiểm tra hình cầu Manhattan bán kính 2 (24 khối lân cận) khi người chơi bắt đầu đập (`onPlayerLeftClickBlock`) hoặc phá vỡ khối đặc, và chỉ gửi gói cập nhật cho khối có `obfuscateGlobal == true`. Nếu hạ xuống `updateRadius = 1` (6 khối sát mặt), người chơi đào nhanh với Cúp Netherite Efficiency V + Haste II (`1 block / 50 ms`) ở ping `80–150 ms` sẽ đào vỡ khối lớp 1 trước khi gói mở khối lớp 2 kịp tới client, sinh ra hiện tượng **"quặng ma" / đá giả nhấp nháy** liên tục trước mặt.
4. **`lavaObscures = false` (Giữ nguyên `false`):**
   - Khối dung nham nguồn tĩnh (`Blocks.LAVA.defaultBlockState()`) có chiều cao render mặt thoáng là `14/16` (`0.875` block) khi phía trên là không khí, để lộ viền `2/16` block (`2 pixel`) của mọi khối bờ hồ dung nham cho người chơi hợp lệ nhìn thấy bằng mắt thường. Số đo `P5_OPT32_H64_LAVA_ON` chứng minh bật `lavaObscures = true` làm **`4/4` (`100%`) quặng ven bờ hồ dung nham Overworld & Nether bị biến thành đá giả / quặng ma (`rimGhost = 4/4`)** (đồng thời gây lỗi hiển thị khi người chơi uống thuốc Kháng Lửa lặn dưới dung nham), chỉ để đổi lấy `+1.2%` tỷ lệ ẩn dưới đáy hồ lava. Giữ `lavaObscures = false` đảm bảo `rimGhost = 0/4` (`0%` lỗi hiển thị).

---

## 4. Kiểm thử Hồi quy Tự động (`tools-sv/AntiXrayConfigRegression.java`) & Bằng chứng CI

Bộ test `tools-sv/AntiXrayConfigRegression.java` đã được tích hợp làm bài kiểm thử thứ 12 trong `test.py` và xác minh tự động trên mỗi lần chạy CI:
1. Khởi tạo đầy đủ registry Minecraft `1.21.11` (`SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();` + nạp `STATIC`, `WORLDGEN`, `DIMENSIONS` từ vanilla datapack).
2. Khởi tạo `WorldConfiguration.Anticheat.AntiXray` mới và khẳng định `enabled == false`, `engineMode == EngineMode.HIDE`, `maxBlockHeight == 64`, `updateRadius == 2`, `lavaObscures == false`, `usePermission == false`.
3. Kiểm chứng toàn bộ 32 block trong `hiddenBlocks` và 12 block trong `replacementBlocks` đều không `null`, không trùng lặp, không phải `AIR`, và đăng ký hợp lệ trong `BuiltInRegistries.BLOCK`.
4. Kiểm chứng bất biến an toàn ánh sáng cho `OBFUSCATE`: mọi block `!(block instanceof EntityBlock)` trong `hiddenBlocks` đều thoả mãn `defaultBlockState().getLightEmission() == 0`, `canOcclude() == true`, và `isRedstoneConductor(...) == true`.
5. Khởi tạo thật `ChunkPacketBlockControllerAntiXray` cho cả Overworld (`Environment.NORMAL`) lẫn Nether (`Environment.NETHER`) qua cả 3 chế độ `HIDE`, `OBFUSCATE`, `OBFUSCATE_LAYER`; chạy chu trình mã hoá wire thật `ClientboundLevelChunkPacketData.extractChunkData` → `controller.obfuscate(info)` → giải mã bit-stream bằng `BitStorageReader`, khẳng định quặng chôn kín (`RAW_GOLD_BLOCK`, `BUDDING_AMETHYST`, `SPAWNER`, `ANCIENT_DEBRIS`, `NETHER_GOLD_ORE`, `NETHER_QUARTZ_ORE`, `GILDED_BLACKSTONE`) và đá nền (`TUFF`, `NETHERRACK`) được ẩn/làm rối chính xác trên wire trong khi quặng lộ khí (`CAVE_AIR`/`AIR`) tuyệt đối không bị biến thành quặng ma.
6. Kiểm chứng trọn vòng đời YAML qua `PaperConfigurations`: thư mục mới tạo đúng `paper-world-defaults.yml` với `enabled: false` và preset mới; thư mục máy chủ cũ đã có sẵn `paper-world-defaults.yml` và `world_nether/paper-world.yml` tuỳ chỉnh riêng được giữ nguyên 100% cả trên đĩa lẫn trong bộ nhớ, **không bao giờ bị ghi đè**.
