# Báo cáo Kỹ thuật S21: Tối ưu Engine Anti-Xray của Paper, Benchmark ABBA, Equivalence Regression & Runtime TCP Wire Probe

- **Vai trò:** `S21` (`AntiXray-Engine` trong đội 27 vai trò)
- **Nhánh làm việc:** `agent/ax-optimize` (`VERSION` giữ nguyên `0.1.0`, nền tảng Minecraft Java `1.21.11`, Paper `#133`)
- **Commit mã nguồn đã đo:** `e832fec9da5c8526f8e3e388b289204e81624de0` (và `9857f04` cho lượt `CI` song song)
- **GitHub Actions Runs (Xanh 100%):**
  - `CI` (`ci.yml` — `workflow_dispatch` trên `agent/ax-optimize`): Run [`51855204275`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51855204275) — **SUCCESS** (`build.py` + `ApiCheck` + `Verify` + 12 bài regression trong `test.py` bao gồm `AntiXrayEquivalenceRegression`).
  - `Anti-Xray Check` (`antixray-check.yml` — `push` trên `agent/ax-optimize`): Run [`51855951053`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51855951053) — **SUCCESS** (`build.py` + `test.py` + `AntiXrayBench` ABBA + server thật trong thư mục tạm + `LocalBotClient` kiểm chứng wire packet qua TCP `127.0.0.1`).
- **Kết luận nghiệm thu:** **ĐẠT (PASS 100%)** — Tốc độ `modifyBlocks` tăng **3.56x–5.10x** ở `EngineMode.HIDE` có quặng (**76.52x** trên section đặc không có quặng), **1.77x–2.26x** ở `EngineMode.OBFUSCATE`, **1.89x–2.30x** ở `EngineMode.OBFUSCATE_LAYER`; giảm **53.6%–58.1%** cấp phát bộ nhớ trên mỗi chunk và giảm **84.6%–96.6%** cấp phát bộ nhớ trong `updateNearbyBlocks`, trong khi giữ kết quả mảng `byte[]` gói chunk và thứ tự/số lần gọi RNG **giống hệt từng bit (100% bit-for-bit identical)** với bản gốc Paper `#133` (`work/latest.jar`).

---

## 1. Phân tích Điểm nghẽn Thực tế của Engine Gốc Paper (`work/latest.jar`)

Đọc toàn bộ 6 tệp trong `paper-server/src/main/java/io/papermc/paper/antixray/` chỉ ra 5 điểm nghẽn chính trên đường nóng gửi chunk (`obfuscate` / `obfuscateLayer`) và đào block (`updateNearbyBlocks`):

1. **Mảng 2 chiều phân mảnh `boolean[16][16]` (`CURRENT`, `NEXT`, `NEXT_NEXT`) & phân nhánh dày đặc theo từng block (`4096` block/section):**
   - Trong Java, mỗi `boolean[16][16]` gồm 17 đối tượng mảng rời rạc trên heap. Mỗi block không đặc (`!solid[bits]`) thực hiện tới 5 phép ghi `next[z ± 1][x ± 1] = true` (tổng cộng ~10 lần dereference con trỏ + kiểm tra biên mảng trên một block), kèm chuỗi lệnh rẽ nhánh khó dự đoán theo mật độ hang động/quặng.
2. **Đọc/ghi Big-Endian `long` từng byte trong `BitStorageReader` và `BitStorageWriter`:**
   - `BitStorageReader.init()` ghép 1 `long` từ `byte[] buffer` bằng 8 lần đọc mảng byte + 7 phép dịch bit + 7 phép OR; `BitStorageWriter.flush()` tách 1 `long` bằng 8 phép dịch bit + 8 lần ghi byte.
   - `BitStorageWriter.skip()` chỉ nhảy từng block một (`bitInLongIndex += bits`), buộc phải đọc cả các `long` trung gian không hề bị sửa đổi khi cả hàng/lớp không có block cần ẩn.
