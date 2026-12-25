# P5 — Đo lường và phân tích chi phí sao chép Chunk Snapshot (Mục 3 ROADMAP)

- **Ngày thực hiện:** 26/12/2026
- **Vai trò:** S5 (`agent/p5-chunk-bench`)
- **Phiên bản mục tiêu:** UlyxSpigot `0.1.0` (Minecraft Java `1.21.11`, Protocol `774`, Paper `#133`)
- **Commit gốc (`main`):** `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`
- **Commit harness đo lường:** `dae75c1462b6fb9990ed8d632d0f06f966ab5bd3`
- **Lượt chạy GitHub Actions:** Run [`51854568181`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51854568181) (Job `160315054901`, Artifact `chunk-bench-51854568181` / ID `17875612444`, SHA-256 `bdff2c961d813a6dbc4f22b9ea96e6ab2b4188264872a071436ab7114ea9a36e`)
- **Nguyên tắc tuân thủ:** **Đo trước khi đụng mã** — giữ nguyên `100%` mã nguồn runtime và toàn bộ mặc định phát hành trong `ulyxspigot.yml` (không sửa `ClientboundLevelChunkPacketData.java.patch` đang do S22 sở hữu).

> [!IMPORTANT]
> **Lưu ý bắt buộc về môi trường đo (GitHub-hosted Runner):**
> Toàn bộ số liệu dưới đây được thu thập trên GitHub-hosted runner `ubuntu-latest` dùng chung tài nguyên ảo hóa (`Intel(R) Xeon(R) 6975P-C`, `4` vCPU, Linux `7.0.0-1021-aws`, OpenJDK Temurin `21.0.13.1+2-LTS`, `-Xms1024m -Xmx1024m -XX:+UseG1GC`, seed cố định `20261226`, world tạm biệt lập trong `/tmp` tự hủy sau khi chạy).
> Do vCPU dùng chung có nhiễu lập lịch nền của hypervisor, các số liệu này **chỉ được dùng để so sánh tương đối giữa các cặp A/B xen kẽ theo lịch ABBA trong cùng một lượt chạy**, **tuyệt đối không dùng để so sánh trực tiếp giá trị MSPT tuyệt đối với các mốc đo trên KingHost** (`CA3`, `CV1`, `CTFinal2` với 75 client Mineflayer trong `ROADMAP.md`).

---

## 1. Khảo sát mã nguồn và các khóa cấu hình liên quan

| Hạng mục | Vị trí mã nguồn (`file:line`) | Mặc định hiện hành & hành vi thực tế |
| --- | --- | --- |
| Cờ trì hoãn mã hóa section | `paper-server/src/main/resources/configurations/ulyxspigot.yml:20-22`<br>`paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java:65,473,777-780`<br>`paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxAsyncChunkSend.java:19-28` | `asynchronous.chunks-sending.enabled: false`. Khi bật, chỉ kích hoạt `ClientboundLevelChunkWithLightPacket.withDeferredSections(...)` nếu đồng thời thỏa: `!modify`, `chunkPacketBlockController == NO_OPERATION_INSTANCE`, `!connection.isMemoryConnection()`, và đang đứng trên `TickThread` sở hữu `(chunkX, chunkZ)`. Hỗ trợ bật/tắt nóng qua `UlyxConfig.reload()`. |
| Ngân sách gửi chunk theo người chơi | `paper-server/src/main/resources/configurations/ulyxspigot.yml:393-396`<br>`paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java:168,570-571`<br>`paper-server/patches/sources/ca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader.java.patch:660-688` | `performance.chunk-send-budget.enabled: false`, `microseconds: 1000` (kẹp `100..20000 µs`). Đặt trần mềm theo thời gian thực thi trên mỗi người chơi kết hợp trần số lượng `AdaptiveWork.chunkLimit(sendQueue.size())` (`2/4/8` theo ngưỡng hàng đợi `16/64`); luôn cho phép tối thiểu lượt gửi đầu tiên (`ix == 0`). |
| Codec & chụp snapshot section / NBT | `paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkPacketData.java.patch:38-250`<br>`paper-server/patches/sources/net/minecraft/network/protocol/game/ClientboundLevelChunkWithLightPacket.java.patch:47-93` | - Đường **A (`deferSections = false`, mặc định)**: Luồng tick gọi `copyHeightmaps`, `serializeSections(sections, chunkPacketInfo)` ghi thẳng 24 section vào một mảng `byte[]`, và `BlockEntityInfo.create(be, false)` (không gọi `CompoundTag.copy()`).<br>- Đường **B (`deferSections = true`)**: Luồng tick gọi `copyHeightmaps`, cấp phát `LevelChunkSection[24]` rồi gọi `sections[i].copy()` cho cả 24 section, và `BlockEntityInfo.create(be, true)` (gọi `updateTag.copy()`). Việc gọi `serializeSections(sectionSnapshots, null)` được dời sang luồng Netty encoder trong `encodeSectionSnapshots()` (`synchronized`, xóa `sectionSnapshots = null` sau lần mã hóa đầu).<br>- Cả **A** và **B** đều khởi tạo `new ClientboundLightUpdatePacketData(pos, lightEngine, null, null)` ngay trên luồng tick. |
| Thứ tự gửi, unload & tái nhập sự kiện | `paper-server/patches/sources/ca/spottedleaf/moonrise/patches/chunk_system/player/RegionizedPlayerChunkLoader.java.patch:181-185,329-374,745-899`<br>`paper-server/patches/sources/net/minecraft/server/network/PlayerChunkSender.java.patch:79-83` | `sendChunk` đánh dấu `sentChunks.add(key)`, đăng ký `addReceivedChunk`, gọi `onChunkWatch`, kiểm tra lại `!removed && sentChunks.contains(key)`, xếp gói `UlyxAsyncChunkSend.createPacket(...)` vào `player.connection`, rồi mới phát `PlayerChunkLoadEvent`. Khi unload, `sendUnloadChunkRaw` gỡ `removeReceivedChunk` rồi gửi `ClientboundForgetLevelChunkPacket` trước `PlayerChunkUnloadEvent`. Cờ `updatingView`/`viewUpdatePending` bảo vệ vòng duyệt `broadcastMap` khỏi đệ quy khi plugin teleport người chơi ngay trong listener unload. |
| Bảng màu 4-bit thực nghiệm | `paper-server/src/main/resources/configurations/ulyxspigot.yml` (`experimental.compactPalettes: false`)<br>`paper-server/patches/sources/net/minecraft/world/level/chunk/Strategy.java.patch:9-47` | Đổi `case 3, 4` từ `FOUR_BITS_LINEAR` sang `HASH_4BIT` (`HashMapPalette` 4-bit). **Phát hiện khi đo:** nhánh `case 1, 2 -> Strategy.FOUR_BITS_LINEAR` cấp sẵn `LinearPalette` 4-bit (sức chứa `16` mục), nên mọi section khởi tạo từ `SingleValuePalette` (0-bit) khi thêm block thứ 2 gọi `onResize(1, ...)` sẽ nhảy thẳng lên `LinearPalette` 4-bit và chứa tới 16 trạng thái mà không bao giờ đi qua `case 3, 4` (chỉ đường `unpack`/`read` mới chạm `case 3, 4`). |
| Gom flush Netty | `paper-server/src/main/resources/configurations/ulyxspigot.yml:17-19`<br>`paper-server/src/main/java/org/ulyxspigot/ulyxspigot/async/UlyxAsyncPacketSending.java:70-159` | `asynchronous.packet-sending.enabled: false`. Không đổi nội dung hay thứ tự gói; chỉ hoãn `ctx.flush()` cho các gói gameplay không có listener kết thúc (bao gồm `ClientboundLevelChunkWithLightPacket`). |

