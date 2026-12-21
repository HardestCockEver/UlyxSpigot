# UniverseSpigot 1.21.11 → UlyxSpigot: khoảng cách cấu hình

## Phần đã triển khai sau khi đối chiếu

Các mục dưới đây có mặc định giữ hành vi cũ. `asynchronous.tracker.enabled` chỉ tính trước khoảng cách, kiểm tra lại vị trí và tầm nhìn trước khi dùng. `asynchronous.mob-spawning.enabled` chỉ tính số lượng toàn cục và điện tích sinh mob trên bản chụp của tick hiện tại. Khi worker trễ, server tự tính lại ngay. Cả hai đều có chi phí tạo bản chụp; cần đo trước khi dùng lâu dài.

Trong `behavior`, `disableBlockTicking`, `disableFluidTicking`, `disableBlockEvents` tạm ngừng xử lý hàng đợi tương ứng. Công việc quá hạn có thể tích tụ. `disableMobWaterSensitivity` bỏ sát thương nhạy nước của mob. `ticksBeforeKillerReset` điều chỉnh thời gian ghi nhận người chơi hoặc chủ sói. `disable-goals.entities` bỏ đăng ký goal lúc tạo mob; `disable-default-equipment-population.entities` chỉ bỏ bước chọn giáp ngẫu nhiên của lớp Mob. Hai danh sách nhận tên như `zombie` hoặc `minecraft:zombie`.

`asynchronous.chunks-sending.enabled` sao chép section trên luồng tick rồi trì hoãn mã hóa đến lúc ghi packet. Trường hợp có controller anti-xray giữ nguyên quyết định `shouldModify` cho từng người chơi. `asynchronous.packet-sending.enabled` gom các lần flush phù hợp trên Netty khi pipeline hỗ trợ; không tự tạo hàng đợi gửi mới. Cả hai mặc định tắt.

## Kế hoạch kiểm thử tiếp

1. Đo từng tùy chọn riêng với cùng phiên bản và cùng số client, ghi phân vị thời gian tick và số lần worker phải tính lại. Đo thêm khi người chơi vượt ranh giới chunk và khi plugin thay đổi packet.
2. Pathfinding: tách yêu cầu tìm đường có thể trả kết quả trễ, chụp địa hình giới hạn, hủy khi đổi đích, xác minh đường trên luồng tick. Giữ API cần kết quả ngay chạy đồng bộ.
3. World ticking: xử lý trạng thái chia sẻ và chạy kiểm thử nhiều world, portal, unload, lưu và tắt server như [kế hoạch riêng](WORLD-TICKING.md). Inventory vẫn gửi theo đúng thứ tự menu.

## Mốc đối chiếu ban đầu (commit 8333ba0)

Đối chiếu `universespigot.yml` trong `../UniverseSpigot-1.21.11-hmm.jar` với [ulyxspigot.yml](paper-server/src/main/resources/configurations/ulyxspigot.yml) và [pufferfish.yml](paper-server/src/main/resources/configurations/pufferfish.yml) đi kèm Ulyx. `version.json` xác nhận Minecraft 1.21.11, protocol 774. JAR còn có YAML Bukkit, commands và help. Phía Universe chỉ kết luận từ tài nguyên cấu hình; phía Ulyx kiểm tra bộ nạp và các điểm sử dụng liên quan trong mã hiện tại. Mọi giá trị trong bảng là mặc định của YAML đi kèm.

Universe có 222 khóa lá, Ulyx có 209 trong `ulyxspigot.yml` và 8 trong `pufferfish.yml`. Hai YAML chính trùng 128 đường dẫn: 108 cùng giá trị, 20 khác giá trị. 94 đường dẫn chỉ có ở YAML Universe bao gồm khóa chuyển vị trí, khóa đã bỏ và tính năng thiếu; trùng tên cũng chưa chứng minh trùng hành vi.

## Bất đồng bộ