3. **Tra cứu bảng trạng thái tách đôi (`solidGlobal` + `obfuscateGlobal`) & quét palette hai lần:**
   - Hai mảng `boolean[Block.BLOCK_STATE_REGISTRY.size()]` (~28 KB × 2 = ~56 KB) vượt kích thước L1d cache thông thường (32–48 KB), khiến mỗi block phải đọc hai bảng riêng biệt và `readPalette` phải quét `Palette<BlockState>` hai lần mỗi section.
   - Ở `EngineMode.HIDE` (chế độ mặc định của Paper), các section đặc gồm `stone`/`deepslate`/`andesite`/`dirt`/`gravel` nhưng không chứa quặng trong palette vẫn bị quét đủ `4096` block.
4. **Cấp phát đối tượng trên mỗi chunk trong `obfuscate` & megamorphic `LayeredIntSupplier`:**
   - Mỗi lần gọi `obfuscate(ChunkPacketInfoAntiXray)` thực hiện 6 lần tra cứu `ThreadLocal.get()` riêng lẻ, cấp phát mới `new BitStorageReader()`, `new BitStorageWriter()`, `new LevelChunkSection[4]`, và ở mode 2/3 cấp phát thêm đối tượng ẩn danh `new LayeredIntSupplier() { ... }` kèm lời gọi `invokeinterface` trong vòng lặp trong cùng (ngăn JIT giữ trạng thái xorshift `state` trong thanh ghi CPU).
5. **Cấp phát 24 đối tượng `BlockPos` và 24 lần tra cứu chunk hash map trong `updateNearbyBlocks`:**
   - Khi `updateRadius = 2` (mặc định), mỗi lần người chơi chạm búa (`onPlayerLeftClickBlock`) hoặc phá một block đặc (`onBlockChange`), Paper cấp phát cứng **24 đối tượng `BlockPos`** (`blockPos.west()`, `temp.west()`, ...) và gọi `level.getBlockStateIfLoaded` → `chunkSource.getChunkAtIfLoadedImmediately` **24 lần**, dù tuyệt đại đa số các block đá bị đào không có quặng ẩn xung quanh và cả 24 toạ độ thường nằm trong cùng một `LevelChunk`.

---

## 2. Thiết kế Tối ưu & Chứng minh Bảo toàn Tuyệt đối Từng Bit + RNG

Các tệp được sửa và đưa vào `tools-sv/sources.txt`:
- `paper-server/src/main/java/io/papermc/paper/antixray/BitStorageReader.java`
- `paper-server/src/main/java/io/papermc/paper/antixray/BitStorageWriter.java`
- `paper-server/src/main/java/io/papermc/paper/antixray/ChunkPacketBlockControllerAntiXray.java`

### 2.1. Chi tiết các tối ưu hoá

1. **`VarHandle` Big-Endian 64-bit (`LONG_BE`) & `skip(int count)` nhảy đa mục + `readRowFlags` theo hàng 16 block:**
   - `BitStorageReader` và `BitStorageWriter` dùng `MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.BIG_ENDIAN)` (biên dịch C2 thành lệnh `movbe` / `bswap` đơn lẻ, bảo toàn chính xác thứ tự byte Big-Endian và điều kiện biên `longInBufferIndex <= buffer.length - 8`).
   - `BitStorageWriter.skip(int count)` tính chính xác số mục trên mỗi `long` (`valuesPerLong = 64 / bits`, xử lý đúng cả các cấu hình có bit đệm cuối `long` như `bits = 5, 6, 7, 15`), nhảy qua toàn bộ các `long` không bẩn mà không cần đọc từ bộ nhớ.
   - `BitStorageReader.readRowFlags(byte[] flags)` có đường chuyên biệt không rẽ nhánh biên cho `bits == 4` (16 block × 4 bit = đúng 1 từ 64-bit `long` cho mỗi hàng `z`).
