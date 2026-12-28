package org.ulyxspigot.ulyxspigot;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.ulyxspigot.ulyxspigot.antixray.BlockEntityShield;
import org.ulyxspigot.ulyxspigot.antixray.LineOfSightHider;
import org.ulyxspigot.ulyxspigot.antixray.MiningPatternAlerts;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncDataSaving;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncInventoryUpdates;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncMobSpawning;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncPacketSending;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncPathfinding;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncTracker;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncWorldTicking;
import org.ulyxspigot.ulyxspigot.virtual.UlyxVirtualThreadDispatcher;

public final class UlyxConfig {
   private static final String HEADER = "This is the main configuration file for UlyxSpigot.\nThese options are experimental and should be tested before production use.\n";
   private static final int CURRENT_CONFIG_VERSION = 2;
   private static final File CONFIG_FILE = new File("ulyxspigot", "ulyxspigot.yml");
   private static final Object LOAD_LOCK = new Object();
   private static final Object CACHE_LOCK = new Object();
   private static volatile boolean loaded;
   private static volatile boolean asyncSystemsConfigured;
   private static YamlConfiguration config;
   private static YamlConfiguration shipped;
   private static volatile boolean skipTrialChambers, skipAncientDebris;
   public static boolean disableTrialChambers() { return skipTrialChambers; }
   public static boolean disableAncientDebris() { return skipAncientDebris; }
   private static String serverBrandNameDisplay = "UlyxSpigot";
   private static boolean useSparkTpsAtTpsCommand = false;
   private static boolean metricsEnabled = true;
   public static volatile boolean disableBlockTicking, disableFluidTicking, disableBlockEvents, disableMobWaterSensitivity;
   public static volatile int ticksBeforeKillerReset = 100;
   private static volatile Set<String> disabledGoals = Set.of(), disabledEquipment = Set.of();

   private static Set<String> entityKeys(String key) {
      Set<String> names = new java.util.HashSet<>();
      for (String name : getStringList(key, List.of())) {
         String id = name.trim().toLowerCase(Locale.ROOT);
         if (!id.isEmpty()) names.add(id.contains(":") ? id : "minecraft:" + id);
      }
      return Set.copyOf(names);
   }

