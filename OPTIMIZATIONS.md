# UlyxSpigot — điểm tích hợp và pipeline bản vá (`ver/26.2`)

Cập nhật 27/12/2026. Nhánh đơn phiên bản `ver/26.2` đặt toàn bộ nguồn sự thật tại gốc repo (`version.json`, `lists/`, `patches/sources/`, `src/`, `api-src/`, `test-src/`) cùng bộ công cụ dùng chung `tools-sv/`.

## Cách bản build tùy chỉnh hoạt động

1. `build.py` / `source-build.py` đọc `version.json` tại gốc để xác định upstream **Purpur `#2633`** (`3f5d9c0e80b56812c1694e014d44fabf540a4cad`, Paper `#135`), JDK yêu cầu (`25`), và Vineflower `1.12.0`.
2. `tools-sv/materialize.py` tải các phụ thuộc đã ghim SHA-256 (Vineflower, `checker-qual`, `annotations`, `jsr305`, `bstats-base` 3.2.1), giải nén đúng các lớp trong `lists/paper.list` (`123` lớp) + `lists/extra.list` (`5` lớp), rồi áp toàn bộ `patches/sources/*.patch` (`122` patch) với `patch --fuzz=0 --binary`.
3. `source-build.py` biên dịch các nguồn trong `lists/sources.txt` (`169` nguồn server gồm `41` lớp UlyxSpigot + `src/main/java/org/purpurmc/purpur/PurpurVersionFetcher.java` — bỏ `CraftItemStack` chưa patch trên `26.2`, cộng `5` lớp API SIMD/Map), chạy `ApiCheck` (`0` thiếu symbol), `BrandOutput` (tự động bỏ qua các lớp đã bị Paper xóa như `PluginRemapper`), `Verify` (`-Xverify:all`), trộn `org.bstats` kèm giấy phép MIT, và đóng gói thành `UlyxSpigot-26.2-0.1.0.jar`.

Thư mục `work/26.2/` và `smoke/26.2/` là đầu ra sinh tự động và bị `.gitignore` loại bỏ.

## Tối ưu & cấu hình Purpur (`purpur.yml`)

Trên nền Purpur `#2633`, toàn bộ các tùy chọn tối ưu hóa và tinh chỉnh gameplay của Purpur (`PurpurConfig` `config-version: 49` và `PurpurWorldConfig`) có sẵn tại **`purpur.yml`** ở thư mục gốc server, song song với `ulyxspigot/ulyxspigot.yml`, `pufferfish.yml`, `spigot.yml` (`config-version: 13`), và `config/paper-world-defaults.yml`. `settings.server-mod-name` lấy mặc định từ `ServerBuildInfo.buildInfo().brandName()` (`UlyxSpigot`).

## Các hệ thống tùy chỉnh UlyxSpigot và mặc định