2. **Gộp cờ trạng thái vào một bảng `byte[] flagsGlobal` duy nhất (~28 KB, nằm gọn trong L1d cache):**
   - Bit `0` (`FLAG_TRANSPARENT = 1`): `!solid`
   - Bit `1` (`FLAG_NON_OBFUSCATE = 2`): `!obfuscate`
   - `readPaletteFlags` chỉ quét `Palette` **1 lần/section** và đồng thời tính tích luỹ không rẽ nhánh `combinedAnd &= f` để biết chính xác section có chứa bất kỳ block nào cần obfuscate hay không (`ctx.paletteHasObfuscatable`).
3. **Đại số Bitmask 16-bit theo từng hàng (`int[16]` thay cho `boolean[16][16]`):**
   - Mỗi mặt phẳng `16×16` (`current`, `next`, `nextNext`) được biểu diễn bằng `int[16]` (64 byte = đúng **1 dòng cache L1** thay vì 17 mảng rời rạc).
   - Với mặt nạ trong suốt `tMask` và không ẩn `nMask` của hàng `z` ở lớp `y + 1`, phép lan truyền 4 hướng ngang sang `next` rút gọn thành hằng số 5 phép toán thanh ghi:
     `next[z] |= nMask | (tMask >>> 1) | ((tMask << 1) & 0xFFFF);` kèm `next[z - 1] |= tMask` và `next[z + 1] |= tMask`.
   - Mặt nạ ứng viên cần ghi đè của hàng `z` ở lớp `y` là `int writeMask = (~(tMask | current[z])) & 0xFFFF;`. Khi `writeMask == 0` (trường hợp phổ biến tuyệt đối trong `EngineMode.HIDE`), toàn bộ 16 block được bỏ qua bằng `writer.skip(16)` mà không cần kiểm tra chunk lân cận hay gọi RNG.
4. **Đường tắt cho section không có block cần ẩn (`!ctx.paletteHasObfuscatable`) & section kề `hasOnlyAir()`:**
   - Khi palette của section `S` không chứa block nào cần ẩn, không một bit nào của `S` có thể bị ghi đè. Engine bỏ qua toàn bộ 3.840–4.096 block của `S` (chỉ đọc đúng 256 block lớp `y = 15` ở offset mục `3840` nếu và chỉ nếu section `S + 1` phía trên cần obfuscate), đồng thời **vẫn tiến trạng thái xorshift `nextLayer()` đúng 15 hoặc 16 bước** y hệt Paper gốc.
   - Khi section lân cận (dưới, trên, hoặc 4 hướng ngang) có `hasOnlyAir() == true`, engine chuẩn hoá ngay về `EMPTY_SECTION`, loại bỏ hàng trăm lượt tra cứu `PalettedContainer` thừa ở biên chunk/section.
5. **Hợp nhất `ObfuscateContext` (1 `ThreadLocal` duy nhất) & Inline Register Xorshift RNG:**
   - Gom `BitStorageReader`, `BitStorageWriter`, `paletteFlags`, `current`, `next`, `nextNext`, `presetBlockStateBits` vào một `static final ThreadLocal<ObfuscateContext> CONTEXT` duy nhất → **0 byte cấp phát bên trong `obfuscate(...)`**.
   - Giữ nguyên công thức khởi tạo seed (`ThreadLocalRandom.current().nextInt()` khác 0, thực hiện trước cả nhánh thoát sớm `maxChunkSectionIndex < 0`) và công thức xorshift 32-bit + Lemire fast-range `(int) ((Integer.toUnsignedLong(rngState) * numberOfBlocks) >>> 32)` ngay trong thanh ghi cục bộ. Khi `writeMask != 0`, các bit `1` được duyệt theo `Integer.numberOfTrailingZeros(writeMask)` (`x = 0 → 15`) và `z = 0 → 15`, đảm bảo **thứ tự và số lần gọi RNG trùng khớp 100%** với Paper gốc. Cung cấp thêm overload `obfuscate(ChunkPacketInfoAntiXray, IntSupplier)` và `obfuscateWithSeed(ChunkPacketInfoAntiXray, IntSupplier)` cho kiểm thử tất định.