   public static boolean skipMobSetup(net.minecraft.world.entity.EntityType<?> type, boolean equipment) {
      Set<String> disabled = equipment ? disabledEquipment : disabledGoals;
      return !disabled.isEmpty() && disabled.contains(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
   }
   private static boolean asyncTrackerEnabled = false;
   private static boolean asyncPathfindingEnabled = false;
   private static int asyncPathfindingThreads = 2;
   private static boolean asyncChunkSendingEnabled = false;
   private static boolean asyncMobSpawningEnabled = false;
   private static boolean asyncDataSavingEnabled = true;
   private static boolean asyncInventoryUpdatesEnabled = false;
   private static boolean asyncPacketSendingEnabled = false;
   private static boolean asyncWorldTickingEnabled = false;
   private static int asyncWorldTickingThreads = 0;
   private static boolean networkTcpFastOpen = false;
   private static volatile boolean networkOptimizeNonFlushPacketSending = false;
   private static volatile boolean networkFilterUselessEntityMotionPackets = false;
   private static volatile boolean antiXrayBlockEntitiesEnabled = false;
   private static List<String> antiXrayBlockEntitiesTypes = BlockEntityShield.DEFAULT_TYPES;
   private static volatile Set<String> antiXrayBlockEntitiesTypeKeys = normalizeRegistryKeys(BlockEntityShield.DEFAULT_TYPES);

   private static Set<String> normalizeRegistryKeys(List<String> entries) {
      if (entries == null || entries.isEmpty()) {
         return Set.of();
      }
      Set<String> names = new java.util.LinkedHashSet<>();
      for (String name : entries) {
         if (name == null) continue;
         String id = name.trim().toLowerCase(Locale.ROOT);
         if (!id.isEmpty()) {
            names.add(id.contains(":") ? id : "minecraft:" + id);
         }
      }
      return names.isEmpty() ? Set.of() : Set.copyOf(names);
   }

   public static boolean isAntiXrayBlockEntitiesEnabled() {
      return antiXrayBlockEntitiesEnabled;
   }

   public static List<String> getAntiXrayBlockEntitiesTypes() {
      return antiXrayBlockEntitiesTypes;
   }

   public static Set<String> getAntiXrayBlockEntitiesTypeKeys() {
      return antiXrayBlockEntitiesTypeKeys;
   }
   private static boolean experimentalReducePlayerChunkSourceUpdates = false;
   private static boolean experimentalReduceChunkMidTickTaskExecution = false;
   private static boolean experimentalDisableChunkNewerVersionLoadCheck = false;
   private static boolean experimentalCompactPalettes = false;
   private static String experimentalNettyTransportType = "EPOLL";
   private static boolean experimentalPrestartVirtualThreads = false;
   private static volatile boolean parallelWorldTickingEnabled = false;
   private static volatile int parallelWorldTickingThreads = 0;
   private static volatile int parallelWorldTickingMinActiveWorlds = 2;
   private static volatile double parallelWorldTickingMinAverageMspt = 0.0;
   private static volatile Set<String> parallelWorldTickingPinnedWorlds = Set.of();

   public static boolean isParallelWorldTickingEnabled() {
      ensureLoaded();
      return parallelWorldTickingEnabled;
   }

   public static int getParallelWorldTickingThreads() {
      ensureLoaded();
      return parallelWorldTickingThreads;
   }

   public static int getParallelWorldTickingMinActiveWorlds() {
      ensureLoaded();
      return parallelWorldTickingMinActiveWorlds;
   }

   public static double getParallelWorldTickingMinAverageMspt() {
      ensureLoaded();
      return parallelWorldTickingMinAverageMspt;
   }

   public static Set<String> getParallelWorldTickingPinnedWorlds() {
      ensureLoaded();
      return parallelWorldTickingPinnedWorlds;
   }

   private static Set<String> normalizePinnedWorlds(List<String> entries) {
      if (entries == null || entries.isEmpty()) {
         return Set.of();
      }
      Set<String> normalized = new java.util.LinkedHashSet<>();
      for (String entry : entries) {
         if (entry != null && !entry.isBlank()) {
            normalized.add(entry.trim().toLowerCase(Locale.ROOT));
         }
      }
      return normalized.isEmpty() ? Set.of() : Set.copyOf(normalized);
   }
   private static boolean developerRecalculateChunksOutOfBounds = false;
   private static boolean developerAllowInvalidEnchantLevels = false;
   private static boolean developerDisableAsyncCatcher = false;
   private static boolean developerDisableSessionLockFile = false;
   private static boolean developerEnableThreadsCommand = false;
   private static boolean developerDebugPistons = false;
   private static boolean developerDebugItemEntities = false;
   private static boolean developerDebugChunkTicking = false;
   private static int developerDebugRateLimitMs = 1000;
   private static boolean miscLogCleanerEnabled = true;
   private static int miscLogCleanerOlderThan = 30;
   private static int miscLogCleanerMaxCount = -1;
   private static boolean miscDisableJoinMessage = false;
   private static boolean miscDisableQuitMessage = false;
   private static String miscSentryDsn = "";
   private static List<String> miscSentryTags = List.of();
   private static volatile boolean startupLogCleanerExecuted;
   private static boolean fixesDisableUnacknowledgedChatKick = true;
   private static boolean fixesFixPluginPlaceholderExploits = false;
   private static boolean fixesAllowTripwireDisarmingExploit = false;
   private static boolean fixesDisableInvalidItemWarn = false;
   private static boolean fixesUseSecureSeedLogic = false;
   private static boolean fixesAlternativeProfileLookup = false;
   private static boolean fixesDisableSavingSnowballs = true;
   private static boolean fixesDisableSavingFireworks = true;
   private static boolean fixesLockOpSystem = false;
   private static volatile boolean fixesMc301114CombatTrackerLeak = true;
   private static volatile int fixesMc301114MaxCombatEntries = 1024;
   private static boolean limitersRedstoneEnabled = false;
   private static int limitersRedstoneMaxRedstonePerTick = 2000;
   private static int limitersRedstoneMaxPistonPerTick = 2000;
   private static int limitersRedstoneMaxHopperPerTick = 2000;
   private static int limitersRedstoneMaxDispenserPerTick = 2000;
   private static int limitersRedstoneMaxDropperPerTick = 2000;
   private static int limitersRedstoneMaxObserverPerTick = 2000;
   private static int limitersRedstoneMaxPistonPush = 12;
   private static Map<String, Integer> limitersRedstoneBlockThreshold = Map.of("OBSERVER", 2000);
   private static int limitersItemMaxMergeAttemptsPerTick = -1;
   private static boolean limitersRemoveExcessMinecarts = true;
   private static boolean limitersRemoveExcessBoats = true;
   private static int limitersExcessMinecartsLimit = 5;
   private static int limitersExcessBoatsLimit = 5;
   private static List<String> limitersNonTickableEntities = List.of("EXAMPLE");
   private static Set<String> limitersNonTickableEntitiesSet = Set.of();
   private static boolean particlesDisableSprintParticles = false;
   private static boolean particlesDisableFallParticles = false;
   private static boolean particlesDisableDeathParticles = false;
   private static boolean particlesDisableBlockBreakParticles = false;
   private static boolean particlesDisableEffectParticles = false;
   private static boolean particlesDisableWaterSplashParticles = false;
   private static boolean particlesDisableBubbleColumnParticles = false;
   private static boolean particlesDisableSpawnerParticles = false;
   private static boolean particlesDisableNewCombatParticles = false;
   private static boolean soundsDisableShoulderEntityAmbientSound = false;
   private static boolean soundsDisablePiglinAngerSound = false;
   private static boolean soundsDisableFootStepSounds = false;
   private static boolean soundsDisableNewCombatSounds = false;
   private static boolean soundsDisableShieldSounds = false;
   private static boolean soundsDisablePistonSounds = false;
   private static boolean performancePacketReducerEnabled = true;
   private static boolean performancePacketReducerReduceHandSwingUpdates = true;
   private static boolean performancePacketReducerFirePacketsEnabled = false;
   private static boolean performancePacketReducerFirePacketsIgnoreInvisible = true;
   private static boolean performanceOptimiseDataPacks = false;
   private static boolean performanceCacheWorldConfigurations = false;
   private static boolean performanceDisableServerDebug = false;
   private static boolean performanceBiomeSeedEnabled = false;
   private static long performanceBiomeSeedObfuscationKey = -5021727204291115347L;
   private static boolean performanceDynamicBrainEnabled = false;
   private static int performanceDynamicBrainMinimumDistance = 12;
   private static int performanceDynamicBrainMaximumActivationPriority = 20;
   private static int performanceDynamicBrainActivationDistanceModifier = 9;
   private static List<String> performanceDynamicBrainDisabledEntities = List.of();
   private static boolean performanceOptimiseBlockEntities = false;
   private static volatile boolean performanceVirtualThreadsEnabled = true;
   private static volatile boolean performanceVirtualThreadsCommandLogging = false;
   private static volatile boolean performanceVirtualThreadsTabCompleting = true;
   private static volatile boolean performanceVirtualThreadsCommandSending = true;
   private static volatile boolean performanceVirtualThreadsChatTextFiltering = true;
   private static volatile boolean performanceVirtualThreadsAuthenticatorScheduler = true;
   private static boolean performanceAlwaysMoistFarmland = false;
   private static boolean performanceAlwaysMoistSugarcane = false;
   private static boolean performanceCheckIfCactusCanSurviveBeforeGrowth = false;
   private static boolean performanceOnlyPlayersUnpackLootTable = true;
   private static boolean performanceOptimisePlayerMovement = false;
   private static boolean performanceOptimisePlayerPickup = false;
   private static boolean performanceOptimiseRails = false;
   private static boolean performanceDisableCriterionTrigger = false;
   private static boolean performanceDisableBlockEntityTicking = false;
   private static boolean performanceDisableTileSnapshotCreation = false;
   private static boolean performanceDisableBlockSnapshotCreation = false;
   private static boolean performanceDisableSpawnerChunkTickIteration = false;
   private static volatile boolean efficientTickLimiter, hopperOptimization, virtualBukkit, virtualChat, optimiseChunkWriting;
   private static volatile int fullTargetCooldown = -1, itemStuckInterval = 1;
   private static volatile int idleHopperMaxTicks;
   private static volatile int idleFurnaceMaxTicks;
   public static volatile boolean adaptiveTracking;
   public static volatile boolean adaptiveMobAI;
   public static volatile boolean suppressMetadata;
   public static volatile long chunkSendBudgetNanos;
   private static volatile boolean dirtyInventoryTracking;
   private static volatile long playerSaveBudgetNanos;
   private static volatile boolean performanceSkipMapItemDataUpdates = true;
   private static volatile boolean performanceReduceUselessEntityMovePackets = true;

   public static int idleHopperMaxTicks() { return idleHopperMaxTicks; }
   public static int idleFurnaceMaxTicks() { return idleFurnaceMaxTicks; }
   public static boolean isDirtyInventoryTrackingEnabled() { return dirtyInventoryTracking; }
   public static long playerSaveBudgetNanos() { return playerSaveBudgetNanos; }
   private static volatile int fluidInterval = 1, blockInterval = 1, eventInterval = 1;
   private static volatile boolean itemMergePrefilter, skipExhaustedMergeScans, fastPacketFilters;
   private static volatile ParticlePolicy particlePolicy = new ParticlePolicy(true, false, 24);
   private static volatile MiningAlertsPolicy miningAlertsPolicy = new MiningAlertsPolicy(false, 300, 40, 0.18, 2.0, 30);

   public static boolean isItemMergePrefilterEnabled() { return itemMergePrefilter; }
   public static boolean isSkipExhaustedMergeScansEnabled() { return skipExhaustedMergeScans; }
   public static boolean useFastPacketFilters() { return fastPacketFilters; }
   public static boolean isPerformanceSkipMapItemDataUpdates() {
      if (!loaded) {
         ensureLoaded();
      }
      return performanceSkipMapItemDataUpdates;
   }

   public static boolean isPerformanceReduceUselessEntityMovePackets() {
      if (!loaded) {
         ensureLoaded();
      }
      return performanceReduceUselessEntityMovePackets;
   }
   public static ParticlePolicy particlePolicy() { return particlePolicy; }

   public record MiningAlertsPolicy(
      boolean enabled,
      int windowSeconds,
      int minStoneBlocks,
      double oreRatioThreshold,
      double buriedVeinWeight,
      int alertCooldownSeconds
   ) {
      public MiningAlertsPolicy {
         windowSeconds = Math.clamp(windowSeconds, 10, 3600);
         minStoneBlocks = Math.clamp(minStoneBlocks, 1, 10000);
         oreRatioThreshold = Math.clamp(oreRatioThreshold, 0.01, 10.0);
         buriedVeinWeight = Math.clamp(buriedVeinWeight, 1.0, 20.0);
         alertCooldownSeconds = Math.clamp(alertCooldownSeconds, 0, 3600);
      }
   }

   public static MiningAlertsPolicy miningAlertsPolicy() {
      ensureLoaded();
      return miningAlertsPolicy;
   }

   public static boolean isAntiXrayMiningAlertsEnabled() {
      ensureLoaded();
      return miningAlertsPolicy.enabled();
   }

   public static int getAntiXrayMiningAlertsWindowSeconds() {
      ensureLoaded();
      return miningAlertsPolicy.windowSeconds();
   }

   public static int getAntiXrayMiningAlertsMinStoneBlocks() {
      ensureLoaded();
      return miningAlertsPolicy.minStoneBlocks();
   }

   public static double getAntiXrayMiningAlertsOreRatioThreshold() {
      ensureLoaded();
      return miningAlertsPolicy.oreRatioThreshold();
   }

   public static double getAntiXrayMiningAlertsBuriedVeinWeight() {
      ensureLoaded();
      return miningAlertsPolicy.buriedVeinWeight();
   }

   public static int getAntiXrayMiningAlertsCooldownSeconds() {
      ensureLoaded();
      return miningAlertsPolicy.alertCooldownSeconds();
   }

   public record ParticlePolicy(boolean earlyCull, boolean limitAmbient, int radius) {
      public ParticlePolicy {
         radius = Math.clamp(radius, 4, 32);
      }

      public int range(String name, boolean forced, boolean alwaysShow) {
         if (forced) return 512;
         if (!limitAmbient || alwaysShow) return 32;
         return switch (name) {
            case "smoke", "large_smoke", "campfire_cosy_smoke", "ash", "white_ash",
                 "spore_blossom_air", "falling_spore_blossom", "cherry_leaves", "pale_oak_leaves" -> radius;
            default -> 32;
         };
      }

      // Same strict comparison and block center as Paper's closerToCenterThan.
      public static boolean inRange(net.minecraft.core.BlockPos pos, double x, double y, double z, int range) {
         double dx = pos.getX() + 0.5 - x;
         double dy = pos.getY() + 0.5 - y;
         double dz = pos.getZ() + 0.5 - z;
         return dx * dx + dy * dy + dz * dz < (double) range * range;
      }
   }

   public static boolean isVirtualBukkitScheduler() { return virtualBukkit; }
   public static boolean isVirtualChatScheduler() { return virtualChat; }
   public static boolean isOptimiseChunkWriting() { return optimiseChunkWriting; }
   public static boolean isHopperOptimizationEnabled() { return hopperOptimization; }
   public static boolean isThrottleFullTargetContainer() { return fullTargetCooldown > 0; }
   public static int getThrottleFullTargetContainer() { return fullTargetCooldown; }
   public static int getTicksBetweenItemStuck() { return itemStuckInterval; }
   public static boolean isEfficientTickLimiterEnabled() { return efficientTickLimiter; }
   public static int worldTickInterval(String type) {
      return switch (type) {
         case "fluid" -> fluidInterval;
         case "block" -> blockInterval;
         case "event" -> eventInterval;
         default -> throw new IllegalArgumentException(type);
      };
   }
   private static int performanceTickingWorldTicksBetweenRaidTicking = 1;
   private static int performanceTickingWorldTicksBetweenStatisticUpdate = 20;
   private static int performanceTickingWorldTicksBetweenPrecipitationUpdates = 5;
   private static int performanceTickingWorldTicksBetweenChunkUpdate = 1;
   private static int performanceTickingEntityTicksBetweenCollisions = 1;
   private static volatile ItemMergeSchedule itemMergeSchedule = new ItemMergeSchedule(2, 40, false);

   public record ItemMergeSchedule(int moving, int stationary, boolean stagger) {
      public ItemMergeSchedule {
         moving = Math.max(1, moving);
         stationary = Math.max(1, stationary);
      }

      public boolean due(boolean changedBlock, int age, int entityId) {
         int period = changedBlock ? moving : stationary;
         if (period == 1) return true;
         if (!stagger) return age % period == 0;
         return ((long) age + entityId) % period == 0;
      }
   }

   public static ItemMergeSchedule itemMergeSchedule() {
      return itemMergeSchedule;
   }
   private static int performanceTickingEntityTicksBetweenLineOfSightUpdate = 10;
   private static int performanceTickingEntityTicksBetweenWaterChecks = 5;
   private static int performanceTickingEntityTicksBetweenEquipmentUpdate = 1;
   private static int performanceTickingEntityTicksBetweenFluidOnEyes = 2;
   private static int performanceTickingEntityTicksBetweenSuffocation = 1;
   private static int performanceTickingEntityTicksBetweenGeneralPathCreation = 4;
   private static int performanceTickingEntityTicksBetweenActivationRangeDelay = 3;
   private static boolean performanceDisableBukkitVanishAPI = false;
   private static boolean behaviorAllowTeleportationWithPassengers = false;
   private static boolean behaviorDisableInitialWorldSpawn = false;
   private static boolean behaviorDisableWorldDataSaving = false;
   private static boolean behaviorDisableChatReporting = false;
   private static boolean behaviorDisablePortalHandling = false;
   private static boolean behaviorDisableProjectileMarginExpansion = false;
   private static boolean behaviorDisableActivationRange = false;
   private static boolean behaviorDisableEntityAI = false;
   private static boolean behaviorDisableTurtleHelmetTicking = false;
   private static boolean behaviorOldDeathItemDropBehavior = false;
   private static boolean behaviorRevertFoodRegeneration = false;
   private static double behaviorCookSpeedMultiplier = 1.0;
   private static boolean behaviorOnlyPlayersPushEntities = false;
   private static boolean behaviorDisableEntitySuffocationCheck = false;
   private static boolean behaviorDisableEntityWorldBorderDamageCheck = false;
   private static boolean behaviorDisableLavaCatchesBlocksOnFire = false;
   private static boolean behaviorDisableLeafDecay = false;
   private static boolean behaviorDisableDragonFightTicking = false;
   private static boolean behaviorDisableWardenSpawnTracking = false;
   private static boolean behaviorDisableSleepAnnounceStatus = false;
   private static boolean behaviorDisableEntityBrain = false;
   private static boolean behaviorDisablePlayerStats = false;
   private static boolean behaviorDisableEntityCollisions = false;
   private static boolean behaviorDisableWeatherCycle = false;
   private static boolean behaviorDisableSkyBrightnessUpdates = false;
   private static boolean behaviorDisableDolphinTreasureGoal = false;
   private static boolean behaviorPistonsAllowTntDuplication = false;
   private static int behaviorStructuresMineshaftMinYLevel = -65;
   private static int behaviorStructuresStrongholdMinYLevel = -65;
   private static int behaviorStructuresStrongholdMaxYLevel = 321;
   private static List<String> loadChunksEntities = List.of("EXAMPLE");
   private static Set<String> loadChunksEntitiesSet = Set.of();
   private static volatile boolean hasLoadChunksEntities = false;
   private static volatile Set<net.minecraft.world.entity.EntityType<?>> resolvedLoadChunksEntityTypes = null;
   private static List<String> waterSensitiveEntities = List.of("EXAMPLE");
   private static Set<String> waterSensitiveEntitiesSet = Set.of();
   private static List<String> entityUpdateInterval = List.of("PLAYER:2");
   private static Map<String, Integer> entityUpdateIntervalByType = Map.of();
   private static volatile it.unimi.dsi.fastutil.objects.Reference2IntMap<net.minecraft.world.entity.EntityType<?>> resolvedEntityUpdateIntervals = null;
   private static boolean disableGrassLightChecks = true;
   private static boolean disableSnowLightChecks = true;
   private static boolean disableSpawnerLightChecks = true;
   private static int spawnerMinSpawnDelay = 200;
   private static int spawnerMaxSpawnDelay = 800;
   private static int spawnerSpawnCount = 4;
   private static int spawnerMaxNearbyEntities = 6;
   private static int spawnerRequiredPlayerRange = 16;
   private static int spawnerSpawnRange = 4;
   private static boolean spawnerDisableMaxNearbyEntitiesCheck = true;
   private static boolean spawnerDisableNearbyPlayersCheck = true;
   private static boolean spawnerDisableObstructionCheck = true;
   private static boolean spawnerDisableWaterPreventSpawnCheck = true;
   private static boolean alternativeFarmsRaidsOldBehavior = false;
   private static boolean alternativeFarmsRaidsDropOminousBottles = false;
   private static double combatMaceLimitFallDistance = -1.0;
   private static boolean combatMaceIgnoreFallDistance = false;
   private static boolean combatAlternativeHitRegistration = false;
   private static boolean combatDisableKnockbackScaling = false;
   private static boolean combatLegacyBlastProtection = false;
   private static boolean combatDisableShieldEffectiveness = false;
   private static boolean combatOldEnchantedGappleEffects = false;
   private static boolean combatImitateSwordBlocking = false;
   private static boolean combatRevertArmorProtection = false;
   private static boolean combatDisableNetheriteKnockbackResistance = false;
   private static boolean combatOldSharpnessDamageBuff = false;
   private static boolean combatPreventCriticalsIfSprinting = true;
   private static boolean combatDisableHitDelay = false;
   private static boolean combatEnableBowBoosting = true;
   private static boolean combatOldCollisionsProjectile = false;
   private static boolean combatDisableSweepingEdge = false;
   private static boolean combatFishingHooksDoKnockback = false;
   private static boolean combatFishingHooksPullEntities = true;
   private static boolean combatOldToolAttackDamage = false;
   private static double combatCriticalModifier = 1.5;
   private static boolean combatKnockbackOldKnockback = false;
   private static double combatKnockbackVertical = 0.4;
   private static double combatKnockbackHorizontal = 0.4;
   private static double combatKnockbackFriction = 2.0;
   private static double combatKnockbackVerticalLimit = 0.4F;

   // --- anti-xray.line-of-sight (experimental) ---
   private static volatile boolean antiXrayLineOfSightEnabled = false;
   private static volatile int antiXrayLineOfSightRadius = 48;
   private static volatile int antiXrayLineOfSightMaxMicrosPerTick = 250;
   private static volatile int antiXrayLineOfSightRaysPerBlock = 4;
   private static volatile LineOfSightConfig antiXrayLineOfSight = new LineOfSightConfig(false, 48, 250, 4);

   public record LineOfSightConfig(boolean enabled, int radius, int maxMicrosPerTick, int raysPerBlock) {
      public LineOfSightConfig {
         radius = Math.clamp(radius, 1, 64);
         maxMicrosPerTick = Math.clamp(maxMicrosPerTick, 1, 10000);
         raysPerBlock = Math.clamp(raysPerBlock, 1, 14);
      }
   }

   private UlyxConfig() {
   }

   public static void ensureLoaded() {
      if (loaded) {
         maybeConfigureAsyncSystems();
      } else {
         synchronized (LOAD_LOCK) {
            if (!loaded) {
               loadConfig();
               runStartupLogCleanerIfNeeded();
               loaded = true;
            }

            maybeConfigureAsyncSystems();
         }
      }
   }

   public static void reload() {
      synchronized (LOAD_LOCK) {
         loadConfig();
         loaded = true;
      }
   }

   public static List<String> getReloadBlockedOptionsFromFile() {
      YamlConfiguration preview = new YamlConfiguration();

      try {
         preview.load(CONFIG_FILE);
      } catch (IOException var2) {
      } catch (InvalidConfigurationException var3) {
         throw new RuntimeException(var3);
      }

      List<String> blockedOptions = new ArrayList<>(3);
      if (preview.getBoolean("experimental.disableChunkNewerVersionLoadCheck", false)) {
         blockedOptions.add("experimental.disableChunkNewerVersionLoadCheck");
      }

      if (preview.getBoolean("developer.disableSessionLockFile", false)) {
         blockedOptions.add("developer.disableSessionLockFile");
      }

      if (preview.getBoolean("experimental.parallel-world-ticking.enabled", false) != parallelWorldTickingEnabled) {
         blockedOptions.add("experimental.parallel-world-ticking.enabled");
      }

      if (preview.getInt("experimental.parallel-world-ticking.threads", 0) != parallelWorldTickingThreads) {
         blockedOptions.add("experimental.parallel-world-ticking.threads");
      }



      return blockedOptions;
   }

   private static void maybeConfigureAsyncSystems() {
      if (!asyncSystemsConfigured && Bukkit.getServer() != null) {
         synchronized (LOAD_LOCK) {
            if (!asyncSystemsConfigured && Bukkit.getServer() != null) {
               UlyxAsyncTracker.reconfigure(asyncTrackerEnabled);
               UlyxAsyncPathfinding.reconfigure(asyncPathfindingEnabled, asyncPathfindingThreads);
               UlyxAsyncMobSpawning.reconfigure(asyncMobSpawningEnabled);
               UlyxAsyncPacketSending.reconfigure(asyncPacketSendingEnabled);
               UlyxAsyncWorldTicking.reconfigure(asyncWorldTickingEnabled, asyncWorldTickingThreads);
               UlyxAsyncDataSaving.reconfigure(asyncDataSavingEnabled);
               UlyxAsyncInventoryUpdates.reconfigure(asyncInventoryUpdatesEnabled);
               asyncSystemsConfigured = true;
            }
         }
      }
   }

   private static Logger logger() {
      Server server = Bukkit.getServer();
      return server != null ? server.getLogger() : Logger.getLogger("UlyxSpigot");
   }

   private static void loadConfig() {
      File parent = CONFIG_FILE.getParentFile();
      if (parent != null && !parent.exists() && !parent.mkdirs()) {
         logger().log(Level.WARNING, "Could not create config directory " + parent.getAbsolutePath());
      }

      copyDefaultConfigIfMissing();
      if (shipped == null) {
         try (InputStream in = UlyxConfig.class.getClassLoader().getResourceAsStream("configurations/ulyxspigot.yml")) {
            if (in == null) throw new IllegalStateException("Missing bundled Ulyx configuration");
            shipped = YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
         } catch (IOException e) { throw new IllegalStateException(e); }
      }
      config = new YamlConfiguration();

      try {
         config.load(CONFIG_FILE);
      } catch (IOException var3) {
      } catch (InvalidConfigurationException var4) {
         logger().log(Level.SEVERE, "Could not load ulyxspigot.yml, please correct your syntax errors", (Throwable)var4);
         throw new RuntimeException(var4);
      }

      config.options()
         .header("This is the main configuration file for UlyxSpigot.\nThese options are experimental and should be tested before production use.\n");
      config.options().parseComments(true);
      config.options().copyDefaults(true);
      for (String path : List.of(
         "asynchronous.pathfinding.enabled",
         "asynchronous.pathfinding.threads",
         "asynchronous.inventory-updates.enabled",
         "asynchronous.world-ticking.enabled",
         "asynchronous.world-ticking.threads",
         "misc.sentry.dsn",
         "misc.sentry.tags",
         "performance.optimiseDataPacks",
         "performance.disableSpawnerChunkTickIteration",
         "performance.packet-reducer.fire-packets.enabled",
         "performance.packet-reducer.fire-packets.ignore-invisible",
         "performance.ticking.world.ticksBetweenStatisticUpdate",
         "performance.ticking.entity.ticksBetweenGeneralPathCreation")) {
         if (config.isSet(path)) logger().warning("[UlyxSpigot] Retired setting ignored: " + path);
      }
      set("config-version", 2);
      skipTrialChambers = getBoolean("behavior.structures.disableTrialChambersGeneration", false);
      skipAncientDebris = getBoolean("behavior.structures.disableAncientDebrisGeneration", false);
      serverBrandNameDisplay = getString("server-brand-name-display", serverBrandNameDisplay);
      useSparkTpsAtTpsCommand = getBoolean("use-spark-tps-at-tps-command", useSparkTpsAtTpsCommand);
      metricsEnabled = getBoolean("metrics.enabled", metricsEnabled);
      asyncDataSavingEnabled = getBoolean("asynchronous.data-saving.enabled", asyncDataSavingEnabled);
      asyncMobSpawningEnabled = getBoolean("asynchronous.mob-spawning.enabled", false);
      asyncTrackerEnabled = getBoolean("asynchronous.tracker.enabled", false);
      asyncChunkSendingEnabled = getBoolean("asynchronous.chunks-sending.enabled", false);
      asyncPacketSendingEnabled = getBoolean("asynchronous.packet-sending.enabled", false);
      asyncWorldTickingEnabled = getBoolean("performance.collect-world-mspt", asyncWorldTickingEnabled);
      networkTcpFastOpen = getBoolean("network.tcp-fast-open", networkTcpFastOpen);
      networkOptimizeNonFlushPacketSending = getBoolean("network.optimize-non-flush-packet-sending", networkOptimizeNonFlushPacketSending);
      networkFilterUselessEntityMotionPackets = getBoolean("network.filter-useless-entity-motion-packets", networkFilterUselessEntityMotionPackets);
      antiXrayBlockEntitiesEnabled = getBoolean("anti-xray.block-entities.enabled", false);
      antiXrayBlockEntitiesTypes = List.copyOf(getStringList("anti-xray.block-entities.types", BlockEntityShield.DEFAULT_TYPES));
      antiXrayBlockEntitiesTypeKeys = normalizeRegistryKeys(antiXrayBlockEntitiesTypes);
      BlockEntityShield.invalidateCache();
      experimentalReducePlayerChunkSourceUpdates = getBoolean("experimental.reducePlayerChunkSourceUpdates", experimentalReducePlayerChunkSourceUpdates);
      experimentalReduceChunkMidTickTaskExecution = getBoolean("experimental.reduceChunkMidTickTaskExecution", experimentalReduceChunkMidTickTaskExecution);
      experimentalDisableChunkNewerVersionLoadCheck = getBoolean(
         "experimental.disableChunkNewerVersionLoadCheck", experimentalDisableChunkNewerVersionLoadCheck
      );
      experimentalCompactPalettes = getBoolean("experimental.compactPalettes", experimentalCompactPalettes);
      experimentalNettyTransportType = getString("experimental.netty-transport-type", experimentalNettyTransportType);
      experimentalPrestartVirtualThreads = getBoolean("experimental.prestartVirtualThreads", experimentalPrestartVirtualThreads);
      parallelWorldTickingEnabled = getBoolean("experimental.parallel-world-ticking.enabled", false);
      parallelWorldTickingThreads = Math.clamp(getInt("experimental.parallel-world-ticking.threads", 0), 0, 16);
      parallelWorldTickingMinActiveWorlds = Math.max(2, getInt("experimental.parallel-world-ticking.min-active-worlds", 2));
      parallelWorldTickingMinAverageMspt = Math.clamp(getDouble("experimental.parallel-world-ticking.min-average-mspt", 0.0), 0.0, 50.0);
      parallelWorldTickingPinnedWorlds = normalizePinnedWorlds(
         getStringList("experimental.parallel-world-ticking.pinned-coordinator-worlds", List.of())
      );
      developerRecalculateChunksOutOfBounds = getBoolean("developer.recalculateChunksOutOfBounds", developerRecalculateChunksOutOfBounds);
      developerAllowInvalidEnchantLevels = getBoolean("developer.allowInvalidEnchantLevels", developerAllowInvalidEnchantLevels);
      developerDisableAsyncCatcher = getBoolean("developer.disableAsyncCatcher", developerDisableAsyncCatcher);
      developerDisableSessionLockFile = getBoolean("developer.disableSessionLockFile", developerDisableSessionLockFile);
      developerEnableThreadsCommand = getBoolean("developer.enable-threads-command", developerEnableThreadsCommand);
      developerDebugPistons = getBoolean("developer.debug.pistons", developerDebugPistons);
      developerDebugItemEntities = getBoolean("developer.debug.item-entities", developerDebugItemEntities);
      developerDebugChunkTicking = getBoolean("developer.debug.chunk-ticking", developerDebugChunkTicking);
      developerDebugRateLimitMs = Math.max(0, Math.min(60000, getInt("developer.debug.rate-limit-ms", developerDebugRateLimitMs)));
      if (developerDebugPistons || developerDebugItemEntities || developerDebugChunkTicking) {
         logger()
            .warning(
               "[UlyxSpigot] Developer debug logging is enabled: pistons="
                  + developerDebugPistons
                  + ", item-entities="
                  + developerDebugItemEntities
                  + ", chunk-ticking="
                  + developerDebugChunkTicking
                  + ", rate-limit-ms="
                  + developerDebugRateLimitMs
            );
      }

      miscLogCleanerEnabled = getBoolean("misc.log-cleaner.enabled", miscLogCleanerEnabled);
      miscLogCleanerOlderThan = getInt("misc.log-cleaner.older-than", miscLogCleanerOlderThan);
      miscLogCleanerMaxCount = getInt("misc.log-cleaner.max-count", miscLogCleanerMaxCount);
      miscDisableJoinMessage = getBoolean("misc.disableJoinMessage", miscDisableJoinMessage);
      miscDisableQuitMessage = getBoolean("misc.disableQuitMessage", miscDisableQuitMessage);
      fixesDisableUnacknowledgedChatKick = getBoolean("fixes.disableUnacknowledgedChatKick", fixesDisableUnacknowledgedChatKick);
      fixesFixPluginPlaceholderExploits = getBoolean("fixes.fixPluginPlaceholderExploits", fixesFixPluginPlaceholderExploits);
      fixesAllowTripwireDisarmingExploit = getBoolean("fixes.allowTripwireDisarmingExploit", fixesAllowTripwireDisarmingExploit);
      fixesDisableInvalidItemWarn = getBoolean("fixes.disableInvalidItemWarn", fixesDisableInvalidItemWarn);
      fixesUseSecureSeedLogic = getBoolean("fixes.useSecureSeedLogic", fixesUseSecureSeedLogic);
      fixesAlternativeProfileLookup = getBoolean("fixes.alternativeProfileLookup", fixesAlternativeProfileLookup);
      fixesDisableSavingSnowballs = getBoolean("fixes.disableSavingSnowballs", fixesDisableSavingSnowballs);
      fixesDisableSavingFireworks = getBoolean("fixes.disableSavingFireworks", fixesDisableSavingFireworks);
      fixesLockOpSystem = getBoolean("fixes.lockOpSystem", fixesLockOpSystem);
      fixesMc301114CombatTrackerLeak = getBoolean("fixes.mc-301114-combat-tracker-memory-leak", fixesMc301114CombatTrackerLeak);
      fixesMc301114MaxCombatEntries = Math.max(16, getInt("fixes.mc-301114-max-combat-entries", fixesMc301114MaxCombatEntries));
      miningAlertsPolicy = new MiningAlertsPolicy(
         getBoolean("anti-xray.mining-alerts.enabled", false),
         getInt("anti-xray.mining-alerts.window-seconds", 300),
         getInt("anti-xray.mining-alerts.min-stone-blocks", 40),
         getDouble("anti-xray.mining-alerts.ore-ratio-threshold", 0.18),
         getDouble("anti-xray.mining-alerts.buried-vein-weight", 2.0),
         getInt("anti-xray.mining-alerts.alert-cooldown-seconds", 30)
      );
      MiningPatternAlerts.onConfigReload(miningAlertsPolicy);
      limitersRedstoneEnabled = getBoolean("limiters.redstone.enabled", limitersRedstoneEnabled);
      limitersRedstoneMaxRedstonePerTick = Math.max(-1, getInt("limiters.redstone.maxRedstonePerTick", limitersRedstoneMaxRedstonePerTick));
      limitersRedstoneMaxPistonPerTick = Math.max(-1, getInt("limiters.redstone.maxPistonPerTick", limitersRedstoneMaxPistonPerTick));
      limitersRedstoneMaxHopperPerTick = Math.max(-1, getInt("limiters.redstone.maxHopperPerTick", limitersRedstoneMaxHopperPerTick));
      limitersRedstoneMaxDispenserPerTick = Math.max(-1, getInt("limiters.redstone.maxDispenserPerTick", limitersRedstoneMaxDispenserPerTick));
      limitersRedstoneMaxDropperPerTick = Math.max(-1, getInt("limiters.redstone.maxDropperPerTick", limitersRedstoneMaxDropperPerTick));
      limitersRedstoneMaxObserverPerTick = Math.max(-1, getInt("limiters.redstone.maxObserverPerTick", limitersRedstoneMaxObserverPerTick));
      limitersRedstoneMaxPistonPush = Math.max(0, getInt("limiters.redstone.maxPistonPush", limitersRedstoneMaxPistonPush));
      limitersRedstoneBlockThreshold = parseKeyIntSection("limiters.redstone.block-threshold", limitersRedstoneBlockThreshold);
      limitersItemMaxMergeAttemptsPerTick = getInt("limiters.item.max-merge-attempts-per-tick", limitersItemMaxMergeAttemptsPerTick);
      limitersRemoveExcessMinecarts = getBoolean("limiters.remove-excess.removeExcessMinecarts", limitersRemoveExcessMinecarts);
      limitersRemoveExcessBoats = getBoolean("limiters.remove-excess.removeExcessBoats", limitersRemoveExcessBoats);
      limitersExcessMinecartsLimit = Math.max(0, getInt("limiters.remove-excess.excessMinecartsLimit", limitersExcessMinecartsLimit));
      limitersExcessBoatsLimit = Math.max(0, getInt("limiters.remove-excess.excessBoatsLimit", limitersExcessBoatsLimit));
      limitersNonTickableEntities = getStringList("limiters.non-tickable-entities", limitersNonTickableEntities);
      limitersNonTickableEntitiesSet = parseEntityTypeSet(limitersNonTickableEntities, "limiters.non-tickable-entities");
      particlesDisableSprintParticles = getBoolean("particles.disableSprintParticles", particlesDisableSprintParticles);
      particlesDisableFallParticles = getBoolean("particles.disableFallParticles", particlesDisableFallParticles);
      particlesDisableDeathParticles = getBoolean("particles.disableDeathParticles", particlesDisableDeathParticles);
      particlesDisableBlockBreakParticles = getBoolean("particles.disableBlockBreakParticles", particlesDisableBlockBreakParticles);
      particlesDisableEffectParticles = getBoolean("particles.disableEffectParticles", particlesDisableEffectParticles);
      particlesDisableWaterSplashParticles = getBoolean("particles.disableWaterSplashParticles", particlesDisableWaterSplashParticles);
      particlesDisableBubbleColumnParticles = getBoolean("particles.disableBubbleColumnParticles", particlesDisableBubbleColumnParticles);
      particlesDisableSpawnerParticles = getBoolean("particles.disableSpawnerParticles", particlesDisableSpawnerParticles);
      particlesDisableNewCombatParticles = getBoolean("particles.disableNewCombatParticles", particlesDisableNewCombatParticles);
      soundsDisableShoulderEntityAmbientSound = getBoolean("sounds.disableShoulderEntityAmbientSound", soundsDisableShoulderEntityAmbientSound);
      soundsDisablePiglinAngerSound = getBoolean("sounds.disablePiglinAngerSound", soundsDisablePiglinAngerSound);
      soundsDisableFootStepSounds = getBoolean("sounds.disableFootStepSounds", soundsDisableFootStepSounds);
      soundsDisableNewCombatSounds = getBoolean("sounds.disableNewCombatSounds", soundsDisableNewCombatSounds);
      soundsDisableShieldSounds = getBoolean("sounds.disableShieldSounds", soundsDisableShieldSounds);
      soundsDisablePistonSounds = getBoolean("sounds.disablePistonSounds", soundsDisablePistonSounds);
      performancePacketReducerEnabled = getBoolean("performance.packet-reducer.enabled", performancePacketReducerEnabled);
      performancePacketReducerReduceHandSwingUpdates = getBoolean(
         "performance.packet-reducer.reduceHandSwingUpdates", performancePacketReducerReduceHandSwingUpdates
      );
      performanceCacheWorldConfigurations = getBoolean("performance.cacheWorldConfigurations", performanceCacheWorldConfigurations);
      performanceDisableServerDebug = getBoolean("performance.disableServerDebug", performanceDisableServerDebug);
      performanceBiomeSeedEnabled = getBoolean("performance.biome-seed.enabled", performanceBiomeSeedEnabled);
      performanceBiomeSeedObfuscationKey = getLong("performance.biome-seed.obfuscation-key", performanceBiomeSeedObfuscationKey);
      performanceDynamicBrainEnabled = getBoolean("performance.dynamic-brain.enabled", performanceDynamicBrainEnabled);
      performanceDynamicBrainMinimumDistance = Math.max(0, getInt("performance.dynamic-brain.minimum-distance", performanceDynamicBrainMinimumDistance));
      performanceDynamicBrainMaximumActivationPriority = Math.max(
         1, getInt("performance.dynamic-brain.maximum-activation-priority", performanceDynamicBrainMaximumActivationPriority)
      );
       performanceDynamicBrainActivationDistanceModifier = Math.clamp(
          getInt("performance.dynamic-brain.activation-distance-modifier", performanceDynamicBrainActivationDistanceModifier), 0, 31
      );
      performanceDynamicBrainDisabledEntities = getStringList("performance.dynamic-brain.disabled-entities", performanceDynamicBrainDisabledEntities);
      UlyxDab.invalidate();
      virtualBukkit = getBoolean("performance.virtual-threads.bukkit-scheduler", false);
      virtualChat = getBoolean("performance.virtual-threads.chat-scheduler", false);
      optimiseChunkWriting = getBoolean("performance.optimiseChunkWriting", true);
      hopperOptimization = getBoolean("performance.hoppers.enabled", true);
      adaptiveTracking = getBoolean("performance.adaptive-entity-tracking", false);
      adaptiveMobAI = getBoolean("performance.adaptive-mob-ai", false);
      suppressMetadata = getBoolean("performance.redundant-metadata-suppression", false);
      chunkSendBudgetNanos = getBoolean("performance.chunk-send-budget.enabled", false)
         ? 1000L * Math.clamp(getInt("performance.chunk-send-budget.microseconds", 1000), 100, 20000) : 0L;
      int idleLimit = Math.clamp(getInt("performance.hoppers.idle-backoff.max-ticks", 8), 1, 40);
      idleHopperMaxTicks = hopperOptimization && getBoolean("performance.hoppers.idle-backoff.enabled", false) ? idleLimit : 0;
      int furnaceIdleLimit = Math.clamp(getInt("performance.idle-furnace-backoff.max-ticks", 40), 1, 200);
      idleFurnaceMaxTicks = getBoolean("performance.idle-furnace-backoff.enabled", false) ? furnaceIdleLimit : 0;
      dirtyInventoryTracking = getBoolean("performance.dirty-inventory-tracking", false);
      int saveMicros = Math.clamp(getInt("performance.player-autosave-budget.microseconds", 1500), 100, 20000);
      playerSaveBudgetNanos = getBoolean("performance.player-autosave-budget.enabled", false) ? saveMicros * 1000L : 0L;
      fullTargetCooldown = Math.clamp(getInt("performance.hoppers.throttleFullTargetContainer", -1), -1, 1200);
      itemStuckInterval = Math.clamp(getInt("performance.ticking.world.ticksBetweenItemStuck", 1), 1, 20);
      efficientTickLimiter = getBoolean("performance.ticking.enableEfficientTickLimiter", false);
      fluidInterval = Math.clamp(getInt("performance.ticking.world.ticksBetweenFluidTicking", 1), 1, 20);
      blockInterval = Math.clamp(getInt("performance.ticking.world.ticksBetweenBlockTicking", 1), 1, 20);
      eventInterval = Math.clamp(getInt("performance.ticking.world.ticksBetweenBlockEvents", 1), 1, 20);
      gg.pufferfish.pufferfish.simd.ImagePalette.setEnabled(getBoolean("performance.map-palette-deduplication", false));
      performanceSkipMapItemDataUpdates = getBoolean(
         "performance.skip-map-item-data-updates-without-craft-renderer", performanceSkipMapItemDataUpdates
      );
      performanceReduceUselessEntityMovePackets = getBoolean(
         "performance.reduce-useless-entity-move-packets", performanceReduceUselessEntityMovePackets
      );
      itemMergePrefilter = getBoolean("performance.item-merge-prefilter", true);
      skipExhaustedMergeScans = getBoolean("performance.skip-exhausted-merge-scans", true);
      fastPacketFilters = getBoolean("performance.fast-packet-filters", true);
      particlePolicy = new ParticlePolicy(
         getBoolean("performance.particle-broadcast.early-cull", true),
         getBoolean("performance.particle-broadcast.limit-ambient", false),
         getInt("performance.particle-broadcast.ambient-radius", 24)
      );
      performanceOptimiseBlockEntities = getBoolean("performance.optimiseBlockEntities", performanceOptimiseBlockEntities);
      performanceVirtualThreadsEnabled = getBoolean("performance.virtual-threads.enabled", performanceVirtualThreadsEnabled);
      performanceVirtualThreadsCommandLogging = getBoolean("performance.virtual-threads.command-logging", performanceVirtualThreadsCommandLogging);
      performanceVirtualThreadsTabCompleting = getBoolean("performance.virtual-threads.tab-completing", performanceVirtualThreadsTabCompleting);
      performanceVirtualThreadsCommandSending = getBoolean("performance.virtual-threads.command-sending", performanceVirtualThreadsCommandSending);
      performanceVirtualThreadsChatTextFiltering = getBoolean("performance.virtual-threads.chat-text-filtering", performanceVirtualThreadsChatTextFiltering);
      performanceVirtualThreadsAuthenticatorScheduler = getBoolean(
         "performance.virtual-threads.authenticator-scheduler", performanceVirtualThreadsAuthenticatorScheduler
      );
       UlyxVirtualThreadDispatcher.reconfigure(
          experimentalPrestartVirtualThreads && performanceVirtualThreadsEnabled,
          performanceVirtualThreadsCommandLogging,
          performanceVirtualThreadsTabCompleting,
         performanceVirtualThreadsAuthenticatorScheduler
      );
      performanceAlwaysMoistFarmland = getBoolean("performance.alwaysMoistFarmland", performanceAlwaysMoistFarmland);
      performanceAlwaysMoistSugarcane = getBoolean("performance.alwaysMoistSugarcane", performanceAlwaysMoistSugarcane);
      performanceCheckIfCactusCanSurviveBeforeGrowth = getBoolean(
         "performance.checkIfCactusCanSurviveBeforeGrowth", performanceCheckIfCactusCanSurviveBeforeGrowth
      );
      performanceOnlyPlayersUnpackLootTable = getBoolean("performance.onlyPlayersUnpackLootTable", performanceOnlyPlayersUnpackLootTable);
      performanceOptimisePlayerMovement = getBoolean("performance.optimisePlayerMovement", performanceOptimisePlayerMovement);
      performanceOptimiseRails = getBoolean("performance.optimiseRails", performanceOptimiseRails);
      performanceOptimisePlayerPickup = getBoolean("performance.optimisePlayerPickup", performanceOptimisePlayerPickup);
      performanceDisableCriterionTrigger = getBoolean("performance.disableCriterionTrigger", performanceDisableCriterionTrigger);
      performanceDisableBlockEntityTicking = getBoolean("performance.disableBlockEntityTicking", performanceDisableBlockEntityTicking);
      performanceDisableTileSnapshotCreation = getBoolean("performance.disableTileSnapshotCreation", performanceDisableTileSnapshotCreation);
      performanceDisableBlockSnapshotCreation = getBoolean("performance.disableBlockSnapshotCreation", performanceDisableBlockSnapshotCreation);
      performanceTickingWorldTicksBetweenRaidTicking = Math.max(
         1, getInt("performance.ticking.world.ticksBetweenRaidTicking", performanceTickingWorldTicksBetweenRaidTicking)
      );
      performanceTickingWorldTicksBetweenPrecipitationUpdates = Math.max(
         1, getInt("performance.ticking.world.ticksBetweenPrecipitationUpdates", performanceTickingWorldTicksBetweenPrecipitationUpdates)
      );
      performanceTickingWorldTicksBetweenChunkUpdate = Math.max(
         1, getInt("performance.ticking.world.ticksBetweenChunkUpdate", performanceTickingWorldTicksBetweenChunkUpdate)
      );
      itemMergeSchedule = new ItemMergeSchedule(
         getInt("performance.ticking.world.ticksBetweenMovingItemMergeSearch", 2),
         getInt("performance.ticking.world.ticksBetweenStaticItemMergeSearch", 40),
         getBoolean("performance.ticking.world.staggerItemMergeSearch", false)
      );
      performanceTickingEntityTicksBetweenCollisions = Math.max(
         1, getInt("performance.ticking.entity.ticksBetweenCollisions", performanceTickingEntityTicksBetweenCollisions)
      );
      performanceTickingEntityTicksBetweenLineOfSightUpdate = Math.max(
         1, getInt("performance.ticking.entity.ticksBetweenLineOfSightUpdate", performanceTickingEntityTicksBetweenLineOfSightUpdate)
      );
      performanceTickingEntityTicksBetweenWaterChecks = Math.max(
         1, getInt("performance.ticking.entity.ticksBetweenWaterChecks", performanceTickingEntityTicksBetweenWaterChecks)
      );
      performanceTickingEntityTicksBetweenEquipmentUpdate = Math.max(
         1, getInt("performance.ticking.entity.ticksBetweenEquipmentUpdate", performanceTickingEntityTicksBetweenEquipmentUpdate)
      );
      performanceTickingEntityTicksBetweenFluidOnEyes = Math.max(
         1, getInt("performance.ticking.entity.ticksBetweenFluidOnEyes", performanceTickingEntityTicksBetweenFluidOnEyes)
      );
      performanceTickingEntityTicksBetweenSuffocation = Math.max(
         1, getInt("performance.ticking.entity.ticksBetweenSuffocation", performanceTickingEntityTicksBetweenSuffocation)
      );
      performanceTickingEntityTicksBetweenActivationRangeDelay = Math.max(
         1, getInt("performance.ticking.entity.ticksBetweenActivationRangeDelay", performanceTickingEntityTicksBetweenActivationRangeDelay)
      );
      performanceDisableBukkitVanishAPI = getBoolean("performance.disableBukkitVanishAPI", performanceDisableBukkitVanishAPI);
      behaviorAllowTeleportationWithPassengers = getBoolean("behavior.allowTeleportationWithPassengers", behaviorAllowTeleportationWithPassengers);
      disableBlockTicking = getBoolean("behavior.disableBlockTicking", false);
      disableFluidTicking = getBoolean("behavior.disableFluidTicking", false);
      disableBlockEvents = getBoolean("behavior.disableBlockEvents", false);
      disableMobWaterSensitivity = getBoolean("behavior.disableMobWaterSensitivity", false);
      ticksBeforeKillerReset = Math.max(0, getInt("behavior.ticksBeforeKillerReset", 100));
      disabledGoals = entityKeys("behavior.disable-goals.entities");
      disabledEquipment = entityKeys("behavior.disable-default-equipment-population.entities");
      behaviorDisableInitialWorldSpawn = getBoolean("behavior.disableInitialWorldSpawn", behaviorDisableInitialWorldSpawn);
      behaviorDisableWorldDataSaving = getBoolean("behavior.disableWorldDataSaving", behaviorDisableWorldDataSaving);
      behaviorDisableChatReporting = getBoolean("behavior.disableChatReporting", behaviorDisableChatReporting);
      behaviorDisablePortalHandling = getBoolean("behavior.disablePortalHandling", behaviorDisablePortalHandling);
      behaviorDisableProjectileMarginExpansion = getBoolean("behavior.disableProjectileMarginExpansion", behaviorDisableProjectileMarginExpansion);
      behaviorDisableActivationRange = getBoolean("behavior.disableActivationRange", behaviorDisableActivationRange);
      behaviorDisableEntityAI = getBoolean("behavior.disableEntityAI", behaviorDisableEntityAI);
      behaviorDisableTurtleHelmetTicking = getBoolean("behavior.disableTurtleHelmetTicking", behaviorDisableTurtleHelmetTicking);
      behaviorOldDeathItemDropBehavior = getBoolean("behavior.oldDeathItemDropBehavior", behaviorOldDeathItemDropBehavior);
      behaviorRevertFoodRegeneration = getBoolean("behavior.revertFoodRegeneration", behaviorRevertFoodRegeneration);
      behaviorCookSpeedMultiplier = Math.max(0.01, getDouble("behavior.cookSpeedMultiplier", behaviorCookSpeedMultiplier));
      behaviorOnlyPlayersPushEntities = getBoolean("behavior.onlyPlayersPushEntities", behaviorOnlyPlayersPushEntities);
      behaviorDisableEntitySuffocationCheck = getBoolean("behavior.disableEntitySuffocationCheck", behaviorDisableEntitySuffocationCheck);
      behaviorDisableEntityWorldBorderDamageCheck = getBoolean("behavior.disableEntityWorldBorderDamageCheck", behaviorDisableEntityWorldBorderDamageCheck);
      behaviorDisableLavaCatchesBlocksOnFire = getBoolean("behavior.disableLavaCatchesBlocksOnFire", behaviorDisableLavaCatchesBlocksOnFire);
      behaviorDisableLeafDecay = getBoolean("behavior.disableLeafDecay", behaviorDisableLeafDecay);
      behaviorDisableDragonFightTicking = getBoolean("behavior.disableDragonFightTicking", behaviorDisableDragonFightTicking);
      behaviorDisableWardenSpawnTracking = getBoolean("behavior.disableWardenSpawnTracking", behaviorDisableWardenSpawnTracking);
      behaviorDisableSleepAnnounceStatus = getBoolean("behavior.disableSleepAnnounceStatus", behaviorDisableSleepAnnounceStatus);
      behaviorDisableEntityBrain = getBoolean("behavior.disableEntityBrain", behaviorDisableEntityBrain);
      behaviorDisablePlayerStats = getBoolean("behavior.disablePlayerStats", behaviorDisablePlayerStats);
      behaviorDisableEntityCollisions = getBoolean("behavior.disableEntityCollisions", behaviorDisableEntityCollisions);
      behaviorDisableWeatherCycle = getBoolean("behavior.disableWeatherCycle", behaviorDisableWeatherCycle);
      behaviorDisableSkyBrightnessUpdates = getBoolean("behavior.disableSkyBrightnessUpdates", behaviorDisableSkyBrightnessUpdates);
      behaviorDisableDolphinTreasureGoal = getBoolean("behavior.disableDolphinTreasureGoal", behaviorDisableDolphinTreasureGoal);
      behaviorPistonsAllowTntDuplication = getBoolean("behavior.pistons.allowTntDuplication", behaviorPistonsAllowTntDuplication);
      behaviorStructuresMineshaftMinYLevel = getInt("behavior.structures.mineshaftMinYLevel", behaviorStructuresMineshaftMinYLevel);
      behaviorStructuresStrongholdMinYLevel = getInt("behavior.structures.strongholdMinYLevel", behaviorStructuresStrongholdMinYLevel);
      behaviorStructuresStrongholdMaxYLevel = getInt("behavior.structures.strongholdMaxYLevel", behaviorStructuresStrongholdMaxYLevel);
      loadChunksEntities = getStringList("load-chunks.entities", loadChunksEntities);
      waterSensitiveEntities = getStringList("water-sensitive.entities", waterSensitiveEntities);
      entityUpdateInterval = getStringList("entity-update-interval", entityUpdateInterval);
      loadChunksEntitiesSet = parseEntityTypeSet(loadChunksEntities, "load-chunks.entities");
      waterSensitiveEntitiesSet = parseEntityTypeSet(waterSensitiveEntities, "water-sensitive.entities");
      entityUpdateIntervalByType = parseEntityUpdateIntervals(entityUpdateInterval);
      synchronized (CACHE_LOCK) {
         hasLoadChunksEntities = hasActiveEntityEntries(loadChunksEntitiesSet);
         resolvedLoadChunksEntityTypes = null;
         resolvedEntityUpdateIntervals = null;
      }
      disableGrassLightChecks = getBoolean("disableGrassLightChecks", disableGrassLightChecks);
      disableSnowLightChecks = getBoolean("disableSnowLightChecks", disableSnowLightChecks);
      disableSpawnerLightChecks = getBoolean("disableSpawnerLightChecks", disableSpawnerLightChecks);
      spawnerMinSpawnDelay = Math.max(0, getInt("spawner.minSpawnDelay", spawnerMinSpawnDelay));
      spawnerMaxSpawnDelay = Math.max(spawnerMinSpawnDelay, getInt("spawner.maxSpawnDelay", spawnerMaxSpawnDelay));
      spawnerSpawnCount = Math.max(1, getInt("spawner.spawnCount", spawnerSpawnCount));
      spawnerMaxNearbyEntities = Math.max(0, getInt("spawner.maxNearbyEntities", spawnerMaxNearbyEntities));
      spawnerRequiredPlayerRange = Math.max(0, getInt("spawner.requiredPlayerRange", spawnerRequiredPlayerRange));
      spawnerSpawnRange = Math.max(0, getInt("spawner.spawnRange", spawnerSpawnRange));
      spawnerDisableMaxNearbyEntitiesCheck = getBoolean("spawner.disableMaxNearbyEntitiesCheck", spawnerDisableMaxNearbyEntitiesCheck);
      spawnerDisableNearbyPlayersCheck = getBoolean("spawner.disableNearbyPlayersCheck", spawnerDisableNearbyPlayersCheck);
      spawnerDisableObstructionCheck = getBoolean("spawner.disableObstructionCheck", spawnerDisableObstructionCheck);
      spawnerDisableWaterPreventSpawnCheck = getBoolean("spawner.disableWaterPreventSpawnCheck", spawnerDisableWaterPreventSpawnCheck);
      alternativeFarmsRaidsOldBehavior = getBoolean("alternative-farms.raids.old-behavior", alternativeFarmsRaidsOldBehavior);
      alternativeFarmsRaidsDropOminousBottles = getBoolean("alternative-farms.raids.drop-ominous-bottles", alternativeFarmsRaidsDropOminousBottles);
      combatMaceLimitFallDistance = getDouble("combat.mace.limit-fall-distance", combatMaceLimitFallDistance);
      combatMaceIgnoreFallDistance = getBoolean("combat.mace.ignore-fall-distance", combatMaceIgnoreFallDistance);
      combatAlternativeHitRegistration = getBoolean("combat.alternative-hit-registration", combatAlternativeHitRegistration);
      combatDisableKnockbackScaling = getBoolean("combat.disableKnockbackScaling", combatDisableKnockbackScaling);
      combatLegacyBlastProtection = getBoolean("combat.legacyBlastProtection", combatLegacyBlastProtection);
      combatDisableShieldEffectiveness = getBoolean("combat.disableShieldEffectiveness", combatDisableShieldEffectiveness);
      combatOldEnchantedGappleEffects = getBoolean("combat.oldEnchantedGappleEffects", combatOldEnchantedGappleEffects);
      combatImitateSwordBlocking = getBoolean("combat.imitateSwordBlocking", combatImitateSwordBlocking);
      combatRevertArmorProtection = getBoolean("combat.revertArmorProtection", combatRevertArmorProtection);
      combatDisableNetheriteKnockbackResistance = getBoolean("combat.disableNetheriteKnockbackResistance", combatDisableNetheriteKnockbackResistance);
      combatOldSharpnessDamageBuff = getBoolean("combat.oldSharpnessDamageBuff", combatOldSharpnessDamageBuff);
      combatPreventCriticalsIfSprinting = getBoolean("combat.preventCriticalsIfSprinting", combatPreventCriticalsIfSprinting);
      combatDisableHitDelay = getBoolean("combat.disableHitDelay", combatDisableHitDelay);
      combatEnableBowBoosting = getBoolean("combat.enableBowBoosting", combatEnableBowBoosting);
      combatOldCollisionsProjectile = getBoolean("combat.oldCollisionsProjectile", combatOldCollisionsProjectile);
      combatDisableSweepingEdge = getBoolean("combat.disableSweepingEdge", combatDisableSweepingEdge);
      combatFishingHooksDoKnockback = getBoolean("combat.fishingHooksDoKnockback", combatFishingHooksDoKnockback);
      combatFishingHooksPullEntities = getBoolean("combat.fishingHooksPullEntities", combatFishingHooksPullEntities);
      combatOldToolAttackDamage = getBoolean("combat.oldToolAttackDamage", combatOldToolAttackDamage);
      combatCriticalModifier = getDouble("combat.criticalModifier", combatCriticalModifier);
      combatKnockbackOldKnockback = getBoolean("combat.knockback.oldKnockback", combatKnockbackOldKnockback);
      combatKnockbackVertical = getDouble("combat.knockback.vertical", combatKnockbackVertical);
      combatKnockbackHorizontal = getDouble("combat.knockback.horizontal", combatKnockbackHorizontal);
      combatKnockbackFriction = getDouble("combat.knockback.friction", combatKnockbackFriction);
      combatKnockbackVerticalLimit = getDouble("combat.knockback.verticalLimit", combatKnockbackVerticalLimit);

      // --- anti-xray.line-of-sight (experimental) ---
      antiXrayLineOfSightEnabled = getBoolean("anti-xray.line-of-sight.enabled", false);
      antiXrayLineOfSightRadius = Math.clamp(getInt("anti-xray.line-of-sight.radius", 48), 1, 64);
      antiXrayLineOfSightMaxMicrosPerTick = Math.clamp(getInt("anti-xray.line-of-sight.max-micros-per-tick", 250), 1, 10000);
      antiXrayLineOfSightRaysPerBlock = Math.clamp(getInt("anti-xray.line-of-sight.rays-per-block", 4), 1, 14);
      antiXrayLineOfSight = new LineOfSightConfig(
         antiXrayLineOfSightEnabled,
         antiXrayLineOfSightRadius,
         antiXrayLineOfSightMaxMicrosPerTick,
         antiXrayLineOfSightRaysPerBlock
      );
      LineOfSightHider.reconfigure(antiXrayLineOfSightEnabled);

      asyncSystemsConfigured = false;
      maybeConfigureAsyncSystems();

      try {
         config.save(CONFIG_FILE);
      } catch (IOException var2) {
         logger().log(Level.SEVERE, "Could not save " + CONFIG_FILE, (Throwable)var2);
      }
   }

   public static String getServerBrandNameDisplay() {
      ensureLoaded();
      return serverBrandNameDisplay;
   }

   public static boolean isUseSparkTpsAtTpsCommand() {
      ensureLoaded();
      return useSparkTpsAtTpsCommand;
   }

   public static boolean isMetricsEnabled() {
      ensureLoaded();
      return metricsEnabled;
   }

   public static boolean isAsyncTrackerEnabled() {
      ensureLoaded();
      return asyncTrackerEnabled;
   }

   public static boolean isAsyncPathfindingEnabled() {
      ensureLoaded();
      return asyncPathfindingEnabled;
   }

   public static int getAsyncPathfindingThreads() {
      ensureLoaded();
      return asyncPathfindingThreads;
   }

   public static boolean isAsyncChunkSendingEnabled() {
      ensureLoaded();
      return asyncChunkSendingEnabled;
   }

   public static boolean isAsyncMobSpawningEnabled() {
      ensureLoaded();
      return asyncMobSpawningEnabled;
   }

   public static boolean isAsyncDataSavingEnabled() {
      ensureLoaded();
      return asyncDataSavingEnabled;
   }

   public static boolean isAsyncInventoryUpdatesEnabled() {
      ensureLoaded();
      return asyncInventoryUpdatesEnabled;
   }

   public static boolean isAsyncPacketSendingEnabled() {
      ensureLoaded();
      return asyncPacketSendingEnabled;
   }

   public static boolean isAsyncWorldTickingEnabled() {
      ensureLoaded();
      return asyncWorldTickingEnabled;
   }

   public static int getAsyncWorldTickingThreads() {
      ensureLoaded();
      return asyncWorldTickingThreads;
   }

   public static boolean isNetworkTcpFastOpen() {
      ensureLoaded();
      return networkTcpFastOpen;
   }

   public static boolean isNetworkOptimizeNonFlushPacketSending() {
      if (!loaded) {
         ensureLoaded();
      }
      return networkOptimizeNonFlushPacketSending;
   }

   public static boolean isNetworkFilterUselessEntityMotionPackets() {
      if (!loaded) {
         ensureLoaded();
      }
      return networkFilterUselessEntityMotionPackets;
   }

   public static boolean isExperimentalReducePlayerChunkSourceUpdates() {
      ensureLoaded();
      return experimentalReducePlayerChunkSourceUpdates;
   }

   public static boolean isExperimentalReduceChunkMidTickTaskExecution() {
      ensureLoaded();
      return experimentalReduceChunkMidTickTaskExecution;
   }

   public static boolean isExperimentalDisableChunkNewerVersionLoadCheck() {
      ensureLoaded();
      return experimentalDisableChunkNewerVersionLoadCheck;
   }

   public static boolean isExperimentalCompactPalettes() {
      ensureLoaded();
      return experimentalCompactPalettes;
   }

   public static String getExperimentalNettyTransportType() {
      ensureLoaded();
      return experimentalNettyTransportType;
   }

   public static boolean isExperimentalPrestartVirtualThreads() {
      ensureLoaded();
      return experimentalPrestartVirtualThreads;
   }

   public static boolean isDeveloperRecalculateChunksOutOfBounds() {
      ensureLoaded();
      return developerRecalculateChunksOutOfBounds;
   }

   public static boolean isDeveloperAllowInvalidEnchantLevels() {
      ensureLoaded();
      return developerAllowInvalidEnchantLevels;
   }

   public static boolean isDeveloperDisableAsyncCatcher() {
      ensureLoaded();
      return developerDisableAsyncCatcher;
   }

   public static boolean isDeveloperDisableSessionLockFile() {
      ensureLoaded();
      return developerDisableSessionLockFile;
   }

   public static boolean isDeveloperEnableThreadsCommand() {
      ensureLoaded();
      return developerEnableThreadsCommand;
   }

   public static boolean isDeveloperDebugPistons() {
      ensureLoaded();
      return developerDebugPistons;
   }

   public static boolean isDeveloperDebugItemEntities() {
      ensureLoaded();
      return developerDebugItemEntities;
   }

   public static boolean isDeveloperDebugChunkTicking() {
      ensureLoaded();
      return developerDebugChunkTicking;
   }

   public static int getDeveloperDebugRateLimitMs() {
      ensureLoaded();
      return developerDebugRateLimitMs;
   }

   public static boolean isMiscLogCleanerEnabled() {
      ensureLoaded();
      return miscLogCleanerEnabled;
   }

   public static int getMiscLogCleanerOlderThan() {
      ensureLoaded();
      return miscLogCleanerOlderThan;
   }

   public static int getMiscLogCleanerMaxCount() {
      ensureLoaded();
      return miscLogCleanerMaxCount;
   }

   public static boolean isMiscDisableJoinMessage() {
      ensureLoaded();
      return miscDisableJoinMessage;
   }

   public static boolean isMiscDisableQuitMessage() {
      ensureLoaded();
      return miscDisableQuitMessage;
   }

   public static String getMiscSentryDsn() {
      ensureLoaded();
      return miscSentryDsn;
   }

   public static List<String> getMiscSentryTags() {
      ensureLoaded();
      return miscSentryTags;
   }

   public static boolean isFixesDisableUnacknowledgedChatKick() {
      ensureLoaded();
      return fixesDisableUnacknowledgedChatKick;
   }

   public static boolean isFixesFixPluginPlaceholderExploits() {
      ensureLoaded();
      return fixesFixPluginPlaceholderExploits;
   }

   public static boolean isFixesAllowTripwireDisarmingExploit() {
      ensureLoaded();
      return fixesAllowTripwireDisarmingExploit;
   }

   public static boolean isFixesDisableInvalidItemWarn() {
      ensureLoaded();
      return fixesDisableInvalidItemWarn;
   }

   public static boolean isFixesUseSecureSeedLogic() {
      ensureLoaded();
      return fixesUseSecureSeedLogic;
   }

   public static boolean isFixesAlternativeProfileLookup() {
      ensureLoaded();
      return fixesAlternativeProfileLookup;
   }

   public static boolean isFixesDisableSavingSnowballs() {
      ensureLoaded();
      return fixesDisableSavingSnowballs;
   }

   public static boolean isFixesDisableSavingFireworks() {
      ensureLoaded();
      return fixesDisableSavingFireworks;
   }

   public static boolean isFixesLockOpSystem() {
      ensureLoaded();
      return fixesLockOpSystem;
   }

   public static boolean isFixesMc301114CombatTrackerLeak() {
      if (!loaded) {
         ensureLoaded();
      }
      return fixesMc301114CombatTrackerLeak;
   }

   public static int getFixesMc301114MaxCombatEntries() {
      if (!loaded) {
         ensureLoaded();
      }
      return fixesMc301114MaxCombatEntries;
   }

   public static boolean isLimitersRedstoneEnabled() {
      ensureLoaded();
      return limitersRedstoneEnabled;
   }

   public static int getLimitersRedstoneMaxRedstonePerTick() {
      ensureLoaded();
      return limitersRedstoneMaxRedstonePerTick;
   }

   public static int getLimitersRedstoneMaxPistonPerTick() {
      ensureLoaded();
      return limitersRedstoneMaxPistonPerTick;
   }

   public static int getLimitersRedstoneMaxHopperPerTick() {
      ensureLoaded();
      return limitersRedstoneMaxHopperPerTick;
   }

   public static int getLimitersRedstoneMaxDispenserPerTick() {
      ensureLoaded();
      return limitersRedstoneMaxDispenserPerTick;
   }

   public static int getLimitersRedstoneMaxDropperPerTick() {
      ensureLoaded();
      return limitersRedstoneMaxDropperPerTick;
   }

   public static int getLimitersRedstoneMaxObserverPerTick() {
      ensureLoaded();
      return limitersRedstoneMaxObserverPerTick;
   }

   public static int getLimitersRedstoneMaxPistonPush() {
      ensureLoaded();
      return limitersRedstoneMaxPistonPush;
   }

   public static int getLimitersRedstoneBlockThreshold(String key) {
      ensureLoaded();
      return key == null ? -1 : limitersRedstoneBlockThreshold.getOrDefault(key.trim().toUpperCase(Locale.ROOT), -1);
   }

   public static int getLimitersItemMaxMergeAttemptsPerTick() {
      ensureLoaded();
      return limitersItemMaxMergeAttemptsPerTick;
   }

   public static boolean isLimitersRemoveExcessMinecarts() {
      ensureLoaded();
      return limitersRemoveExcessMinecarts;
   }

   public static boolean isLimitersRemoveExcessBoats() {
      ensureLoaded();
      return limitersRemoveExcessBoats;
   }

   public static int getLimitersExcessMinecartsLimit() {
      ensureLoaded();
      return limitersExcessMinecartsLimit;
   }

   public static int getLimitersExcessBoatsLimit() {
      ensureLoaded();
      return limitersExcessBoatsLimit;
   }

   public static List<String> getLimitersNonTickableEntities() {
      ensureLoaded();
      return limitersNonTickableEntities;
   }

   public static boolean isLimitersNonTickableEntity(String entityTypeName) {
      ensureLoaded();
      return entityTypeName == null ? false : limitersNonTickableEntitiesSet.contains(entityTypeName.trim().toUpperCase(Locale.ROOT));
   }

   public static boolean isParticlesDisableSprintParticles() {
      ensureLoaded();
      return particlesDisableSprintParticles;
   }

   public static boolean isParticlesDisableFallParticles() {
      ensureLoaded();
      return particlesDisableFallParticles;
   }

   public static boolean isParticlesDisableDeathParticles() {
      ensureLoaded();
      return particlesDisableDeathParticles;
   }

   public static boolean isParticlesDisableBlockBreakParticles() {
      ensureLoaded();
      return particlesDisableBlockBreakParticles;
   }

   public static boolean isParticlesDisableEffectParticles() {
      ensureLoaded();
      return particlesDisableEffectParticles;
   }

   public static boolean isParticlesDisableWaterSplashParticles() {
      ensureLoaded();
      return particlesDisableWaterSplashParticles;
   }

   public static boolean isParticlesDisableBubbleColumnParticles() {
      ensureLoaded();
      return particlesDisableBubbleColumnParticles;
   }

   public static boolean isParticlesDisableSpawnerParticles() {
      ensureLoaded();
      return particlesDisableSpawnerParticles;
   }

   public static boolean isParticlesDisableNewCombatParticles() {
      ensureLoaded();
      return particlesDisableNewCombatParticles;
   }

   public static boolean isSoundsDisableShoulderEntityAmbientSound() {
      ensureLoaded();
      return soundsDisableShoulderEntityAmbientSound;
   }

   public static boolean isSoundsDisablePiglinAngerSound() {
      ensureLoaded();
      return soundsDisablePiglinAngerSound;
   }

   public static boolean isSoundsDisableFootStepSounds() {
      ensureLoaded();
      return soundsDisableFootStepSounds;
   }

   public static boolean isSoundsDisableNewCombatSounds() {
      ensureLoaded();
      return soundsDisableNewCombatSounds;
   }

   public static boolean isSoundsDisableShieldSounds() {
      ensureLoaded();
      return soundsDisableShieldSounds;
   }

   public static boolean isSoundsDisablePistonSounds() {
      ensureLoaded();
      return soundsDisablePistonSounds;
   }

   public static boolean isPerformancePacketReducerEnabled() {
      ensureLoaded();
      return performancePacketReducerEnabled;
   }

   public static boolean isPerformancePacketReducerReduceHandSwingUpdates() {
      ensureLoaded();
      return performancePacketReducerReduceHandSwingUpdates;
   }

   public static boolean isPerformancePacketReducerFirePacketsEnabled() {
      ensureLoaded();
      return performancePacketReducerFirePacketsEnabled;
   }

   public static boolean isPerformancePacketReducerFirePacketsIgnoreInvisible() {
      ensureLoaded();
      return performancePacketReducerFirePacketsIgnoreInvisible;
   }

   public static boolean isPerformanceOptimiseDataPacks() {
      ensureLoaded();
      return performanceOptimiseDataPacks;
   }

   public static boolean isPerformanceCacheWorldConfigurations() {
      ensureLoaded();
      return performanceCacheWorldConfigurations;
   }

   public static boolean isPerformanceDisableServerDebug() {
      ensureLoaded();
      return performanceDisableServerDebug;
   }

   public static boolean isPerformanceBiomeSeedEnabled() {
      ensureLoaded();
      return performanceBiomeSeedEnabled;
   }

   public static long getPerformanceBiomeSeedObfuscationKey() {
      ensureLoaded();
      return performanceBiomeSeedObfuscationKey;
   }

   public static boolean isPerformanceDynamicBrainEnabled() {
      ensureLoaded();
      return performanceDynamicBrainEnabled;
   }

   public static int getPerformanceDynamicBrainMinimumDistance() {
      ensureLoaded();
      return performanceDynamicBrainMinimumDistance;
   }

   public static int getPerformanceDynamicBrainMaximumActivationPriority() {
      ensureLoaded();
      return performanceDynamicBrainMaximumActivationPriority;
   }

   public static int getPerformanceDynamicBrainActivationDistanceModifier() {
      ensureLoaded();
      return performanceDynamicBrainActivationDistanceModifier;
   }

   public static List<String> getPerformanceDynamicBrainDisabledEntities() {
      ensureLoaded();
      return performanceDynamicBrainDisabledEntities;
   }

   public static boolean isPerformanceOptimiseBlockEntities() {
      ensureLoaded();
      return performanceOptimiseBlockEntities;
   }

   public static boolean isPerformanceVirtualThreadsEnabled() {
      ensureLoaded();
      return performanceVirtualThreadsEnabled;
   }

   public static boolean isPerformanceVirtualThreadsCommandLogging() {
      ensureLoaded();
      return performanceVirtualThreadsCommandLogging;
   }

   public static boolean isPerformanceVirtualThreadsTabCompleting() {
      ensureLoaded();
      return performanceVirtualThreadsTabCompleting;
   }

   public static boolean isPerformanceVirtualThreadsCommandSending() {
      ensureLoaded();
      return performanceVirtualThreadsCommandSending;
   }

   public static boolean isPerformanceVirtualThreadsChatTextFiltering() {
      ensureLoaded();
      return performanceVirtualThreadsChatTextFiltering;
   }

   public static boolean isPerformanceVirtualThreadsAuthenticatorScheduler() {
      ensureLoaded();
      return performanceVirtualThreadsAuthenticatorScheduler;
   }

   public static boolean isPerformanceAlwaysMoistFarmland() {
      ensureLoaded();
      return performanceAlwaysMoistFarmland;
   }

   public static boolean isPerformanceAlwaysMoistSugarcane() {
      ensureLoaded();
      return performanceAlwaysMoistSugarcane;
   }

   public static boolean isPerformanceCheckIfCactusCanSurviveBeforeGrowth() {
      ensureLoaded();
      return performanceCheckIfCactusCanSurviveBeforeGrowth;
   }

   public static boolean isPerformanceOnlyPlayersUnpackLootTable() {
      ensureLoaded();
      return performanceOnlyPlayersUnpackLootTable;
   }

   public static boolean isPerformanceOptimisePlayerMovement() {
      ensureLoaded();
      return performanceOptimisePlayerMovement;
   }

   public static boolean isPerformanceOptimisePlayerPickup() {
      ensureLoaded();
      return performanceOptimisePlayerPickup;
   }

   public static boolean isPerformanceOptimiseRails() {
      ensureLoaded();
      return performanceOptimiseRails;
   }

   public static boolean isPerformanceDisableCriterionTrigger() {
      ensureLoaded();
      return performanceDisableCriterionTrigger;
   }

   public static boolean isPerformanceDisableBlockEntityTicking() {
      ensureLoaded();
      return performanceDisableBlockEntityTicking;
   }

   public static boolean isPerformanceDisableTileSnapshotCreation() {
      ensureLoaded();
      return performanceDisableTileSnapshotCreation;
   }

   public static boolean isPerformanceDisableBlockSnapshotCreation() {
      ensureLoaded();
      return performanceDisableBlockSnapshotCreation;
   }

   public static boolean isPerformanceDisableSpawnerChunkTickIteration() {
      ensureLoaded();
      return performanceDisableSpawnerChunkTickIteration;
   }

   public static int getPerformanceTickingWorldTicksBetweenRaidTicking() {
      ensureLoaded();
      return performanceTickingWorldTicksBetweenRaidTicking;
   }

   public static int getPerformanceTickingWorldTicksBetweenStatisticUpdate() {
      ensureLoaded();
      return performanceTickingWorldTicksBetweenStatisticUpdate;
   }

   public static int getPerformanceTickingWorldTicksBetweenPrecipitationUpdates() {
      ensureLoaded();
      return performanceTickingWorldTicksBetweenPrecipitationUpdates;
   }

   public static int getPerformanceTickingWorldTicksBetweenChunkUpdate() {
      ensureLoaded();
      return performanceTickingWorldTicksBetweenChunkUpdate;
   }

   public static int getPerformanceTickingEntityTicksBetweenCollisions() {
      ensureLoaded();
      return performanceTickingEntityTicksBetweenCollisions;
   }

   public static int getPerformanceTickingEntityTicksBetweenLineOfSightUpdate() {
      ensureLoaded();
      return performanceTickingEntityTicksBetweenLineOfSightUpdate;
   }

   public static int getPerformanceTickingEntityTicksBetweenWaterChecks() {
      ensureLoaded();
      return performanceTickingEntityTicksBetweenWaterChecks;
   }

   public static int getPerformanceTickingEntityTicksBetweenEquipmentUpdate() {
      ensureLoaded();
      return performanceTickingEntityTicksBetweenEquipmentUpdate;
   }

   public static int getPerformanceTickingEntityTicksBetweenFluidOnEyes() {
      ensureLoaded();
      return performanceTickingEntityTicksBetweenFluidOnEyes;
   }

   public static int getPerformanceTickingEntityTicksBetweenSuffocation() {
      ensureLoaded();
      return performanceTickingEntityTicksBetweenSuffocation;
   }

   public static int getPerformanceTickingEntityTicksBetweenGeneralPathCreation() {
      ensureLoaded();
      return performanceTickingEntityTicksBetweenGeneralPathCreation;
   }

   public static int getPerformanceTickingEntityTicksBetweenActivationRangeDelay() {
      ensureLoaded();
      return performanceTickingEntityTicksBetweenActivationRangeDelay;
   }

   public static boolean isPerformanceDisableBukkitVanishAPI() {
      ensureLoaded();
      return performanceDisableBukkitVanishAPI;
   }

   public static boolean isBehaviorAllowTeleportationWithPassengers() {
      ensureLoaded();
      return behaviorAllowTeleportationWithPassengers;
   }

   public static boolean isBehaviorDisableInitialWorldSpawn() {
      ensureLoaded();
      return behaviorDisableInitialWorldSpawn;
   }

   public static boolean isBehaviorDisableWorldDataSaving() {
      ensureLoaded();
      return behaviorDisableWorldDataSaving;
   }

   public static boolean isBehaviorDisableChatReporting() {
      ensureLoaded();
      return behaviorDisableChatReporting;
   }

   public static boolean isBehaviorDisablePortalHandling() {
      ensureLoaded();
      return behaviorDisablePortalHandling;
   }

   public static boolean isBehaviorDisableProjectileMarginExpansion() {
      ensureLoaded();
      return behaviorDisableProjectileMarginExpansion;
   }

   public static boolean isBehaviorDisableActivationRange() {
      ensureLoaded();
      return behaviorDisableActivationRange;
   }

   public static boolean isBehaviorDisableEntityAI() {
      ensureLoaded();
      return behaviorDisableEntityAI;
   }

   public static boolean isBehaviorDisableTurtleHelmetTicking() {
      ensureLoaded();
      return behaviorDisableTurtleHelmetTicking;
   }

   public static boolean isBehaviorOldDeathItemDropBehavior() {
      ensureLoaded();
      return behaviorOldDeathItemDropBehavior;
   }

   public static boolean isBehaviorRevertFoodRegeneration() {
      ensureLoaded();
      return behaviorRevertFoodRegeneration;
   }

   public static double getBehaviorCookSpeedMultiplier() {
      ensureLoaded();
      return behaviorCookSpeedMultiplier;
   }

   public static boolean isBehaviorOnlyPlayersPushEntities() {
      ensureLoaded();
      return behaviorOnlyPlayersPushEntities;
   }

   public static boolean isBehaviorDisableEntitySuffocationCheck() {
      ensureLoaded();
      return behaviorDisableEntitySuffocationCheck;
   }

   public static boolean isBehaviorDisableEntityWorldBorderDamageCheck() {
      ensureLoaded();
      return behaviorDisableEntityWorldBorderDamageCheck;
   }

   public static boolean isBehaviorDisableLavaCatchesBlocksOnFire() {
      ensureLoaded();
      return behaviorDisableLavaCatchesBlocksOnFire;
   }

   public static boolean isBehaviorDisableLeafDecay() {
      ensureLoaded();
      return behaviorDisableLeafDecay;
   }

   public static boolean isBehaviorDisableDragonFightTicking() {
      ensureLoaded();
      return behaviorDisableDragonFightTicking;
   }

   public static boolean isBehaviorDisableWardenSpawnTracking() {
      ensureLoaded();
      return behaviorDisableWardenSpawnTracking;
   }

   public static boolean isBehaviorDisableSleepAnnounceStatus() {
      ensureLoaded();
      return behaviorDisableSleepAnnounceStatus;
   }

   public static boolean isBehaviorDisableEntityBrain() {
      ensureLoaded();
      return behaviorDisableEntityBrain;
   }

   public static boolean isBehaviorDisablePlayerStats() {
      ensureLoaded();
      return behaviorDisablePlayerStats;
   }

   public static boolean isBehaviorDisableEntityCollisions() {
      ensureLoaded();
      return behaviorDisableEntityCollisions;
   }

   public static boolean isBehaviorDisableWeatherCycle() {
      ensureLoaded();
      return behaviorDisableWeatherCycle;
   }

   public static boolean isBehaviorDisableSkyBrightnessUpdates() {
      ensureLoaded();
      return behaviorDisableSkyBrightnessUpdates;
   }

   public static boolean isBehaviorDisableDolphinTreasureGoal() {
      ensureLoaded();
      return behaviorDisableDolphinTreasureGoal;
   }

   public static boolean isBehaviorPistonsAllowTntDuplication() {
      ensureLoaded();
      return behaviorPistonsAllowTntDuplication;
   }

   public static int getBehaviorStructuresMineshaftMinYLevel() {
      ensureLoaded();
      return behaviorStructuresMineshaftMinYLevel;
   }

   public static int getBehaviorStructuresStrongholdMinYLevel() {
      ensureLoaded();
      return behaviorStructuresStrongholdMinYLevel;
   }

   public static int getBehaviorStructuresStrongholdMaxYLevel() {
      ensureLoaded();
      return behaviorStructuresStrongholdMaxYLevel;
   }

   public static List<String> getLoadChunksEntities() {
      ensureLoaded();
      return loadChunksEntities;
   }

   public static List<String> getWaterSensitiveEntities() {
      ensureLoaded();
      return waterSensitiveEntities;
   }

   public static List<String> getEntityUpdateInterval() {
      ensureLoaded();
      return entityUpdateInterval;
   }

   public static boolean hasLoadChunksEntities() {
      if (!loaded) {
         ensureLoaded();
      }
      return hasLoadChunksEntities;
   }

   public static boolean isLoadChunksEntity(net.minecraft.world.entity.EntityType<?> type) {
      if (!loaded) {
         ensureLoaded();
      }
      if (!hasLoadChunksEntities || type == null) {
         return false;
      }
      Set<net.minecraft.world.entity.EntityType<?>> cached = resolvedLoadChunksEntityTypes;
      if (cached == null) {
         synchronized (CACHE_LOCK) {
            cached = resolvedLoadChunksEntityTypes;
            if (cached == null) {
               cached = resolveLoadChunksEntityTypes(loadChunksEntitiesSet);
               if (cached != null) {
                  resolvedLoadChunksEntityTypes = cached;
               }
            }
         }
      }
      if (cached == null) {
         net.minecraft.resources.Identifier key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
         return matchesConfiguredEntityKey(key, loadChunksEntitiesSet);
      }
      return cached.contains(type);
   }

   public static boolean isLoadChunksEntity(String entityType) {
      ensureLoaded();
      return entityType == null ? false : loadChunksEntitiesSet.contains(entityType.toUpperCase(Locale.ROOT));
   }

   public static boolean isWaterSensitiveEntity(String entityType) {
      ensureLoaded();
      return entityType == null ? false : waterSensitiveEntitiesSet.contains(entityType.toUpperCase(Locale.ROOT));
   }

   public static int getEntityUpdateIntervalFor(net.minecraft.world.entity.EntityType<?> type, int defaultInterval) {
      if (!loaded) {
         ensureLoaded();
      }
      if (type == null) {
         return defaultInterval;
      }
      it.unimi.dsi.fastutil.objects.Reference2IntMap<net.minecraft.world.entity.EntityType<?>> cached = resolvedEntityUpdateIntervals;
      if (cached == null) {
         synchronized (CACHE_LOCK) {
            cached = resolvedEntityUpdateIntervals;
            if (cached == null) {
               cached = resolveEntityUpdateIntervals(entityUpdateIntervalByType);
               if (cached != null) {
                  resolvedEntityUpdateIntervals = cached;
               }
            }
         }
      }
      if (cached == null) {
         net.minecraft.resources.Identifier key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
         if (key == null) {
            return defaultInterval;
         }
         Integer full = entityUpdateIntervalByType.get(key.toString().toUpperCase(Locale.ROOT));
         if (full != null) {
            return full.intValue();
         }
         return net.minecraft.resources.Identifier.DEFAULT_NAMESPACE.equals(key.getNamespace())
            ? entityUpdateIntervalByType.getOrDefault(key.getPath().toUpperCase(Locale.ROOT), defaultInterval)
            : defaultInterval;
      }
      int interval = cached.getInt(type);
      return interval >= 1 ? interval : defaultInterval;
   }

   public static int getEntityUpdateIntervalFor(String entityType, int defaultInterval) {
      ensureLoaded();
      return entityType == null ? defaultInterval : entityUpdateIntervalByType.getOrDefault(entityType.toUpperCase(Locale.ROOT), defaultInterval);
   }

   private static boolean matchesConfiguredEntityKey(net.minecraft.resources.Identifier key, Set<String> configured) {
      if (key == null) {
         return false;
      }
      if (configured.contains(key.toString().toUpperCase(Locale.ROOT))) {
         return true;
      }
      return net.minecraft.resources.Identifier.DEFAULT_NAMESPACE.equals(key.getNamespace())
         && configured.contains(key.getPath().toUpperCase(Locale.ROOT));
   }

   private static boolean hasActiveEntityEntries(Set<String> entries) {
      if (entries == null || entries.isEmpty()) {
         return false;
      }
      for (String entry : entries) {
         if (entry != null && !entry.isBlank() && !"EXAMPLE".equalsIgnoreCase(entry)) {
            return true;
         }
      }
      return false;
   }

   private static Set<net.minecraft.world.entity.EntityType<?>> resolveLoadChunksEntityTypes(Set<String> configured) {
      if (configured == null || configured.isEmpty()) {
         return Set.of();
      }
      if (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.size() == 0) {
         return null;
      }
      it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet<net.minecraft.world.entity.EntityType<?>> resolved =
         new it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet<>();
      for (net.minecraft.world.entity.EntityType<?> entityType : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
         net.minecraft.resources.Identifier key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entityType);
         if (matchesConfiguredEntityKey(key, configured)) {
            resolved.add(entityType);
         }
      }
      if (resolved.isEmpty()) {
         return Set.of();
      }
      resolved.trim();
      return resolved;
   }