| Hệ thống | Mặc định | Ghi chú |
| --- | --- | --- |
| `asynchronous.data-saving` | bật | Nén/ghi snapshot người chơi độc lập theo thứ tự UUID trên worker có thứ tự. Đây là hệ thống async duy nhất bật mặc định. |
| `experimental.parallel-world-ticking.enabled` | tắt | Tick nhiều world song song theo mô hình Dynamic Per-Tick World Lease (`UlyxParallelWorldTicker`, `UlyxWorldTickThread`, `CrossWorldBarrierQueue`) kèm cô lập scratch state theo world. Xem [WORLD-TICKING.md](WORLD-TICKING.md). |
| `asynchronous.tracker`, `mob-spawning`, `packet-sending`, `chunks-sending`, `pathfinding`, `inventory-updates`, `world-ticking` | tắt | Thực nghiệm; `asynchronous.world-ticking.*` là khóa cũ đã ngừng sử dụng, thay bằng `experimental.parallel-world-ticking.*`. |
| `performance.collect-world-mspt` | tắt | Chỉ thu thập số đo MSPT theo world cho `/ulyx mspt world` (không kích hoạt song song hóa). |
| `anti-xray.*` (`block-entities`, `line-of-sight`, `mining-alerts`) | tắt | Ba lớp mở rộng Anti-Xray tùy chọn; engine Anti-Xray có sẵn được tối ưu bit-identical (`0 B` cấp phát trong `obfuscate`). |
| `performance.idle-furnace-backoff.enabled` | tắt | Backoff lũy thừa tới `max-ticks: 40` cho lò rảnh/kẹt với 12 cổng đánh thức `0-tick`. |
| `metrics.enabled` (bStats `36282`) | bật | Gửi ẩn danh mỗi 30 phút từ daemon thread của bStats; tắt bằng `metrics.enabled: false`, `plugins/bStats/config.yml`, hoặc `-Dulyxspigot.metrics.test=true`. |
| Giới hạn redstone/vật phẩm (`limiters.*`) | phần lớn tắt | Chỉ bật khi đã đo với farm thật. |
| Virtual threads (`performance.virtual-threads.*`) | bật một phần | Xem `src/main/resources/configurations/ulyxspigot.yml`. |

Không bao giờ đặt cấu hình benchmark vào mặc định phát hành. Xem [PERFORMANCE.md](PERFORMANCE.md) để biết phạm vi từng khóa, [UNIVERSE.md](UNIVERSE.md) để đối chiếu UniverseSpigot, và [WORLD-TICKING.md](WORLD-TICKING.md) cho kiến trúc tick song song.

## Điểm khác biệt chính của nhánh `ver/26.2` (so với [`ver/1.21.11`](https://github.com/HardestCockEver/UlyxSpigot/tree/ver/1.21.11))

- **6 lớp đổi tên trên `26.2`:** `MSPTCommand → PaperMSPTCommand` (chuyển sang Brigadier), `criterion/SimpleCriterionTrigger → triggers/SimpleCriterionTrigger`, `monster/Slime → monster/cubemob/Slime`, `FarmBlock → FarmlandBlock`, `SpreadingSnowyDirtBlock → SpreadingSnowyBlock`, `EndDragonFight → EnderDragonFight`.
- **`ChunkPos` là `record`:** dùng `.x()`, `.z()`, `ChunkPos.pack(x, z)`.
- **`SavedDataStorage` / `ChunkMap`:** `DimensionDataStorage` đổi thành `SavedDataStorage` (khởi tạo trong `MinecraftServer.createLevel`), `trackerEntities` chuyển từ `ServerEntityLookup` sang `ChunkMap` (mở qua `ulyx$trackerEntities()`).
- **`MinecraftServer.fatalException`:** Paper/Purpur `26.2` bỏ `fatalException` tĩnh và thay bằng `chunkSystemCrash`; UlyxSpigot bổ sung lại `fatalException`/`managedBlock` kiểm tra cả hai để worker crash đánh thức coordinator ngay lập tức.
- **Spigot `config-version`:** `13` · **Purpur `config-version`:** `49` · **Protocol:** `776`.
- **`CraftItemStack`:** bỏ khỏi `lists/` để giữ nguyên `.class` gốc của upstream (không có patch).
- **`BlockEntityInfo`:** `private static class` trong `26.2` (truy cập qua reflection trong `test-src/ChunkWireRegression.java`).
- **`PurpurVersionFetcher`:** override tại `src/main/java/org/purpurmc/purpur/PurpurVersionFetcher.java` (`distance() == -2`, không truy vấn build Purpur upstream).
- **Regression:** `python3 test.py` chạy `27` suite (gồm `PurpurIntegrationRegression`, `LeafNetworkWireRegression`, `LeafJoinAndIdleRegression`, `LeafCoreOptimizationsRegression` và `13` override trong `test-src/`).

## Wave 4 (28/12/2026) — 4 trụ cột tối ưu & khóa cấu hình mới