6. **Tối ưu `updateNearbyBlocks` không cấp phát `BlockPos` thừa & dùng lại `LevelChunk`:**
   - Kiểm tra trực tiếp toạ độ nguyên `(x, y, z)` trên `LevelChunk` trung tâm (1 lần tra cứu chunk duy nhất cho toàn bộ vùng lõi `x, z ∈ [2..13]` với `updateRadius = 2` hoặc `[1..14]` với `updateRadius = 1`), bỏ qua ngay các section `hasOnlyAir()`, và **chỉ cấp phát `new BlockPos(x, y, z)` khi block tại đó thực sự thuộc diện `obfuscate`** để truyền vào `chunkSource.blockChanged(...)` theo đúng thứ tự 24 (hoặc 6) vị trí của Paper gốc. Giữ fallback nguyên bản khi `level.captureTreeGeneration == true`.

### 2.2. Kiểm chứng Tương thích Binary API (`ApiCheck` & `Verify`)

- Mọi chữ ký `public` / `protected` / package-private và inner interface `LayeredIntSupplier` của `ChunkPacketBlockControllerAntiXray`, `BitStorageReader`, `BitStorageWriter` đều được bảo toàn nguyên vẹn.
- Trong cả `CI` (`51855204275`) và `Anti-Xray Check` (`51855951053`), `source-build.py` chạy `ApiCheck work/latest.jar work/source.jar` báo `Missing named-class symbols: 0` và `Verify` xác minh bytecode toàn bộ các lớp biên dịch thành công.

---

## 3. Kết quả Benchmark ABBA Xen kẽ (`tools-sv/AntiXrayBench.java`)

- **Môi trường đo:** GitHub-hosted runner `ubuntu-latest`, `OpenJDK Temurin 21.0.13.1+2-LTS (x86_64)`, `-Xms512m -Xmx1024m -XX:+UseParallelGC`, seed thế giới cố định `0x5eeda7102026`.
- **Phương pháp:** Tải class `ChunkPacketBlockControllerAntiXray` gốc chưa chỉnh sửa từ `work/latest.jar` qua `URLClassLoader` cô lập đối đầu trực tiếp với bản tối ưu trong cùng JVM. Làm nóng 8 lượt tứ giác ABBA (`WARMUP_QUARTETS = 8`), sau đó đo 15 lượt tứ giác **A-B-B-A** xen kẽ (`30` mẫu mỗi bên, `48` chunk/mẫu cho `modifyBlocks`, `2048` lượt đào/mẫu cho `updateNearbyBlocks`). Mỗi mẫu đều chạy sanity-check `Arrays.equals` trước khi đo. Bộ nhớ cấp phát đo bằng `com.sun.management.ThreadMXBean.getThreadAllocatedBytes(threadId)`.

### 3.1. Bảng kết quả ABBA: `modifyBlocks` (`ns/chunk` & `Bytes/chunk`)