---

## 2. Kiểm chứng quy ước giao thức Vanilla 1.21.11 (Protocol 774)

### 2.1 Tại sao `ClientboundLevelChunkPacketData` bắt buộc phải gửi đủ `sections.length` section?

Đối chiếu trực tiếp bytecode của `LevelChunkSection.write`, `FriendlyByteBuf.writeFixedSizeLongArray` và hàm giải mã phía client `LevelChunk.replaceWithPacketData`:

1. **Không có bitmask chỉ số Y cho block section:** Từ Minecraft 1.18+ đến `1.21.11` (protocol `774`), Mojang đã bỏ hoàn toàn trường `availableSections` bitmask khỏi `ClientboundLevelChunkPacketData`. Hàm `LevelChunk.replaceWithPacketData` đọc tuần tự không điều kiện qua toàn bộ mảng `this.sections` theo chiều cao của dimension (Overworld `-64..319` = `24` section từ chỉ số `0` đến `23`):
   ```java
   this.clearAllBlockEntities();
   for (LevelChunkSection section : this.sections) {
       section.read(buffer);
   }
   ```
2. **Định dạng dây (wire format) tối giản của section rỗng trong 1.21.11:** Trong `1.21.11`, `PalettedContainer$Data.write` gọi `FriendlyByteBuf.writeFixedSizeLongArray(long[])` — hàm này **không ghi `VarInt` độ dài mảng** mà chỉ ghi đúng `array.length * 8` byte (`0` byte cho `ZeroBitStorage.RAW`). Do đó một section không khí rỗng đơn biome (`SingleValuePalette(AIR)` + `SingleValuePalette(biome0)`) chỉ tốn đúng **6 byte** trên đường truyền:
   - `nonEmptyBlockCount`: `2` byte (`short = 0`)
   - `states`: `1` byte (`bitsPerEntry = 0`) + `1` byte (`VarInt(0)` cho `Blocks.AIR`) + `0` byte (`long[0]`) = `2` byte
   - `biomes`: `1` byte (`bitsPerEntry = 0`) + `1` byte (`VarInt(biomeId < 128)`) + `0` byte (`long[0]`) = `2` byte
3. **Bằng chứng thực nghiệm trong `ChunkSnapshotBench.runProtocolVerification`:**
   - Trên chunk Overworld 24 section (`sections[0..7]` địa hình, `sections[8..22]` gồm **15 section không khí rỗng**, `sections[23]` có khối đánh dấu `SEA_LANTERN` tại `(5, 306, 7)`):
     - Luồng chuẩn 24 section dài **`16.671` B** (tổng gói kèm heightmap + NBT + ánh sáng dài **`63.460` B**), giải mã qua `replaceWithPacketData` còn dư **`0` B**, bảo toàn chính xác `SEA_LANTERN` tại `Y = 306` và không khí ở `Y = 64..303`.
     - Khi thử loại bỏ 15 section rỗng khỏi stream (chỉ ghi 9 section có block), stream còn `16.581` B — chỉ tiết kiệm **`90` B (`0,14%` tổng gói)** nhưng gây ra **2 lỗi nghiêm trọng tức thì** ở client Vanilla:
       1. **Trượt trục Y −240 block:** Section `23` (`Y = 304..319`) bị `replaceWithPacketData` đọc nhầm vào `client.sections[8]` (`Y = 64..79`), làm khối `SEA_LANTERN` từ `Y = 306` rơi xuống `Y = 66`.
       2. **Vỡ bộ giải mã / ngắt kết nối:** Ngay ở vòng lặp kế tiếp (`client.sections[9]`), `FriendlyByteBuf.readShort()` ném `IndexOutOfBoundsException: readerIndex(16581) + length(2) exceeds writerIndex(16581)`.
   - Ngược lại, `ClientboundLightUpdatePacketData` đã có sẵn 4 mặt nạ `BitSet` (`skyYMask`, `blockYMask`, `emptySkyYMask`, `emptyBlockYMask`) cho `26` light section (`minSection - 1` đến `maxSection + 1`), nên các tầng ánh sáng rỗng tự nhiên không gửi mảng `2.048` B.