Wave 4 nâng quy mô nhánh `ver/26.2` lên `148` patch (`+26`), `45` tệp Java `src/main/java/` (`+3` lớp tiện ích trong `org.ulyxspigot.ulyxspigot.util`: `BinaryGoalSet`, `BlockEntityTickersList`, `EvictingRingList`), `30` dòng `lists/extra.list` (`+25`), `198` dòng `lists/sources.txt`. Chi tiết nguồn gốc và giấy phép tại [PROVENANCE.md](PROVENANCE.md), báo cáo đối chiếu tại [leaf-comparative-study-and-optimizations.md](audits/2026-12-28/leaf-comparative-study-and-optimizations.md).

1. **Idle / Bộ nhớ & Vòng đời**: `UlyxAsyncDataSaving` bật `allowCoreThreadTimeOut(true)` (60s); `PaperConfigurationTask` tôn trọng cờ virtual thread; `CombatTracker` dùng `EvictingRingList` (sửa `MC-301114`); `SortedArraySet` thêm `naturalBinarySearch`/`customBinarySearch` (giữ nguyên `removeIf` gốc kèm `Arrays.fill(..., null)`); `Sensing` gộp 2 `IntOpenHashSet` thành 1 `Int2ByteOpenHashMap`; `BlockEntityTickersList` gom xóa theo chỉ số; `Entity.EMPTY_PASSENGERS`; `ServerDebugSubscribers`, `SynchedEntityData`, `LivingEntity.activeEffects` fast-path (gồm `tickEffects` & `getEffect`).
2. **Player Join & Chunk Pipeline**: ticket `RegionizedPlayerChunkLoader.PLAYER_JOIN` (Paper `#11398`); `PlayerList.sendAllPlayerInfoBuckets`; `Commands` tối ưu `PlayerCommandSendEvent`; `ClientboundCommandsPacket`; `ClientboundLightUpdatePacketData` dùng `ThreadLocal<byte[][]>` tự mở rộng + xóa `null` trong `finally`; `ClientboundLevelChunkPacketData`, `SerializableChunkData`, `ThreadedTicketLevelPropagator`, `SWMRNibbleArray`.
3. **Networking & Packet Serialization**: `VarInt`/`VarLong` unrolled tách 2 tầng C2-inlineable (`write` + `ulyx$writeCont` + `ulyx$pack28` 33 byte `<= MaxInlineSize=35`, tránh vượt `FreqInlineSize=325` của bản Leaf đơn khối 540 byte; giữ `VarInt.writeSlow` trên `26.2`); `FriendlyByteBuf` ghi bulk `long[]`; `Connection` Netty `lazyExecute` cho gói không flush (Paper `#10172`, opt-in); `EventLoopGroupHolder` fallback `IO_URING` an toàn qua kiểm tra `Class.forName` chuỗi tên lớp; `ServerEntity` lọc gói move/motion dư thừa (so sánh `Mth.unpackDegrees(lastSentYRot/XRot)`, giữ `FishingHook`); `MapItem` bỏ qua cập nhật nếu không có `CraftMapRenderer`.
4. **Core Tick Power**: `CollisionUtil` hoist `PalettedContainer.Data` (HaHaWTH GPL-3.0-only §7(b)); `BinaryGoalSet` chèn tại `gap` giữ FIFO; `LocalMobCapCalculator` `int[]`; `ChunkMap.entityMap` `Int2ObjectLinkedOpenHashMap`; `NaturalSpawner`, `EntityGetter`, `EnderMan` `getChunkIfLoaded`; `LevelChunk`, `LevelTicks`, `Level.getBlockState`/`canSee` fast-path; `New/OldMinecartBehavior` guard listener; `LivingEntity.travel` giữ nguyên mã gốc (không dính lỗi NPE Leaf `0279`); `Entity.isClearVolume` dùng `section.hasFluid()`; `SimpleCriterionTrigger`/`InventoryChangeTrigger`; cache `WorldBorder` trên `ServerLevel`; cache tra cứu `EntityType` trong `UlyxConfig`.