| Kịch bản | `EngineMode` | Profile dữ liệu | `lavaObscures` | Paper gốc median (`ns/chunk`) | Bản tối ưu median (`ns/chunk`) | Tăng tốc (`Speedup`) | Paper alloc (`B/chunk`) | Opt alloc (`B/chunk`) | Giảm alloc |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|
| `hide_low_ore` | `HIDE` | Mật độ quặng thấp (~1% quặng + hang) | `false` | `270,433.3` | `75,950.2` | **3.56x** | `224` | `104` | **-53.6%** |
| `hide_high_ore` | `HIDE` | Mật độ quặng cao (~11% quặng + hang) | `false` | `377,473.8` | `93,128.2` | **4.05x** | `224` | `104` | **-53.6%** |
| `hide_all_air` | `HIDE` | Section toàn `air` (`0-bit` palette) | `false` | `1,651.9` | `1,893.7` | `0.87x` *(~1.8 µs)* | `224` | `104` | **-53.6%** |
| `hide_solid_no_ores` | `HIDE` | Section đặc đa block không có quặng | `false` | `250,291.6` | `3,270.8` | **76.52x** | `224` | `104` | **-53.6%** |
| `hide_lava_off` | `HIDE` | Hồ dung nham ngầm + quặng | `false` | `343,116.5` | `67,324.8` | **5.10x** | `224` | `104` | **-53.6%** |
| `hide_lava_on` | `HIDE` | Hồ dung nham ngầm + quặng | `true` | `302,398.8` | `73,330.6` | **4.12x** | `224` | `104` | **-53.6%** |
| `obfuscate_low_ore` | `OBFUSCATE` | Mật độ quặng thấp | `false` | `546,474.8` | `302,602.2` | **1.81x** | `248` | `104` | **-58.1%** |
| `obfuscate_high_ore` | `OBFUSCATE` | Mật độ quặng cao | `false` | `551,298.4` | `307,904.1` | **1.79x** | `248` | `104` | **-58.1%** |
| `obfuscate_all_air` | `OBFUSCATE` | Section toàn `air` | `false` | `212.9` | `139.3` | **1.53x** | `248` | `104` | **-58.1%** |
| `obfuscate_solid_no_ores` | `OBFUSCATE` | Section đặc đa block không có quặng | `false` | `556,549.8` | `313,650.8` | **1.77x** | `248` | `104` | **-58.1%** |
| `obfuscate_lava_off` | `OBFUSCATE` | Hồ dung nham ngầm + quặng | `false` | `523,887.3` | `231,354.7` | **2.26x** | `248` | `104` | **-58.1%** |
| `obfuscate_lava_on` | `OBFUSCATE` | Hồ dung nham ngầm + quặng | `true` | `552,882.8` | `311,307.7` | **1.78x** | `248` | `104` | **-58.1%** |
| `obf_layer_low_ore` | `OBFUSCATE_LAYER` | Mật độ quặng thấp | `false` | `545,393.1` | `284,141.5` | **1.92x** | `248` | `104` | **-58.1%** |
| `obf_layer_high_ore` | `OBFUSCATE_LAYER` | Mật độ quặng cao | `false` | `552,678.4` | `292,358.4` | **1.89x** | `248` | `104` | **-58.1%** |
| `obf_layer_all_air` | `OBFUSCATE_LAYER` | Section toàn `air` | `false` | `135.1` | `121.8` | **1.11x** | `248` | `104` | **-58.1%** |
| `obf_layer_solid_no_ores` | `OBFUSCATE_LAYER` | Section đặc đa block không có quặng | `false` | `562,005.2` | `287,023.3` | **1.96x** | `248` | `104` | **-58.1%** |
| `obf_layer_lava_off` | `OBFUSCATE_LAYER` | Hồ dung nham ngầm + quặng | `false` | `523,626.2` | `227,222.0` | **2.30x** | `248` | `104` | **-58.1%** |
| `obf_layer_lava_on` | `OBFUSCATE_LAYER` | Hồ dung nham ngầm + quặng | `true` | `552,510.5` | `290,330.1` | **1.90x** | `248` | `104` | **-58.1%** |

> **Ghi chú về `104 B/chunk` còn lại trong `modifyBlocks`:** `obfuscate(...)` đã đạt **0 B/chunk** (xoá sạch `120–144 B` của `BitStorageReader`, `BitStorageWriter`, `LevelChunkSection[4]` và `LayeredIntSupplier`). `104 B` còn lại nằm hoàn toàn ở bước gọi `ChunkPos.asLong` / mảng varargs `LevelChunk[4]` khi gọi `ChunkPacketInfoAntiXray.setNearbyChunks(LevelChunk...)` vốn giữ nguyên chữ ký ABI của Paper.

### 3.2. Bảng kết quả ABBA: `updateNearbyBlocks` (`ns/op` & `Bytes/op`)