### 2.2 Phát hiện phụ về thứ tự khóa NBT khi `CompoundTag.copy()` chạy ở nhánh `deferSections = true`

Trong `BlockEntityInfo.create(blockEntity, true)`, lệnh `updateTag.copy()` tạo `new Object2ObjectOpenHashMap(this.tags.size(), 0.8f)` (ví dụ `2` khóa → bảng băm `4` bucket), trong khi `new CompoundTag()` gốc dùng `new Object2ObjectOpenHashMap(8, 0.8f)` (`16` bucket). Khi `CompoundTag` có từ `2` khóa cấp cao trở lên, phép băm lại đổi thứ tự duyệt khóa khi tuần tự hóa ra wire:
- Stream 24 section: khớp byte-for-byte `100%` (`eager_and_deferred_exact_section_stream_parity = true`).
- Tổng số byte toàn gói: khớp tuyệt đối `63.460 == 63.460` B (`eager_and_deferred_exact_wire_length_parity = true`).
- Giải mã ngược qua `ClientboundLevelChunkWithLightPacket.STREAM_CODEC.decode`: khớp ngữ nghĩa `100%` (`CompoundTag.equals == true` cho mọi BlockEntity, heightmap và light BitSet).

---

## 3. Kết quả đo gốc (GitHub Actions Run `51854568181`)

### 3.1 Bảng 1 — Chi phí mã hóa vs sao chép theo từng loại Section (4 vòng ABBA xen kẽ × 5.000 lượt/nhánh sau làm nóng 15.000 lượt)

| Loại Section | Palette (`bpe`) | `long[]` (B) | Wire (B) | `write` mean / p50 (ns) | `write` Alloc (B) | `copy()` mean / p50 (ns) | `copy()` Alloc (B) | Tỷ lệ `copy / write` (ns) | Tỷ lệ `copyAlloc / wire` |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `empty_air` (4096 AIR, 1 biome) | `SingleValuePalette` (`0b`) | 0 | **6** | 270,97 / 250,29 | 0,0 | 560,52 / 103,45 | **416,0** | 2,07× | **69,33×** |
| `uniform_stone` (4096 STONE, 1 biome) | `SingleValuePalette` (`0b`) | 0 | **6** | 313,66 / 305,03 | 0,0 | 127,68 / 128,89 | **416,0** | 0,41× | **69,33×** |
| `uniform_deepslate_4biomes` (1 block, 4 biome) | `SingleValuePalette` (`0b`) | 0 | **28** | 645,81 / 612,87 | 0,0 | 215,89 / 203,42 | **576,0** | 0,33× | **20,57×** |
| `terrain_2states_4bit_linear` (2 block) | `LinearPalette` (`4b`) | 2.048 | **2.056** | 444,62 / 412,25 | 0,0 | 814,25 / 389,73 | **2.656,0** | 1,83× | 1,29× |
| `terrain_8states_4bit_linear` (`compact=false`) | `LinearPalette` (`4b`) | 2.048 | **2.062** | 411,35 / 407,26 | 0,42 | 602,00 / 772,85 | **2.656,0** | 1,46× | 1,29× |
| `terrain_8states_4bit_hash` (`compact=true`*) | `LinearPalette`* (`4b`) | 2.048 | **2.062** | 404,30 / 397,72 | 0,0 | 817,91 / 816,89 | **2.656,0** | 2,02× | 1,29× |
| `terrain_40states_6bit_hash` (40 block, 4 biome) | `HashMapPalette` (`6b`) | 3.280 | **3.346** | 854,21 / 797,51 | 0,0 | 783,96 / 484,68 | **5.040,0** | 0,92× | 1,51× |
| `terrain_200states_8bit_hash` (200 block, 4 biome) | `HashMapPalette` (`8b`) | 4.096 | **4.396** | **2.387,29** / 2.380,95 | 0,0 | **746,72** / 747,14 | **8.736,0** | **0,31×** | 1,99× |
| `terrain_300states_15bit_global` (300 block, 4 biome) | `GlobalPalette` (`15b`) | 8.192 | **8.217** | 1.197,43 / 1.196,73 | 0,0 | 758,45 / 757,46 | **8.856,0** | 0,63× | 1,08× |

*\*Ghi chú:* Như đã nêu ở Mục 1, `terrain_8states_4bit_hash` vẫn mang `LinearPalette` vì `onResize(1, ...)` từ `SingleValuePalette` rơi vào `case 1, 2 -> FOUR_BITS_LINEAR` trong `Strategy.java.patch`.

### 3.2 Bảng 2 — Phép đo ABBA gói Chunk Overworld 24-Section (`A = Eager` vs `B = Deferred Snapshot`)

Tách riêng luồng Tick (`createPacket`) và luồng Netty Encoder độc lập (`STREAM_CODEC.encode`), 4 vòng ABBA xen kẽ:

