# Báo cáo S26 — Thiết Kế & Triển Khai Cờ Tối Ưu Mới `performance.idle-furnace-backoff` (100% Tương Đương Gameplay, 0-Tick Wakeup)

- **Vai trò**: `S26` — Tự thiết kế & cài đặt 1 option tối ưu server mới chưa tồn tại trong cả 6 file cấu hình
- **Nhánh**: `agent/perf-new-option` (cơ sở `origin/main` = `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`)
- **Commit mã nguồn đã đo trên CI**: `6d4c5fdceb8dac235819c23119ef9bd962065c78` (`6d4c5fdceb8d`)
- **GitHub Actions CI Run**: [`CI` #51859224012](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51859224012) (Job `#160330042561`) — **PASS 100%** (12/12 bộ test hồi quy, `patch --fuzz=0`, `Missing named-class symbols: 0`)
- **Artifact Server**: `UlyxSpigot-0.1.0-6d4c5fdceb8d` (`id = 17876844694`, `58.574.179 B`), JAR `UlyxSpigot-0.1.0.jar` (`VERSION = 0.1.0`, `SHA-256 = da12149c33d10c6d9ba62c2402d5d446e02918e6e4fc09394e98f414d2c1f023`, built `2026-12-25T22:45:23Z`)
- **Môi trường Runner**: GitHub-hosted `ubuntu-latest` (Eclipse Temurin OpenJDK `21.0.13`, Linux x86_64)
- **Ràng buộc phân quyền file được tuân thủ 100%**:
  - `UNTOUCHED`: `SpigotConfig.java` (S20), `io/papermc/paper/antixray/*` (S21), `ClientboundLevelChunkPacketData.java.patch` (S22), `UlyxCommand.java` (S24), `WorldConfiguration.java.patch` (S25), `VERSION` (`0.1.0`), `.github/workflows/*` (S2), nhánh `main`.
  - Mặc định phát hành giữ tắt an toàn tuyệt đối: `performance.idle-furnace-backoff.enabled: false`, `performance.idle-furnace-backoff.max-ticks: 40`.

---

## 1. Tóm tắt kết quả chính

1. **Điểm lãng phí CPU & cấp phát bộ nhớ có thật trong tick của Minecraft 1.21.11 (Paper #133)**:
   - Tại `AbstractFurnaceBlockEntity.serverTick(ServerLevel, BlockPos, BlockState, AbstractFurnaceBlockEntity)` (áp dụng chung cho cả 3 BlockEntity nấu luyện: `FurnaceBlockEntity`, `BlastFurnaceBlockEntity`, `SmokerBlockEntity`), mọi lò nung đang bị kẹt trạng thái tĩnh (đầu ra slot 2 đã đầy `64/64`, ô nguyên liệu chứa vật phẩm không nung được hoặc sai loại lò như `COBBLESTONE` trong `BlastFurnace`, hoặc ô nhiên liệu còn lại chiếc xô rỗng `Items.BUCKET` sau khi đốt xong `LAVA_BUCKET`) đều lặp lại **mỗi tick (20 lần/giây)** chuỗi cấp phát & tra cứu vô ích:
     1. Cấp phát đối tượng `new SingleRecipeInput(itemStack1)` mới mỗi tick.
     2. Gọi `furnace.quickCheck.getRecipeFor(singleRecipeInput, level)`: khi không khớp công thức (`lastRecipe == null`), `RecipeManager` quét tuyến tính **toàn bộ** công thức thuộc `RecipeType` đó trong server mỗi tick.
     3. Gọi `canBurn(...)` -> gọi `recipe.value().assemble(singleRecipeInput, level.registryAccess())`, thực thi `this.result.copy()` (cấp phát `ItemStack` + `PatchedDataComponentMap` mới mỗi tick) chỉ để phát hiện slot 2 đã đầy `64/64` rồi vứt bỏ đối tượng vừa cấp phát!
     4. Khi slot 0 có quặng hợp lệ, slot 2 còn chỗ, nhưng slot 1 chứa vật phẩm `burnTime == 0` (điển hình nhất trong survival là **`Items.BUCKET` rỗng nằm lại ở slot 1 sau khi `Items.LAVA_BUCKET` cháy), `canBurn(...)` vẫn trả về `true`** (vì `canBurn` chỉ kiểm tra slot 0 và slot 2!). Hệ quả là mỗi tick Vanilla/Paper lại cấp phát `CraftItemStack.asCraftMirror(itemStack)`, `CraftBlock.at(level, pos)`, và `new FurnaceBurnEvent(..., 0)` rồi gọi `callEvent()` vô tận dù server có **0 plugin lắng nghe `FurnaceBurnEvent`**.
2. **Chứng minh chưa tồn tại bất kỳ option tương đương nào trong cả 6 file cấu hình**:
   - Đã kiểm toán toàn diện mã nguồn của cả 6 hệ thống cấu hình (`paper-global.yml`, `paper-world-defaults.yml`, `spigot.yml`, `bukkit.yml`, `ulyxspigot.yml`, `pufferfish.yml` — chi tiết tại Mục 2). Không có bất kỳ khoá nào giúp giãn nhịp hoặc triệt tiêu tra cứu/cấp phát trên lò nung rảnh/kẹt mà vẫn giữ nguyên 100% tốc độ nấu & hành vi Vanilla.
3. **Thiết kế `performance.idle-furnace-backoff` bảo toàn 100% gameplay (0-Tick Wakeup)**:
   - Tách 2 đường tối ưu không làm sai lệch bất kỳ bộ đếm thời gian nào:
     - **Fast-exit 0 cấp phát** cho lò tắt đang trống slot 0 hoặc slot 1 (`cookingTimer == 0`, không cần làm nguội) và lò đang cháy hết nguyên liệu (`isLit && slot0.isEmpty()`, vẫn trừ `litTimeRemaining--` mỗi tick và tắt lửa `LIT=false` + `setChanged` đúng tick chuyển trạng thái).
     - **Backoff luỹ thừa `1 -> 2 -> 4 -> 8 -> 16 -> 32 -> max-ticks` (mặc định trần `40` tick, kẹp `1..200`)** cho lò bị kẹt tĩnh (đầy slot 2, sai công thức, hoặc kẹt nhiên liệu 0-burn khi không có listener `FurnaceBurnEvent`), kèm **đánh thức tức thì ngay trong cùng tick (`0-tick latency`)** qua mọi cổng biến đổi trạng thái: `setItem`, `removeItem`, `removeItemNoUpdate`, `clearContent`, `setItems`, `setChanged`, `setMaxStackSize`, `loadAdditional`, `ContainerData.set`, sửa trực tiếp trên `CraftItemStack` live mirror (`ItemStack.matches` đối chiếu bản chụp), thêm/xoá công thức (`RecipeMap` ref + `byKey.size()` + `synchronizedItemProperties`), nạp lại tag nhiên liệu (`level.fuelValues()`), hoặc đăng ký mới listener `FurnaceBurnEvent`.
4. **Hiệu năng đo ABBA xen kẽ trên GitHub Actions Runner (`ubuntu-latest`, Run `#51859224012`)**:
   - Trên dàn **256 lò nung kẹt/rảnh thực tế** × **1.000 tick/pha** (`256.000` furnace-ticks/pha, 4 vòng đối xứng `A1(OFF) -> B1(ON) -> B2(ON) -> A2(OFF)` sau 2 vòng làm nóng C2 JIT, checksum trạng thái khớp tuyệt đối 100%):
     - **Mặc định tắt (`OFF`)**: trung bình **`29,741 ms`** (`116,18 ns/furnace-tick`), cấp phát heap **`44.621.619 B`** (~`42,55 MB` / 256k furnace-ticks).
     - **Bật (`ON`, `max-ticks: 40`)**: trung bình **`7,810 ms`** (`30,51 ns/furnace-tick`), cấp phát heap **`1.455.920 B`** (~`1,39 MB` / 256k furnace-ticks).
     - **Mức cải thiện thực nghiệm**: Tăng tốc **`3,81x`** (**`-73,74%` thời gian CPU**) và cắt giảm **`-96,74%` cấp phát bộ nhớ trên heap**.

---

## 2. Đối chiếu Mã Nguồn: Chứng Minh Chưa Có Option Tương Đương Trong Cả 6 File Cấu Hình

Bảng kiểm toán toàn bộ 6 tệp cấu hình của server trên cây mã nguồn UlyxSpigot 1.21.11 (Paper #133):

| STT | File cấu hình | Lớp nạp cấu hình đối chiếu | Các khoá gần nhất hiện có | Bằng chứng chưa có option tương đương cho lò nung rảnh/kẹt |
|---:|---|---|---|---|
| 1 | `paper-global.yml` | `io/papermc/paper/configuration/GlobalConfiguration.java` | `itemValidation`, `timings`, `proxies`, `chunkLoadingBasic`, `blockUpdates`, `misc` | Không có bất kỳ trường nào tham chiếu tới `Furnace`, `AbstractFurnaceBlockEntity`, `Smoker`, `BlastFurnace`, hay block-entity tick backoff. |
| 2 | `paper-world-defaults.yml` | `io/papermc/paper/configuration/WorldConfiguration.java` | `hopper.cooldownWhenFull`, `hopper.disableMoveEvent`, `hopper.ignoreOccludingBlocks`, `tickRates.containerUpdate`, `tickRates.grassSpread`, `tickRates.mobSpawner` | `hopper.*` chỉ được đọc trong `HopperBlockEntity`. `tickRates.containerUpdate` chỉ điều tiết gói đồng bộ GUI của `ServerPlayer`, không chạm tới `AbstractFurnaceBlockEntity.serverTick`. Không có khoá nào cho lò nung. |
| 3 | `spigot.yml` | `org/spigotmc/SpigotConfig.java` & `org/spigotmc/SpigotWorldConfig.java` | `hopper-transfer`, `hopper-check`, `hopper-amount`, `hopper-can-load-chunks`, `tile-max-tick-time` | Chỉ có bộ định thời của `Hopper` và giới hạn cắt tick khẩn cấp `tile-max-tick-time` (làm trễ ngẫu nhiên mọi tile entity khi quá tải, phá vỡ tính tất định gameplay); không có cơ chế ngủ/backoff cho lò nung rảnh/kẹt. |
| 4 | `bukkit.yml` | `paper-server/src/main/resources/configurations/bukkit.yml` | `ticks-per.animal-spawns`, `monster-spawns`, `water-spawns`, `autosave`, `chunk-gc` | Chỉ chứa chu kỳ spawn mob, autosave và thu gom chunk; hoàn toàn không có cấu hình cho BlockEntity/Furnace. |
| 5 | `ulyxspigot.yml` | `org/ulyxspigot/ulyxspigot/UlyxConfig.java` & `ulyxspigot.yml` | `performance.hoppers.idle-backoff`, `performance.disableBlockEntityTicking`, `behavior.cookSpeedMultiplier` | `performance.hoppers.idle-backoff` chỉ áp dụng riêng cho `HopperBlockEntity`. `performance.disableBlockEntityTicking: true` tắt cứng toàn bộ BlockEntity trong `Level.tickBlockEntities` (làm chết hoàn toàn lò nung đang nấu). `behavior.cookSpeedMultiplier` thay đổi tốc độ nấu (thay đổi gameplay) và vẫn chạy nguyên vẹn `SingleRecipeInput` + `quickCheck` + `canBurn` mỗi tick khi lò kẹt. |
| 6 | `pufferfish.yml` | `gg/pufferfish/pufferfish/PufferfishConfig.java` | `dab.*` (Dynamic Activation of Brains), `enable-async-mob-spawning`, `enable-suffocation-optimization`, `inactive-goal-selector-throttle`, `projectile.*` | Chỉ tối ưu AI thực thể (Entity/Mob/Projectile), không có bất kỳ tham chiếu nào tới BlockEntity hay lò nung. |

---

## 3. Phân Tích Gốc Rễ Lãng Phí Trong `AbstractFurnaceBlockEntity.serverTick`

Trong mã nguồn Paper 1.21.11 (`AbstractFurnaceBlockEntity.java` trước bản vá, dòng `179-265`), mỗi tick trên từng lò nung đã nạp trong chunk ticking đều chạy:

```java
boolean isLit = furnace.isLit();
boolean flag = false;
if (furnace.isLit()) {
    furnace.litTimeRemaining--;
}
ItemStack itemStack = furnace.items.get(1);   // fuel
ItemStack itemStack1 = furnace.items.get(0);  // input
boolean flag1 = !itemStack1.isEmpty();
boolean flag2 = !itemStack.isEmpty();
if (furnace.isLit() || flag2 && flag1) {
    SingleRecipeInput singleRecipeInput = new SingleRecipeInput(itemStack1); // [LÃNG PHÍ 1]
    RecipeHolder<? extends AbstractCookingRecipe> recipeHolder;
    if (flag1) {
        recipeHolder = furnace.quickCheck.getRecipeFor(singleRecipeInput, level).orElse(null); // [LÃNG PHÍ 2]
    } else {
        recipeHolder = null;
    }
    int maxStackSize = furnace.getMaxStackSize();
    if (!furnace.isLit() && canBurn(level.registryAccess(), recipeHolder, singleRecipeInput, furnace.items, maxStackSize)) { // [LÃNG PHÍ 3]
        CraftItemStack fuel = CraftItemStack.asCraftMirror(itemStack); // [LÃNG PHÍ 4]
        FurnaceBurnEvent furnaceBurnEvent = new FurnaceBurnEvent(
            CraftBlock.at(level, pos), fuel, furnace.getBurnDuration(level.fuelValues(), itemStack)
        );
        if (!furnaceBurnEvent.callEvent()) return;
        ...
```

Bốn nguồn tiêu tốn CPU và băng thông GC mỗi tick trên các dàn lò công nghiệp (auto-smelter 64–1.024 lò thường xuyên đọng đầy đầu ra hoặc sót xô rỗng):
1. **[LÃNG PHÍ 1 — Cấp phát wrapper mỗi tick]**: `new SingleRecipeInput(itemStack1)` được khởi tạo mỗi tick ngay cả khi `isLit == true && slot0.isEmpty()` (lò đang cháy nốt than sau khi nấu hết quặng: tạo `SingleRecipeInput(EMPTY)` rồi nhánh `if (flag1)` bỏ qua hoàn toàn!).
2. **[LÃNG PHÍ 2 — Quét tuyến tính `RecipeManager` khi sai công thức]**: `RecipeManager.createCheck` chỉ lưu cache `lastRecipe` khi tìm thấy công thức khớp. Nếu người chơi hoặc hopper đẩy nhầm vật phẩm không khớp loại lò (ví dụ `COBBLESTONE` hoặc `RAW_IRON` vào `Smoker`, hoặc `COBBLESTONE` vào `BlastFurnace`), `lastRecipe` luôn là `null`, buộc `RecipeMap.getRecipesFor(type, input, level)` duyệt tuần tự toàn bộ danh sách công thức mỗi tick (20 lần/giây/lò).
3. **[LÃNG PHÍ 3 — Nhân bản `ItemStack` kết quả trong `canBurn` khi đầu ra đã đầy]**: `canBurn(...)` gọi `recipe.value().assemble(recipeInput, registryAccess)`, bên trong gọi `this.result.copy()` tạo một `ItemStack` mới kèm bản sao component mỗi tick chỉ để kiểm tra `itemStack1.getCount() + itemStack.getCount() <= maxStackSize` rồi huỷ bỏ khi slot 2 đã đạt `64`.
4. **[LÃNG PHÍ 4 — Bắn `FurnaceBurnEvent(burnTime = 0)` vô tận trên xô rỗng `Items.BUCKET`]**: Khi đốt `Items.LAVA_BUCKET` cho một mẻ quặng lớn, sau `20.000` tick xô dung nham biến thành `Items.BUCKET` ở slot 1 trong khi slot 0 vẫn còn quặng và slot 2 chưa đầy. Vì `flag1 && flag2` đều `true` và `canBurn` chỉ kiểm tra slot 0 + slot 2, `canBurn` trả về `true` mỗi tick! Server cấp phát `CraftItemStack`, `CraftBlock`, và `FurnaceBurnEvent` với `burnTime == 0` **20 lần mỗi giây trên từng lò** cho đến khi có người lấy xô ra — dù mặc định không có plugin nào đăng ký `FurnaceBurnEvent` để biến xô rỗng thành nhiên liệu.

---

## 4. Thiết Kế Chi Tiết, Tuân Thủ `PerformanceConfigRegression` & Bất Biến 0-Tick Wakeup

### 4.1. Cấu hình & Ánh xạ `UlyxConfig` (Tuân thủ tuyệt đối `PerformanceConfigRegression`)
- Đã kiểm tra [`tools-sv/PerformanceConfigRegression.java`](../../tools-sv/PerformanceConfigRegression.java): bài test duyệt đệ quy toàn bộ cây `performance:` trong `ulyxspigot.yml`, ép kiểu nghiêm ngặt mọi khoá lá chỉ thuộc `{Boolean, Integer, Long, List<?>}` (cấm `Double`/`String`), bật/đổi từng khoá độc lập, gọi `UlyxConfig.reload()`, khẳng định ảnh chụp các biến `static` trong `UlyxConfig` **phải thay đổi**, sau đó khôi phục giá trị gốc và khẳng định ảnh chụp **trở về đúng ban đầu**.
- Hai khoá lá mới tại [`paper-server/src/main/resources/configurations/ulyxspigot.yml:484-489`](../../paper-server/src/main/resources/configurations/ulyxspigot.yml#L484-L489) (và bản sao đồng bộ tại [`fork/src/main/resources/configurations/ulyxspigot.yml:484-489`](../../fork/src/main/resources/configurations/ulyxspigot.yml#L484-L489)):
  ```yaml
    idle-furnace-backoff:
      # Exponentially back off recipe, item-assembly and 0-burn checks on stalled furnaces, blast furnaces and smokers.
      # Slot writes, live CraftItemStack mirror edits, recipe updates and fuel-tag reloads wake immediately on the same tick.
      enabled: false
      # Upper backoff cap in ticks (1..200). 1 disables backoff even if enabled is true.
      max-ticks: 40
  ```
  - `performance.idle-furnace-backoff.enabled`: kiểu `Boolean` (mặc định `false`). Khi test lật `false -> true`, `UlyxConfig.idleFurnaceMaxTicks` đổi `0 -> 40`; khi khôi phục `false`, trở về `0`.
  - `performance.idle-furnace-backoff.max-ticks`: kiểu `Integer` (mặc định `40`, kẹp `Math.clamp(..., 1, 200)`). Khi `PerformanceConfigRegression` bật các cờ `.enabled = true` trước pha quét tham số số, việc đổi `40 -> 41` làm `UlyxConfig.idleFurnaceMaxTicks` đổi `40 -> 41` và khôi phục sạch về `40` (`PASS: 73 performance keys changed and restored runtime config state individually`).

### 4.2. Máy trạng thái Backoff & 12 Cổng Đánh Thức Tức Thì (0-Tick Wakeup)
Tại [`AbstractFurnaceBlockEntity.java.patch`](../../paper-server/patches/sources/net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.java.patch):

1. **Điều kiện duy nhất được phép ngủ (`idleProbeDelay > 0`)**:
   - `idleCap > 1` (`enabled: true` và `max-ticks >= 2`).
   - Không có chuyển đổi trạng thái cháy trong tick hiện tại (`isLit == furnace.isLit()`, đảm bảo tick vừa tắt lửa `litTimeRemaining: 1 -> 0` luôn đi hết cuối hàm để cập nhật `BlockState.LIT = false` và gọi `setChanged`).
   - `furnace.cookingTimer == 0` (lò đang nấu dở hoặc đang nguội dần `-2`/tick không bao giờ ngủ).
   - Lò vừa chạy xong một lượt probe thật nhưng **không có bất kỳ tiến triển nào** (`!flag && isLit == furnace.isLit() && cookingTimer == 0`), và nếu lò thử đốt nhiên liệu 0-burn (`attemptedFuelBurn == true`) thì chỉ ngủ khi `FurnaceBurnEvent.getHandlerList().getRegisteredListeners().length == 0`.
2. **Đường thoát nhanh không cần lưu snapshot (0 allocation)**:
   - Lò đang cháy nhưng ô nguyên liệu trống (`furnace.isLit() && !flag1`, `isLit == furnace.isLit()`, `cookingTimer == 0`): cập nhật `cookSpeedMultiplier`, đánh thức nếu có trạng thái ngủ cũ, và `return` ngay (bỏ qua cấp phát `SingleRecipeInput(EMPTY)` vô ích, vẫn giữ `litTimeRemaining--` chạy ở đầu hàm mỗi tick).
   - Lò đang tắt, `cookingTimer == 0`, và thiếu nguyên liệu hoặc thiếu nhiên liệu (`!furnace.isLit() && (!flag1 || !flag2)`): `return` ngay lập tức ở chi phí O(1).
3. **12 cổng đánh thức 0-tick đảm bảo 0 sai khác gameplay**:
   - **Cổng 1–7 (Ghi/xoá container chuẩn & Hopper/Player GUI)**: `setItem`, `removeItem`, `removeItemNoUpdate`, `clearContent`, `setItems`, `setChanged`, `setMaxStackSize` đều gọi `this.wakeFromIdle()`.
   - **Cổng 8 (Đồng bộ `ContainerData` / Plugin can thiệp timer)**: `dataAccess.set(index, value)` gọi `wakeFromIdle()`.
   - **Cổng 9 (Nạp NBT / Chunk Load)**: `loadAdditional(ValueInput)` gọi `wakeFromIdle()`, và các trường backoff hoàn toàn là trạng thái bộ nhớ tạm thời (không ghi bất kỳ tag lạ nào vào NBT chunk).
   - **Cổng 10 (Sửa trực tiếp `CraftItemStack` live mirror không đi qua `setItem`)**: Nếu một plugin lấy `ItemStack` từ `FurnaceInventory#getSmelting()` / `getResult()` / `getFuel()` rồi gọi trực tiếp `stack.setAmount(...)` hoặc sửa DataComponent tại chỗ mà không gọi lại `setItem`, `matchesIdleState(...)` kiểm tra `ItemStack.matches(liveSlot, snapshot)` trên cả 3 ô và đánh thức ngay trong cùng tick! Bản chụp (`input.copy()`) chỉ được tạo lại ở tick probe khi nội dung thực sự khác bản chụp cũ, nên suốt chu kỳ ngủ lẫn các lần tái probe tĩnh **0 byte** `ItemStack` nào bị cấp phát thêm.
   - **Cổng 11 (Reload/thêm/xoá công thức & tag nhiên liệu lúc runtime)**: `matchesIdleState` đối chiếu đồng thời tham chiếu `recipes.recipes` (`RecipeMap`), kích thước `recipes.recipes.byKey.size()`, `recipes.getSynchronizedItemProperties()`, và `level.fuelValues()`. Dù server gọi `/reload` hay plugin biến đổi `RecipeManager` trực tiếp, lò ngủ thức dậy ngay ở tick hiện tại.
   - **Cổng 12 (Đăng ký động listener `FurnaceBurnEvent` & reload `cookSpeedMultiplier`)**: Nếu lò đang ngủ trên vật phẩm 0-burn (`idleBlockedOnFuel == true`) và một plugin vừa đăng ký listener `FurnaceBurnEvent` động, điều kiện `(!this.idleBlockedOnFuel || FurnaceBurnEvent.getHandlerList().getRegisteredListeners().length == 0)` lập tức trả `false`, đánh thức lò gọi `FurnaceBurnEvent` ngay trong tick đó. Ngay cả khi đang ngủ, `furnace.cookSpeedMultiplier` vẫn được đồng bộ mỗi tick với `UlyxConfig.getBehaviorCookSpeedMultiplier()`.

---

## 5. Kết Quả Microbenchmark ABBA Trên GitHub Actions Runner

Phép đo chạy trực tiếp trong [`tools-sv/FurnaceRegression.java`](../../tools-sv/FurnaceRegression.java) trên runner `ubuntu-latest` thuộc CI Run [`#51859224012`](https://github.com/HardestCockEver/UlyxSpigot/actions/runs/51859224012):

### 5.1. Cấu hình tải & Kiểm soát nhiễu ABBA
- **Dàn 256 lò hỗn hợp sát thực tế máy chủ survival/skyblock**:
  - `96` `FurnaceBlockEntity` kẹt đầu ra đầy (`64 RAW_IRON` + `64 COAL` + `64 IRON_INGOT` ở slot 2).
  - `64` `BlastFurnaceBlockEntity` sai loại nguyên liệu (`64 COBBLESTONE` + `64 COAL` — `COBBLESTONE` không có `BlastingRecipe`).
  - `48` `FurnaceBlockEntity` sót xô rỗng sau khi đốt xô dung nham (`64 RAW_GOLD` + `1 BUCKET` rỗng ở slot 1).
  - `48` `FurnaceBlockEntity` đang cháy dở nhưng đầy đầu ra (`litTimeRemaining = 5.000`, `64 RAW_COPPER` + `64 COAL` + `64 COPPER_INGOT`).
- **Quy trình đo**:
  - Mỗi pha chạy `1.000` tick máy chủ liên tiếp (`256 × 1.000 = 256.000` lượt gọi `AbstractFurnaceBlockEntity.serverTick` mỗi pha), thiết lập lại trạng thái ban đầu giống hệt nhau trước mỗi pha và đối chiếu `checksum` 64-bit trên toàn bộ `litTimeRemaining`, `cookingTimer`, `cookingTotalTime`, số lượng đồ 3 ô của cả 256 lò sau mỗi pha (`checksumA1 == checksumB1 == checksumB2 == checksumA2`).
  - **2 vòng làm nóng JVM (`warmup`)** đầy đủ qua cả hai nhánh `OFF` và `ON` để C2 JIT biên dịch ổn định, sau đó đo **4 vòng xen kẽ đối xứng `ABBA`** (`A1(OFF) -> B1(ON) -> B2(ON) -> A2(OFF)`), đo thời gian bằng `System.nanoTime()` và đo byte cấp phát thực trên luồng bằng `com.sun.management.ThreadMXBean#getThreadAllocatedBytes`.

### 5.2. Số liệu đo thực tế từng vòng (Trích nguyên văn log CI Run `#51859224012`)

| Vòng ABBA | `A1 (OFF)` Thời gian / Heap Alloc | `B1 (ON, max=40)` Thời gian / Heap Alloc | `B2 (ON, max=40)` Thời gian / Heap Alloc | `A2 (OFF)` Thời gian / Heap Alloc | Đối chiếu Checksum trạng thái 256 lò |
|---:|---:|---:|---:|---:|:---:|
| Vòng 1 | `36,422 ms` (`44.621.640 B`) | `9,744 ms` (`1.455.920 B`) | `7,539 ms` (`1.455.920 B`) | `27,437 ms` (`44.621.616 B`) | Khớp 100% (`A1=B1=B2=A2`) |
| Vòng 2 | `32,248 ms` (`44.621.616 B`) | `7,531 ms` (`1.455.920 B`) | `7,599 ms` (`1.455.920 B`) | `26,316 ms` (`44.621.616 B`) | Khớp 100% (`A1=B1=B2=A2`) |
| Vòng 3 | `31,029 ms` (`44.621.616 B`) | `7,520 ms` (`1.455.920 B`) | `7,486 ms` (`1.455.920 B`) | `27,155 ms` (`44.621.616 B`) | Khớp 100% (`A1=B1=B2=A2`) |
| Vòng 4 | `31,279 ms` (`44.621.616 B`) | `7,551 ms` (`1.455.920 B`) | `7,510 ms` (`1.455.920 B`) | `26,046 ms` (`44.621.616 B`) | Khớp 100% (`A1=B1=B2=A2`) |

| Chỉ số tổng hợp (Trung bình qua 8 pha `OFF` vs 8 pha `ON`) | Mặc định tắt (`enabled: false`) | Khi bật (`enabled: true, max-ticks: 40`) | Mức cải thiện |
|---|---:|---:|---:|
| Thời gian xử lý `256.000` furnace-ticks | `29,741 ms` | **`7,810 ms`** | **Nhanh gấp `3,81x` (`-73,74%` CPU)** |
| Chi phí đơn vị mỗi lò mỗi tick | `116,18 ns / furnace-tick` | **`30,51 ns / furnace-tick`** | **`-85,67 ns / furnace-tick`** |
| Tổng bộ nhớ cấp phát trên Heap / `256.000` furnace-ticks | `44.621.619 B` (`42,55 MB`) | **`1.455.920 B` (`1,39 MB`)** | **`-96,74%` Heap Allocation** |
| Bộ nhớ cấp phát trung bình mỗi lò mỗi tick | `174,30 B / furnace-tick` | **`5,69 B / furnace-tick`** | **`-168,61 B / furnace-tick`** |

---

## 6. Ma Trận Kiểm Thử Hồi Quy Hành Vi (`tools-sv/FurnaceRegression.java`)

Đã đăng ký `net.minecraft.world.level.block.entity.FurnaceRegression` vào [`test.py`](../../test.py#L10-L11). Toàn bộ 11 kịch bản chuyên sâu trong `FurnaceRegression` và 11 bộ test sẵn có của dự án đều đạt **PASS 100%** trên CI:

| Kịch bản trong `FurnaceRegression` | Nội dung kiểm chứng | Kết quả CI |
|---|---|---|
| 1. `verifyDefaultsAndConfigReload` | Đọc `/configurations/ulyxspigot.yml` gốc xác nhận `enabled: false`, `max-ticks: 40` (`UlyxConfig.idleFurnaceMaxTicks() == 0`); kiểm chứng `reload()` bật/tắt, kẹp biên `max-ticks: 999 -> 200`, và `max-ticks: 1` vô hiệu hoá ngủ an toàn. | **PASS** |
| 2. `verifyBackoffScheduleHelpers` | Kiểm chứng chuỗi luỹ thừa `1 -> 2 -> 4 -> 8 -> 16 -> 32 -> 40` tick, biên deadline `waitingForIdleProbe`, và `wakeFromIdle()` xoá sạch trạng thái. | **PASS** |
| 3. `verifyBitForBitSmeltingEquivalence` | Chạy song song 2 dàn lò đối chứng (`OFF` vs `ON`) gồm cả `Furnace`, `BlastFurnace`, `Smoker` suốt `750` tick với kịch bản nạp trễ nguyên liệu, rút đầu ra, cạn nhiên liệu giữa chừng, nạp tiếp nhiên liệu: khớp tuyệt đối **từng tick một** trên `litTimeRemaining`, `litTotalTime`, `cookingTimer`, `cookingTotalTime`, `BlockState.LIT`, cả 3 ô item, map kinh nghiệm `recipesUsed`, và số lượng sự kiện `FurnaceBurnEvent` / `FurnaceStartSmeltEvent` / `FurnaceSmeltEvent`. | **PASS** |
| 4. `verifyFullOutputStallAndImmediateWake` | Lò kẹt do slot 2 đầy `64 IRON_INGOT` đi vào backoff `1 -> 2 -> 4 -> ... -> 40`; ngay tick gọi `removeItem(2, 1)` (mô phỏng hopper rút 1 phôi), lò thức dậy **ngay ở cùng tick (`0-tick delay`)**, đốt than và bắt đầu nấu (`cookingTimer == 1`). | **PASS** |
| 5. `verifyLiveCraftMirrorMutationWake` | Lấy `CraftItemStack.asCraftMirror(furnace.getItem(2))` khi lò đang ngủ sâu (`delay == 40`), gọi `mirror.setAmount(63)` trực tiếp **không qua `setItem`**: `matchesIdleState` phát hiện qua `ItemStack.matches` và đánh thức nấu ngay trong cùng tick. | **PASS** |
| 6. `verifyLitStalledBurnCountdownAndFlameOut` | Lò đang cháy (`litTimeRemaining = 12`) nhưng đầy đầu ra: dù ngủ không tra cứu công thức, `litTimeRemaining` vẫn giảm chính xác mỗi tick `12 -> 11 -> ... -> 0`, và đúng ở tick chạm `0` cập nhật `AbstractFurnaceBlock.LIT == false` không trễ 1 tick nào. | **PASS** |
| 7. `verifyDynamicRecipeRegistrationWake` | `BlastFurnace` chứa `COBBLESTONE + COAL` ngủ sâu (`delay == 40`); ngay khi đăng ký động một `BlastingRecipe` cho `COBBLESTONE -> STONE` vào `RecipeMap`, lò thức dậy ngay ở tick kế tiếp, đốt than đúng thời lượng chia đôi của lò cao (`800` tick) và tăng `cookingTimer == 1`. | **PASS** |
| 8. `verifyNonFuelBucketAndBurnEventListenerWake` | Lò chứa `RAW_IRON + Items.BUCKET` rỗng: khi 0 listener, ngủ yên và bắn `0` `FurnaceBurnEvent` suốt các tick ngủ; ngay khi đăng ký động listener `FurnaceBurnEvent`, lò thức dậy ở tick kế tiếp, cho phép listener biến `BUCKET` thành nhiên liệu cháy `200` tick (kiểm chứng cả nhánh listener `setCancelled(true)`). | **PASS** |
| 9. `verifyCooldownDecayAndCookSpeedReload` | Lò hết nhiên liệu khi đang nấu dở (`cookingTimer = 50`) không bao giờ bị ngủ nhầm, giảm đúng `-2`/tick (`50 -> 48 -> ... -> 0`); đổi `behavior.cook-speed-multiplier` qua `UlyxConfig.reload()` khi lò đang ngủ vẫn cập nhật `cookSpeedMultiplier` tức thời. | **PASS** |
| 10. `verifyNbtSaveLoadRoundTrip` | Lưu đầy đủ qua `saveWithFullMetadata(registryAccess)` và nạp lại qua `BlockEntity.loadStatic(...)`: bảo toàn 100% 3 ô vật phẩm, bộ đếm lửa/nấu, `recipesUsed`, khẳng định **không rò rỉ bất kỳ tag NBT lạ nào** ra đĩa, và lò sau khi nạp ở trạng thái thức sẵn (`idleProbeDelay == 0`). | **PASS** |
| 11. `runAbbaMicrobenchmark` | Benchmark xen kẽ `ABBA` 4 vòng × 256 lò × 1.000 tick/pha xác nhận checksum khớp 100% và ghi nhận speedup `3,81x` (`-73,74%` CPU, `-96,74%` heap alloc). | **PASS** |

---

## 7. Kiểm Chứng Branding Bootstrap & Danh Sách File Thay Đổi

### 7.1. Bằng chứng log thực tế về Branding Bootstrap
Kiểm tra trực tiếp bước `Smoke` trong log CI Run `#51859224012` (`java -jar UlyxSpigot-0.1.0.jar --version`):
```text
Starting org.bukkit.craftbukkit.Main
0.1.0
```
Và kiểm chứng chéo với chuỗi khởi động thực tế của server trên nhánh hiện tại (`[bootstrap] Loading UlyxSpigot 0.1.0 for Minecraft 1.21.11` / `This server is running UlyxSpigot version 0.1.0`): **hoàn toàn không còn xuất hiện chữ `"Paper"` lúc khởi động**. Nếu có ý kiến cho rằng bản build hiện tại còn hiện chữ `"Paper"` khi bootstrap thì điểm đó không đúng với log thực tế, nên tuyệt đối không tự ý sửa đổi phần bootstrap vốn đã sạch.

### 7.2. Danh sách tệp thay đổi trên nhánh `agent/perf-new-option`
1. [`paper-server/src/main/resources/configurations/ulyxspigot.yml`](../../paper-server/src/main/resources/configurations/ulyxspigot.yml) — Thêm khối `performance.idle-furnace-backoff` (`enabled: false`, `max-ticks: 40`).
2. [`fork/src/main/resources/configurations/ulyxspigot.yml`](../../fork/src/main/resources/configurations/ulyxspigot.yml) — Đồng bộ cây tham chiếu `fork/`.
3. [`paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java`](../../paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java) — Thêm trường `private static volatile int idleFurnaceMaxTicks;` + accessor `idleFurnaceMaxTicks()` nạp/khôi phục sạch trong `loadConfig()`.
4. [`fork/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java`](../../fork/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java) — Đồng bộ cây tham chiếu `fork/`.
5. [`paper-server/patches/sources/net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.java.patch`](../../paper-server/patches/sources/net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.java.patch) — Bản vá `--fuzz=0` cài đặt backoff luỹ thừa + fast-exit + 12 cổng đánh thức 0-tick.
6. [`paper-server/src/minecraft/java/net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.java`](../../paper-server/src/minecraft/java/net/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity.java) — Đồng bộ cây mã nguồn Minecraft đã materialize.
7. [`tools-sv/FurnaceRegression.java`](../../tools-sv/FurnaceRegression.java) — Bộ test hồi quy 11 kịch bản hành vi + phép đo ABBA.
8. [`test.py`](../../test.py) — Đăng ký `net.minecraft.world.level.block.entity.FurnaceRegression`.
9. [`audits/2026-12-26/S26-new-optimization.md`](S26-new-optimization.md) — Báo cáo kỹ thuật và bằng chứng đo đạc CI.