| Kịch bản | `EngineMode` | Cấu hình đào | Paper gốc median (`ns/op`) | Bản tối ưu median (`ns/op`) | Tăng tốc (`Speedup`) | Paper alloc (`B/op`) | Opt alloc (`B/op`) | Giảm alloc |
|---|---|---|---:|---:|---:|---:|---:|---:|
| `update_r2_stone_no_ore` | `HIDE` | `updateRadius = 2`, đào đá không kề quặng | `605.5` | `432.9` | **1.40x** | `610` | `34` | **-94.4%** |
| `update_r2_adjacent_ores` | `HIDE` | `updateRadius = 2`, đào đá sát cụm quặng dày | `797.8` | `734.3` | **1.09x** | `610` | `94` | **-84.6%** |
| `update_r2_obfuscate_mode` | `OBFUSCATE` | `updateRadius = 2`, đào đá ở mode 2 | `693.8` | `502.3` | **1.38x** | `610` | `34` | **-94.4%** |
| `update_r1_adjacent_ores` | `HIDE` | `updateRadius = 1`, đào đá sát cụm quặng | `354.7` | `234.5` | **1.51x** | `149` | `5` | **-96.6%** |

---

## 4. Kiểm thử Tương đương Từng Bit (`tools-sv/AntiXrayEquivalenceRegression.java` trong `test.py`)

`AntiXrayEquivalenceRegression` đã được tích hợp trực tiếp vào `test.py` và chạy tự động trên mọi lượt CI:
1. **Ma trận đầy đủ `3 × 3 × 4 × 2 × 3 = 216` lượt so sánh chunk toàn phần + `18` lượt cấu hình biên palette:**
   - Đủ 3 `EngineMode`: `HIDE`, `OBFUSCATE`, `OBFUSCATE_LAYER`.
   - Đủ 3 môi trường dimension: `NORMAL` (Overworld `-64..319`, chuyển tiếp `deepslate`/`stone` tại `Y = 0`), `NETHER` (`netherrack`), `THE_END` (`end_stone`).
   - Đủ biên `maxBlockHeight`: âm (`-64`, `-32`, `-15` kiểm tra làm tròn `>> 4 << 4` và thoát sớm `maxChunkSectionIndex < 0`), `0`, `64`, `128`, `320`.
   - Cả `lavaObscures = false` và `lavaObscures = true` (kiểm chứng cả dung nham tĩnh `Blocks.LAVA.defaultBlockState()` lẫn dung nham chảy `LiquidBlock.LEVEL > 0` vốn không bao giờ che khuất).
   - Đủ mọi loại `Palette`: `0-bit` `SingleValuePalette` (toàn `air` và toàn `stone`/`deepslate`), `4-bit` `LinearPalette`, `5-bit` / `6-bit` / `7-bit` (`valuesPerLong = 9`, `3840 % 9 = 6`) / `8-bit` `HashMapPalette`, và `15-bit` `GlobalPalette` (`>265` `BlockState` khác nhau trong cùng 1 section), cùng `hiddenBlocks` có trọng số lặp và `EntityBlock` (`CHEST`, `ENDER_CHEST`).
   - Mọi lượt đều đối chiếu `Arrays.mismatch(outPaper, outOpt) == -1` (sai lệch dù chỉ 1 bit lập tức ném `AssertionError`) VÀ kiểm tra cả trạng thái `ThreadLocalRandom` sau khi chạy trùng khớp 100%.
2. **Kiểm chứng `IntSupplier` tất định:**
   - Đối chiếu cả `obfuscateWithSeed` lẫn `obfuscate(info, IntSupplier)` theo từng block với chuỗi xorshift chuẩn của Paper, xác nhận số lần gọi `random.getAsInt()` và thứ tự gọi trùng tuyệt đối.
3. **Kiểm chứng `updateNearbyBlocks` (`onBlockChange` & `onPlayerLeftClickBlock`):**
   - Đối chiếu danh sách toạ độ `List<BlockPos>` được đánh dấu `blockChanged` (cả tập hợp lẫn thứ tự gọi) qua `updateRadius = 0, 1, 2, 3`, tại tâm chunk, sát biên chunk, góc 4 chunk (gồm cả chunk kề đã nạp và chưa nạp `null`), đáy thế giới `Y = -64/-63` và sát ngưỡng `maxBlockHeightUpdatePosition = 65/66`.

---

## 5. Runtime TCP Wire Probe trên Server Thật (`tools-sv/antixray_probe/` & `.github/workflows/antixray-check.yml`)