| Kịch bản Chunk (24 section) | Rỗng / Đặc | BE (Overflow) | Wire 24-Sec / Tổng (B) | A Tick (ns) | B Tick (ns) | Δ Tick | A Encoder (ns) | B Encoder (ns) | A Tổng CPU (ns) | B Tổng CPU (ns) | A Tổng Alloc (B) | B Tổng Alloc (B) | Δ Tổng Alloc |
| --- | :---: | :---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `void_24_empty` | 24 / 0 | 0 (0) | 144 / 1.056 | 5.169 | 4.565 | **−11,68%** | 3.279 | 5.438 | 8.448 | 10.003 | 2.728 | **12.824** | **+370,09%** |
| `superflat_1solid_23empty` | 23 / 1 | 0 (0) | 2.196 / 52.324 | 10.804 | 8.225 | **−23,87%** | 7.368 | 11.907 | 18.172 | 20.132 | 54.839 | **67.182** | **+22,51%** |
| `overworld_8terrain_16empty` | 16 / 8 | 4 (0) | 14.494 / 61.274 | **21.723** | **10.345** | **−52,38%** | 11.579 | 28.864 | 33.302 | 39.210 | 64.302 | **93.856** | **+45,96%** |
| `duplicate_8identical_16empty` | 16 / 8 | 0 (0) | 16.592 / 70.837 | 17.941 | 10.864 | **−39,44%** | 6.854 | 20.501 | 24.795 | 31.365 | 74.035 | **102.051** | **+37,84%** |
| `nbt_heavy_32be` | 16 / 8 | 32 (0) | 14.494 / 66.416 | 16.935 | 16.792 | **−0,84%** | 23.296 | 37.315 | 40.231 | 54.107 | 72.367 | **115.775** | **+59,98%** |
| `nbt_overflow_760be` | 16 / 8 | 760 (10) | 14.494 / 200.299 | **30.676** | **145.846** | **+375,44%** | 410.607 | 436.247 | 441.283 | 582.094 | 283.431 | **742.711** | **+162,04%** |

#### Phân rã chi phí từng thành phần trên `overworld_8terrain_16empty` (`61.274` B wire):

| Thành phần | Wire (B) | Tỷ trọng Wire | Thời gian (ns/chunk) | Cấp phát Heap (B/chunk) | Nhận xét kỹ thuật |
| --- | ---: | ---: | ---: | ---: | --- |
| `copyHeightmaps` (3 heightmap client) | ~912 | 1,5% | 204,87 | 1.496,08 | Clone `long[37]` × 3 qua `Stream` + `Collectors.toMap`. |
| `section.copy()` × **16 section rỗng** | **96** | **0,16%** | 1.016,45 | **6.736,00** | Cấp phát **70,17×** số byte wire do tạo 16 `LevelChunkSection` + 16 `ShortList`/`Short2ShortOpenHashMap` + 32 `PalettedContainer` + 32 `Data`. |
| `section.copy()` × **8 section địa hình** | 14.398 | 23,50% | 2.138,38 | 20.560,00 | Clone `SimpleBitStorage` `long[]`, palette và 8 `ShortList` không dùng tới. |
| Tổng `section.copy()` × 24 section (nhánh B) | 14.494 | 23,65% | 2.820,76 | **27.280,00** | Sau đó Netty encoder vẫn phải cấp phát thêm `byte[14494]` (~16 KB) khi gọi `serializeSections`. |
| `serializeSections` trực tiếp 24 section (nhánh A) | 14.494 | 23,65% | 10.753,35 | **14.584,08** | Cấp phát đúng 1 mảng `byte[14494]` + wrapper `FriendlyByteBuf`, `0` đối tượng phụ mỗi section. |
| `LightUpdate` — không có ánh sáng (`0 sky, 0 block`) | 6 | — | 121,27 (+41,94 ghi) | 280,00 | Chỉ cấp phát 4 `BitSet` + 2 `ArrayList` rỗng. |
| `LightUpdate` — `18 sky, 0 block` | 36.922 | — | 3.733,51 (+914,61 ghi) | 38.104,00 | Clone `18 × byte[2048]` trên luồng tick. |
| `LightUpdate` — Overworld chuẩn (`18 sky, 4 block`) | **45.138** | **73,67%** | **4.381,12** (+1.097,14 ghi) | **46.512,00** | **Chiếm 73,7% byte chưa nén** và chạy đồng bộ trên luồng tick ở cả A lẫn B. |
| `LightUpdate` — tối đa (`26 sky, 24 block`) | 102.530 | — | 8.636,74 (+2.427,95 ghi) | 105.464,00 | Clone `50 × byte[2048]` trên luồng tick. |
| `BlockEntityInfo` — `4` BE (`copyTag=false` vs `true`) | 725 | 1,18% | 208,22 vs **732,81** (+1.906 ghi) | 216,0 vs **2.392,0** | `copyTag=true` tăng cấp phát NBT trên luồng tick **11,1×**. |
| `BlockEntityInfo` — `32` BE (`copyTag=false` vs `true`) | 5.827 | — | 1.921,40 vs **6.585,76** (+15.727 ghi) | 1.224,0 vs **18.632,0** | `copyTag=true` tăng cấp phát NBT **15,2×**, triệt tiêu lợi thế tick của nhánh B. |
| `BlockEntityInfo` — `128` BE (`copyTag=false` vs `true`) | 23.364 | — | 1.580,97 vs **17.612,27** (+64.694 ghi) | 4.680,0 vs **74.312,0** | `copyTag=true` chậm hơn **11,1×** và cấp phát gấp **15,9×** trên luồng tick. |

#### Chi phí Fanout khi nhiều người chơi cùng tải một chunk trong cùng một tick (`overworld_8terrain_16empty`):

| Số người nhận (`k`) | A Tick CPU cho cả `k` người (ns) | B Tick CPU cho cả `k` người (ns) | A Tổng Alloc cho `k` người (B) | B Tổng Alloc cho `k` người (B) |
| ---: | ---: | ---: | ---: | ---: |
| `1` người chơi | 17.794,49 | 12.381,41 | 64.153,13 | 93.737,13 |
| `4` người chơi | 79.169,92 | 38.332,02 | 256.612,53 | 374.948,53 |
| `10` người chơi | **187.579,16** | **92.969,72** | **640.438,80** | **936.278,80** |

### 3.3 Bảng 3 — Phép đo Live Server ABBA trên World tạm `/tmp` (Seed `20261226`, `UlyxSpigot-0.1.0.jar`, `-Xms1024m -Xmx1024m -XX:+UseG1GC`, `view-distance=5`, `simulation-distance=4`, nén mạng `256`, `8` TCP Bot thật)