| Khóa dưới `asynchronous.` | Universe | Ulyx hiện tại |
| --- | --- | --- |
| `data-saving.enabled` | `false`; mô tả bao gồm dữ liệu world và người chơi | **Có một phần, `true`.** `PlayerList` tạo snapshot NBT người chơi trên luồng tick; worker nén và ghi theo thứ tự cho từng UUID. Lưu world, thống kê và advancement nằm ngoài nhánh async này. `performance.player-autosave-budget` chỉ chia ngân sách autosave định kỳ. |
| `tracker.enabled` | `false` | **Đã bỏ.** Tracking, visibility và sự kiện ghép người xem vẫn trên luồng tick. `performance.adaptive-entity-tracking` chỉ giảm nhịp cập nhật động vật nghỉ đủ điều kiện. |
| `pathfinding.enabled`, `pathfinding.threads` | `false`, `2` | **Đã bỏ.** Tìm đường trên dữ liệu world đang hoạt động chạy trên luồng tick. `dynamic-brain` và `adaptive-mob-ai` giảm tần suất xử lý AI; không có pool tìm đường thay thế. |
| `chunks-sending.enabled` | `false` | **Đã bỏ.** Vòng chuẩn bị và xếp gửi chunk giữ thứ tự trên luồng tick. `performance.chunk-send-budget` đặt ngân sách mềm mỗi người chơi cho vòng gửi hiện có. |
| `mob-spawning.enabled` | `false` | **Đã bỏ.** Tính mob cap từ entity và chunk của tick hiện tại, trên luồng tick. Không có tính năng async tương đương. |
| `world-ticking.enabled`, `world-ticking.threads` | `false`, `6` | **Đã bỏ.** `performance.collect-world-mspt` (`false`) đo tick tuần tự từng world cho `/ulyx mspt world`. |
| `inventory-updates.enabled` | `false` | **Đã bỏ.** Cập nhật slot giữ thứ tự menu; `performance.dirty-inventory-tracking` chỉ rút gọn kiểm tra slot rỗng đủ điều kiện. |
| `packet-sending.enabled` | `false` | **Đã bỏ.** Dùng đường gửi có thứ tự của kết nối. Lọc packet, bỏ metadata lặp và virtual thread dựng cây lệnh là các tối ưu riêng. |

