# Báo cáo port Paper `26.2` (`#135`, JDK `25`) & `update-paper.py` — 27/12/2026

## Thông số phiên bản

| Trường | `1.21.11` | `26.2` |
| --- | --- | --- |
| Paper build / channel | `#133` (`STABLE`) | `#135` (`STABLE`) |
| Paper commit | `55000b168182ade302b22cdcd118e8d11547fb89` | `e4d6dfd1597968e78a3d405dce73d1d1f14a4b81` |
| JDK | `21` (Temurin/Adoptium) | `25` (Temurin/Adoptium) |
| Vineflower | `1.11.2` (`vf1112.jar`, SHA-256 `e1e2415e...`) | `1.12.0` (`vf1120.jar`, SHA-256 `1dfcfe97...`) |
| Protocol | `774` | `776` |
| Spigot `config-version` | `12` | `13` |
| Server sources biên dịch | `169` (`122` patches) | `168` (`122` patches; bỏ `CraftItemStack` chưa patch) |
| API overrides | `5` | `5` (`MapPalette.colors` mở `public` cho `VectorMapPalette`) |
| `ApiCheck` missing symbols | `0` (server & API) | `0` (server & API) |
| `Verify` classes | `520` | `506` |
| Output JAR | `UlyxSpigot-1.21.11-0.1.0.jar` | `UlyxSpigot-26.2-0.1.0.jar` (`69.240.836` B, SHA-256 `6f7ea273...`) |

## Các thay đổi API chính trên Paper `26.2`

1. **6 lớp đổi tên:** `MSPTCommand → PaperMSPTCommand`, `criterion/SimpleCriterionTrigger → triggers/SimpleCriterionTrigger`, `monster/Slime → monster/cubemob/Slime`, `FarmBlock → FarmlandBlock`, `SpreadingSnowyDirtBlock → SpreadingSnowyBlock`, `EndDragonFight → EnderDragonFight`.
2. **`PluginRemapper` đã bị Paper xóa:** `tools-sv/BrandOutput.java` bỏ qua an toàn các lớp không còn tồn tại trong JAR đích.
3. **`ChunkPos` chuyển sang `record`:** cập nhật `.x` / `.z` / `asLong` / `toLong` sang `.x()` / `.z()` / `pack`.
4. **`SavedDataStorage` thay `DimensionDataStorage`:** khởi tạo trong `MinecraftServer.createLevel`, nên wrapper `scheduleSave()` chuyển từ `ServerChunkCache` sang `MinecraftServer.java.patch`.
5. **`ChunkMap.trackerEntities` & `PlayerList.getPlayers()` & `LevelChunkSection.getStates()`:** bổ sung `ChunkMap.ulyx$trackerEntities()`, đổi `server.getPlayerList().players` → `getPlayers()`, `sec.states` → `sec.getStates()`, và `EntityType.byString(...)` → `BuiltInRegistries.ENTITY_TYPE.getOptional(...)` trong `UlyxDab.java`.
6. **Audit các patch auto-regenerate (`scratch/audit_26_2_autogen.py`):** phát hiện và tái tạo sạch **9** patch bị lệch hunk chèn thuần (`SingleUserAreaMap`, `ServerTextFilter`, `Tadpole`, `PistonMovingBlockEntity`, `ChunkGenerator`, `OreFeature`, `PaperCommands` đặt `COMMANDS.put` sau `forEach`, `AbstractMinecart`, `DispenserBlock`).
7. **Sửa tương thích javac `26.2` khác:** bỏ `CraftItemStack` khỏi `26.2/lists/` để dùng nguyên `.class` gốc của Paper `26.2`, qualified `Player.Spigot` (`CraftPlayer`), FQN shadowing (`CraftEventFactory`), diamond typing (`EnderDragonFight.CODEC`), block lambda (`Hoglin`), `shouldPower` (`PoweredRailBlock`), `user.addEffect` (`Consumable`), `targetState.state` (`ScatteredOreFeature`), khôi phục `fatalException`/`managedBlock` (`MinecraftServer`).
8. **Static brand scan & `brand_probe` (`--no-boot`):**
   - `A-version.txt`: `0.1.0` (`PASS`), `0` hit `\bPaper\b`.
   - `B-help.txt`: `0` hit `\bPaper\b` (`3` hit `paper` không phân biệt hoa thường cho cờ tương thích).
   - Manifest `inner-server`: `Brand-Id=ulyxspigot:ulyxspigot`, `Brand-Name=UlyxSpigot`, `Implementation-Version=0.1.0`.
   - `BrandMovementProbeClient.java` & `FailMoveProbePlugin.java` biên dịch sạch trên `26.2` (JDK `25`).
   - `tools-sv/bootstrap_evidence.py` cập nhật `MC_PROTOCOLS = {'1.21.11': 774, '26.2': 776}`.