- **Tổng kết toàn phiên chạy trực tiếp:** Tiền sinh `417` chunk Overworld trên 2 sân tách rời (Arena West `cx ∈ [-8..8], cz ∈ [-6..6]` và Arena East `cx ∈ [24..37], cz ∈ [-6..7]`, có gắn Sign 4 dòng, Chest, Campfire, Sea Lantern); mỗi cửa sổ đo `120` tick (kèm `45` tick xả sạch hàng đợi giữa hai cửa sổ), chia làm đoạn **Đi xuyên 5 biên chunk (`boundary_walk`, tick `0..49`)** và **Teleport xa 512 block + lệch chéo (`teleport_burst`, tick `50..119`)**.
- **Kiểm toán thứ tự gói trên pipeline Netty & TCP client:** Đã gửi **`24.136`** gói `ClientboundLevelChunkWithLightPacket` (`15.516` eager + `8.620` deferred), **`23.488`** gói `ClientboundForgetLevelChunkPacket`, kiểm tra **`2.680`** gói delta block/BE/light (`274.513` gói Play, **`1.067.519.512` B chưa nén → `149.070.205` B TCP nén zlib, tỷ lệ nén `0,14`**) với **`0` vi phạm thứ tự gói (`total_packet_order_violations = 0`)**.

| Cửa sổ | Cấu hình | Mean MSPT (ms) | p50 (ms) | p95 (ms) | p99 (ms) | Max (ms) | Tick >50ms | Đoạn Xuyên biên Mean / p95 (ms) | Đoạn Teleport Mean / p95 / p99 (ms) | Tick Alloc (MB) | GC (lần / ms) | Chunk Gửi / Unload (Def/Eag) | Vi phạm thứ tự |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `WARMUP_A` | Làm nóng A | 4,153 | 3,366 | 7,683 | 12,475 | 22,936 | 0 | 4,285 / 9,796 | 4,059 / 7,287 / 12,404 | 105,22 | 0 / 0 | 1076 / 1076 (0/1076) | 0 |
| `WARMUP_B` | Làm nóng B | 2,504 | 2,085 | 4,923 | 7,037 | 11,729 | 0 | 2,453 / 5,118 | 2,541 / 4,253 / 7,090 | 108,85 | 0 / 0 | 1076 / 1076 (1076/0) | 0 |
| **`A1`** | `chunks-sending: false` | **2,650** | 2,013 | 4,882 | 5,915 | 8,951 | 0 | 2,536 / 5,275 | 2,732 / 4,555 / 6,137 | **93,03** | 0 / 0 | 1076 / 1076 (0/1076) | 0 |
| **`B1`** | `chunks-sending: true` | **2,398** | 1,942 | 4,427 | 9,066 | 20,427 | 0 | 2,421 / 4,224 | 2,382 / 4,554 / 7,259 | **106,37** | 1 / 17 | 1076 / 1076 (1076/0) | 0 |
| **`B2`** | `chunks-sending: true` | **2,126** | 1,806 | 3,801 | 4,888 | 7,494 | 0 | 1,968 / 3,729 | 2,239 / 4,086 / 5,700 | **106,14** | 0 / 0 | 1076 / 1076 (1076/0) | 0 |
| **`A2`** | `chunks-sending: false` | **2,350** | 1,655 | 4,533 | 6,504 | 17,674 | 0 | 2,063 / 4,553 | 2,556 / 3,907 / 10,233 | **90,58** | 1 / 14 | 1076 / 1076 (0/1076) | 0 |
| **`A3`** | `chunks-sending: false` | **2,237** | 1,654 | 4,445 | 5,413 | 6,791 | 0 | 2,080 / 4,468 | 2,349 / 4,150 / 5,409 | **90,60** | 0 / 0 | 1076 / 1076 (0/1076) | 0 |
| **`B3`** | `chunks-sending: true` | **1,913** | 1,601 | 3,351 | 5,485 | 6,912 | 0 | 1,776 / 3,259 | 2,012 / 3,481 / 6,157 | **105,81** | 0 / 0 | 1076 / 1076 (1076/0) | 0 |
| **`B4`** | `chunks-sending: true` | **1,895** | 1,551 | 3,360 | 5,602 | 8,722 | 0 | 1,722 / 3,336 | 2,019 / 3,524 / 6,578 | **105,79** | 0 / 0 | 1076 / 1076 (1076/0) | 0 |
| **`A4`** | `chunks-sending: false` | **2,139** | 1,543 | 4,339 | 4,700 | 6,125 | 0 | 1,982 / 4,346 | 2,252 / 3,638 / 5,160 | **89,90** | 0 / 0 | 1076 / 1076 (0/1076) | 0 |
| **TB Nhánh A (`A1..A4`)** | Đối chứng (`false`) | **2,344** | 1,716 | **4,550** | **5,633** | 9,885 | **0** | **2,165** / 4,661 | **2,472** / 4,063 / 6,735 | **91,03** (`88,7 KB/chunk`) | 1 / 14 | 4304 / 4304 (0/4304) | **0** |
| **TB Nhánh B (`B1..B4`)** | Snapshot (`true`) | **2,083 (−11,1%)** | 1,725 | **3,735 (−17,9%)** | **6,260 (+11,1%)** | 10,889 | **0** | **1,972 (−8,9%)** / 3,637 | **2,163 (−12,5%)** / 3,911 / 6,424 | **106,03 (+16,5%)** (`103,3 KB/chunk`) | 1 / 17 | 4304 / 4304 (4304/0) | **0** |
| **`NB1`** | `chunk-send-budget: false` | 2,280 | 1,489 | 4,366 | 7,175 | 11,562 | 0 | 2,005 / 4,324 | 2,476 / 4,613 / 8,675 | 89,92 | 1 / 10 | 1076 / 1076 (0/1076) | 0 |
| **`BG1`** | `chunk-send-budget: 500µs` | 2,132 | 2,002 | 3,522 | 5,555 | 6,415 | 0 | 1,929 / 3,278 | 2,277 / 3,832 / 5,843 | 89,88 | 0 / 0 | 1076 / 1076 (0/1076) | 0 |
| **`BG2`** | `chunk-send-budget: 500µs` | 2,099 | 2,010 | 3,409 | 3,842 | 6,281 | 0 | 1,979 / 3,268 | 2,185 / 3,568 / 4,635 | 89,87 | 0 / 0 | 1076 / 1076 (0/1076) | 0 |
| **`NB2`** | `chunk-send-budget: false` | 2,222 | 1,456 | 4,109 | 5,880 | 18,097 | 0 | 1,885 / 3,971 | 2,462 / 4,771 / 9,769 | 89,94 | 1 / 17 | 1076 / 1076 (0/1076) | 0 |