[UlyxConfig](paper-server/src/main/java/org/ulyxspigot/ulyxspigot/UlyxConfig.java#L424-L450) cảnh báo và bỏ qua cả chín khóa async cũ nếu còn trong YAML. Bật `developer.disableAsyncCatcher` không khôi phục các worker đã bỏ.

## Ma trận ngoài async

| Nhóm | Khoảng cách thực tế ở Ulyx |
| --- | --- |
| **Đã chuyển đường dẫn** | Bỏ tiền tố `behavior.` ở `load-chunks.entities`, `water-sensitive.entities`, `entity-update-interval`, ba cờ `disable{Grass,Snow,Spawner}LightChecks` và tám cài đặt spawner từ `minSpawnDelay` đến `disableNearbyPlayersCheck`. `misc.disableJoinQuitMessage` tách thành `misc.disableJoinMessage` và `misc.disableQuitMessage`. |
| **Ánh xạ qua Pufferfish** | `limiters.projectile.maxProjectileLoadsPerTick` / `maxProjectileLoadsPerProjectile` → `projectile.max-loads-per-tick` / `max-loads-per-projectile` (đều `10`). `behavior.disableEndCrystalRespawn` → đảo giá trị `allow-end-crystal-respawn` cho đường đặt crystal. `behavior.disableBooks` gần nhất với `enable-books` đảo giá trị; Ulyx chặn đường chỉnh sửa sách và có ngoại lệ `pufferfish.usebooks`. `performance.throttleInactiveGoalSelector`: có khóa `inactive-goal-selector-throttle` được đọc nhưng không thấy nơi gọi getter ngoài khai báo, nên chưa tính là tương đương. |
| **Gần tên, khác hành vi** | `behavior.spawner.disableCollisionCheck` gần với `spawner.disableObstructionCheck` (AABB và obstruction của mob). `disableRulesCheck` không có bản tương đương: `disableSpawnerLightChecks` tác động kiểm tra ánh sáng, còn `spawner.disableWaterPreventSpawnCheck` chỉ bỏ chặn nước. `combat.enableSwordBlocking` gần với `imitateSwordBlocking` (đang dùng kiếm hoặc người chơi cúi với kiếm tay chính). `combat.oldBlastProtection` nói về knockback nổ 1.20.4; `legacyBlastProtection` chỉnh giảm sát thương nổ. |
| **Tick, block và world** | `behavior.disableBlockTicking`, `disableBlockEvents`, `disableFluidTicking`, `disableChunkTicking` chưa có công tắc tương đương: `performance.ticking.world` chỉ giãn nhịp các đường tương ứng; `ticksBetweenChunkUpdate` chỉ giãn random block tick. Chưa thấy khóa Ulyx cho `disableEnchantmentTicking`, `disableBlockSurvivalChecks`, `disableCactusFlowerGrow`, `disableDripLeafInsideCheck`, `openChestWithBlockOnTop`, `disableBlockLightUpdates`. |
| **Entity, người chơi và hiệu ứng** | Chưa có khóa tương đương cho `removePlayersFromTabList`, `disableLocatorBar` (dùng gamerule vanilla nếu muốn tắt), `disableMobWaterSensitivity` (danh sách Ulyx chỉ **thêm** loại nhạy nước), `useInitialEntityTrackingRange`, `entity-tracking-range` theo từng loại (`entity-update-interval` chỉ đổi nhịp), `disable-goals.entities`, `disable-default-equipment-population.entities`, `ticksBeforeKillerReset`, `disableVexCollisions`, `behavior.effects.{strength,speed,regeneration}` và `behavior.player.{disableSwimmingPose,disablePlayerPoseCollisionCheck}`. |
| **Projectile, PvP và teleport** | Chưa thấy bản tương đương cho `behavior.projectile-hit-box.entities` theo từng loại/trục, `alwaysAccurateProjectiles`, `windChargesIgnoreExplosionKnockbackResistanceAttribute`, `combat.accurateProjectileCollisions`, `legacy-tracking-order` hay `disable-armor-reduction-limit`. `combat.alternative-hit-registration` chỉnh khoảng cách/hộp va chạm khi xử lý packet tương tác. `cancelProjectileHitsWhenEventIsCancelled` không có cờ tương đương: patch Ulyx xử lý nhánh hủy hit ngoài block, riêng wind charge bị loại bỏ. Hai cờ `retainPlayerMotionOnRelativeTeleports` và `developer.retainPassengersForAPITeleports` thiếu điều khiển toàn cục tương ứng; API có cờ trục vận tốc, còn `allowTeleportationWithPassengers` chỉ mở đường teleport khi có passenger. |
| **Mạng, developer, misc** | Chưa thấy `behavior.alternativeKeepAlive`; `developer.{minJumpVerticalDeltaThreshold,disableDataVersionChecks,disableWorldTimePacketReuse,callItemDamageEventForZeroDamage,cancelArrowShootSoundWhenShootEventIsCancelled,addPacketIdBeforeCompressedData}`; `misc.{sendParticleFeedbackToNonPlayers,unlockAllRecipes,throttleLoginsPerSecond}`. `misc.sentry.{dsn,tags}` đã bị bỏ và có cảnh báo. |
| **Fixes và tối ưu còn thiếu** | Chưa thấy khóa tương đương cho `fixes.{disableUnsupportedPostProcessingWarning,fixOffHandGhostBlocks,fixRightClickOffhandCooldown,dontSendKnockbackIfZero,respectCustomPotionsMaxStackSizeOnHoppers}`, `performance.disableMonsterNoActionTimeLightChecks` hay `optimizedContainerLoading`. `performance.optimiseDataPacks`, `disableSpawnerChunkTickIteration` và hai lá `packet-reducer.fire-packets` đã bị bỏ. `packet-reducer.enabled` vẫn có, nhưng nhánh Ulyx giảm cập nhật vung tay. |

**Mặc định dễ đổi hành vi khi chuyển:** Ulyx bật sẵn lưu snapshot người chơi async, bow boosting, dọn log, bỏ kick vì chat chưa ACK, bỏ lưu snowball/firework, bỏ kiểm tra ánh sáng cỏ/tuyết, giới hạn va chạm thuyền/minecart (`5` thay vì `10`, phía Universe tắt), packet reducer, virtual thread tổng/auth/tab và tối ưu hopper. `hoppers.throttleFullTargetContainer` đổi `8` → `-1`; nhịp cấu hình line-of-sight, kiểm tra nước, fluid ở mắt và activation đổi từ `1` thành `10/5/2/3`. Xem [PERFORMANCE.md](PERFORMANCE.md) để biết điều kiện mỗi nhánh.

## Khuyến nghị

**Ưu tiên 1 — chuyển cấu hình theo từng khóa.** Ánh xạ các đường dẫn đã chuyển và các cờ Pufferfish có điểm sử dụng; đặt rõ các giá trị ảnh hưởng PvP, farm, hopper và lưu dữ liệu. Kiểm tra spawn bằng spawner, respawn rồng, projectile đi qua biên chunk và lưu/đọc lại dữ liệu người chơi.

**Ưu tiên 2 — chọn theo điểm nghẽn đo được.** Đo MSPT theo world và p95/p99 thời gian tick với cùng tải. Thử riêng các cờ Ulyx sẵn có (autosave budget, chunk send budget, tracking/AI thích ứng, dirty inventory). Với tính năng còn thiếu, ưu tiên sai lệch tái hiện được, chẳng hạn giới hạn stack potion qua hopper hoặc hành vi offhand trên máy chủ PvP.

**Ưu tiên 3 — chỉ triển khai async mới khi có số liệu.** Giữ event Bukkit, cập nhật world và thứ tự gửi trên luồng sở hữu. Nếu tìm đường thực sự là điểm nghẽn, chỉ đưa phần tính toán trên snapshot bất biến sang worker có hàng đợi giới hạn; kiểm tra lại kết quả trên luồng tick trước khi áp dụng. Hoãn tick world song song và hàng gửi riêng cho inventory/packet vì rủi ro sai thứ tự và mất đồng bộ.