### 6 khóa `ulyxspigot.yml` mới (Wave 4)

| Khóa đầy đủ | Mặc định | Ghi chú & đánh đổi |
| --- | --- | --- |
| `network.optimize-non-flush-packet-sending` | `false` | Bật Netty `lazyExecute` cho gói `!flush` nhằm giảm đánh thức event-loop. **Cảnh báo ProtocolLib:** giữ `false` nếu dùng ProtocolLib hoặc plugin yêu cầu thứ tự pipeline tức thời cho gói không flush. |
| `network.filter-useless-entity-motion-packets` | `false` | Opt-in (Canvas): bỏ `ClientboundSetEntityMotionPacket` dư thừa nhưng bảo toàn `ItemEntity` (khi đổi vị trí), `EyeOfEnder`, `Squid`, `ShulkerBullet`, `FishingHook`. |
| `fixes.mc-301114-combat-tracker-memory-leak` | `true` | Giới hạn danh sách `CombatTracker.entries` bằng `EvictingRingList` để tránh rò rỉ bộ nhớ `MC-301114`. |
| `fixes.mc-301114-max-combat-entries` | `1024` | Số bản ghi tối đa giữ lại mỗi entity (kẹp `>= 16`). |
| `performance.skip-map-item-data-updates-without-craft-renderer` | `true` | Bỏ qua `MapItem.update(...)` khi bản đồ không còn `CraftMapRenderer` (giảm CPU cho bản đồ custom/trống). |
| `performance.reduce-useless-entity-move-packets` | `true` | Bỏ gói `Pos`/`PosRot`/`Rot` dư khi delta vị trí = 0 và góc trùng `Mth.unpackDegrees(lastSentYRot/XRot)`, không đổi `onGround`; tự động đặt lại cờ `sentPosition`/`sentRotation`. |

### Ghi chú tương đồng `ver/1.21.11` vs `ver/26.2`

- **Chỉ có trên `ver/1.21.11`:** `VarInt.writeOld`, `ServerWaypointManager.locatorBarEnabled` (upstream `7e34fba076`), `KeepAlive.copyForListenerHandoff` (`c39822ae08`), `ItemStack` `captureTreeGeneration` `finally` (Paper `#14001`), `LivingEntity.travel` `getFluidIfLoaded` fallback.
- **Khác biệt gói & triển khai:** `criterion/` (`1.21.11`) vs `triggers/` (`26.2`); `SortedArraySet` tối ưu `removeIf` (`1.21.11`) vs `naturalBinarySearch` (`26.2`, giữ nguyên `removeIf` gốc); `Entity.isClearVolume` dùng `hasOnlyAir()` (`1.21.11`) vs `hasFluid()` (`26.2`); `EventLoopGroupHolder` cảnh báo trực tiếp (`1.21.11`) vs `Class.forName` chuỗi tên lớp (`26.2`, không phụ thuộc compile-time).
- **Trạng thái red-team:** toàn bộ **15/15** hạng mục kiểm toán trên cả `ver/1.21.11` và `ver/26.2` đều **PASS** (bao gồm `26.2` `Level.java.patch:157` đã khôi phục `this.shouldTickBlocksAt(ticker.getPos())` và `1.21.11` `CollisionUtil.java.patch:6` giữ nguyên văn thông báo HaHaWTH GPL-3.0-only §7(b)).

## Vòng đời metrics

`UlyxMetrics.start()` được gọi ngay sau dòng `Done (...)` trong `MinecraftServer.runServer()`, và `UlyxMetrics.shutdown()` được gọi trong `stopServer()` cùng `UlyxParallelWorldTicker.shutdown(...)` và các worker async khác. Mọi lỗi metrics đều bị bắt, ghi cảnh báo và không làm hỏng khởi động/tắt server.