### 3.4 Bảng 4 — Chi phí Paper Anti-Xray theo từng người chơi (In-Server ABBA trên Chunk Overworld 24-Section có 4 chunk láng giềng đã nạp)

| Chế độ Anti-Xray & Quyền người chơi | `shouldModify` | Deferred | Wire 24-Sec (B) | Wire Tổng Gói (B) | Tạo gói + `obfuscate` (ns) | Netty `encode` (ns) | Tổng CPU (ns) | Tổng Alloc (B) |
| --- | :---: | :---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `no_op_eager` (Tắt Anti-Xray, Eager) | `false` | `false` | 16.644 | 46.524 | 29.042,57 | 12.151,97 | **41.194,54** | 85.296,00 |
| `no_op_deferred` (Tắt Anti-Xray, Deferred) | `false` | `true` | 16.644 | 46.524 | **11.658,30** | 32.667,76 | **44.326,06** | 113.272,00 |
| `antixray_hide_mode1_bypass_player` (`EngineMode.HIDE`, có quyền bypass) | `false` | `false` | **20.084** (+20,7%) | 49.964 | 31.612,19 | 9.687,18 | **41.299,37** | 87.722,00 |
| `antixray_hide_mode1_obfuscated_player` (`EngineMode.HIDE`, người chơi thường) | `true` | `false` | **20.084** (+20,7%) | 49.964 | **526.326,75** (`18,1×`) | 9.067,19 | **535.393,93** | 88.350,88 |
| `antixray_obfuscate_mode2_bypass_player` (`EngineMode.OBFUSCATE`, có quyền bypass) | `false` | `false` | **26.808** (+61,1%) | 56.688 | 39.056,59 | 8.973,08 | **48.029,67** | 94.376,00 |
| `antixray_obfuscate_mode2_obfuscated_player` (`EngineMode.OBFUSCATE`, người chơi thường) | `true` | `false` | **26.808** (+61,1%) | 56.688 | **577.886,75** (`19,9×`) | 9.479,98 | **587.366,74** | 95.048,00 |

---

## 4. Giả thuyết điểm nghẽn và Phương án sửa nhỏ nhất (Đề xuất cho đợt sau S22)

Dữ liệu ABBA chỉ ra `asynchronous.chunks-sending.enabled: true` hiện tại **có giảm thời gian luồng tick khi gửi địa hình chuẩn** (`−52,38%` ở micro-bench `overworld_8terrain_16empty`; `−11,1%` mean MSPT và `−17,9%` p95 MSPT ở live server), **nhưng đánh đổi bằng áp lực cấp phát bộ nhớ lớn và suy thoái nặng khi nhiều BlockEntity**:

### Điểm nghẽn #1 — Cấp phát rác `LevelChunkSection.copy()` cho section rỗng & đồng nhất (`+16,5%` đến `+46%` RAM)
- **Bằng chứng số đo:** Trong một chunk Overworld tiêu chuẩn, `16/24` section là không khí rỗng chỉ mã hóa thành **`96` B** trên wire (`6` B/section), nhưng `16 × section.copy()` cấp phát **`6.736` B** (`70,17×` kích thước wire). Ngay cả trên 8 section địa hình, `new LevelChunkSection(LevelChunkSection)` luôn khởi tạo `new ca.spottedleaf.moonrise.common.list.ShortList()` → `new Short2ShortOpenHashMap()` (`tickingBlocks`) dù bản chụp mạng chỉ dùng để gọi `write()` rồi bỏ (`this.sectionSnapshots = null`). Trên live server, mỗi cửa sổ `1.076` chunk của nhánh B cấp phát nhiều hơn nhánh A **`+15,0 MB` ngay trên luồng tick** (`106,03 MB` vs `91,03 MB`), kéo p99 của `B1` lên `9,066 ms` khi chạm ngưỡng Young GC.
- **Phương án sửa nhỏ nhất (chỉ thực hiện sau khi S22 hoàn tất trên `ClientboundLevelChunkPacketData.java.patch`):**
  - Thay mảng `LevelChunkSection[] sectionSnapshots` bằng mảng snapshot nhẹ `SectionSnapshot[sections.length]` vẫn giữ đủ `24` phần tử đúng chỉ số section Vanilla:
    1. **Nhánh 0-bit (`SingleValuePalette` cho cả `states` và `biomes`):** Không gọi `section.copy()` và không tạo `PalettedContainer`/`ShortList`; chỉ chụp `nonEmptyBlockCount` (`short`), `BlockState` đơn nhất và `Holder<Biome>` đơn nhất (với trường hợp phổ biến nhất `hasOnlyAir()` + biome đơn có thể ghi thẳng `6` byte vào stream khi encode mà tốn `0` byte cấp phát phụ mỗi section).
    2. **Nhánh có dữ liệu (`bitsPerEntry > 0`):** Chỉ gọi `section.getStates().data.copy()` và `biomes.data.copy()` kèm `short nonEmptyBlockCount`, **bỏ hoàn toàn việc cấp phát `LevelChunkSection` và `Moonrise ShortList` (`Short2ShortOpenHashMap`)**.

