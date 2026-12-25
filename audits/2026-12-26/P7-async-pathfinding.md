# Kế hoạch Kiến trúc Sâu — Mục 5 ROADMAP: Async Pathfinding (& Ranh giới Sở hữu với Mục 6: Parallel World Ticking)

- **Vai trò:** S7 — Kiến trúc sư trưởng phụ trách Mục 5 (`Async Pathfinding`) và hợp đồng giao tiếp với Mục 6 (`Parallel World Ticking` — S15)
- ** Nền tảng đối chiếu:** UlyxSpigot `0.1.0` (`Minecraft Java 1.21.11`, `Paper #133`, commit tham chiếu `b654e3cf0867d4ef3fda698d7c6108f90061ef1e`)
- **Trạng thái repo `d:\UlyxSpigot`:** Chỉ đọc 100% (`git status` sạch, không sửa mã ở bước lập kế hoạch duyệt)

---

## 1. Hiện trạng trong UlyxSpigot 0.1.0 và Lý do Nhánh Cũ Đã Bị Gỡ Bỏ

Đối chiếu trực tiếp mã nguồn và bản vá hiện hành trong repo:

1. **Stub tương thích [`UlyxAsyncPathfinding.java`](file:///d:/UlyxSpigot/paper-server/src/main/java/org/ulyxspigot/ulyxspigot/async/UlyxAsyncPathfinding.java#L8-L34):**
   - `canOffload()` luôn trả `false` (`line 22-24`).
   - `reconfigure(boolean shouldEnable, int configuredThreads)` chỉ log cảnh báo một lần `"asynchronous.pathfinding.enabled is ignored: live-world path searches run on the tick thread."` (`line 14-20`).
   - `supply(Supplier<T>)` gọi `TickThread.ensureTickThread("Cannot run live-world pathfinding asynchronously")` rồi chạy đồng bộ (`line 26-29`).
   - Trong [`MinecraftServer.java.patch`](file:///d:/UlyxSpigot/paper-server/patches/sources/net/minecraft/server/MinecraftServer.java.patch#L70-L73), `stopServer()` hiện mới gọi `shutdown()` cho `UlyxAsyncDataSaving`, `UlyxAsyncMobSpawning`, `UlyxAsyncTracker` và `UlyxMetrics` — **chưa nối `UlyxAsyncPathfinding.shutdown()`**.
2. **Cấu hình đã nghỉ hưu trong [`UlyxConfig.java`](file:///d:/UlyxSpigot/paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java#L65-L66) và [`ulyxspigot.yml`](file:///d:/UlyxSpigot/paper-server/src/main/resources/configurations/ulyxspigot.yml#L17-L33):**
   - Hai khóa cũ `asynchronous.pathfinding.enabled` và `asynchronous.pathfinding.threads` (cùng `performance.ticking.entity.ticksBetweenGeneralPathCreation`) nằm trong danh sách cảnh báo nghỉ hưu tại [`UlyxConfig.java:415-429`](file:///d:/UlyxSpigot/paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java#L415-L429) và đã rút khỏi `ulyxspigot.yml` (đối chiếu [`UNIVERSE.md:30,36`](file:///d:/UlyxSpigot/UNIVERSE.md#L30-L36), [`PERFORMANCE.md:90-92`](file:///d:/UlyxSpigot/PERFORMANCE.md#L90-L92)).
3. **Tối ưu đồng bộ hiện có trong [`PathFinder.java.patch`](file:///d:/UlyxSpigot/paper-server/patches/sources/net/minecraft/world/level/pathfinder/PathFinder.java.patch#L21-L280) ([`PathFinder.java`](file:///d:/UlyxSpigot/paper-server/src/minecraft/java/net/minecraft/world/level/pathfinder/PathFinder.java#L39-L191)):**
   - Ràng buộc cứng `TickThread.ensureTickThread(mob, "Cannot run live-world pathfinding asynchronously")` tại `PathFinder.java:46`.
   - Đã tối ưu vòng lặp A* đồng bộ: thay `List<Entry<Target, BlockPos>>` bằng hai mảng song song `BlockPos[] positions` / `Target[] goals`, không tính lại `neighbor.h` khi nút đã nằm trong `openSet`, và dùng `selectBest(...)` + `Collections.reverse(nodes)` để chỉ cấp phát một `Path` duy nhất cho đích thắng cuộc.
4. **Vì sao tuyệt đối không được chạy `NodeEvaluator` gốc trên dữ liệu world sống từ worker thread:**
   Kiểm tra bytecode & mã giải nén Vineflower 1.11.2 của Paper #133 chỉ ra **6 điểm rò rỉ dữ liệu sống/race trực tiếp** nếu đẩy `PathFinder.findPath(PathNavigationRegion, Mob, ...)` nguyên bản sang worker:
   - **`ServerLevel.pathTypesByPosCache` (`PathTypeCache` không đồng bộ):** `PathfindingContext.<init>` (`PathfindingContext.java:19-21`) tự động lấy `serverLevel.getPathTypeCache()` ([`ServerLevel.java:285,2592`](file:///d:/UlyxSpigot/paper-server/src/minecraft/java/net/minecraft/server/level/ServerLevel.java#L285)). `PathTypeCache` dùng hai mảng thường `long[4096] positions` và `PathType[4096] pathTypes` không khóa/không `volatile`, trong khi tick thread gọi `invalidate(pos)` mỗi khi block đổi ([`ServerLevel.java:1808`](file:///d:/UlyxSpigot/paper-server/src/minecraft/java/net/minecraft/server/level/ServerLevel.java#L1808)). Đọc/ghi chéo thread gây cặp `(pos, pathType)` bị xé (torn entry) hoặc `NullPointerException`.
   - **Đột biến trực tiếp `Mob.pathfindingMalus` (`EnumMap` không thread-safe):** `AmphibiousNodeEvaluator.prepare/done` (`AmphibiousNodeEvaluator.java:21-35`) và `Sniffer.onPathfindingStart/Done` (`Sniffer.java:105-114`, gọi từ `WalkNodeEvaluator.prepare/done` tại `WalkNodeEvaluator.java:44,49`) ghi đè `mob.setPathfindingMalus(PathType.WATER / WALKABLE / WATER_BORDER, ...)` ngay trên thực thể `Mob` sống!
   - **Truy cập `Mob.getRandom()` (`LegacyRandomSource` có `ThreadingDetector`):** `FlyNodeEvaluator.iteratePathfindingStartNodeCandidatePositions` (`FlyNodeEvaluator.java:337`) gọi `mob.getRandom()` khi mob bay nhỏ (`size < 1.0`, như Bee/Allay/Parrot) kẹt ở ô xuất phát — gọi khác thread sẽ ném `ThreadingDetector` crash ngay lập tức.
   - **Đọc trực tiếp `ChunkAccess[][]` sống trong `PathNavigationRegion`:** `PalettedContainer.set/getAndSet` (`PalettedContainer.java:243-260`) sửa tại chỗ `SimpleBitStorage` (`long[]`) và `LinearPalette`/`HashMapPalette` khi không cần `onResize`. Giữ `LevelChunk` sống sang worker vừa gây data race trên bảng mã block, vừa neo chunk đã unload trên heap.
   - **Đọc `BlockEntity` và `Entity`/`ItemStack` sống khi tính va chạm `VoxelShape`:** `WalkNodeEvaluator.getFloorLevel` (`WalkNodeEvaluator.java:216`) và `WalkNodeEvaluator.hasCollisions` (`WalkNodeEvaluator.java:378` → `CollisionGetter.noCollision(mob, box)`) đi qua `MovingPistonBlock.getCollisionShape` (`MovingPistonBlock.java:98` gọi `level.getBlockEntity(pos)`), `ShulkerBoxBlock.getShape` (`ShulkerBoxBlock.java:163` gọi `level.getBlockEntity(pos)`), `EntityCollisionContext` (`EntityCollisionContext.java:36-41` đọc `mob.getMainHandItem()`), `PowderSnowBlock.getCollisionShape` (`PowderSnowBlock.java:148` đọc `mob.getItemBySlot(EquipmentSlot.FEET)`), và `WorldBorder`.
   - **Gọi Bukkit Event trong `PathNavigation.createPath`:** Paper vá `EntityPathfindEvent` + kiểm tra `WorldBorder` ngay bên trong `PathNavigation.createPath(Set<BlockPos>, Entity, ...)` (`PathNavigation.java:165-183`). `PaperEventManager` bắt buộc event chạy đồng bộ trên luồng sở hữu.

---

## 2. Phân Loại Toàn Diện Call-Site Tìm Đường trên Minecraft 1.21.11 Paper #133

Quét toàn bộ hằng số bytecode (`constant pool` + `javap -c`) trên JAR server Paper #133 (`SHA-256: 266aa45b...`) xác định chính xác: **36 lớp** tham chiếu `createPath`, **6 lớp** tham chiếu `findPath`/`findPathToPois`, **3 lớp** tham chiếu `recomputePath`, và **55 lớp (66 call-site)** tham chiếu `PathNavigation#moveTo`.

### 2.1. Nhóm S (`MUST_SYNC`) — Bắt buộc chạy đồng bộ trên Owning Tick Thread (0-tick latency)

Mọi lời gọi trực tiếp `PathNavigation.createPath(...)`, `PathFinder.findPath(...)`, `AcquirePoi.findPathToPois(...)`, và lời gọi `moveTo` có kiểm tra kết quả tức thì để ra quyết định không thể quay lui **bắt buộc giữ nguyên đường đồng bộ**:

| Phân nhóm | Lớp & Phương thức thật (Paper 1.21.11 #133) | Lý do kỹ thuật bắt buộc chạy đồng bộ trên owning thread |
| --- | --- | --- |
| **API Plugin công khai (Bukkit / Paper)** | [`PaperPathfinder.java:52-64`](file:///d:/UlyxSpigot/paper-server/src/main/java/com/destroystokyo/paper/entity/PaperPathfinder.java#L52-L64) (`findPath(Location)`, `findPath(Entity)`); [`Pathfinder.java:99-102,163-166`](file:///d:/UlyxSpigot/paper-api/src/main/java/com/destroystokyo/paper/entity/Pathfinder.java#L99-L102) (`moveTo(Location, double)`, `moveTo(Entity, double)`) | Hợp đồng API trả về `@Nullable PathResult` hoặc `boolean` ngay cho plugin trong cùng frame. `Pathfinder#moveTo(Location, speed)` là `default` method gọi `findPath(loc)` rồi `moveTo(PathResult, speed)`. Trả `null` tạm hay `Path` rỗng giả sẽ phá vỡ plugin đọc `getPoints()`, `canReachFinalPoint()`, hoặc nhánh fallback `if (!pathfinder.moveTo(...))`. |
| **Chọn & chiếm giữ POI tức thì (Villager / Brain)** | `AcquirePoi.create` → `AcquirePoi.findPathToPois` (`AcquirePoi.java:103-117,128-141`) | Chạy A* đa đích tới tối đa 5 POI ứng viên (`PoiAccess.findNearestPoiPositions`), kiểm tra ngay `path != null && path.canReach()` để rút `BlockPos target = path.getTarget()` và **chiếm slot nguyên tử** qua `poiManager.take(...)` + ghi `MemoryModuleType` + phát gói hạt, hoặc phạt toàn bộ ứng viên vào `JitteredLinearRetry` (`40..400` tick). Nếu trả trễ, nhiều Villager sẽ tranh chấp cùng 1 giường/trạm nghề hoặc tự khóa retry 20 giây. |
| **Cảm biến giường & tìm nhà Villager** | `NearestBedSensor.doTick` (`NearestBedSensor.java:62-72`); `SetClosestHomeAsWalkTarget.create` (`SetClosestHomeAsWalkTarget.java:60-72`); `VillagerMakeLove.tryToGiveBirth` → `takeVacantBed` → `canReach` (`VillagerMakeLove.java:67,95-103`); `YieldJobSite.nearbyWantsJobsite` → `canReachPos` (`YieldJobSite.java:45,74,81-83`) | `VillagerMakeLove` gọi `createPath` ngay trong callback predicate của `PoiManager.take` ở đúng tick sinh con để quyết định đẻ Villager con hay hủy sinh (phát hạt giận dữ `byte 13`). `YieldJobSite` dùng `canReachPos` trong `Stream.filter` để nhường `POTENTIAL_JOB_SITE` ngay trong tick cho Villager đứng cạnh. |
| **Vị từ khả thi chiến đấu / di chuyển & Blacklist dài hạn** | `TargetGoal.canAttack` → `canReach` (`TargetGoal.java:96-127`, khi `mustReach=true`); `LongJumpToRandomPos.pickCandidate` (`LongJumpToRandomPos.java:157-163`); `PrepareRamNearestTarget.calculateRammingStartPosition` (`PrepareRamNearestTarget.java:163-166`); `ShootTongue.canPathfindToTarget` (`ShootTongue.java:58,137-140`); `Sniffer.canDig` (`Sniffer.java:247-271`); `TransportItemsBetweenContainers.hasValidTravellingPath` (`TransportItemsBetweenContainers.java:342-348`) | Đều đọc ngay `path.canReach()`, `path.getEndNode()` hoặc `path.getDistToTarget()`: `TargetGoal` quyết định bắn `EntityTargetEvent`; `LongJumpToRandomPos` dùng **logic đảo** (`path == null \|\| !path.canReach()` mới nhảy xa — trả `null` giả sẽ làm Goat/Frog nhảy vào mọi ô kề bên); `ShootTongue` blacklist mục tiêu 100 tick; `TransportItemsBetweenContainers` (Copper Golem vận chuyển đồ 1.21.11) blacklist rương vào `UNREACHABLE_TRANSPORT_BLOCK_POSITIONS` suốt **6.000 tick** nếu `path` sai! |
| **Quét hoa / cờ Raid / cửa làng & Ong về tổ** | `Bee$BeePollinateGoal.findNearbyFlower` (`Bee.java:1225`, blacklist hoa 600 tick); `Bee$BeeGoToHiveGoal.pathfindDirectlyTowards` (`Bee.java:825-830`, gọi `moveTo(DDDID)Z` với multiplier `10.0F` rồi đọc ngay `getPath().canReach()`, nếu `false` gọi `dropAndBlacklistHive()`!); `Raider$ObtainRaidLeaderBannerGoal.canUse` (`Raider.java:360`, blacklist banner 600 tick); `MoveThroughVillageGoal.canUse` (`MoveThroughVillageGoal.java:86,95,106`, bật/tắt `setCanOpenDoors` tạm thời và duyệt `path.getNode(i)` tìm cửa gỗ ngay tại chỗ) | Mọi điểm này đều đọc cấu trúc `Node` hoặc `canReach()` ngay dòng lệnh kế tiếp để ghi vào bộ nhớ cấm (blacklist). Đặc biệt `BeeGoToHiveGoal.pathfindDirectlyTowards` là **điểm gọi duy nhất trong toàn bộ game** của overload 5 tham số `PathNavigation.moveTo(double, double, double, int, double)`: giữ overload 5 tham số này chạy đồng bộ sẽ bảo vệ 100% logic ong tìm tổ mà không cần vá lớp `Bee`. |
| **Khởi tạo Goal / Patrol Leader / Command / Test** | `MeleeAttackGoal.canUse` (`MeleeAttackGoal.java:45`, có cooldown 20 tick); `AvoidEntityGoal.canUse` (`AvoidEntityGoal.java:85`); `PatrollingMonster$LongDistancePatrolGoal.tick` (`PatrollingMonster.java:178`, leader phát tọa độ `setPatrolTarget` cho đồng đội hoặc nghỉ 200 tick tùy kết quả `moveTo`); `DebugPathCommand.fillBlocks` (`DebugPathCommand.java:39`, lệnh `/debugpath`); `GameTestHelper`; `AbstractHorse.followMommy` (`AbstractHorse.java:553`); `Fox$FoxPounceGoal.canUse` (`Fox.java:1129`) | Cần kết quả quyết định trạng thái tức thì (`canUse` chiếm `Goal.Flag.MOVE`, leader truyền lệnh tuần tra, hoặc lệnh admin báo lỗi Brigadier `ERROR_NO_PATH` / `ERROR_NOT_COMPLETE`). |

### 2.2. Nhóm A1 (`ASYNC_ELIGIBLE_PHASE_1`) — Cho phép kết quả trễ 1–2 tick an toàn ngay từ Đợt 1

Kiểm tra bytecode `javap -c` chứng minh **tất cả các điểm nóng tìm đường lặp lại tần suất cao nhất trong gameplay tự nhiên** không đọc `getPath()` ngay sau lời gọi và hoàn toàn chịu được độ trễ 1–2 tick:

1. **Tính lại đường phản ứng theo cập nhật block (`ServerLevel.sendBlockUpdated` → `PathNavigation.recomputePath`):**
   - Call-site: [`ServerLevel.java:1819,1832`](file:///d:/UlyxSpigot/paper-server/src/minecraft/java/net/minecraft/server/level/ServerLevel.java#L1819-L1832) và nhánh trễ `hasDelayedRecomputation` trong `PathNavigation.tick()` (`PathNavigation.java:108-119,262-264`, `FlyingPathNavigation.java:47-49`).
   - Đặc tính: Kiểu trả về `void`. Khi piston đẩy/kéo, cửa đóng/mở, nước/lava chảy hoặc người chơi đặt/phá block cạnh khu mob đông, `sendBlockUpdated` có thể kích hoạt `recomputePath()` đồng loạt cho hàng chục mob trong cùng 1 tick. Chuyển `recomputePath()` sang chụp snapshot giới hạn + worker nền giúp triệt tiêu gai MSPT đồng bộ này.
2. **Đuổi theo thực thể di chuyển (`PathNavigation.moveTo(Entity, double)` — 20 call-site trên toàn server):**
   - Bytecode xác nhận **19/20 call-site thực hiện lệnh `pop` (bỏ qua hoàn toàn boolean trả về)**: `TemptGoal.navigateTowards`, `FollowOwnerGoal.tick`, `FollowParentGoal.tick`, `BreedGoal.tick`, `FollowMobGoal.tick`, `OcelotAttackGoal.tick`, `RangedAttackGoal.tick`, `RangedBowAttackGoal.tick`, `RangedCrossbowAttackGoal.tick`, nhóm hành vi giáo mới của 1.21.11 (`SpearApproach.tick`, `SpearAttack.tick`, `SpearUseGoal.tick`), `Fox$StalkPreyGoal.tick`, `Fox$FoxSearchForItemsGoal.start/tick`, `Dolphin$DolphinSwimWithPlayerGoal.tick`, `Dolphin$PlayWithItemsGoal`, `AbstractSchoolingFish.pathToLeader`, `Panda$PandaSitGoal`.
   - Call-site thứ 20 duy nhất kiểm tra boolean là `MeleeAttackGoal.tick()` (`MeleeAttackGoal.java:106`): khi trả `false` chỉ cộng thêm `+15` tick vào `ticksUntilNextPathRecalculation`. Khi yêu cầu async hợp lệ được nhận vào hàng đợi (chunk đích đã nạp, qua `WorldBorder` & `EntityPathfindEvent`), `moveTo(Entity, double)` trả `true` để mob tiếp tục trượt mượt theo `this.path` hiện có thêm 1 tick trong lúc chờ đường mới; nếu worker trả về thất bại, callback trên tick thread mới tăng `pathfindFailures++` và ghi `lastFailure = MinecraftServer.currentTick` để kích hoạt đúng cơ chế phạt 40 tick sau 10 lần thất bại của Paper (`PathNavigation.java:216,226-227`).
3. **Di chuyển tuần hành / lang thang theo tọa độ (`PathNavigation.moveTo(double, double, double, double)` — 35/37 call-site dùng `pop`):**
   - Bao gồm: `RandomStrollGoal.start` (và mọi lớp con `WaterAvoidingRandomStrollGoal`, `WaterAvoidingRandomFlyingGoal`), `PanicGoal.start`, `FleeSunGoal.start`, `MoveToBlockGoal.moveMobToBlock` & `MoveToBlockGoal.tick` (mỗi 40 tick), `MoveTowardsTargetGoal.start`, `MoveTowardsRestrictionGoal.start`, `PathfindToRaidGoal.tick` (Raider tiến về tâm Raid), `Raider$RaiderMoveThroughVillageGoal.start/tick`, `BreathAirGoal`, `FollowBoatGoal`, `LlamaFollowCaravanGoal`, `RunAroundLikeCrazyGoal`, `SpearAttack`/`SpearRetreat`/`SpearUseGoal`, `Bee.pathfindRandomlyTowards`, `BeePollinateGoal.canBeeUse`, `CatRelaxOnOwnerGoal`, `DolphinSwimToTreasureGoal`, `TurtleGoHomeGoal`/`TurtleTravelGoal`, `DrownedGoToWaterGoal`/`DrownedSwimUpGoal`, `WanderingTrader$WanderToPositionGoal`, `PathfinderMob.closeRangeLeashBehaviour`, và nhánh `StrollThroughVillageGoal.moveRandomly()`.
   - Hai ngoại lệ duy nhất kiểm tra boolean của `moveTo(DDDD)Z` là `PatrollingMonster$LongDistancePatrolGoal.tick` (giữ đồng bộ ở Đợt 1 bằng điều kiện `!(this.mob instanceof PatrollingMonster)`) và `StrollThroughVillageGoal.tick` (`StrollThroughVillageGoal.java:64` — giữ đồng bộ hoặc xử lý tương thích nhờ đặt trước `this.targetPos = wantedPos`).

#### Giải quyết bài toán sống còn của Goal State Machine khi `this.path` đang chờ Worker (Tránh cả lỗi hủy Goal sớm lẫn lỗi NPE)

Trong [`Mob.java:818-836`](file:///d:/UlyxSpigot/paper-server/src/minecraft/java/net/minecraft/world/entity/Mob.java#L818-L836) (`serverAiStep`), thứ tự mỗi tick là: `sensing.tick()` → `targetSelector` → `goalSelector` → `navigation.tick()` → `customServerAiStep` → `controls`.
Ở tick `T`, `RandomStrollGoal.start()` gọi `navigation.moveTo(...)`. Sang tick `T+1`, `goalSelector` gọi `RandomStrollGoal.canContinueToUse()` (`RandomStrollGoal.java:68`: `return !this.mob.getNavigation().isDone() && ...`).
- Nếu `this.path == null` và `isDone()` trả `true` → **mọi Goal tuần hành/hoảng loạn/đi theo chủ sẽ tự gọi `stop()` ngay ở tick `T+1`**, hủy luôn yêu cầu async vừa gửi!
- Ngược lại, nếu chỉ sửa `isDone()` trả `false` khi `this.path == null` mà không sửa `PathNavigation.tick()` → dòng `PathNavigation.java:282` (`this.path.getNextEntityPos(this.mob)`) sẽ **ném `NullPointerException`**!
- Nếu gán một đối tượng `Path` rỗng giả tạo vào `this.path` (cách làm của một số fork cũ) → plugin gọi `Mob#getPathfinder().getCurrentPath()` ([`PaperPathfinder.java:46,115,143`](file:///d:/UlyxSpigot/paper-server/src/main/java/com/destroystokyo/paper/entity/PaperPathfinder.java#L46)), `shouldRecomputePath` (`PathNavigation.java:447`) hoặc `DebugSubscriptions.ENTITY_PATHS` ([`Mob.java:1665`](file:///d:/UlyxSpigot/paper-server/src/minecraft/java/net/minecraft/world/entity/Mob.java#L1665)) sẽ gặp trạng thái `Path` hỏng!

**Thiết kế chuẩn cho UlyxSpigot:**
1. **`getPath()` giữ nguyên trả về `this.path` thật** (`null` nếu chưa có đường hoàn chỉnh; tuyệt đối không tạo `Path` giả). Nhờ đó `PaperPathfinder.hasPath()` (`this.entity.getNavigation().getPath() != null && !...isDone()`) luôn an toàn 100% cho plugin.
2. **Thu hoạch kết quả sớm ở đầu `Mob.serverAiStep()`** (trước `targetSelector`/`goalSelector`) **và** đầu `PathNavigation.tick()`: một yêu cầu gửi ở tick `T` thường được worker tính xong ngay trong khoảng nghỉ giữa hai tick (~35–45 ms), nên đầu tick `T+1` `this.path` thật đã sẵn sàng **trước khi** `Goal.canContinueToUse()` chạy (độ trễ hiệu dụng = 1 tick, không lỡ nhịp Goal).
3. **Khi worker bận tới tick `T+2`:** `PathNavigation.isDone()` trả `(this.path == null || this.path.isDone()) && !this.hasActivePendingAsync()`, giữ Goal không bị hủy oan trong tối đa `max-pending-ticks` (mặc định `2` tick); đồng thời bên trong `PathNavigation.tick()` (`PathNavigation.java:266,281`) và `FlyingPathNavigation.tick()` (`FlyingPathNavigation.java:51,63`) kiểm tra tường minh `if (this.path != null && !this.path.isDone())` trước khi đọc `this.path`, loại bỏ hoàn toàn nguy cơ NPE. Quá `max-pending-ticks` mà worker chưa xong thì yêu cầu tự hết hạn (expire) trên tick thread để mob không bao giờ kẹt trạng thái chờ vô hạn.

### 2.3. Nhóm A2 (`DEFERRED_PHASE_2`) — Hoãn có chủ đích sang Đợt 2

- **`MoveToTargetSink` (`MoveToTargetSink.java:46-64,113-138`)** của hệ `Brain` (Villager, Piglin, Hoglin, Goat, Frog, Allay, Warden, Creaking...): `checkExtraStartConditions()` gọi `tryComputePath` đồng bộ để quyết định xóa ngay `MemoryModuleType.WALK_TARGET`, gán `CANT_REACH_WALK_TARGET_SINCE`, hoặc tính điểm lùi `DefaultRandomPos.getPosTowards`, rồi `start()` ghi `MemoryModuleType.PATH` vào `Brain`. Hơn nữa, UlyxSpigot đã có `performance.dynamic-brain` ([`UlyxDab.java`](file:///d:/UlyxSpigot/paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxDab.java)) giảm nhịp `Brain.tick` ở xa. Tách `MoveToTargetSink` đòi hỏi thêm trạng thái chờ nội bộ trong `Behavior` để không xóa nhầm `WALK_TARGET`, nên hoãn sang Đợt 2 sau khi Đợt 1 có số đo thực tế.

---

## 3. Thiết Kế `ImmutablePathRegionSnapshot` & `MobPathSnapshot` (Chụp Giới Hạn Trên Tick Thread)

### 3.1. Tiền kiểm đồng bộ trước khi chụp (Zero-Waste Gate trên Owning Tick Thread)

Trước khi tốn dù chỉ 1 byte cho snapshot, luồng tick của `ServerLevel` thực hiện tuần tự:
1. Kiểm tra điều kiện gốc của `PathNavigation`: `!targets.isEmpty()`, `mob.getY() >= level.getMinY()`, `this.canUpdatePath()`, mob còn sống/hợp lệ (`mob.isAlive() && !mob.isRemoved() && mob.valid`).
2. Với `GroundPathNavigation`: tra `LevelChunk targetChunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4)`. Nếu `targetChunk == null` → trả `false` ngay (không chụp). Nếu `!canPathToTargetsBelowSurface` → tính luôn `pos = findSurfacePosition(targetChunk, pos, reachRange)` trên tick thread (`GroundPathNavigation.java:47-55`).
3. Khử trùng lặp yêu cầu: nếu `this.path != null && !this.path.isDone() && targets.contains(this.targetPos)` (khi không phải `recomputePath`), hoặc `this.pendingAsync != null && this.pendingAsync.matches(targets, reachRange)` → bỏ qua ngay, không chụp lại.
4. **Kiểm tra `WorldBorder.isWithinBounds(possibleTarget)` và bắn `EntityPathfindEvent` đồng bộ trên owning tick thread** (`PathNavigation.java:165-183`). Nếu plugin cancel hết tập đích → kết thúc ngay với chi phí chụp = 0.

### 3.2. Co gọn Bounding Box (`CaptureBounds`) & Cắt tỉa Section Dọc

Trong vanilla (`PathNavigation.java:186-188`), `PathNavigationRegion` luôn quét hình lập phương tâm `centerPos`, bán kính `i = (int)(followRange + regionOffset)` (ví dụ Zombie `followRange = 35`, `regionOffset = 16` → bán kính `51` block, phủ `7x7 = 49` chunk × `24` section dọc = `1.176` section dù mục tiêu chỉ cách 8 block!).

`ImmutablePathRegionSnapshot` giới hạn chặt cả 3 chiều nhưng **giữ nguyên kết quả A***:
- **Bán kính ngang (`horizontalRadius`):** `int r = Math.min(maxCaptureRadiusBlocks, (int)Math.ceil(followRange) + regionOffset)` (với `maxCaptureRadiusBlocks` mặc định `48`, cấu hình `16..64`). Nếu một mob boss tùy chỉnh có `followRange > maxCaptureRadiusBlocks` và đích nằm ngoài hộp `maxCaptureRadiusBlocks`, yêu cầu tự động chuyển về đường đồng bộ để không cắt cụt tầm nhìn của boss.
- **Cắt tỉa section dọc (`minSectionY .. maxSectionY`):**
  - Trong `PathFinder.findPath` (`PathFinder.java:99,109`), A* không bao giờ mở rộng nút có `distanceTo(start) >= followRange`. Tuy nhiên `WalkNodeEvaluator.getStart()` (khi mob đang rơi trên không) hoặc `tryFindFirstNonWaterBelow` (`WalkNodeEvaluator.java:75,342`) có thể dò thẳng xuống mặt đất bên dưới chân mob.
  - Trên tick thread, xác định nhanh `floorProbeY` ngay tại cột `(mobBlockX, mobBlockZ)` (tối đa vài phép đọc trên 1 chunk nơi mob đang đứng), sau đó kẹp:
    - `minBlockY = Math.max(level.getMinY(), Math.min(floorProbeY - 2, center.getY() - r - mob.getMaxFallDistance() - 2))`
    - `maxBlockY = Math.min(level.getMaxY(), center.getY() + r + Mth.ceil(mob.getBbHeight()) + 2)`
  - Số section dọc cần xét mỗi cột chunk giảm từ **24 section** (`-64..319`) xuống chỉ còn **4–6 section**!

### 3.3. Biểu diễn dữ liệu trong `ImmutablePathRegionSnapshot`: Vì sao dùng Hybrid `SectionSnapshot` thay vì chỉ Bitpack `PathType`

> **Lưu ý tên lớp thật trên Minecraft 1.21.11 Paper #133:** Enum `BlockPathTypes` cũ đã được Mojang đổi tên thành `net.minecraft.world.level.pathfinder.PathType` (gồm 29 hằng số tại `PathType.java:3-32`). Trong khi đó, `BlockStateBase.isPathfindable(PathComputationType)` trên 1.21.11 là hàm thuần của riêng `BlockState` (không còn nhận `BlockGetter`/`BlockPos` như các bản cũ; đối chiếu [`SnowLayerBlock.java:43`](file:///d:/UlyxSpigot/paper-server/src/minecraft/java/net/minecraft/world/level/block/SnowLayerBlock.java#L43)).

**So sánh hai hướng biểu diễn:**
1. **Nếu chỉ bitpack `PathType` (5 bit/ô = 2.560 byte/section) ngay trên tick thread:**
   - *Thất bại về CPU:* Tính trước `getPathTypeFromState` cho toàn bộ `5x5x5 = 125` section (`512.000` block) trên tick thread tốn thời gian gấp hàng chục lần bản thân thuật toán A* (vốn chỉ thăm ~100–400 nút = ~1.500 ô)!
   - *Thiếu dữ liệu vật lý bắt buộc:* `WalkNodeEvaluator` không chỉ đọc `PathType`, mà còn gọi:
     - `getFloorLevel` (`WalkNodeEvaluator.java:216`): đọc `blockState.getCollisionShape(level, pos).max(Axis.Y)` để phân biệt độ cao bước chân trên slab (`0.5`), snow layer (`0.125..1.0`), farmland (`0.9375`), soul sand (`0.875`), honey, mud, cầu thang, hàng rào (`1.5`);
     - `hasCollisions(AABB)` (`WalkNodeEvaluator.java:378` → `BlockCollisions.java:89-99`): kiểm tra giao cắt `VoxelShape` 3D cho cửa/hàng rào và khi mob có `bbWidth < 1.0F` nhảy lên bậc (`tryJumpOn`);
     - `FluidState` (`WalkNodeEvaluator.java:63,209`, `SwimNodeEvaluator.java:96`): kiểm tra `Fluids.WATER.getSource(false)` và `FluidTags.WATER`.
2. **Thiết kế chuẩn — Hybrid `SectionSnapshot` bất biến + `WorkerPathTypeCache` lười trên worker:**
   Mỗi ô trong lưới section 3D `[chunkCountX][chunkCountZ][sectionCountY]` của `ImmutablePathRegionSnapshot` là một `SectionSnapshot` **không giữ bất kỳ tham chiếu nào tới `LevelChunk`, `LevelChunkSection`, `PalettedContainer` sống hay `BlockEntity`**:
   - `UNLOADED_SECTION` (singleton): đại diện cho chunk chưa nạp (`getChunkNow == null`). `getBlockStateIfLoaded` trả `null` → evaluator trả `PathType.BLOCKED`, khớp 100% bản vá `"Do not load chunks during pathfinding"` của Paper (`WalkNodeEvaluator.java:480-482`, `PathNavigationRegion.java:89-92`).
   - `AIR_SECTION` (singleton, **0 byte cấp phát**): dùng khi `section.hasOnlyAir()` (`section.nonEmptyBlockCount == 0`, chiếm ~50–65% số section trên mặt đất). Trả tức thì `Blocks.AIR.defaultBlockState()` và `Fluids.EMPTY.defaultFluidState()`.
   - `SingleStateSection(BlockState state)` (**16 byte, 0 copy mảng**): dùng khi `section.states.data.configuration().bitsInMemory() == 0` (ví dụ section đặc toàn `STONE` dưới lòng đất hoặc đặc toàn `WATER` dưới biển).
   - `PalettedSectionCopy(int bits, BitStorage immutableStorageCopy, BlockState[] fastPaletteCopy)` (hoặc `PalettedContainer.Data<BlockState> dataCopy` qua `section.states.data.copy()` tại `PalettedContainer.java:484-486`):
     - Sao chép độc lập mảng `long[]` (`~2 KB` cho section 4-bit thông thường, `System.arraycopy` mất ~80 ns trong L1 cache) và mảng `BlockState[]` của bảng màu (`BlockState` là singleton bất biến toàn cục trong registry Minecraft).
     - Worker đọc trực tiếp `BlockState` với độ phức tạp $O(1)$ không khóa, tuyệt đối không bị ảnh hưởng khi tick thread gọi `LevelChunkSection.setBlockState` sau đó.
   - **Bảng hình va chạm động tách rời `BlockEntity` (`Long2ObjectMap<VoxelShape> dynamicShapes`):**
     - Khi quét từng `LevelChunk` trên tick thread, nếu `!chunk.getBlockEntities().isEmpty()`, chỉ kiểm tra các `BlockEntity` nằm trong `CaptureBounds`: nếu là `PistonMovingBlockEntity` (`MovingPistonBlock.java:98`) hoặc `ShulkerBoxBlockEntity` (`ShulkerBoxBlock.java:163`), gọi `state.getCollisionShape(chunk, bePos)` **ngay trên tick thread** để thu `VoxelShape` (đối tượng giá trị bất biến!) rồi lưu vào `dynamicShapes` (99,9% trường hợp không có piston đang trượt/shulker đang mở → dùng singleton `Long2ObjectMaps.emptyMap()`, **0 cấp phát**!).
     - Trên worker, `ImmutablePathRegionSnapshot.getBlockEntity(BlockPos)` **luôn trả `null`** (0 rò rỉ `BlockEntity`), còn hàm truy vấn `getCollisionShape(state, pos, context)` tra `dynamicShapes` trước khi rơi về hình va chạm tĩnh đã cache sẵn trong `BlockStateBase.Cache`!

### 3.4. Chia sẻ `SectionSnapshot` Nội Bộ Tick & Ngân Sách Thời Gian Mềm (`capture-budget-microseconds`)

Áp dụng đúng triết lý đã kiểm chứng của Mục 1 ROADMAP (`Shared Tracker Snapshot` trong [`UlyxAsyncTracker.java:50-67`](file:///d:/UlyxSpigot/paper-server/src/main/java/org/ulyxspigot/ulyxspigot/async/UlyxAsyncTracker.java#L50-L67)) và `PlayerSaveBudget`:
1. **Cache `SectionSnapshot` cục bộ theo từng `ServerLevel` trong 1 tick (`ServerLevel.ulyxTickSectionSnapshots` — `Long2ObjectOpenHashMap<SectionSnapshot>`):**
   - Khóa bởi `SectionPos.asLong(chunkX, sectionY, chunkZ)`.
   - Nếu 20 Zombie trong cùng khu farm cùng gọi `moveTo`/`recomputePath` ở tick `T`, section `(cx, cy, cz)` **chỉ được clone `long[]` đúng 1 lần duy nhất**; 19 Zombie còn lại tái sử dụng cùng tham chiếu `PalettedSectionCopy` bất biến!
   - Khi `ServerLevel.sendBlockUpdated(pos, ...)` chạy giữa tick ([`ServerLevel.java:1802`](file:///d:/UlyxSpigot/paper-server/src/minecraft/java/net/minecraft/server/level/ServerLevel.java#L1802)), xóa ngay khóa `SectionPos.asLong(pos)` khỏi `ulyxTickSectionSnapshots` để mọi snapshot chụp sau thời điểm sửa block thấy ngay dữ liệu mới. Cuối `ServerLevel.tick(...)`, `ulyxTickSectionSnapshots.clear()` giải phóng toàn bộ tham chiếu ngay lập tức (không giữ qua tick sau).
2. **Ngân sách chụp mỗi world mỗi tick (`capture-budget-microseconds`, mặc định `750 µs`):**
   - Biến đếm `ulyxPathCaptureSpentNanos` đặt trên từng instance `ServerLevel` (reset về `0` đầu `ServerLevel.tick`), luôn cho phép **tối thiểu 1 lượt chụp mỗi tick** để đảm bảo tiến độ.
   - Khi `ulyxPathCaptureSpentNanos >= captureBudgetNanos` hoặc hàng đợi hữu hạn `ArrayBlockingQueue<PathTask>(maxQueueSize)` đã đầy:
     - Tuyệt đối **không chặn (block) tick thread** và không cố chụp thêm snapshot;
     - Với `recomputePath()` hoặc `moveTo` khi mob đang có `this.path` còn đi được → đặt `this.hasDelayedRecomputation = true` (hoặc dời sang chu kỳ Goal kế tiếp), tránh dồn tải ngược về tick thread!
3. **Mạch ngắt thích ứng `Admission` (học từ `UlyxAsyncTracker.Admission`, `UlyxAsyncTracker.java:28-47`):**
   - Mỗi cửa sổ 20 tick, nếu quá một nửa số yêu cầu async bị hết hạn (`expired * 2 > completed`) do thiếu CPU core, `Admission` tạm nghỉ offload trong `20` tick để không tốn chi phí chụp snapshot vô ích khi máy chủ đang bão hòa toàn bộ core.

### 3.5. `MobPathSnapshot` & Bộ Đánh Giá Nút Thuần Bản Chụp (`SnapshotNodeEvaluators`) trên Worker

Worker hoàn toàn không nhận tham chiếu `Mob` mà chỉ nhận record bất biến `MobPathSnapshot`:
- Tọa độ & hình học: `mobX, mobY, mobZ`, `BlockPos mobBlockPos`, `AABB boundingBox`, `float bbWidth, bbHeight`, `int entityWidth, entityHeight, entityDepth`, `float maxUpStep`, `int maxFallDistance`, `float fallDistance`.
- Trạng thái vật lý & va chạm: `boolean onGround, inWater, inLiquid, isPassenger, descending, canStandOnWater, canStandOnLava, canWalkOnPowderSnow`.
- Thông số môi trường tĩnh tại thời điểm chụp: `int minY, height, seaLevel`, `WorldBorderBounds(double minX, double minZ, double maxX, double maxZ)`.
- Bảng trọng số `float[] malusByPathType` (kích thước `PathType.values().length = 29`): sao chép trên tick thread từ `mob.getPathfindingMalus(type)` sau khi áp quy tắc tạm thời của `AmphibiousNodeEvaluator` (`WATER=0, WALKABLE=6, WATER_BORDER=4`) mà không sửa `EnumMap` của `Mob` trên worker.
- Cấu hình evaluator: `EvaluatorKind` (`WALK`, `SWIM`, `FLY`, `AMPHIBIOUS`), `boolean canPassDoors, canOpenDoors, canFloat, canWalkOverFences, allowBreaching, prefersShallowSwimming`, `int maxVisitedNodes`, `float maxVisitedNodesMultiplier`, `float followRange`, `int reachRange`, `long randomSeed` (chỉ lấy khi `FLY && boundingBox.getSize() < 1.0`), `boolean captureDebug`.
- **Cache `PathType` đóng dấu theo worker thread (`ThreadLocal<WorkerPathTypeCache>`):** Mảng trực tiếp `long[4096] posKeys`, `PathType[4096] values`, `int[4096] stamps` kèm bộ đếm `currentStamp++` đầu mỗi tác vụ A* — xóa trắng cache trong $O(1)$ với **0 cấp phát bộ nhớ** và **0 xung đột với `ServerLevel.pathTypesByPosCache`**.

---

## 4. Token Thế Hệ (`worldGeneration` + `navEpoch`) Huỷ Yêu Cầu Cũ & Kiểm Tra Lại (`PathRevalidator`) Trước Khi Dùng

### 4.1. Cơ chế Token Thế Hệ Kép & Hủy Sớm Giữa Vòng Lặp A*

Mỗi `ServerLevel` sở hữu `final long ulyxWorldGeneration` (tăng đơn điệu toàn cục mỗi lần tạo `ServerLevel`) và cờ `volatile boolean ulyxAcceptingAsyncWork = true`. Mỗi `PathNavigation` sở hữu `private long ulyxPathEpoch = 0L` và `@Nullable PendingPathRequest ulyxPendingAsync` (chỉ đọc/ghi trên owning tick thread của world đó):

```java
public record PendingPathRequest(
    long worldGeneration,
    long navEpoch,
    long submittedGameTime,
    BlockPos startMobBlockPos,
    Set<BlockPos> approvedTargets,
    @Nullable UUID targetEntityUuid,
    @Nullable BlockPos targetEntityBlockPos,
    int reachRange,
    double speedModifier,
    boolean fromMoveToEntity,
    boolean isRecompute,
    AtomicBoolean cancelled,
    AtomicReference<@Nullable CompletedCandidate> resultSlot
) {}
```

**9 nhóm sự kiện kích hoạt `cancelPendingAsync()` (`++this.ulyxPathEpoch; pending.cancelled().set(true); this.ulyxPendingAsync = null;`) ngay lập tức trên owning tick thread:**
1. **`PathNavigation.stop()` (`PathNavigation.java:381`):** Goal kết thúc, `Mob.stopInPlace()`, `PaperPathfinder.stopPathfinding()`, mob ngủ/ngồi/bị choáng.
2. **Lời gọi đồng bộ ghi đè:** bất kỳ lời gọi `createPath(...)` đồng bộ hoặc `moveTo(@Nullable Path, double)` nào gán đường đi mới.
3. **Đổi tọa độ đích (`targetPos`) hoặc `reachRange`:** yêu cầu `moveTo` mới có tập đích khác yêu cầu đang bay sẽ hủy yêu cầu cũ và thay bằng epoch mới (**tối đa 1 yêu cầu đang bay trên mỗi `Mob`** — chính sách *latest-wins*).
4. **Thực thể mục tiêu (`targetEntity`) đổi hoặc di chuyển xa:** `mob.getTarget()` đổi sang thực thể khác, mục tiêu chết/bị xóa/chuyển spectator/sang chiều không gian khác, hoặc khi kết quả về mục tiêu đã dời quá `max(2, reachRange + 1)` block so với `targetEntityBlockPos`.
5. **Đổi năng lực di chuyển của Mob:** gọi `setCanOpenDoors`, `setCanPassDoors`, `setCanFloat`, `setCanWalkOverFences`, `setAvoidSun`, `setCanPathToTargetsBelowSurface`, `Mob.setPathfindingMalus`, `updatePathfinderMaxVisitedNodes`, `setMaxVisitedNodesMultiplier`.
6. **Đổi trạng thái vật lý / phương tiện của Mob:** `!mob.isAlive()`, `mob.isRemoved()`, `!mob.valid`, `!mob.aware`, `mob.isNoAi()`, `!canUpdatePath()` (ví dụ mob mặt đất bị đánh văng lên không), lên/xuống xe cưỡi (`startRiding` / `removeVehicle` làm đổi kết quả `Mob.getNavigation()` tại [`Mob.java:258-259`](file:///d:/UlyxSpigot/paper-server/src/minecraft/java/net/minecraft/world/entity/Mob.java#L258-L259)), hoặc mob đã trôi lệch quá 2 block khỏi `startMobBlockPos` (`mob.blockPosition().distSqr(startMobBlockPos) > 4.0`).
7. **Đổi chiều không gian (Portal / Teleport xuyên world):** `ServerLevel$EntityCallbacks.onTickingEnd` và `onTrackingEnd` ([`ServerLevel.java:2807,2856`](file:///d:/UlyxSpigot/paper-server/src/minecraft/java/net/minecraft/server/level/ServerLevel.java#L2807)) gọi `mob.getNavigation().ulyxCancelPendingAsync()`.
8. **Chunk ngừng entity-ticking / Unload:** `onTickingEnd` hủy ngay yêu cầu đang bay khi chunk hạ cấp khỏi `ENTITY_TICKING`.
9. **Unload World / Reload tắt cờ / Shutdown server:** đặt `level.ulyxAcceptingAsyncWork = false`, hủy mọi `PendingPathRequest` của `level.navigatingMobs`.

**Cắt sớm trên Worker:** Trong vòng lặp A* của `SnapshotPathFinder.findPath`, mỗi `16` nút mở rộng (`(visited & 15) == 0`), worker kiểm tra `if (cancelled.get() || Thread.currentThread().isInterrupted()) return;`. Yêu cầu đã hủy dừng ngay trong vài micro-giây thay vì chạy hết trần `maxVisitedNodes`.

### 4.2. Kiểm tra lại đường đi trên Tick Thread (`PathRevalidator`) trước khi gán `this.path`

**Phát hiện race quan trọng:** Giả sử snapshot được chụp đầu tick `T` (lúc `this.path` đang là `null` hoặc đường cũ). Cuối tick `T`, người chơi đặt tường/đóng cửa/đổ lava hoặc piston đẩy block chắn ngang nút thứ `14` của đường đi **đang tính trên worker**. Khi đó `ServerLevel.sendBlockUpdated` chạy ở cuối tick `T` kiểm tra `navigation.shouldRecomputePath(pos)` trên `this.path` cũ/null nên trả `false` và **không** đánh dấu tính lại! Sang đầu tick `T+1`, đường mới từ worker về tới `PathNavigation` — lúc này sẽ **không còn `sendBlockUpdated` nào bắn lại cho nút thứ `14` nữa**!

Do đó, `PathRevalidator` trên owning tick thread **bắt buộc quét xác minh toàn bộ $L$ nút (`0 .. L-1`) của đường thắng cuộc** (với `followRange <= 48`, $L$ chỉ khoảng `10..50` nút; đọc qua `PathfindingContext` sống tận dụng `ServerLevel.pathTypesByPosCache` đã được `sendBlockUpdated` làm mới chỉ tốn **~1,0–1,5 µs**!):

1. **Xác minh epoch & trạng thái mob:** `req.worldGeneration() == level.ulyxWorldGeneration`, `req.navEpoch() == this.ulyxPathEpoch`, `level.ulyxAcceptingAsyncWork`, `mob.isAlive() && mob.valid && this.canUpdatePath()`, và khoảng cách từ `mob.blockPosition()` tới nút đầu / `startMobBlockPos` $\le 2$ block.
2. **Quét toàn bộ nút $i \in [0, L-1]$ trên `ServerLevel` sống:**
   - **Chunk còn nạp & trong `WorldBorder`:** `level.getBlockStateIfLoaded(nodePos) != null && level.getWorldBorder().isWithinBounds(nodePos)`. Nếu `false` → **BÁC BỎ (`REJECT`)**.
   - **Tính lại `liveType = this.nodeEvaluator.getPathTypeOfMob(liveContext, node.x, node.y, node.z, this.mob)` và `liveMalus = this.mob.getPathfindingMalus(liveType)`:**
     - Nếu `liveMalus < 0.0F` → **BÁC BỎ** (bắt trọn: **cửa gỗ vừa đóng** khi `!canOpenDoors()` → `DOOR_WOOD_CLOSED (-1.0)`; **cửa sắt vừa đóng** → `DOOR_IRON_CLOSED (-1.0)`; **cửa mở** khi `!canPassDoors()` → `BLOCKED (-1.0)`; **hàng rào/tường/cổng rào đóng mới đặt** → `FENCE (-1.0)`; **tường block mới đặt / piston chắn** → `BLOCKED (-1.0)`; **lava mới đổ** → `LAVA (-1.0)`; **powder snow / xương rồng / bụi dâu mới đặt** → `POWDER_SNOW` / `DAMAGE_OTHER (-1.0)`).
     - Nếu `liveType != snapshotNodeType && liveMalus > snapshotNodeMalus` → **BÁC BỎ** (bắt trọn nguy hiểm mới xuất hiện dù malus không âm: **lửa / lửa trại / magma mới đặt hoặc lan tới** làm `WALKABLE (0.0)` biến thành `DAMAGE_FIRE (16.0)` hoặc `DANGER_FIRE (8.0)`, cạnh xương rồng `DANGER_OTHER (8.0)`, nước tràn `WATER (8.0)`).
     - **Kiểm tra sập sàn (`Floor Collapse Check`):** Với mob đi bộ (`canNavigateGround()` và không đang bơi), nếu ở snapshot `snapshotNodeType` là sàn đứng được (`WALKABLE`, `WALKABLE_DOOR`, `RAIL`, `STICKY_HONEY`...) nhưng `liveType == PathType.OPEN` (block sàn dưới chân vừa bị đào/nổ mất tạo hố rơi) → **BÁC BỎ** ngay để mob không bước hụt xuống vực/bẫy!
     - **Kiểm tra chênh lệch độ cao bậc nhảy (`Step Height Check`):** Với `GroundPathNavigation`, nếu $i > 0$ và `WalkNodeEvaluator.getFloorLevel(level, nodePos) - prevFloorLevel > Math.max(1.125, mob.maxUpStep())` → **BÁC BỎ**.
   - Cập nhật `node.type = liveType; node.costMalus = liveMalus;` cho nút hợp lệ.
3. **Gán & hậu xử lý chuẩn Vanilla trên Tick Thread:**
   - Dựng `Path verifiedPath = new Path(nodes, target, reached)` (kèm `DebugData` nếu `captureDebug`), cập nhật `this.targetPos = target; this.reachRange = req.reachRange(); this.resetStuckTimeout();` rồi gọi `this.moveTo(verifiedPath, req.speedModifier())` (`PathNavigation.java:232-254`) để chạy nguyên vẹn `this.trimPath()` trên dữ liệu sống (xử lý leo miệng vạc `BlockTags.CAULDRONS` tại `PathNavigation.java:395` và cắt đường tránh nắng `avoidSun` bằng `level.canSeeSky` tại `GroundPathNavigation.java:122-135`).
4. **Xử lý khi Revalidation thất bại (`REJECT`):**
   - Hủy kết quả stale, **không gán** vào `this.path`.
   - Nếu mob đang có mục tiêu cần đi tới, đặt `this.hasDelayedRecomputation = true` (hoặc tăng bộ đếm `revalidationRejects` để lần kế tiếp trên cùng mục tiêu chạy đồng bộ nếu bị bác bỏ 2 lần liên tiếp), đảm bảo mob tìm ngay đường vòng qua vật cản mới mà không đâm đầu vào lava/tường/cửa đóng và không đứng đơ.

---

## 5. Giao Diện & Ranh Giới Quyền Sở Hữu Với Mục 6: Parallel World Ticking (Hợp Đồng Kiến Trúc S7 ↔ S15)

Để bản thiết kế Mục 5 (S7) khớp hoàn hảo với Mục 6 (S15 — đối chiếu [`WORLD-TICKING.md`](file:///d:/UlyxSpigot/WORLD-TICKING.md)), mọi ranh giới sở hữu luồng và dữ liệu được khóa chặt như sau:

| Khía cạnh | Quy ước ranh giới giữa Async Pathfinding (S7) và World Ticking (S15) |
| --- | --- |
| **Kiểm tra luồng sở hữu (`TickThread`)** | Không dùng `Bukkit.isPrimaryThread()` hay `Thread.currentThread() == server.getRunningThread()` trong mã pathfinding; thống nhất dùng `TickThread.ensureTickThread(mob, ...)` và `TickThread.isTickThreadFor(level, chunkX, chunkZ)` (`TickThread.java:93,174,198`). Khi chạy tuần tự hiện tại, hàm này kiểm tra server tick thread; khi S15 bật tick song song theo world, hàm này kiểm tra đúng `WorldThread` đang sở hữu `ServerLevel` đó mà không phải sửa lại bất kỳ điểm gọi nào của S7. |
| **Định danh luồng Worker tìm đường** | Worker của `UlyxAsyncPathfinding` là `Thread.ofPlatform().name("Ulyx-Async-Pathfinder-", 1).daemon(true)`, **tuyệt đối KHÔNG kế thừa `TickThread`**. Nhờ vậy, nếu có bất kỳ đường gọi nhầm nào từ worker vào `ServerLevel`, `LevelChunk`, hay `PaperEventManager`, `TickThread` / `AsyncCatcher` sẽ phát hiện và chặn ngay lập tức. |
| **Không trạng thái `static` chia sẻ xuyên World** | Toàn bộ trạng thái điều phối theo tick — gồm `ulyxWorldGeneration`, `ulyxAcceptingAsyncWork`, `ulyxPathCaptureSpentNanos`, `ulyxTickSectionSnapshots` (`Long2ObjectOpenHashMap<SectionSnapshot>`), `pathTypesByPosCache` và `navigatingMobs` — **đều thuộc từng instance `ServerLevel`** (hoặc đối tượng `WorldPathContext` gắn 1-1 với `ServerLevel`). Hai world tick song song ở S15 không bao giờ chạm chung một map hay biến đếm ngân sách chụp. |
| **Đường trả kết quả không tranh chấp xuyên World** | Worker chỉ ghi `CompletedCandidate` vào `AtomicReference` của chính `PendingPathRequest` đó (`resultSlot.set(...)`). Chỉ luồng sở hữu `mob.level()` mới đọc `resultSlot.get()` khi tick `Mob` của world mình — không có hàng đợi hoàn tất toàn cục để tránh khóa chung hoặc áp nhầm kết quả sang world khác. |
| **Cấm tuyệt đối chờ ngược (Zero Deadlock Guarantee)** | Luồng sở hữu world **không bao giờ** gọi `Future.get()`/`join()` đợi pathfinder worker; chiều ngược lại, pathfinder worker **không bao giờ** gửi task hay chờ `ServerChunkCache.mainThreadProcessor` / `moonrise$executeMidTickTasks` ([`WORLD-TICKING.md:9,19`](file:///d:/UlyxSpigot/WORLD-TICKING.md#L9)). Đồ thị chờ giữa World Threads và Pathfinder Pool là phi chu trình (DAG 1 chiều hoàn toàn không khóa chờ). |
| **Bàn giao Portal / Unload / Reload / Shutdown** | Khi entity qua portal (`teleportCrossDimension`), `onTickingEnd`/`onTrackingEnd` trên world nguồn hủy `ulyxPathEpoch` trước khi entity sang world đích. Khi `CraftServer.unloadWorld` hoặc `ServerLevel.close()`, world đó gạt `ulyxAcceptingAsyncWork = false`, xóa `ulyxTickSectionSnapshots` và hủy mọi yêu cầu đang bay của `navigatingMobs` trước khi đóng storage. World mới nạp lại trùng `ResourceKey<Level>` có `ulyxWorldGeneration` mới nên miễn nhiễm 100% với kết quả trễ từ lần load cũ. |
| **Quy hoạch tổng ngân sách CPU Thread** | Khi cả Mục 5 và Mục 6 cùng bật trên máy chủ $C$ vCPU: tổng `worldTickThreads + asyncPathfindingThreads` được khuyến nghị (và tự kẹp an toàn khi khởi tạo pool) không vượt quá `Math.max(2, C - 1)` để tránh context-switch thrashing trên các VPS 4–8 vCPU. |

---

## 6. Phạm Vi Đợt 1, Cờ Cấu Hình Mới, Bất Biến, Kế Hoạch Test & Tiêu Chí ABBA Bật Mặc Định

### 6.1. Phạm vi an toàn của Đợt 1 (Phase 1 Safe Scope)

1. **Chỉ offload Nhóm A1:** `PathNavigation.recomputePath()`, `PathNavigation.moveTo(Entity, double)`, và `PathNavigation.moveTo(double, double, double, double)` (loại trừ `PatrollingMonster` đang tuần tra). Mọi lời gọi `createPath(...)`, overload 5 tham số `moveTo(DDDID)Z` (`BeeGoToHiveGoal`), `PaperPathfinder` API, toàn bộ hệ POI/Villager (`AcquirePoi`, `NearestBedSensor`, `VillagerMakeLove`, `YieldJobSite`), và `MoveToTargetSink` giữ đồng bộ 100%.
2. **Whitelist khớp lớp chính xác (`.getClass() == ...`, KHÔNG dùng `instanceof`):**
   - Chỉ offload khi:
     - `navigation.pathFinder.getClass() == PathFinder.class` (tự động loại `Warden$1$1` dùng khoảng cách XZ riêng và mọi `PathFinder` custom của plugin);
     - `navigation.getNodeEvaluator().getClass()` thuộc đúng 4 lớp chuẩn: `WalkNodeEvaluator.class`, `SwimNodeEvaluator.class`, `FlyNodeEvaluator.class`, `AmphibiousNodeEvaluator.class` (tự động loại `Frog$FrogNodeEvaluator`, `Creaking$HomeNodeEvaluator`, và mọi evaluator NMS của plugin như Citizens / MythicMobs / Pet plugins);
     - `navigation.getClass()` thuộc đúng 5 lớp chuẩn: `GroundPathNavigation.class`, `WallClimberNavigation.class`, `WaterBoundPathNavigation.class`, `FlyingPathNavigation.class`, `AmphibiousPathNavigation.class`;
     - `!(mob instanceof Sniffer)` (do `Sniffer` override `onPathfindingStart`/`onPathfindingDone`).
   - Mọi trường hợp ngoài whitelist trên tự động đi thẳng vào nhánh đồng bộ hiện hữu mà không thay đổi bất kỳ hành vi nào.
3. **Diện tích can thiệp bản vá NMS tối thiểu:** Chỉ thêm 4 lớp điều hướng (`PathNavigation`, `GroundPathNavigation`, `FlyingPathNavigation`, `WallClimberNavigation`) vào `tools-sv/paper.list` + `tools-sv/sources.txt`, cộng với các hook vòng đời gọn nhẹ trên 3 patch sẵn có (`MinecraftServer.java.patch`, `ServerLevel.java.patch`, `Mob.java.patch`) và đồng bộ gương `fork/`.

### 6.2. Tên cờ cấu hình mới (Mặc định TẮT, tương thích 100% `PerformanceConfigRegression`)

- **Giữ nguyên cảnh báo nghỉ hưu** cho `asynchronous.pathfinding.enabled` và `asynchronous.pathfinding.threads` trong [`UlyxConfig.java:415-416`](file:///d:/UlyxSpigot/paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java#L415-L416) để người dùng nâng cấp từ `universespigot.yml` cũ không vô tình kích hoạt lại ý nghĩa tìm đường trên world sống đã bỏ.
- **Đặt nhóm khóa mới dưới `performance.async-pathfinding.*` trong `ulyxspigot.yml`** (cùng quy ước với `performance.collect-world-mspt`, `performance.chunk-send-budget.*` và `performance.player-autosave-budget.*`):

```yaml
performance:
  async-pathfinding:
    # Experimental: offload eligible natural AI repathing onto bounded immutable terrain snapshots.
    # Bukkit/Paper Pathfinder API, POI claiming and reachability predicates always run synchronously.
    enabled: false
    # Maximum background pathfinder worker threads (1..32; capped to availableProcessors - 1 at runtime).
    threads: 2
    # Maximum queued snapshot path tasks across workers (8..1024); excess tasks defer without blocking the tick.
    max-queue-size: 64
    # Soft per-world main-thread snapshot capture budget per tick in microseconds (100..20000).
    capture-budget-microseconds: 750
    # Maximum horizontal terrain snapshot radius in blocks around the mob (16..64).
    max-capture-radius: 48
    # Maximum ticks an AI navigation waits for an in-flight async path before expiring it (1..5).
    max-pending-ticks: 2
```

- **Thiết kế tương thích tuyệt đối với [`PerformanceConfigRegression.java:16-58`](file:///d:/UlyxSpigot/tools-sv/PerformanceConfigRegression.java#L16-L58):**
  1. `PerformanceConfigRegression` tự động quét mọi khóa lá dưới `performance.*`, bật trước mọi khóa `*.enabled = true` làm `baseline` (`line 33-35`), rồi lần lượt đổi từng khóa lá (`!flag` cho `Boolean`, `number + 1` cho `Integer`/`Long`) và dùng reflection đọc mọi field `static` của `UlyxConfig` có kiểu `primitive`, `Record`, hoặc `List.class` (`line 17-20`).
  2. Trong `UlyxConfig`, lưu cấu hình vào một field `private static volatile AsyncPathfindingPolicy asyncPathfindingPolicy` có kiểu Java `record`:
     ```java
     public record AsyncPathfindingPolicy(
         boolean enabled, int threads, int maxQueueSize,
         int captureBudgetMicros, int maxCaptureRadius, int maxPendingTicks
     ) {
         public AsyncPathfindingPolicy {
             threads = Math.clamp(threads, 1, 32);
             maxQueueSize = Math.clamp(maxQueueSize, 8, 1024);
             captureBudgetMicros = Math.clamp(captureBudgetMicros, 100, 20000);
             maxCaptureRadius = Math.clamp(maxCaptureRadius, 16, 64);
             maxPendingTicks = Math.clamp(maxPendingTicks, 1, 5);
         }
     }
     ```
  3. **Bẫy CI quan trọng đã hóa giải:** Tuyệt đối **không** kẹp `threads` theo `Runtime.getRuntime().availableProcessors()` bên trong constructor của `AsyncPathfindingPolicy` lưu trên `UlyxConfig`! Trên GitHub Actions runner 2-vCPU, nếu `threads` mặc định là `2` và probe của `PerformanceConfigRegression` thử `2 + 1 = 3` mà bị kẹp về `2`, `changed.equals(baseline)` sẽ bằng `true` và làm fail CI với `AssertionError: No config state change`! Việc kẹp theo `availableProcessors() - 1` chỉ thực hiện bên trong `UlyxAsyncPathfinding.reconfigure(policy)` khi khởi tạo `ThreadPoolExecutor`.
  4. Khi `reload()` trả giá trị gốc, `asyncPathfindingPolicy` trở về đúng giá trị `baseline` và `UlyxAsyncPathfinding.reconfigure(...)` dọn sạch pool khi `enabled == false` (không rò rỉ trạng thái). Số khóa lá của `performance.*` tăng từ `71` lên `77` khóa.

### 6.3. Danh sách 12 Bất biến (Invariants) bắt buộc giữ

- **I1 (Zero Live World/Entity Leak):** Không một tham chiếu nào tới `ServerLevel`, `LevelChunk`, `LevelChunkSection`, `PalettedContainer` sống, `BlockEntity`, `Entity`/`Mob`, `ItemStack`, `PoiManager`, hay `WorldBorder` sống được phép đi vào `PathTask` hoặc worker thread.
- **I2 (Non-TickThread Worker Enforcement):** Mọi thread trong pool `Ulyx-Async-Pathfinder` không kế thừa `TickThread`; `TickThread.isTickThread()` luôn trả `false` trên worker.
- **I3 (Owning-Thread Event & Mutation):** `EntityPathfindEvent`, kiểm tra `WorldBorder`, chụp `ImmutablePathRegionSnapshot`, cập nhật `ulyxPathEpoch`, `PathRevalidator`, `trimPath()`, và phép gán `this.path` chỉ được chạy trên luồng sở hữu của `mob.level()`.
- **I4 (Synchronous API & POI Parity):** `Mob#getPathfinder()` (`PaperPathfinder`), mọi lời gọi `createPath(...)`, `AcquirePoi` / `NearestBedSensor` / `VillagerMakeLove` / `YieldJobSite`, `BeeGoToHiveGoal.pathfindDirectlyTowards`, và các vị từ khả thi/blacklist luôn trả kết quả đồng bộ tức thì giống hệt Paper #133.
- **I5 (No Dummy/Empty `Path` Exposure):** `PathNavigation.getPath()` không bao giờ trả về một `Path` giả, rỗng hoặc đang tính dở; chỉ trả `null` hoặc một `Path` hoàn chỉnh đã qua kiểm chứng.
- **I6 (At-Most-One In-Flight Request per Mob):** Mỗi `PathNavigation` có tối đa 1 `PendingPathRequest` hoạt động tại mọi thời điểm; yêu cầu mới luôn hủy token của yêu cầu cũ trước khi gửi.
- **I7 (Dual-Epoch Monotonicity):** Kết quả từ worker chỉ được xét nếu khớp đồng thời cả `worldGeneration` (của instance `ServerLevel`) lẫn `navEpoch` (của `PathNavigation`).
- **I8 (Full-Path Live Revalidation):** Toàn bộ các nút `0 .. L-1` của đường thắng cuộc từ snapshot phải qua kiểm chứng `PathType`, malus, sập sàn (`WALKABLE -> OPEN`) và độ cao bước nhảy trên `ServerLevel` sống trước khi gán `this.path`.
- **I9 (Non-Blocking Tick Thread):** Luồng tick không bao giờ đợi worker (`Future.get`/`join` bị cấm) và không bao giờ bị chặn khi hàng đợi worker đầy hoặc hết ngân sách chụp.
- **I10 (Bounded Memory & Queue):** Hàng đợi worker hữu hạn (`max-queue-size`), bán kính chụp hữu hạn (`max-capture-radius`), tuổi chờ tối đa hữu hạn (`max-pending-ticks`), và cache `ulyxTickSectionSnapshots` bắt buộc `clear()` cuối mỗi tick của world.
- **I11 (Custom Subclass / Plugin NMS Isolation):** Mọi lớp con tùy chỉnh của `PathNavigation`, `PathFinder`, hoặc `NodeEvaluator` (ngoài danh sách khớp `.getClass() == ...`) tự động đi đường đồng bộ gốc.
- **I12 (Clean Lifecycle Teardown):** `stop()`, `onTickingEnd`, `onTrackingEnd`, portal teleport, `unloadWorld`, `/ulyx reload` (khi tắt cờ) và `MinecraftServer.stopServer()` đều vô hiệu hóa kết quả cũ và giải phóng sạch worker pool.

### 6.4. Danh sách Test Race & Đúng Hành Vi Cần Viết (Đăng ký vào `test.py` trên GitHub Actions)

Tạo bộ test mới `tools-sv/AsyncPathfindingRegression.java` (chạy dưới `test.py` cùng `Bootstrap.bootStrap()`, không gửi mạng, chạy dưới giới hạn `-Xmx460m`) và mở rộng probe tích hợp:

1. **T1 — Bit-Exact Parity Test (`SnapshotPathFinder` vs `PathFinder` gốc):** Dựng địa hình đa dạng (slab, cầu thang, snow layer 1..8 lớp, hàng rào, cổng rào mở/đóng, cửa gỗ/cửa sắt, nước, lava, lửa, honey, soul sand, powder snow, cột 3D cho mob bay/bơi/lưỡng cư) và khẳng định danh sách `Node`, `target`, `canReach()` từ `SnapshotPathFinder` trên `ImmutablePathRegionSnapshot` **trùng khớp 100%** với `PathFinder.findPath` đồng bộ của Paper #133 cho cả 4 loại evaluator (`Walk`, `Swim`, `Fly`, `Amphibious`).
2. **T2 — Snapshot Isolation Under Concurrent Block Mutation (Race Test):** Chụp `ImmutablePathRegionSnapshot` rồi cho luồng tick liên tục ghi đè `LevelChunkSection.setBlockState` (cả trường hợp không resize palette lẫn trường hợp kích hoạt `PalettedContainer.onResize` từ 0-bit → 4-bit → 5-bit → Global) trong khi 4 worker chạy A* lặp 5.000 lần song song: khẳng định 0 exception, 0 torn palette read, kết quả A* trên snapshot bất biến tuyệt đối.
3. **T3 — No Live Reference Leak Audit (Reflection Reachability Test):** Duyệt đồ thị trường (field graph) bằng reflection trên `ImmutablePathRegionSnapshot`, `MobPathSnapshot` và `PathTask` để chứng minh **không tồn tại bất kỳ tham chiếu nào** tới `Level`, `ChunkAccess`, `LevelChunkSection`, `PalettedContainer`, `BlockEntity`, `Entity`, `ItemStack` hay `WorldBorder`.
4. **T4 — Dynamic `BlockEntity` Shape Snapshot Test:** Kiểm chứng ô có `Blocks.MOVING_PISTON` và `ShulkerBoxBlock` đang mở giữ đúng `VoxelShape` đã chụp trên tick thread mà `snapshot.getBlockEntity(pos)` vẫn trả `null`.
5. **T5 — Epoch Cancellation Matrix & Early Abort Test:** Dùng chốt chặn (`CountDownLatch`) giữ worker giữa vòng lặp A*, lần lượt kích hoạt trên luồng sở hữu: (a) đổi `targetPos`, (b) đổi/xóa `targetEntity`, (c) `navigation.stop()`, (d) đổi `setCanOpenDoors`/`setPathfindingMalus`, (e) đổi `worldGeneration` (mô phỏng unload + load lại world cùng tên), (f) `onTickingEnd`. Mở chốt và khẳng định worker thoát sớm qua `cancelled.get()` và `pollAndApplyAsyncPath()` loại bỏ 100% kết quả cũ.
6. **T6 — Mid-Flight Block Change Revalidation Test (Cửa, Lava/Lửa, Hàng rào, Tường, Sập sàn):** Chụp snapshot khi đường thông thoáng → worker tính ra đường đi qua `(x, y, z)` → trước khi áp kết quả, đổi trạng thái sống tại nút thứ `1` và nút thứ `15` (xa đầu đường!) thành: (a) cửa gỗ đóng với mob `!canOpenDoors()`, (b) cửa sắt đóng, (c) `Blocks.LAVA` / `Blocks.FIRE`, (d) `Blocks.OAK_FENCE` / `Blocks.COBBLESTONE`, (e) đào mất block sàn dưới chân thành hố sâu 5 block. Khẳng định `PathRevalidator` bác bỏ cả 5 trường hợp (kể cả ở nút thứ `15`) và không gán đường nguy hiểm vào `this.path`.
7. **T7 — Goal Continuity & No-NPE Pending Window Test:** Mô phỏng chu kỳ tick của `RandomStrollGoal` / `MeleeAttackGoal` qua 4 tick: tick 0 gửi async (`this.path == null`, `isDone() == false`, `getPath() == null`, `PaperPathfinder.hasPath() == false`), `PathNavigation.tick()` chạy không NPE; tick 1 kết quả về đầu `serverAiStep` trước `canContinueToUse()`, Goal tiếp tục chạy mượt; trường hợp worker treo quá `max-pending-ticks = 2`, yêu cầu tự hết hạn ở tick 3 và `isDone()` trở về `true` để Goal kết thúc sạch.
8. **T8 — Intra-Tick `SectionSnapshot` Sharing & `sendBlockUpdated` Cache Invalidation Test:** 10 yêu cầu chụp chồng vùng trong cùng 1 tick của 1 world dùng chung cùng instance `SectionSnapshot` (đếm số lần clone `long[]` = 1); ngay sau khi gọi `invalidateSection(pos)` (mô phỏng `sendBlockUpdated`), yêu cầu chụp thứ 11 tạo `SectionSnapshot` mới phản ánh block vừa đổi; hai world khác nhau không chia sẻ cache.
9. **T9 — Queue Saturation, Microsecond Budget & `Admission` Cooldown Test:** Dùng đồng hồ giả (`LongSupplier nanoClock` như `Regression.checkAutosaves`) và queue đầy: khẳng định luôn cho phép tối thiểu 1 lượt chụp mỗi tick, phần vượt ngân sách không block luồng tick, và khi quá nửa số task trễ hạn thì `Admission` nghỉ đúng 20 tick rồi tự thử lại.
10. **T10 — Config & Reload Lifecycle Test (`PerformanceConfigRegression` + Live Toggle):** Bật/tắt `performance.async-pathfinding.*` qua `/ulyx reload` giữa lúc đang có tác vụ trong pool: khẳng định 77 khóa `performance.*` đều PASS `PerformanceConfigRegression`, pool đóng sạch khi tắt và `MinecraftServer.stopServer()` không để sót thread treo.

### 6.5. Tiêu Chí Định Lượng ABBA Để Được Phép Đề Xuất Bật Mặc Định (`enabled: true`)

Theo nguyên tắc cứng của [`ROADMAP.md`](file:///d:/UlyxSpigot/ROADMAP.md#L48-L65) (*"không áp cấu hình benchmark vào mặc định phát hành"* — xem tiền lệ `CTFinal2` của Tracker vẫn giữ mặc định tắt khi số đo còn dao động), `performance.async-pathfinding.enabled` **bắt buộc giữ mặc định `false`** và chỉ được phép trình duyệt đổi sang `true` khi đạt **đồng thời cả 6 ngưỡng định lượng sau** trên chuỗi đo lặp xen kẽ **A/B/B/A** (sau khi làm nóng JVM, cùng commit/JAR, cùng seed, cùng tham số RAM/GC, trên world tạm riêng):

1. **Tải hỗn hợp có mật độ Mob & cập nhật địa hình thực tế (Mob-Dense + Piston/Door Arena, tối thiểu 75 bot + $\ge 300$ mob hoạt động gồm Zombie, Skeleton, Villager, Animal, Aquatic/Flying + farm piston/cửa đóng mở):**
   - **p95 MSPT giảm $\ge 10\%$** và **p99 MSPT giảm $\ge 15\%$** ổn định qua cả hai cặp `A1 vs B1` và `B2 vs A2` (không đảo chiều giữa các lượt đo).
   - Tổng thời gian pha `pathfind` + `capture` + `revalidate` trên owning tick thread thấp hơn tối thiểu **40%** so với tổng thời gian `pathfind` đồng bộ ở nhánh tắt.
   - Số tick vượt ngưỡng `> 50 ms` giảm hoặc bằng (tuyệt đối không tăng ở bất kỳ cặp AB/BA nào).
2. **Không thoái hóa ở tải nhẹ / ít Mob (Low-Mob / Pure Walk+Redstone Baseline — sân 75 bot đi bộ + farm 128 piston/observer/hopper của `ROADMAP.md`):**
   - Trung bình MSPT và p95 MSPT khi bật cờ không xấu đi quá **`+0,15 ms`** (`< 1,5%`) so với khi tắt cờ.
3. **Độ tươi & Hiệu quả sử dụng Worker (Worker Hit & Freshness Ratio):**
   - $\ge 90\%$ yêu cầu đã chụp và gửi sang worker hoàn tất trong vòng $\le 2$ tick (`expiredRate < 5%`).
   - Tỷ lệ bị `PathRevalidator` bác bỏ do địa hình đổi giữa chừng `revalidationRejectRate < 5%` trong tải survival chuẩn (và `0` trường hợp mob đi xuyên cửa đóng/hàng rào/tường hoặc bước vào lava mới đặt).
4. **Chi phí Bộ nhớ & GC (Allocation & Pause Overhead):**
   - Tốc độ cấp phát heap (MB/s) tăng không quá **`+5%`** (nhờ `AIR_SECTION`/`SingleStateSection` 0-copy và chia sẻ `ulyxTickSectionSnapshots` trong tick) và tổng thời gian dừng GC mỗi đoạn 1.440 tick không tăng quá **`+5%`**.
5. **Tương thích Đa World & Hạ tầng thấp (2-vCPU Runner & Multi-World Load):**
   - Chạy ổn định với 3 chiều không gian (`world`, `world_nether`, `world_the_end`) đều có người chơi và mob hoạt động cùng lúc, không xuất hiện một lỗi `TickThread` / `AsyncCatcher` / `ConcurrentModificationException` nào, và trên máy 2-vCPU mạch `Admission` tự bảo vệ không làm tăng p99 MSPT.
6. **Bảo toàn 100% hành vi Gameplay & Plugin:**
   - Vượt qua toàn bộ `test.py` (12 bộ regression gồm `AsyncPathfindingRegression`), `test_transfers.py`, kiểm thử Villager nhận giường/trạm nghề/sinh sản, Raid/Patrol, Ong tìm hoa/về tổ, Copper Golem vận chuyển đồ giữa rương, và plugin gọi `Mob#getPathfinder()` trên bản sao có plugin thực tế.