## Kiểm tra wire-format

- `ClientboundLevelChunkPacketData` & `ClientboundLevelChunkWithLightPacket`: **không đổi khung ngoài** so với `1.21.11` (`int x`, `int z`, `HEIGHTMAPS_STREAM_CODEC`, `VarInt` + raw bytes max `2.097.152`, `BlockEntityInfo`: `byte packedXZ`, `short y`, `registry(BLOCK_ENTITY_TYPE)`, `readNbt`/`writeNbt`). `BlockEntityInfo` đổi modifier sang `private static class` nên `26.2/test-src/ChunkWireRegression.java` truy cập qua reflection nhưng giữ nguyên mọi byte assertion.
- **`LevelChunkSection` thêm `fluidCount` `short` (header section 4 byte):** `nonEmptyBlockCount` + `fluidCount` trước block states/biomes; `AntiXrayEquivalenceRegression` đã xác nhận **`234` chunk matrix (`8.074.464` byte packet) khớp bit-for-bit** với Paper `26.2` gốc, và `26.2/test-src/ChunkWireRegression.java` đã assert đầy đủ trường `fluidCount` mới.

## Tự động cập nhật Paper (`update-paper.py`)

Sử dụng PaperMC Fill v3 (`https://fill.papermc.io/v3/projects/paper/...`, API v2 cũ trả `410 Gone`).

Kết quả `python update-paper.py --check --mc all` (27/12/2026):
- `[1.21.11] UP_TO_DATE: current=#133 latest=#133 (STABLE, paper-1.21.11-133.jar)`
- `[26.2] UP_TO_DATE: current=#135 latest=#135 (STABLE, paper-26.2-135.jar)`

## Kiểm thử `26.2` (`test.py --mc 26.2` + `26.2/test-src/`)

Đã tạo `13` override trong `26.2/test-src/` (giữ nguyên toàn bộ assertion và không chạm test của `1.21.11`): `AntiXrayConfigRegression`, `AntiXrayEquivalenceRegression`, `BlockEntityShieldRegression`, `ChunkRegression`, `ChunkWireRegression`, `ConfigUsageAudit`, `FurnaceRegression`, `HopperRegression`, `InventoryRegression`, `LineOfSightHiderRegression`, `MiningPatternRegression`, `PerformanceConfigRegression`, `RuntimeBugFixesRegression` *(trong đó `InventoryRegression` & `HopperRegression` thêm bind `DATA_COMPONENT_INITIALIZERS` sau `Bootstrap.bootStrap()`, và `ConfigUsageAudit` ghi nhận khóa `performance.ticking.entity.ticksBetweenFluidOnEyes` đã gộp vào `EntityFluidInteraction` trên `26.2`)*.
- **`FurnaceRegression` (`S26` ABBA):** `OFF avg=185.636 ms` → `ON avg=33.223 ms` (**`5.59x`, `-82.10%` CPU, `-96.74%` heap alloc**).
- **`AntiXrayEquivalenceRegression`:** `234` chunk matrix runs, **`8.074.464` packet bytes bit-for-bit identical**, `792` `updateNearbyBlocks` scenarios.
- **`BlockEntityShieldRegression`, `ChunkRegression`, `ChunkWireRegression`, `LineOfSightHiderRegression`, `MiningPatternRegression`, `PerformanceConfigRegression`, `RuntimeBugFixesRegression`, `AntiXrayConfigRegression`, `InventoryRegression`, `HopperRegression`, `ConfigUsageAudit`:** tất cả **PASS**.
- **Chạy end-to-end `python test.py --mc 26.2`:** **23/23 PASS** (exit `0`, JDK `25`; `ConfigUsageAudit`: `241` YAML keys, `232` active `UlyxConfig` fields, `12` frozen pre-existing retired fields).