### Điểm nghẽn #2 — Sao chép kép `CompoundTag.copy()` trên luồng tick khi nhiều BlockEntity (`+375,44%` thời gian tick ở 760 BE)
- **Bằng chứng số đo:** Ở `32` BE, `updateTag.copy()` tốn `6.585 ns` và `18.632 B` (so với `1.921 ns` và `1.224 B` ở nhánh A), xóa sạch lợi thế luồng tick (`Δ Tick = −0,84%`). Ở `760` BE, nhánh B tốn **`145.846 ns` vs `30.676 ns` (`+375,44%` chậm hơn trên luồng tick)** và cấp phát `523 KB/chunk` trên luồng tick.
- **Nguyên nhân gốc:** Chuẩn Vanilla `BlockEntity.getUpdateTag(HolderLookup.Provider)` vốn đã tạo mới một `CompoundTag` riêng cho lần gọi đó; `sanitizeSentNbt(updateTag)` sửa trên bản mới đó, rồi nhánh `deferSections = true` lại gọi thêm `updateTag.copy()` lần thứ hai (đồng thời băm lại bảng `Object2ObjectOpenHashMap`).
- **Phương án sửa nhỏ nhất (phối hợp sau S22):** Kiểm toán cùng bản vá chống lộ dữ liệu BlockEntity của S22: nếu `getUpdateTag` + bước lọc của S22 đã sản sinh `CompoundTag` tách rời hoàn toàn khỏi trạng thái sống của `BlockEntity`, bỏ lần `updateTag.copy()` thứ hai (hoặc chỉ copy phòng vệ khi phát hiện tham chiếu chia sẻ; đồng thời chỉ bật nhánh deferred cho chunk có `blockEntities.size() <= ngưỡng nhỏ`, ví dụ `<= 16`, còn chunk dày đặc container/sign tự động dùng đường eager `serializeSections` vốn nhanh hơn cả trên tick lẫn tổng CPU).

### Điểm nghẽn #3 — Ánh sáng (`73,7%` byte gói) & Fanout nhiều người chơi cùng tải một chunk
- **Bằng chứng số đo:** `ClientboundLightUpdatePacketData` chiếm `45.138 / 61.274 B` (`73,67%`) và `46.512 B` cấp phát trên luồng tick ở cả hai nhánh A/B. Khi `10` người chơi đi vào cùng một chunk trong một tick, server tạo `10` gói riêng biệt (`936 KB` ở nhánh B, `640 KB` ở nhánh A).
- **Phương án sửa nhỏ nhất:** Chưa đụng vào `ClientboundLightUpdatePacketData` khi chưa đo thực tế mật độ gom nhóm 75–100 người chơi trên KingHost. Nếu phép đo KingHost cho thấy nhiều người chơi nhận cùng một chunk trong cùng một lượt `RegionizedPlayerChunkLoader.tick()`, có thể chia sẻ tạm thời cùng một instance `ClientboundLevelChunkWithLightPacket` bất biến trong phạm vi một lượt tick cho các kết nối thỏa `modify == false && controller == NO_OPERATION_INSTANCE` (sau khi đã encode hoặc dùng `encodeSectionSnapshots()` thread-safe sẵn có).

### Điểm nghẽn #4 — Tương tác Anti-Xray & `chunk-send-budget`
- **Anti-Xray:** `obfuscate()` tốn `526–578 µs/chunk` (`18–20×` gói thường) và phụ thuộc chặt vào `ChunkPacketInfo` điền lúc `serializeSections` cộng cờ `packet.setReady(true)` từ `executor` của Paper. Quyết định hiện tại của `UlyxAsyncChunkSend` (trả hoàn toàn về đường Paper khi `controller != NO_OPERATION_INSTANCE`) là **đúng và an toàn**, cần giữ nguyên cho `modify == true`. Lưu ý nhỏ: `ClientboundLevelChunkWithLightPacket.withDeferredSections` dòng `74–76` hiện truyền cứng `modifyBlocks = true` nếu `controller != NO_OPERATION_INSTANCE`; nếu về sau mở đường deferred cho người chơi có quyền `paper.antixray.bypass` (`modify == false`), không được đi qua nhánh ép `modifyBlocks = true` đó kẻo mất quyền bypass.
- **`performance.chunk-send-budget`:** Dữ liệu live ABBA (`NB1/BG1/BG2/NB2`) xác nhận ngân sách mềm `500 µs` hạ mượt p95 (`4,238 → 3,466 ms`, `−18,2%`) và p99 (`6,528 → 4,699 ms`, `−28,0%`) khi 8 người chơi đồng loạt teleport mà không phát sinh thêm cấp phát bộ nhớ và vẫn xả hết `1.076` chunk trong cửa sổ. Tuy nhiên với `view-distance` lớn hoặc nhiều người đăng nhập cùng lúc, ngân sách quá thấp có thể kéo dài thời gian hiện chunk xa, nên giữ mặc định `false` để chủ máy chủ bật theo tải thực.

---

## 5. Các bài Test hồi quy bắt buộc phải bổ sung trước khi sửa mã

Khi triển khai phương án sửa nhỏ nhất ở Mục 4 (sau đợt S22), bắt buộc bổ sung các test hồi quy tự động sau vào `tools-sv/ChunkRegression.java` (chạy trong `test.py` trên mỗi lượt CI):

1. **Test bảo toàn số lượng section và tọa độ Y qua `LevelChunk.replaceWithPacketData`:**
   - Kiểm tra đầy đủ chiều cao Overworld (`24` section, `Y = -64..319`), Nether (`8` section, `Y = 0..127`), End (`16` section, `Y = 0..255`) và chiều cao tùy chỉnh datapack: chunk có chuỗi section rỗng xen giữa các tầng có block ở đáy, giữa và đỉnh (`Y = 306`).
   - Khẳng định `readableBytes() == 0` sau khi đọc và mọi block nằm đúng tọa độ Y tuyệt đối (chứng minh tối ưu cho section rỗng không bao giờ làm lệch chỉ số section phía client).