Trong Run [`51855951053`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51855951053):
1. `run_probe.py` dựng một thư mục tạm độc lập `/tmp/ulyx-antixray-probe-*`, chỉ ghi `eula=true` và `config/paper-world-defaults.yml` (`anticheat.anti-xray.enabled: true`, `engine-mode: 1`, `max-block-height: 64`, `update-radius: 2`) trong thư mục tạm đó (không chạm mặc định phát hành; tự xoá sạch sau khi xong).
2. `AntiXrayProbePlugin` + `CaveRevealScenario` tạo hang ngầm bằng đá tại chunk `(0, 0)`, `Y = 34..37` với:
   - Quặng kim cương bị bao kín 6 mặt đá tại `(12, 35, 4)` (ngăn cách với không khí hang bằng vách đá `(11, 35, 4)`).
   - Quặng vàng bị bao kín 6 mặt đá tại `(6, 35, 1)` (ngăn cách với không khí hang bằng vách đá `(6, 35, 2)`).
   - Quặng kim cương lộ ra không khí hang tại `(8, 35, 6)` (mặt Bắc `(8, 35, 5)` là `minecraft:air`).
3. `LocalBotClient` kết nối socket TCP thật tới `127.0.0.1:37457`, thực hiện đầy đủ Handshake → Login → Configuration → Play `1.21.11` và giải mã trực tiếp gói `ClientboundLevelChunkWithLightPacket` cùng `ClientboundBlockUpdatePacket` nhận trên đường dây:
   - **Gói chunk ban đầu `(0, 0)`:**
     - `(12, 35, 4)` (quặng kín 6 mặt) → nhận trên wire là `Block{minecraft:stone}` (**đã ẩn thành công**).
     - `(6, 35, 1)` (quặng kín 6 mặt) → nhận trên wire là `Block{minecraft:stone}` (**đã ẩn thành công**).
     - `(8, 35, 6)` (quặng lộ không khí) → nhận trên wire là `Block{minecraft:diamond_ore}` (**giữ nguyên chính xác**).
   - **Khi phá block đá vách hang `(11, 35, 4)` (`onBlockChange` → `updateNearbyBlocks`):**
     - Client lập tức nhận gói cập nhật trên wire mở lộ `(12, 35, 4)` thành `Block{minecraft:diamond_ore}` (`PASS_WIRE_REVEAL_BREAK`).
   - **Khi gửi gói `ServerboundPlayerActionPacket(START_DESTROY_BLOCK)` vào vách đá `(6, 35, 2)` (`onPlayerLeftClickBlock` → `updateNearbyBlocks`):**
     - Client lập tức nhận gói cập nhật trên wire mở lộ `(6, 35, 1)` thành `Block{minecraft:gold_ore}` (`PASS_WIRE_REVEAL_LEFTCLICK`).
4. **Ghi chú kiểm chứng thực tế về branding bootstrap từ log khởi động server thật (`antixray-probe.log`):**
   - Log thực tế ghi nhận `[bootstrap] Loading UlyxSpigot 0.1.0 for Minecraft 1.21.11` và `This server is running UlyxSpigot version 0.1.0`; hoàn toàn không còn dòng hiển thị thương hiệu `"Paper"` nào cho người dùng lúc khởi động (chỉ giữ định danh namespace datapack nội bộ `paper` để tương thích upstream).
5. **Khả năng mở rộng cho S22 / S23 / S24 / S25:**
   - `tools-sv/antixray_probe/` tách rõ giao diện `ProbeScenario` (phía server plugin, tự động quét thêm `tools-sv/antixray_probe/scenarios/*.java` và điều phối lệnh `/axprobe <scenario> <action>`) và `ClientScenarioVerifier` (phía `LocalBotClient`, nhận đầy đủ `onChunkPacket`, `onBlockUpdate`, `onPlayPacket`), cho phép S22 (BlockEntity Shield), S23 (Raytrace Hider), S24 và S25 gắn thêm kịch bản kiểm thử tích hợp mà không cần viết lại hạ tầng mạng.