   private static it.unimi.dsi.fastutil.objects.Reference2IntMap<net.minecraft.world.entity.EntityType<?>> resolveEntityUpdateIntervals(
      Map<String, Integer> configured
   ) {
      if (configured == null || configured.isEmpty()) {
         it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<net.minecraft.world.entity.EntityType<?>> empty =
            new it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<>(0);
         empty.defaultReturnValue(-1);
         return empty;
      }
      if (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.size() == 0) {
         return null;
      }
      it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<net.minecraft.world.entity.EntityType<?>> resolved =
         new it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<>(configured.size());
      resolved.defaultReturnValue(-1);
      for (net.minecraft.world.entity.EntityType<?> entityType : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
         net.minecraft.resources.Identifier key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entityType);
         if (key != null) {
            Integer interval = configured.get(key.toString().toUpperCase(Locale.ROOT));
            if (interval == null && net.minecraft.resources.Identifier.DEFAULT_NAMESPACE.equals(key.getNamespace())) {
               interval = configured.get(key.getPath().toUpperCase(Locale.ROOT));
            }
            if (interval != null) {
               resolved.put(entityType, interval.intValue());
            }
         }
      }
      resolved.trim();
      return resolved;
   }

   public static boolean isDisableGrassLightChecks() {
      ensureLoaded();
      return disableGrassLightChecks;
   }

   public static boolean isDisableSnowLightChecks() {
      ensureLoaded();
      return disableSnowLightChecks;
   }

   public static boolean isDisableSpawnerLightChecks() {
      ensureLoaded();
      return disableSpawnerLightChecks;
   }

   public static int getSpawnerMinSpawnDelay() {
      ensureLoaded();
      return spawnerMinSpawnDelay;
   }

   public static int getSpawnerMaxSpawnDelay() {
      ensureLoaded();
      return spawnerMaxSpawnDelay;
   }

   public static int getSpawnerSpawnCount() {
      ensureLoaded();
      return spawnerSpawnCount;
   }

   public static int getSpawnerMaxNearbyEntities() {
      ensureLoaded();
      return spawnerMaxNearbyEntities;
   }

   public static int getSpawnerRequiredPlayerRange() {
      ensureLoaded();
      return spawnerRequiredPlayerRange;
   }

   public static int getSpawnerSpawnRange() {
      ensureLoaded();
      return spawnerSpawnRange;
   }

   public static boolean isSpawnerDisableMaxNearbyEntitiesCheck() {
      ensureLoaded();
      return spawnerDisableMaxNearbyEntitiesCheck;
   }

   public static boolean isSpawnerDisableNearbyPlayersCheck() {
      ensureLoaded();
      return spawnerDisableNearbyPlayersCheck;
   }

   public static boolean isSpawnerDisableObstructionCheck() {
      ensureLoaded();
      return spawnerDisableObstructionCheck;
   }

   public static boolean isSpawnerDisableWaterPreventSpawnCheck() {
      ensureLoaded();
      return spawnerDisableWaterPreventSpawnCheck;
   }

   public static boolean isAlternativeFarmsRaidsOldBehavior() {
      ensureLoaded();
      return alternativeFarmsRaidsOldBehavior;
   }

   public static boolean isAlternativeFarmsRaidsDropOminousBottles() {
      ensureLoaded();
      return alternativeFarmsRaidsDropOminousBottles;
   }

   public static double getCombatMaceLimitFallDistance() {
      ensureLoaded();
      return combatMaceLimitFallDistance;
   }

   public static boolean isCombatMaceIgnoreFallDistance() {
      ensureLoaded();
      return combatMaceIgnoreFallDistance;
   }

   public static boolean isCombatAlternativeHitRegistration() {
      ensureLoaded();
      return combatAlternativeHitRegistration;
   }

   public static boolean isCombatDisableKnockbackScaling() {
      ensureLoaded();
      return combatDisableKnockbackScaling;
   }

   public static boolean isCombatLegacyBlastProtection() {
      ensureLoaded();
      return combatLegacyBlastProtection;
   }

   public static boolean isCombatDisableShieldEffectiveness() {
      ensureLoaded();
      return combatDisableShieldEffectiveness;
   }

   public static boolean isCombatOldEnchantedGappleEffects() {
      ensureLoaded();
      return combatOldEnchantedGappleEffects;
   }

   public static boolean isCombatImitateSwordBlocking() {
      ensureLoaded();
      return combatImitateSwordBlocking;
   }

   public static boolean isCombatRevertArmorProtection() {
      ensureLoaded();
      return combatRevertArmorProtection;
   }

   public static boolean isCombatDisableNetheriteKnockbackResistance() {
      ensureLoaded();
      return combatDisableNetheriteKnockbackResistance;
   }

   public static boolean isCombatOldSharpnessDamageBuff() {
      ensureLoaded();
      return combatOldSharpnessDamageBuff;
   }

   public static boolean isCombatPreventCriticalsIfSprinting() {
      ensureLoaded();
      return combatPreventCriticalsIfSprinting;
   }

   public static boolean isCombatDisableHitDelay() {
      ensureLoaded();
      return combatDisableHitDelay;
   }

   public static boolean isCombatEnableBowBoosting() {
      ensureLoaded();
      return combatEnableBowBoosting;
   }

   public static boolean isCombatOldCollisionsProjectile() {
      ensureLoaded();
      return combatOldCollisionsProjectile;
   }

   public static boolean isCombatDisableSweepingEdge() {
      ensureLoaded();
      return combatDisableSweepingEdge;
   }

   public static boolean isCombatFishingHooksDoKnockback() {
      ensureLoaded();
      return combatFishingHooksDoKnockback;
   }

   public static boolean isCombatFishingHooksPullEntities() {
      ensureLoaded();
      return combatFishingHooksPullEntities;
   }

   public static boolean isCombatOldToolAttackDamage() {
      ensureLoaded();
      return combatOldToolAttackDamage;
   }

   public static double getCombatCriticalModifier() {
      ensureLoaded();
      return combatCriticalModifier;
   }

   public static boolean isCombatKnockbackOldKnockback() {
      ensureLoaded();
      return combatKnockbackOldKnockback;
   }

   public static double getCombatKnockbackVertical() {
      ensureLoaded();
      return combatKnockbackVertical;
   }

   public static double getCombatKnockbackHorizontal() {
      ensureLoaded();
      return combatKnockbackHorizontal;
   }

   public static double getCombatKnockbackFriction() {
      ensureLoaded();
      return combatKnockbackFriction;
   }

   public static double getCombatKnockbackVerticalLimit() {
      ensureLoaded();
      return combatKnockbackVerticalLimit;
   }

   // --- anti-xray.line-of-sight getters ---
   public static boolean isAntiXrayLineOfSightEnabledFast() {
      return loaded ? antiXrayLineOfSightEnabled : isAntiXrayLineOfSightEnabled();
   }

   public static LineOfSightConfig antiXrayLineOfSightFast() {
      if (!loaded) {
         ensureLoaded();
      }
      return antiXrayLineOfSight;
   }

   public static boolean isAntiXrayLineOfSightEnabled() {
      ensureLoaded();
      return antiXrayLineOfSightEnabled;
   }

   public static int getAntiXrayLineOfSightRadius() {
      ensureLoaded();
      return antiXrayLineOfSightRadius;
   }

   public static int getAntiXrayLineOfSightMaxMicrosPerTick() {
      ensureLoaded();
      return antiXrayLineOfSightMaxMicrosPerTick;
   }

   public static int getAntiXrayLineOfSightRaysPerBlock() {
      ensureLoaded();
      return antiXrayLineOfSightRaysPerBlock;
   }

   public static LineOfSightConfig antiXrayLineOfSight() {
      ensureLoaded();
      return antiXrayLineOfSight;
   }

   private static void copyDefaultConfigIfMissing() {
      if (!CONFIG_FILE.exists()) {
         try {
            try (InputStream input = UlyxConfig.class.getClassLoader().getResourceAsStream("configurations/ulyxspigot.yml")) {
               if (input != null) {
                  Files.copy(input, CONFIG_FILE.toPath());
                  return;
               }

               logger().warning("[UlyxSpigot] Could not find default ulyxspigot.yml template resource");
            }
         } catch (IOException var5) {
            logger().log(Level.WARNING, "[UlyxSpigot] Failed to create default ulyxspigot.yml", (Throwable)var5);
         }
      }
   }

   private static void runStartupLogCleanerIfNeeded() {
      if (!startupLogCleanerExecuted) {
         startupLogCleanerExecuted = true;
         if (miscLogCleanerEnabled) {
            Path logsDirectory = Path.of("logs");
            if (Files.isDirectory(logsDirectory)) {
               List<Path> files = new ArrayList<>();

               try (Stream<Path> stream = Files.list(logsDirectory)) {
                  stream.filter(x$0 -> Files.isRegularFile(x$0)).filter(UlyxConfig::isLogFile).forEach(files::add);
               } catch (IOException var12) {
                  logger().log(Level.WARNING, "[UlyxSpigot] Failed to list log files", (Throwable)var12);
                  return;
               }

               if (!files.isEmpty()) {
                  int deleted = 0;
                  if (miscLogCleanerOlderThan >= 0) {
                     long cutoff = System.currentTimeMillis() - miscLogCleanerOlderThan * 24L * 60L * 60L * 1000L;

                     for (Path file : new ArrayList<>(files)) {
                        try {
                           if (Files.getLastModifiedTime(file).toMillis() < cutoff && Files.deleteIfExists(file)) {
                              files.remove(file);
                              deleted++;
                           }
                        } catch (IOException var10) {
                           logger().log(Level.WARNING, "[UlyxSpigot] Failed to delete old log file " + file.getFileName(), (Throwable)var10);
                        }
                     }
                  }

                  if (miscLogCleanerMaxCount >= 0 && files.size() > miscLogCleanerMaxCount) {
                     files.sort((a, b) -> {
                        try {
                           return Long.compare(Files.getLastModifiedTime(b).toMillis(), Files.getLastModifiedTime(a).toMillis());
                        } catch (IOException var3x) {
                           return 0;
                        }
                     });

                     for (int i = miscLogCleanerMaxCount; i < files.size(); i++) {
                        Path file = files.get(i);

                        try {
                           if (Files.deleteIfExists(file)) {
                              deleted++;
                           }
                        } catch (IOException var9) {
                           logger().log(Level.WARNING, "[UlyxSpigot] Failed to delete extra log file " + file.getFileName(), (Throwable)var9);
                        }
                     }
                  }

                  if (deleted > 0) {
                     logger().info("[UlyxSpigot] Log cleaner removed " + deleted + " file(s) from logs/");
                  }
               }
            }
         }
      }
   }

   private static boolean isLogFile(Path path) {
      String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
      return name.endsWith(".log") || name.endsWith(".log.gz");
   }

   private static Set<String> parseEntityTypeSet(List<String> entries, String path) {
      if (entries != null && !entries.isEmpty()) {
         Set<String> parsed = new HashSet<>();

         for (String entry : entries) {
            if (entry != null && !entry.isBlank()) {
               String normalized = entry.trim().toUpperCase(Locale.ROOT);
               if (!normalized.isEmpty() && !parsed.add(normalized)) {
                  logger().warning("[UlyxSpigot] Duplicate entity type in " + path + ": " + entry);
               }
            }
         }

         return parsed.isEmpty() ? Set.of() : Collections.unmodifiableSet(parsed);
      } else {
         return Set.of();
      }
   }

   private static Map<String, Integer> parseEntityUpdateIntervals(List<String> entries) {
      if (entries != null && !entries.isEmpty()) {
         Map<String, Integer> parsed = new HashMap<>();

         for (String entry : entries) {
            if (entry != null && !entry.isBlank()) {
               String[] split = entry.split(":", 2);
               if (split.length != 2) {
                  logger().warning("[UlyxSpigot] Invalid entity-update-interval entry (expected ENTITY:NUMBER): " + entry);
               } else {
                  String key = split[0].trim().toUpperCase(Locale.ROOT);
                  if (key.isEmpty()) {
                     logger().warning("[UlyxSpigot] Invalid entity-update-interval entry (empty entity type): " + entry);
                  } else {
                     int interval;
                     try {
                        interval = Integer.parseInt(split[1].trim());
                     } catch (NumberFormatException var8) {
                        logger().warning("[UlyxSpigot] Invalid entity-update-interval number in entry: " + entry);
                        continue;
                     }

                     if (interval < 1) {
                        logger().warning("[UlyxSpigot] entity-update-interval must be >= 1, got " + interval + " in entry: " + entry);
                     } else {
                        parsed.put(key, interval);
                     }
                  }
               }
            }
         }

         return parsed.isEmpty() ? Map.of() : Collections.unmodifiableMap(parsed);
      } else {
         return Map.of();
      }
   }

   private static Map<String, Integer> parseKeyIntSection(String path, Map<String, Integer> defaults) {
      Map<String, Integer> fallback = defaults != null && !defaults.isEmpty() ? Collections.unmodifiableMap(new HashMap<>(defaults)) : Map.of();
      ConfigurationSection section = config.getConfigurationSection(path);
      if (section == null) {
         config.addDefault(path, fallback);
         return fallback;
      } else {
         Map<String, Integer> parsed = new HashMap<>();

         for (String key : section.getKeys(false)) {
            if (key != null && !key.isBlank()) {
               String normalized = key.trim().toUpperCase(Locale.ROOT);
               int value = section.getInt(key, fallback.getOrDefault(normalized, 0));
               if (value < 0) {
                  logger().warning("[UlyxSpigot] " + path + "." + key + " must be >= 0, got " + value);
               } else {
                  parsed.put(normalized, value);
               }
            }
         }

         return parsed.isEmpty() ? fallback : Collections.unmodifiableMap(parsed);
      }
   }

   private static void set(String path, Object value) {
      config.addDefault(path, value);
      config.set(path, value);
   }

   private static String getString(String path, String def) {
      def = shipped.getString(path, def);
      config.addDefault(path, def);
      return config.getString(path, def);
   }

   private static List<String> getStringList(String path, List<String> def) {
      if (shipped.isList(path)) def = shipped.getStringList(path);
      config.addDefault(path, def);
      return new ArrayList<>(config.getStringList(path));
   }

   private static boolean getBoolean(String path, boolean def) {
      def = shipped.getBoolean(path, def);
      config.addDefault(path, def);
      return config.getBoolean(path, def);
   }

   private static int getInt(String path, int def) {
      def = shipped.getInt(path, def);
      config.addDefault(path, def);
      return config.getInt(path, def);
   }

   private static long getLong(String path, long def) {
      def = shipped.getLong(path, def);
      config.addDefault(path, def);
      return config.getLong(path, def);
   }

   private static double getDouble(String path, double def) {
      def = shipped.getDouble(path, def);
      config.addDefault(path, def);
      return config.getDouble(path, def);
   }
}