2. **Test phân biệt section rỗng (`AIR`, `nonEmptyBlockCount = 0`) với section đặc đồng nhất 0-bit (`4096 × STONE/DEEPSLATE`, `nonEmptyBlockCount = 4096`) và đa biome (`0-bit states + 2-bit biomes`):**
   - Khẳng định đường tắt 0-bit bảo toàn chính xác `nonEmptyBlockCount` (`0` vs `4096`) và bảng biome 4×4×4 sau khi client `LevelChunkSection.read(buf)` giải mã (nếu ghi sai `nonEmptyBlockCount = 0` cho section đá đặc, client Vanilla sẽ bỏ render và tính sai occlusion/lighting).
3. **Test toàn vẹn ánh sáng 26 tầng (`ClientboundLightUpdatePacketData`):**
   - Kiểm tra đầy đủ 4 mặt nạ `skyYMask`, `emptySkyYMask`, `blockYMask`, `emptyBlockYMask` trên `sections.length + 2` tầng (gồm cả tầng rìa dưới `Y = -80..-65` và rìa trên `Y = 320..335`), bao gồm tầng `DataLayer == null`, tầng `DataLayer.isEmpty() == true` và tầng có nibble ánh sáng `0..15`; đột biến `DataLayer` sống sau khi tạo gói không được làm đổi dữ liệu gửi client.
4. **Test đột biến đồng thời NBT đa khóa lồng nhau + tràn ngưỡng `Paper.excessiveTELimit` (`>750` BE):**
   - Mở rộng `ChunkRegression` với `CompoundTag` nhiều khóa lồng `CompoundTag`/`ListTag` (tương thích với bộ lọc chống lộ BE của S22), đột biến tag sống ngay sau khi tạo gói trên luồng tick rồi mã hóa trên virtual thread/Netty thread, khẳng định ngữ nghĩa `CompoundTag.equals` và các gói tràn `extraPackets` (`ClientboundBlockEntityDataPacket`) không bị ảnh hưởng.
5. **Test Anti-Xray song song hai người chơi khác quyền trên cùng chunk:**
   - Cùng một chunk chứa quặng ẩn gửi trong cùng một tick cho Player A (`shouldModify = true`) và Player B (`shouldModify = false`, bypass): gói của A giữ `isReady() == false` cho tới khi `obfuscate()` hoàn tất và quặng bị che thật sự trong buffer; gói của B sẵn sàng ngay và giữ nguyên quặng thật; hai buffer độc lập tuyệt đối.
6. **Test thứ tự gói khi unload / teleport / listener tái nhập:**
   - Khẳng định bất biến `LOAD → [0..N DELTA] → UNLOAD` cho từng tọa độ `(cx, cz)` khi người chơi di chuyển xuyên biên chunk liên tục và khi listener `PlayerChunkUnloadEvent` gọi `player.teleport(...)` đổi vùng nhìn ngay giữa vòng cập nhật.

---

## 6. Điều kiện để xóa cờ thực nghiệm và chính sách mặc định

1. **Chính sách mặc định hiện tại:**
   - **Giữ nguyên `asynchronous.chunks-sending.enabled: false` và `performance.chunk-send-budget.enabled: false`** trong `paper-server/src/main/resources/configurations/ulyxspigot.yml` (và bản gương `fork/`). Không áp bất kỳ cấu hình benchmark nào vào mặc định phát hành.
2. **5 điều kiện nghiệm thu bắt buộc trước khi bật mặc định và tiến tới xóa cờ thực nghiệm `asynchronous.chunks-sending.enabled`:**
   - **ĐK 1 (Xóa chi phí cấp phát thừa & suy thoái BE):** Bản sửa `SectionSnapshot` nhẹ + ngưỡng/tối ưu BE sau S22 đưa chênh lệch tổng cấp phát bộ nhớ của nhánh B so với nhánh A trên `ChunkSnapshotBench` từ `+45,96%` xuống **`<= +5%`**, và chunk dày đặc BE (`32..760` BE) không còn chậm hơn nhánh A trên luồng tick.
   - **ĐK 2 (Độ phủ hồi quy 100%):** Toàn bộ 6 nhóm test hồi quy ở Mục 5 + `ChunkRegression` + 11 bộ test trong `test.py` + `test_transfers.py` vượt qua 100% trên CI.
   - **ĐK 3 (Xác nhận ABBA trên phần cứng mục tiêu KingHost):** Lặp lại phép đo ABBA 8 pha với 75–100 client thực + bộ plugin thực trên world tạm KingHost (tuân thủ quy trình không backup/xóa sạch world tạm của Prompt 3): cả **mean MSPT, p95 và p99** đều không thoái lui, tổng thời gian GC không tăng quá `5%`, `0` tick `>50 ms` phát sinh thêm, và client Vanilla `1.21.11` hiển thị đúng địa hình/ánh sáng/sign/chest khi đi bộ lẫn teleport xa.
   - **ĐK 4 (Tương thích hệ sinh thái plugin & Anti-Xray):** Kiểm chứng chạy chung không xung đột với Paper Anti-Xray (`HIDE` & `OBFUSCATE`) và các plugin can thiệp packet phổ biến (PacketEvents, GrimAC, ViaVersion).
   - **ĐK 5 (Chu kỳ ổn định thực tế):** Sau khi thỏa ĐK 1–4, chuyển cờ sang mặc định `true` (vẫn giữ khóa tắt khẩn cấp trong ít nhất 2 mốc commit phát hành được vận hành thực tế không phát sinh lỗi mất đồng bộ chunk/light/NBT), sau đó mới deprecate và tiến tới xóa cờ thực nghiệm như các khóa retired trong `UlyxConfig`.
