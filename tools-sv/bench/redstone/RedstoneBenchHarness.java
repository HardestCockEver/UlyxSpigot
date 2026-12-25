package org.ulyxspigot.ulyxspigot.bench;

import ca.spottedleaf.moonrise.common.map.SynchronisedLong2ObjectMap;
import ca.spottedleaf.moonrise.common.util.CoordinateUtils;
import io.papermc.paper.antixray.ChunkPacketBlockController;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.configuration.WorldConfiguration;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.logging.Logger;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;
import net.minecraft.world.level.redstone.NeighborUpdater;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WritableLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.inventory.HopperInventorySearchEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.SimplePluginManager;
import org.spigotmc.SpigotWorldConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.limiters.UlyxRedstoneLimiter;
import org.ulyxspigot.ulyxspigot.rails.UlyxRailOptimizations;
import sun.misc.Unsafe;

/**
 * Empirical verification and ABBA interleaved micro-benchmark harness for Prompt 6:
 *   1. UlyxRedstoneLimiter semantics, config clamping bugs, and per-world tick isolation
 *   2. NeighborUpdater / CollectingNeighborUpdater signal order, BlockPhysicsEvent fast-path, and mid-update cutoff anomalies
 *   3. ObserverBlock pulse timing (2gt delay + 2gt width), LevelTicks priority FIFO order, and lost/stuck-ON pulse bugs
 *   4. PistonBaseBlock push/pull block coordinate conservation, BlockPistonExtend/RetractEvent, MovingPiston finalization, and drift anomalies
 *   5. PoweredRailBlock vs UlyxRailOptimizations signal parity, duplicate root signal queries, and ABBA latency
 *   6. HopperBlockEntity full-target throttle (value=1 dead-zone), idle backoff, redstone lock wake isolation, and NBT restart item conservation
 *
 * Run in an isolated working directory on the compiled UlyxSpigot classpath after build.py.
 */
public final class RedstoneBenchHarness {
    private static final File CONFIG_FILE = new File("ulyxspigot/ulyxspigot.yml");
    private static final Unsafe UNSAFE = lookupUnsafe();
    private static RegistryAccess REGISTRIES;
    private static RecordingEventBus EVENT_BUS;
    private static Plugin DUMMY_PLUGIN;

    private static int warmupRounds = 3;
    private static int measureRounds = 4; // 4 interleaved ABBA pairs = 8 A + 8 B samples

    private static final List<Map<String, Object>> CHECK_RESULTS = new ArrayList<>();
    private static final List<Map<String, Object>> ANOMALIES_PROVEN = new ArrayList<>();
    private static final List<Map<String, Object>> BENCHMARK_RESULTS = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Path jsonOut = Path.of("redstone-bench-results.json");
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--json-out" -> jsonOut = Path.of(args[++i]);
                case "--warmup-rounds" -> warmupRounds = Math.max(1, Integer.parseInt(args[++i]));
                case "--measure-rounds" -> measureRounds = Math.max(1, Integer.parseInt(args[++i]));
                default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }

        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        installBukkitStubs();
        resetShippedConfig();

        long suiteStart = System.nanoTime();
        System.out.println("=== UlyxSpigot P6 Redstone, Observer, Piston & Hopper Verification + ABBA Benchmark ===");
        System.out.println("Warmup ABBA pairs=" + warmupRounds + ", Measured ABBA pairs=" + measureRounds);

        try {
            runLimiterSuite();
            runNeighborUpdaterSuite();
            runObserverSuite();
            runPistonSuite();
            runPoweredRailSuite();
            runHopperAndRestartConservationSuite();
        } finally {
            HandlerList.unregisterAll();
            resetShippedConfig();
            org.ulyxspigot.ulyxspigot.async.UlyxAsyncDataSaving.shutdown();
            org.ulyxspigot.ulyxspigot.async.UlyxAsyncMobSpawning.shutdown();
            org.ulyxspigot.ulyxspigot.async.UlyxAsyncTracker.shutdown();
        }

        double elapsedSec = (System.nanoTime() - suiteStart) / 1_000_000_000.0;
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("suite", "P6-redstone-observer-piston-hopper");
        root.put("java_version", System.getProperty("java.version"));
        root.put("os_name", System.getProperty("os.name"));
        root.put("os_arch", System.getProperty("os.arch"));
        root.put("available_processors", Runtime.getRuntime().availableProcessors());
        root.put("warmup_abba_pairs", warmupRounds);
        root.put("measured_abba_pairs", measureRounds);
        root.put("elapsed_seconds", round3(elapsedSec));
        root.put("checks_passed", CHECK_RESULTS.size());
        root.put("anomalies_reproduced", ANOMALIES_PROVEN.size());
        root.put("checks", CHECK_RESULTS);
        root.put("anomalies", ANOMALIES_PROVEN);
        root.put("benchmarks", BENCHMARK_RESULTS);

        if (jsonOut.getParent() != null) {
            Files.createDirectories(jsonOut.getParent());
        }
        Files.writeString(jsonOut, toJson(root, 0), StandardCharsets.UTF_8);
        System.out.printf(Locale.ROOT,
            "=== ALL %d INVARIANT CHECKS PASSED, %d SOURCE ANOMALIES REPRODUCED, %d ABBA BENCHMARKS RECORDED (%.2fs) ===%n",
            CHECK_RESULTS.size(), ANOMALIES_PROVEN.size(), BENCHMARK_RESULTS.size(), elapsedSec);
    }

    // =========================================================================
    // SUITE 1: UlyxRedstoneLimiter & WorldConfiguration Default Audit
    // =========================================================================
    private static void runLimiterSuite() throws Exception {
        resetShippedConfig();
        HarnessServerLevel worldA = HarnessServerLevel.create("limiter_world_a");
        HarnessServerLevel worldB = HarnessServerLevel.create("limiter_world_b");

        // 1.0 Check WorldConfiguration patched redstoneImplementation default
        WorldConfiguration wc = worldA.paperConfig();
        check(wc.misc.redstoneImplementation == WorldConfiguration.Misc.RedstoneImplementation.ALTERNATE_CURRENT,
            "Expected Ulyx WorldConfiguration default redstoneImplementation to be ALTERNATE_CURRENT, got " + wc.misc.redstoneImplementation);
        recordAnomaly("WC-ALTERNATE-CURRENT-DEFAULT",
            "io/papermc/paper/configuration/WorldConfiguration.java.patch:8",
            "Default redstoneImplementation changed from Paper's VANILLA to ALTERNATE_CURRENT, altering wire update order, locationality, and 0-tick/instant-wire farm mechanics out of the box.",
            Map.of("patched_default", wc.misc.redstoneImplementation.name(),
                   "update_order", wc.misc.alternateCurrentUpdateOrder.name()));

        // 1.1 Default OFF behavior
        worldA.currentTick = 100L;
        check(!UlyxConfig.isLimitersRedstoneEnabled(), "limiters.redstone.enabled must default to false");
        check(UlyxRedstoneLimiter.getEffectiveMaxPistonPush() == 12, "Default maxPistonPush must be 12");
        for (int i = 0; i < 2500; i++) {
            check(UlyxRedstoneLimiter.tryAcquireRedstone(worldA, Blocks.REDSTONE_WIRE.defaultBlockState(), Blocks.REDSTONE_WIRE),
                "Limiter disabled must never reject redstone");
            check(UlyxRedstoneLimiter.tryAcquireObserver(worldA), "Limiter disabled must never reject observer");
            check(UlyxRedstoneLimiter.tryAcquirePiston(worldA), "Limiter disabled must never reject piston");
            check(UlyxRedstoneLimiter.tryAcquireHopper(worldA), "Limiter disabled must never reject hopper");
        }
        recordCheck("limiter.default_off", "All 6 counters unlimited and maxPistonPush=12 when limiters.redstone.enabled=false");

        // 1.2 Per-tick budget enforcement, world isolation, and tick reset
        YamlConfiguration yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxRedstonePerTick", 64);
        yaml.set("limiters.redstone.maxPistonPerTick", 16);
        yaml.set("limiters.redstone.maxObserverPerTick", 32);
        yaml.set("limiters.redstone.maxHopperPerTick", 24);
        yaml.set("limiters.redstone.maxDispenserPerTick", 8);
        yaml.set("limiters.redstone.maxDropperPerTick", 8);
        yaml.set("limiters.redstone.maxPistonPush", 8);
        yaml.set("limiters.redstone.block-threshold.OBSERVER", 2000);
        applyConfig(yaml);

        worldA.currentTick = 200L;
        worldB.currentTick = 200L;
        check(UlyxRedstoneLimiter.getEffectiveMaxPistonPush() == 8, "Expected effective maxPistonPush=8");
        int acquiredA = 0;
        for (int i = 0; i < 100; i++) {
            if (UlyxRedstoneLimiter.tryAcquireRedstone(worldA, Blocks.REDSTONE_WIRE.defaultBlockState(), Blocks.STONE)) {
                acquiredA++;
            }
        }
        check(acquiredA == 64, "Expected exact 64 redstone acquisitions on worldA, got " + acquiredA);
        check(UlyxRedstoneLimiter.tryAcquireRedstone(worldB, Blocks.REDSTONE_WIRE.defaultBlockState(), Blocks.STONE),
            "worldB must have isolated per-world TickState budget");

        worldA.currentTick = 201L;
        check(UlyxRedstoneLimiter.tryAcquireRedstone(worldA, Blocks.REDSTONE_WIRE.defaultBlockState(), Blocks.STONE),
            "Advancing gameTime must reset per-world TickState counters");
        recordCheck("limiter.world_isolation_and_tick_reset", "Exact cap=64 enforced on worldA, isolated from worldB, reset at tick 201");

        // 1.3 Stationary gameTime lockout (tickTime=false or frozen tick)
        worldA.currentTick = 202L;
        for (int i = 0; i < 16; i++) {
            check(UlyxRedstoneLimiter.tryAcquirePiston(worldA), "Expected piston budget slot " + i);
        }
        check(!UlyxRedstoneLimiter.tryAcquirePiston(worldA), "17th piston must be rejected at tick 202");
        // Simulate next server tick in a dimension with tickTime=false (gameTime stays 202L)
        boolean stillLockedWhenGameTimeFrozen = !UlyxRedstoneLimiter.tryAcquirePiston(worldA);
        check(stillLockedWhenGameTimeFrozen, "Expected stationary gameTime to fail reset");
        recordAnomaly("LIM-STATIONARY-GAMETIME-LOCKOUT",
            "org/ulyxspigot/ulyxspigot/limiters/UlyxRedstoneLimiter.java:63-66",
            "TickState resets only when level.getGameTime() changes; worlds with tickTime=false or /tick freeze permanently lock out redstone/pistons/observers/hoppers once budget hits 0.",
            Map.of("game_time", 202L, "locked_across_ticks", true));

        // 1.4 UlyxConfig Math.max(0, -1) total-blackout bug when setting -1 ("unlimited")
        yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxObserverPerTick", -1);
        applyConfig(yaml);
        worldA.currentTick = 205L;
        int clampedObserverLimit = UlyxConfig.getLimitersRedstoneMaxObserverPerTick();
        boolean firstObserverAllowed = UlyxRedstoneLimiter.tryAcquireObserver(worldA);
        check(clampedObserverLimit == 0 && !firstObserverAllowed,
            "Expected UlyxConfig Math.max(0, -1) clamping bug to turn -1 into 0 and block 100% of observers");
        recordAnomaly("LIM-NEGATIVE-ONE-CLAMP-BLACKOUT",
            "org/ulyxspigot/ulyxspigot/UlyxConfig.java:536-542",
            "UlyxRedstoneLimiter checks `limit < 0` for unlimited counters, but UlyxConfig clamps all 7 `max*` keys with `Math.max(0, ...)`. Setting `-1` silently becomes `0`, blocking 100% of updates.",
            Map.of("configured_yaml_value", -1, "loaded_runtime_limit", clampedObserverLimit, "first_update_allowed", firstObserverAllowed));

        // 1.5 OBSERVER dual-threshold vs ignored block-threshold keys
        yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxObserverPerTick", 100);
        yaml.set("limiters.redstone.maxPistonPerTick", 50);
        yaml.set("limiters.redstone.block-threshold.OBSERVER", 10);
        yaml.set("limiters.redstone.block-threshold.PISTON", 5);
        applyConfig(yaml);
        worldA.currentTick = 206L;
        int obsCount = 0;
        for (int i = 0; i < 30; i++) {
            if (UlyxRedstoneLimiter.tryAcquireObserver(worldA)) obsCount++;
        }
        int pisCount = 0;
        for (int i = 0; i < 60; i++) {
            if (UlyxRedstoneLimiter.tryAcquirePiston(worldA)) pisCount++;
        }
        check(obsCount == 10 && pisCount == 50,
            "Expected OBSERVER capped at min(100,10)=10 while PISTON ignores block-threshold.PISTON=5 (got obs=" + obsCount + ", pis=" + pisCount + ")");
        recordAnomaly("LIM-DEAD-BLOCK-THRESHOLD-MAP",
            "org/ulyxspigot/ulyxspigot/limiters/UlyxRedstoneLimiter.java:68-73",
            "`limiters.redstone.block-threshold` is parsed as a generic Map<String,Integer>, but `tryAcquire` hardcodes lookup exclusively for `CounterType.OBSERVER`; entries for PISTON/HOPPER/etc. are silently ignored.",
            Map.of("observer_effective_cap", obsCount, "piston_configured_threshold", 5, "piston_effective_cap", pisCount));

        // 1.6 Substring classification audit (`computeRedstoneLike`)
        yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxRedstonePerTick", 5);
        applyConfig(yaml);
        worldA.currentTick = 207L;
        // Non-matching redstone components updating stone bypass the limiter completely even past budget!
        Block[] bypassedComponents = {
            Blocks.HOPPER, Blocks.DROPPER, Blocks.DISPENSER, Blocks.CRAFTER,
            Blocks.POWERED_RAIL, Blocks.DETECTOR_RAIL, Blocks.ACTIVATOR_RAIL,
            Blocks.SCULK_SENSOR, Blocks.COPPER_BULB, Blocks.TRAPPED_CHEST, Blocks.NOTE_BLOCK
        };
        for (Block b : bypassedComponents) {
            for (int i = 0; i < 20; i++) {
                check(UlyxRedstoneLimiter.tryAcquireRedstone(worldA, b.defaultBlockState(), Blocks.STONE),
                    "Expected " + BuiltInRegistries.BLOCK.getKey(b) + " to bypass substring heuristic");
            }
        }
        // Meanwhile, non-circuit deepslate_redstone_ore DOES consume the 5-update redstone budget!
        int oreConsumed = 0;
        for (int i = 0; i < 10; i++) {
            if (UlyxRedstoneLimiter.tryAcquireRedstone(worldA, Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState(), Blocks.STONE)) {
                oreConsumed++;
            }
        }
        check(oreConsumed == 5, "Expected deepslate_redstone_ore to consume all 5 redstone budget slots, got " + oreConsumed);
        recordAnomaly("LIM-SUBSTRING-CLASSIFICATION-SKEW",
            "org/ulyxspigot/ulyxspigot/limiters/UlyxRedstoneLimiter.java:130-143",
            "`computeRedstoneLike` matches registry path substrings, counting `redstone_ore`/`deepslate_redstone_ore` as redstone while missing `powered_rail`, `detector_rail`, `hopper`, `dropper`, `dispenser`, `crafter`, `sculk_sensor`, and `copper_bulb`.",
            Map.of("bypassed_components_tested", bypassedComponents.length, "deepslate_redstone_ore_consumed_slots", oreConsumed));

        // 1.7 ABBA Benchmark: UlyxRedstoneLimiter overhead per tryAcquireRedstone call
        final int opsPerRound = 200_000;
        BlockState wireState = Blocks.REDSTONE_WIRE.defaultBlockState();
        runAbbaBenchmark(
            "limiter_try_acquire_redstone",
            "UlyxRedstoneLimiter.tryAcquireRedstone (200k ops/round)",
            opsPerRound,
            () -> {
                resetShippedConfig(); // enabled = false
                worldA.currentTick++;
            },
            () -> {
                int pass = 0;
                for (int i = 0; i < opsPerRound; i++) {
                    if (UlyxRedstoneLimiter.tryAcquireRedstone(worldA, wireState, Blocks.REDSTONE_WIRE)) pass++;
                }
                if (pass != opsPerRound) throw new AssertionError();
            },
            () -> {
                YamlConfiguration cfg = loadConfigYaml();
                cfg.set("limiters.redstone.enabled", true);
                cfg.set("limiters.redstone.maxRedstonePerTick", opsPerRound + 1000);
                applyConfig(cfg);
                worldA.currentTick++;
            },
            () -> {
                int pass = 0;
                for (int i = 0; i < opsPerRound; i++) {
                    if (UlyxRedstoneLimiter.tryAcquireRedstone(worldA, wireState, Blocks.REDSTONE_WIRE)) pass++;
                }
                if (pass != opsPerRound) throw new AssertionError();
            }
        );
        resetShippedConfig();
    }

    // =========================================================================
    // SUITE 2: NeighborUpdater & CollectingNeighborUpdater
    // =========================================================================
    private static void runNeighborUpdaterSuite() throws Exception {
        resetShippedConfig();
        HarnessServerLevel level = HarnessServerLevel.create("neighbor_world");
        BlockPos center = new BlockPos(16, 64, 16);

        // Place 6 Redstone Lamps around center, initially powered by REDSTONE_BLOCK at center
        level.putBlock(center, Blocks.REDSTONE_BLOCK.defaultBlockState());
        Direction[] expectedOrder = {
            Direction.WEST, Direction.EAST, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH
        };
        for (Direction dir : expectedOrder) {
            level.putBlock(center.relative(dir), Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        }
        EVENT_BUS.reset();
        level.updateNeighborsAt(center, Blocks.REDSTONE_BLOCK);

        // 2.1 Verify all 6 lamps lit and zero BlockPhysicsEvent allocated when no listener registered
        for (Direction dir : expectedOrder) {
            check(level.getBlockState(center.relative(dir)).getValue(BlockStateProperties.LIT),
                "Lamp at " + dir + " must be LIT=true after neighbor update");
        }
        check(EVENT_BUS.physicsEvents == 0, "Expected 0 BlockPhysicsEvent calls when HandlerList is empty, got " + EVENT_BUS.physicsEvents);
        recordCheck("neighbor.zero_listener_fast_path", "6 adjacent RedstoneLamps updated in vanilla order with 0 BlockPhysicsEvent allocations");

        // 2.2 Register BlockPhysicsEvent listener: verify exact UPDATE_ORDER and selective cancellation
        List<Direction> observedDirections = new ArrayList<>();
        RegisteredListener physicsListener = registerListener(BlockPhysicsEvent.getHandlerList(), event -> {
            BlockPhysicsEvent bpe = (BlockPhysicsEvent) event;
            BlockPos target = new BlockPos(bpe.getBlock().getX(), bpe.getBlock().getY(), bpe.getBlock().getZ());
            for (Direction d : expectedOrder) {
                if (center.relative(d).equals(target)) {
                    if (observedDirections.size() < 6) {
                        observedDirections.add(d);
                    }
                    if (d == Direction.UP) {
                        bpe.setCancelled(true);
                    }
                    break;
                }
            }
        });
        try {
            // Reset lamps to unlit while center is REDSTONE_BLOCK, then trigger updateNeighborsAt
            for (Direction dir : expectedOrder) {
                level.putBlock(center.relative(dir), Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, false));
            }
            observedDirections.clear();
            EVENT_BUS.reset();
            level.updateNeighborsAt(center, Blocks.REDSTONE_BLOCK);

            check(observedDirections.equals(Arrays.asList(expectedOrder)),
                "Expected exact NeighborUpdater.UPDATE_ORDER " + Arrays.toString(expectedOrder) + ", got " + observedDirections);
            for (Direction dir : expectedOrder) {
                boolean lit = level.getBlockState(center.relative(dir)).getValue(BlockStateProperties.LIT);
                if (dir == Direction.UP) {
                    check(!lit, "Cancelled BlockPhysicsEvent on UP must prevent handleNeighborChanged");
                } else {
                    check(lit, "Uncancelled neighbor " + dir + " must still update to LIT=true");
                }
            }
            recordCheck("neighbor.update_order_and_physics_cancellation",
                "Verified exact [WEST, EAST, DOWN, UP, NORTH, SOUTH] order and selective UP cancellation");
        } finally {
            BlockPhysicsEvent.getHandlerList().unregister(physicsListener);
        }

        // 2.3 Prove mid-propagation circuit desync when UlyxRedstoneLimiter cuts off after 3 updates
        for (Direction dir : expectedOrder) {
            level.putBlock(center.relative(dir), Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        }
        YamlConfiguration yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxRedstonePerTick", 3);
        applyConfig(yaml);
        level.currentTick = 500L;
        level.updateNeighborsAt(center, Blocks.REDSTONE_BLOCK);

        int litCount = 0;
        List<String> litSides = new ArrayList<>();
        List<String> darkSides = new ArrayList<>();
        for (Direction dir : expectedOrder) {
            if (level.getBlockState(center.relative(dir)).getValue(BlockStateProperties.LIT)) {
                litCount++;
                litSides.add(dir.name());
            } else {
                darkSides.add(dir.name());
            }
        }
        // Note: each lamp turning LIT=true also triggers setBlock -> 6 secondary neighbor updates which also hit the exhausted limiter!
        check(litCount > 0 && litCount < 6,
            "Expected partial mid-propagation desync (0 < litCount < 6), got litCount=" + litCount);
        recordAnomaly("NU-MID-PROPAGATION-DESYNC",
            "net/minecraft/world/level/redstone/NeighborUpdater.java.patch:57",
            "Dropping `NeighborUpdater.executeUpdate` mid-fanout when `maxRedstonePerTick` runs out updates earlier faces while silently dropping remaining faces of the same block change, leaving circuits half-powered.",
            Map.of("maxRedstonePerTick", 3, "updated_sides", litSides, "dropped_sides", darkSides));
        resetShippedConfig();

        // 2.4 ABBA Benchmark: NeighborUpdater 0-listener fast-path vs 1-listener BlockPhysicsEvent allocation path
        final int fanoutsPerRound = 15_000; // 15,000 * 6 = 90,000 neighbor updates per round
        final int opsPerRound = fanoutsPerRound * 6;
        // Put plain stone around center so handleNeighborChanged is lightweight O(1) no-op
        level.putBlock(center, Blocks.STONE.defaultBlockState());
        for (Direction dir : expectedOrder) {
            level.putBlock(center.relative(dir), Blocks.STONE.defaultBlockState());
        }
        final RegisteredListener[] benchListenerHolder = new RegisteredListener[1];
        try {
            runAbbaBenchmark(
                "neighbor_updater_physics_fastpath",
                "CollectingNeighborUpdater 6-way fanout (90k updates/round: 0 listeners vs 1 BlockPhysicsEvent listener)",
                opsPerRound,
                () -> {
                    if (benchListenerHolder[0] != null) {
                        BlockPhysicsEvent.getHandlerList().unregister(benchListenerHolder[0]);
                        benchListenerHolder[0] = null;
                    }
                },
                () -> {
                    for (int i = 0; i < fanoutsPerRound; i++) {
                        level.updateNeighborsAt(center, Blocks.REDSTONE_WIRE);
                    }
                },
                () -> {
                    if (benchListenerHolder[0] == null) {
                        benchListenerHolder[0] = registerListener(BlockPhysicsEvent.getHandlerList(), ev -> {});
                    }
                },
                () -> {
                    for (int i = 0; i < fanoutsPerRound; i++) {
                        level.updateNeighborsAt(center, Blocks.REDSTONE_WIRE);
                    }
                }
            );
        } finally {
            if (benchListenerHolder[0] != null) {
                BlockPhysicsEvent.getHandlerList().unregister(benchListenerHolder[0]);
            }
        }
    }

    // =========================================================================
    // SUITE 3: ObserverBlock Pulse Timing, Scheduled Ticks & Stuck-ON Bug
    // =========================================================================
    private static void runObserverSuite() throws Exception {
        resetShippedConfig();
        HarnessServerLevel level = HarnessServerLevel.create("observer_world");
        BlockPos obsPos = new BlockPos(16, 64, 16);
        BlockPos frontPos = obsPos.north(); // (16, 64, 15)
        BlockPos outputLampPos = obsPos.south(); // (16, 64, 17) - behind NORTH-facing observer!

        level.putBlock(frontPos, Blocks.STONE.defaultBlockState());
        level.putBlock(obsPos, Blocks.OBSERVER.defaultBlockState()
            .setValue(DirectionalBlock.FACING, Direction.NORTH)
            .setValue(ObserverBlock.POWERED, false));
        level.putBlock(outputLampPos, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, false));

        List<String> redstoneTransitions = new ArrayList<>();
        RegisteredListener redstoneListener = registerListener(BlockRedstoneEvent.getHandlerList(), ev -> {
            BlockRedstoneEvent bre = (BlockRedstoneEvent) ev;
            if (bre.getBlock().getX() == obsPos.getX() && bre.getBlock().getY() == obsPos.getY() && bre.getBlock().getZ() == obsPos.getZ()) {
                redstoneTransitions.add("t=" + level.currentTick + ":" + bre.getOldCurrent() + "->" + bre.getNewCurrent());
            }
        });
        try {
            // 3.1 Trigger shape change in front of observer at t=10
            level.currentTick = 10L;
            level.setBlock(frontPos, Blocks.COBBLESTONE.defaultBlockState(), 3);
            check(!level.getBlockState(obsPos).getValue(ObserverBlock.POWERED), "Observer must not power instantaneously on t=10");
            check(level.blockTicks.count() >= 1, "Observer must schedule 2gt delayed tick on t=10");

            level.currentTick = 11L;
            level.runScheduledBlockTicks(Integer.MAX_VALUE);
            check(!level.getBlockState(obsPos).getValue(ObserverBlock.POWERED), "Observer must remain unpowered at t=11 (1gt elapsed)");

            level.currentTick = 12L;
            level.runScheduledBlockTicks(Integer.MAX_VALUE);
            check(level.getBlockState(obsPos).getValue(ObserverBlock.POWERED), "Observer must turn POWERED=true at t=12 (2gt delay)");
            check(level.getBlockState(outputLampPos).getValue(BlockStateProperties.LIT), "Output lamp behind observer must turn LIT=true at t=12");

            level.currentTick = 13L;
            level.runScheduledBlockTicks(Integer.MAX_VALUE);
            check(level.getBlockState(obsPos).getValue(ObserverBlock.POWERED), "Observer pulse must hold POWERED=true at t=13 (2gt width)");

            level.currentTick = 14L;
            level.runScheduledBlockTicks(Integer.MAX_VALUE);
            check(!level.getBlockState(obsPos).getValue(ObserverBlock.POWERED), "Observer must turn POWERED=false at t=14");
            check(redstoneTransitions.equals(List.of("t=12:0->15", "t=14:15->0")),
                "Expected exact observer BlockRedstoneEvent sequence [t=12:0->15, t=14:15->0], got " + redstoneTransitions);
            recordCheck("observer.pulse_2gt_delay_2gt_width_and_events",
                "Verified exact 2gt delay, 2gt pulse width, output neighbor update, and BlockRedstoneEvent [0->15, 15->0]");
        } finally {
            BlockRedstoneEvent.getHandlerList().unregister(redstoneListener);
        }

        // 3.1b Verify plugin BlockRedstoneEvent cancellation (newCurrent overridden to 0)
        RegisteredListener cancelRising = registerListener(BlockRedstoneEvent.getHandlerList(), ev -> {
            BlockRedstoneEvent bre = (BlockRedstoneEvent) ev;
            if (bre.getOldCurrent() == 0 && bre.getNewCurrent() == 15) {
                bre.setNewCurrent(0);
            }
        });
        try {
            level.currentTick = 20L;
            level.setBlock(frontPos, Blocks.STONE.defaultBlockState(), 3);
            level.currentTick = 22L;
            level.runScheduledBlockTicks(Integer.MAX_VALUE);
            check(!level.getBlockState(obsPos).getValue(ObserverBlock.POWERED),
                "Observer must stay POWERED=false when plugin overrides BlockRedstoneEvent newCurrent to 0");
            recordCheck("observer.plugin_event_current_override", "Plugin overriding BlockRedstoneEvent(0->15) to 0 cleanly suppresses pulse");
        } finally {
            BlockRedstoneEvent.getHandlerList().unregister(cancelRising);
        }

        // 3.2 Multi-priority & FIFO subTickOrder verification in LevelTicks<Block>
        LevelTicks<String> priorityQueue = new LevelTicks<>(chunkPos -> true);
        priorityQueue.addContainer(new ChunkPos(0, 0), new LevelChunkTicks<>());
        long sub = 0L;
        priorityQueue.schedule(new ScheduledTick<>("obs_fifo_1", new BlockPos(1, 64, 1), 30L, TickPriority.NORMAL, sub++));
        priorityQueue.schedule(new ScheduledTick<>("repeater_power", new BlockPos(2, 64, 1), 30L, TickPriority.HIGH, sub++));
        priorityQueue.schedule(new ScheduledTick<>("obs_fifo_2", new BlockPos(3, 64, 1), 30L, TickPriority.NORMAL, sub++));
        priorityQueue.schedule(new ScheduledTick<>("repeater_unpower", new BlockPos(4, 64, 1), 30L, TickPriority.VERY_HIGH, sub++));
        priorityQueue.schedule(new ScheduledTick<>("repeater_facing_diode", new BlockPos(5, 64, 1), 30L, TickPriority.EXTREMELY_HIGH, sub++));
        List<String> order = new ArrayList<>();
        priorityQueue.tick(30L, Integer.MAX_VALUE, (pos, tag) -> order.add(tag));
        List<String> expectedQueueOrder = List.of(
            "repeater_facing_diode", "repeater_unpower", "repeater_power", "obs_fifo_1", "obs_fifo_2"
        );
        check(order.equals(expectedQueueOrder), "Expected priority+FIFO order " + expectedQueueOrder + ", got " + order);
        recordCheck("observer.scheduled_tick_priority_and_fifo",
            "Verified EXTREMELY_HIGH -> VERY_HIGH -> HIGH -> NORMAL(FIFO #1 -> #2) in LevelTicks");

        // 3.3 Reproduce BOTH Lost Rising-Edge Pulse AND Permanent Bricked Stuck-ON Observer under UlyxRedstoneLimiter
        BlockPos obs0 = new BlockPos(20, 64, 16);
        BlockPos obs1 = new BlockPos(22, 64, 16);
        BlockPos obs2 = new BlockPos(24, 64, 16);
        for (BlockPos p : List.of(obs0, obs1, obs2)) {
            level.putBlock(p.north(), Blocks.STONE.defaultBlockState());
            level.putBlock(p, Blocks.OBSERVER.defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH)
                .setValue(ObserverBlock.POWERED, false));
        }

        YamlConfiguration yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxObserverPerTick", 1);
        yaml.set("limiters.redstone.block-threshold.OBSERVER", 1);
        applyConfig(yaml);

        // At t=40, trigger obs1 and obs2 -> both scheduled for t=42
        level.currentTick = 40L;
        level.setBlock(obs1.north(), Blocks.COBBLESTONE.defaultBlockState(), 3);
        level.setBlock(obs2.north(), Blocks.COBBLESTONE.defaultBlockState(), 3);

        // Also at t=42 BEFORE running scheduled ticks, trigger obs0 isn't due yet; first run t=42:
        // obs1 takes the 1 slot (turns POWERED=true, schedules turn-off at t=44 with new subTickOrder).
        // Wait: to make obs0 run BEFORE obs1's turn-off at t=44, schedule obs0 BEFORE obs1 schedules its turn-off!
        level.currentTick = 42L;
        level.setBlock(obs0.north(), Blocks.COBBLESTONE.defaultBlockState(), 3); // schedules obs0 rising edge for t=44 FIRST!
        level.runScheduledBlockTicks(Integer.MAX_VALUE); // runs t=42: obs1 turns ON (schedules turn-off for t=44 SECOND), obs2 is DROPPED!

        boolean obs1PoweredAt42 = level.getBlockState(obs1).getValue(ObserverBlock.POWERED);
        boolean obs2LostPulseAt42 = !level.getBlockState(obs2).getValue(ObserverBlock.POWERED);
        check(obs1PoweredAt42 && obs2LostPulseAt42, "Expected obs1 ON and obs2 pulse lost at t=42");

        // Now advance to t=44: obs0 (scheduled earlier!) consumes the 1 slot; obs1's falling-edge turn-off is REJECTED and popped!
        level.currentTick = 44L;
        level.runScheduledBlockTicks(Integer.MAX_VALUE);
        boolean obs1StuckOnAt44 = level.getBlockState(obs1).getValue(ObserverBlock.POWERED);
        check(obs1StuckOnAt44, "Expected obs1 falling-edge tick to be dropped, leaving POWERED=true!");

        // Disable limiter completely at t=50 and mutate block in front of obs1: prove obs1 is STILL PERMANENTLY BRICKED!
        resetShippedConfig();
        for (long t = 45L; t <= 55L; t++) {
            level.currentTick = t;
            if (t == 50L) {
                level.setBlock(obs1.north(), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            }
            level.runScheduledBlockTicks(Integer.MAX_VALUE);
        }
        boolean obs1PermanentlyBricked = level.getBlockState(obs1).getValue(ObserverBlock.POWERED);
        check(obs1PermanentlyBricked, "Expected obs1 to remain permanently stuck POWERED=true even after limiter disabled and front block changed!");
        recordAnomaly("OBS-LOST-PULSE-AND-PERMANENT-STUCK-ON",
            "net/minecraft/world/level/block/ObserverBlock.java.patch:53-69",
            "Gating `ObserverBlock.tick` with `tryAcquireObserver` after `LevelTicks` has popped the scheduled tick drops rising-edge pulses without rescheduling AND drops falling-edge turn-offs, leaving `POWERED=true` permanently (which blocks `ObserverBlock.updateShape` from ever re-scheduling again).",
            Map.of("obs2_rising_pulse_lost", obs2LostPulseAt42,
                   "obs1_falling_edge_dropped", obs1StuckOnAt44,
                   "obs1_permanently_bricked_after_limiter_disabled", obs1PermanentlyBricked));

        // 3.4 ABBA Benchmark: 128-Observer Farm over 120 pulse-ticks (matching ROADMAP 128-observer farm geometry)
        HarnessServerLevel benchWorld = HarnessServerLevel.create("observer_bench_world");
        BlockPos[] farmObservers = new BlockPos[128];
        for (int i = 0; i < 128; i++) {
            BlockPos p = new BlockPos((i & 15) * 2, 64, (i >> 4) * 2);
            farmObservers[i] = p;
            benchWorld.putBlock(p.north(), Blocks.STONE.defaultBlockState());
            benchWorld.putBlock(p, Blocks.OBSERVER.defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.NORTH)
                .setValue(ObserverBlock.POWERED, false));
        }
        // 30 cycles * 128 observers * 2 transitions (ON + OFF) = 7,680 observer ticks (exact ROADMAP farm pulse count!)
        final int cycles = 30;
        final int totalObserverTransitions = cycles * 128 * 2;
        runAbbaBenchmark(
            "observer_128_farm_7680_pulses",
            "128-Observer Farm x 30 cycles = 7,680 pulse transitions (ROADMAP workload: limiter OFF vs ON)",
            totalObserverTransitions,
            () -> resetShippedConfig(),
            () -> runObserverFarmCycles(benchWorld, farmObservers, cycles),
            () -> {
                YamlConfiguration cfg = loadConfigYaml();
                cfg.set("limiters.redstone.enabled", true);
                cfg.set("limiters.redstone.maxObserverPerTick", 100_000);
                cfg.set("limiters.redstone.block-threshold.OBSERVER", 100_000);
                cfg.set("limiters.redstone.maxRedstonePerTick", 100_000);
                applyConfig(cfg);
            },
            () -> runObserverFarmCycles(benchWorld, farmObservers, cycles)
        );
        resetShippedConfig();
    }

    private static void runObserverFarmCycles(HarnessServerLevel world, BlockPos[] observers, int cycles) {
        EVENT_BUS.reset();
        for (int c = 0; c < cycles; c++) {
            BlockState frontState = (c & 1) == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.STONE.defaultBlockState();
            long baseTick = world.currentTick + 1L;
            world.currentTick = baseTick;
            for (BlockPos obs : observers) {
                world.putBlock(obs.north(), frontState);
                frontState.updateNeighbourShapes(world, obs.north(), 2);
            }
            world.currentTick = baseTick + 2L;
            world.runScheduledBlockTicks(Integer.MAX_VALUE);
            world.currentTick = baseTick + 4L;
            world.runScheduledBlockTicks(Integer.MAX_VALUE);
        }
        if (EVENT_BUS.redstoneEvents != cycles * observers.length * 2) {
            throw new AssertionError("Expected " + (cycles * observers.length * 2) + " observer BlockRedstoneEvents, got " + EVENT_BUS.redstoneEvents);
        }
        for (BlockPos obs : observers) {
            if (world.getBlockState(obs).getValue(ObserverBlock.POWERED)) {
                throw new AssertionError("Stuck observer detected at " + obs);
            }
        }
    }

    // =========================================================================
    // SUITE 4: Piston Push/Pull, Block Coordinates, MovingPiston & Drift Bug
    // =========================================================================
    private static void runPistonSuite() throws Exception {
        resetShippedConfig();
        HarnessServerLevel level = HarnessServerLevel.create("piston_world");
        BlockPos pistonPos = new BlockPos(10, 64, 10);
        BlockPos powerPos = pistonPos.above();

        // 4.1 Sticky piston 3-block push + finalize + sticky pull + finalize
        level.putBlock(pistonPos, Blocks.STICKY_PISTON.defaultBlockState()
            .setValue(DirectionalBlock.FACING, Direction.EAST)
            .setValue(PistonBaseBlock.EXTENDED, false));
        level.putBlock(pistonPos.east(1), Blocks.SLIME_BLOCK.defaultBlockState());
        level.putBlock(pistonPos.east(2), Blocks.SLIME_BLOCK.defaultBlockState());
        level.putBlock(pistonPos.east(3), Blocks.DIAMOND_BLOCK.defaultBlockState());

        PistonStructureResolver resolver = new PistonStructureResolver(level, pistonPos, Direction.EAST, true);
        check(resolver.resolve() && resolver.getToPush().size() == 3, "Expected PistonStructureResolver to resolve 3 blocks");

        EVENT_BUS.reset();
        level.soundCount = 0;
        level.putBlock(powerPos, Blocks.REDSTONE_BLOCK.defaultBlockState());
        boolean extended = level.getBlockState(pistonPos).triggerEvent(level, pistonPos, 0, Direction.EAST.get3DDataValue());
        check(extended, "Sticky piston extension triggerEvent must return true");
        check(EVENT_BUS.pistonExtendEvents == 1, "Expected 1 BlockPistonExtendEvent, got " + EVENT_BUS.pistonExtendEvents);
        check(level.getBlockState(pistonPos).getValue(PistonBaseBlock.EXTENDED), "Piston base must have EXTENDED=true");
        check(level.getBlockState(pistonPos.east(1)).is(Blocks.MOVING_PISTON), "Head position must be MOVING_PISTON during animation");
        check(level.getBlockState(pistonPos.east(4)).is(Blocks.MOVING_PISTON), "Shifted diamond block must be MOVING_PISTON during animation");
        level.finalizeAllMovingPistons();

        check(level.getBlockState(pistonPos.east(1)).is(Blocks.PISTON_HEAD), "Expected PISTON_HEAD at +1 after finalTick");
        check(level.getBlockState(pistonPos.east(2)).is(Blocks.SLIME_BLOCK), "Expected SLIME_BLOCK at +2 after finalTick");
        check(level.getBlockState(pistonPos.east(3)).is(Blocks.SLIME_BLOCK), "Expected SLIME_BLOCK at +3 after finalTick");
        check(level.getBlockState(pistonPos.east(4)).is(Blocks.DIAMOND_BLOCK), "Expected DIAMOND_BLOCK at +4 after finalTick");
        check(level.soundCount == 1, "Expected 1 piston extend sound when disablePistonSounds=false");

        // Now unpower and retract sticky piston with slime chain!
        level.putBlock(powerPos, Blocks.AIR.defaultBlockState());
        boolean retracted = level.getBlockState(pistonPos).triggerEvent(level, pistonPos, 1, Direction.EAST.get3DDataValue());
        check(retracted, "Sticky piston retraction triggerEvent must return true");
        check(EVENT_BUS.pistonRetractEvents == 1, "Expected 1 BlockPistonRetractEvent, got " + EVENT_BUS.pistonRetractEvents);
        level.finalizeAllMovingPistons();

        check(level.getBlockState(pistonPos).is(Blocks.STICKY_PISTON) && !level.getBlockState(pistonPos).getValue(PistonBaseBlock.EXTENDED),
            "Piston base must return to STICKY_PISTON[EXTENDED=false]");
        check(level.getBlockState(pistonPos.east(1)).is(Blocks.SLIME_BLOCK), "SLIME_BLOCK #1 must return to +1");
        check(level.getBlockState(pistonPos.east(2)).is(Blocks.SLIME_BLOCK), "SLIME_BLOCK #2 must return to +2");
        check(level.getBlockState(pistonPos.east(3)).is(Blocks.DIAMOND_BLOCK), "DIAMOND_BLOCK must return to +3");
        check(level.getBlockState(pistonPos.east(4)).isAir(), "+4 must be AIR (no ghost/duplicated block)");
        recordCheck("piston.sticky_push_pull_coordinate_conservation",
            "3-block slime+diamond chain pushed to +4 and pulled back to +1..+3 with exact events and 0 ghost blocks");

        // 4.2 Event cancellation, maxPistonPush, disablePistonSounds, and allowTntDuplication non-TNT safety
        RegisteredListener cancelExtend = registerListener(BlockPistonExtendEvent.getHandlerList(), ev -> ((BlockPistonExtendEvent) ev).setCancelled(true));
        try {
            level.putBlock(powerPos, Blocks.REDSTONE_BLOCK.defaultBlockState());
            boolean cancelledResult = level.getBlockState(pistonPos).triggerEvent(level, pistonPos, 0, Direction.EAST.get3DDataValue());
            check(!cancelledResult && level.getBlockState(pistonPos.east(3)).is(Blocks.DIAMOND_BLOCK) && level.getBlockState(pistonPos.east(4)).isAir(),
                "Cancelled BlockPistonExtendEvent must leave all block coordinates untouched");
        } finally {
            BlockPistonExtendEvent.getHandlerList().unregister(cancelExtend);
        }

        YamlConfiguration yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxPistonPush", 2);
        yaml.set("sounds.disablePistonSounds", true);
        yaml.set("behavior.pistons.allowTntDuplication", true);
        applyConfig(yaml);
        level.currentTick = 600L;
        check(!level.getBlockState(pistonPos).triggerEvent(level, pistonPos, 0, Direction.EAST.get3DDataValue()),
            "3-block push must be rejected when maxPistonPush=2");

        // Reduce chain to 1 DIAMOND_BLOCK (<= maxPistonPush=2): verify sound muted AND non-TNT block is NOT duplicated by allowTntDuplication!
        level.putBlock(pistonPos.east(1), Blocks.DIAMOND_BLOCK.defaultBlockState());
        level.putBlock(pistonPos.east(2), Blocks.AIR.defaultBlockState());
        level.putBlock(pistonPos.east(3), Blocks.AIR.defaultBlockState());
        level.soundCount = 0;
        check(level.getBlockState(pistonPos).triggerEvent(level, pistonPos, 0, Direction.EAST.get3DDataValue()),
            "1-block diamond push must succeed when maxPistonPush=2");
        level.finalizeAllMovingPistons();
        check(level.soundCount == 0, "disablePistonSounds=true must suppress PISTON_EXTEND sound");
        int diamondBlocks = 0;
        for (int dx = 1; dx <= 4; dx++) {
            if (level.getBlockState(pistonPos.east(dx)).is(Blocks.DIAMOND_BLOCK)) diamondBlocks++;
        }
        check(diamondBlocks == 1, "allowTntDuplication=true must never duplicate non-TNT blocks (count=" + diamondBlocks + ")");
        level.putBlock(powerPos, Blocks.AIR.defaultBlockState());
        check(level.getBlockState(pistonPos).triggerEvent(level, pistonPos, 1, Direction.EAST.get3DDataValue()), "Retract 1-block diamond");
        level.finalizeAllMovingPistons();
        recordCheck("piston.cancellation_pushlimit_sounds_and_tnt_isolation",
            "Verified event cancel rollback, maxPistonPush=2 enforcement, disablePistonSounds=true, and non-TNT anti-desync safety");

        // 4.3 Reproduce Piston Position Drift / Stuck Extended Anomaly when maxPistonPerTick runs out during runBlockEvents
        BlockPos p1 = new BlockPos(10, 70, 10);
        BlockPos p2 = new BlockPos(10, 70, 14);
        for (BlockPos p : List.of(p1, p2)) {
            level.putBlock(p, Blocks.STICKY_PISTON.defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.EAST)
                .setValue(PistonBaseBlock.EXTENDED, false));
            level.putBlock(p.east(1), Blocks.IRON_BLOCK.defaultBlockState());
            level.putBlock(p.east(2), Blocks.AIR.defaultBlockState());
        }
        resetShippedConfig();
        // Extend both pistons cleanly at t=610
        level.currentTick = 610L;
        for (BlockPos p : List.of(p1, p2)) {
            level.putBlock(p.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            level.blockEvent(p, Blocks.STICKY_PISTON, 0, Direction.EAST.get3DDataValue());
        }
        level.runQueuedBlockEvents();
        level.finalizeAllMovingPistons();
        check(level.getBlockState(p1.east(2)).is(Blocks.IRON_BLOCK) && level.getBlockState(p2.east(2)).is(Blocks.IRON_BLOCK),
            "Both iron blocks must be at +2 after extension");

        // Now enable limiter with maxPistonPerTick=1 at t=614 and unpower both pistons!
        yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxPistonPerTick", 1);
        applyConfig(yaml);
        level.currentTick = 614L;
        for (BlockPos p : List.of(p1, p2)) {
            level.putBlock(p.above(), Blocks.AIR.defaultBlockState());
            level.blockEvent(p, Blocks.STICKY_PISTON, 1, Direction.EAST.get3DDataValue());
        }
        level.runQueuedBlockEvents(); // pops both BlockEventData entries just like ServerLevel.runBlockEvents!
        level.finalizeAllMovingPistons();

        boolean p1RetractedOk = !level.getBlockState(p1).getValue(PistonBaseBlock.EXTENDED) && level.getBlockState(p1.east(1)).is(Blocks.IRON_BLOCK);
        boolean p2StuckExtended = level.getBlockState(p2).getValue(PistonBaseBlock.EXTENDED)
            && level.getBlockState(p2.east(1)).is(Blocks.PISTON_HEAD)
            && level.getBlockState(p2.east(2)).is(Blocks.IRON_BLOCK);
        check(p1RetractedOk && p2StuckExtended,
            "Expected p1 retracted and p2 stuck EXTENDED=true with IRON_BLOCK stranded at +2");
        recordAnomaly("PIS-RETRACTION-DROP-POSITION-DRIFT",
            "net/minecraft/world/level/block/piston/PistonBaseBlock.java.patch:173-179",
            "Rejecting `PistonBaseBlock.triggerEvent` via `tryAcquirePiston` after `ServerLevel.runBlockEvents` has dequeued `BlockEventData` permanently drops retraction/extension events, leaving unpowered pistons stuck `EXTENDED=true` and farm blocks stranded out of position.",
            Map.of("p1_iron_block_offset", "+1 (expected)", "p2_stuck_extended_unpowered", p2StuckExtended, "p2_iron_block_offset", "+2 (drifted)"));
        resetShippedConfig();

        // 4.4 ABBA Benchmark: 128 Sticky Pistons x 30 push+pull cycles = 3,840 pushes + 3,840 pulls (exact ROADMAP farm workload!)
        HarnessServerLevel pistonBenchWorld = HarnessServerLevel.create("piston_bench_world");
        BlockPos[] farmPistons = new BlockPos[128];
        for (int i = 0; i < 128; i++) {
            BlockPos p = new BlockPos((i & 7) * 5, 64, (i >> 3) * 3);
            farmPistons[i] = p;
            pistonBenchWorld.putBlock(p, Blocks.STICKY_PISTON.defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.EAST)
                .setValue(PistonBaseBlock.EXTENDED, false));
            pistonBenchWorld.putBlock(p.east(1), Blocks.STONE.defaultBlockState());
        }
        final int pistonCycles = 30;
        final int totalPistonMoves = pistonCycles * 128 * 2; // 7,680 moves (3,840 pushes + 3,840 pulls)
        runAbbaBenchmark(
            "piston_128_farm_3840_push_3840_pull",
            "128-Sticky-Piston Farm x 30 cycles = 3,840 pushes + 3,840 pulls (ROADMAP workload: limiter OFF vs ON)",
            totalPistonMoves,
            () -> resetShippedConfig(),
            () -> runPistonFarmCycles(pistonBenchWorld, farmPistons, pistonCycles),
            () -> {
                YamlConfiguration cfg = loadConfigYaml();
                cfg.set("limiters.redstone.enabled", true);
                cfg.set("limiters.redstone.maxPistonPerTick", 100_000);
                cfg.set("limiters.redstone.maxRedstonePerTick", 100_000);
                applyConfig(cfg);
            },
            () -> runPistonFarmCycles(pistonBenchWorld, farmPistons, pistonCycles)
        );
        resetShippedConfig();
    }

    private static void runPistonFarmCycles(HarnessServerLevel world, BlockPos[] pistons, int cycles) {
        EVENT_BUS.reset();
        for (int c = 0; c < cycles; c++) {
            world.currentTick++;
            for (BlockPos p : pistons) {
                world.putBlock(p.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                world.getBlockState(p).triggerEvent(world, p, 0, Direction.EAST.get3DDataValue());
            }
            world.finalizeAllMovingPistons();

            world.currentTick++;
            for (BlockPos p : pistons) {
                world.putBlock(p.above(), Blocks.AIR.defaultBlockState());
                world.getBlockState(p).triggerEvent(world, p, 1, Direction.EAST.get3DDataValue());
            }
            world.finalizeAllMovingPistons();
        }
        if (EVENT_BUS.pistonExtendEvents != cycles * pistons.length || EVENT_BUS.pistonRetractEvents != cycles * pistons.length) {
            throw new AssertionError("Piston event count mismatch: extend=" + EVENT_BUS.pistonExtendEvents + ", retract=" + EVENT_BUS.pistonRetractEvents);
        }
        for (BlockPos p : pistons) {
            if (world.getBlockState(p).getValue(PistonBaseBlock.EXTENDED)
                || !world.getBlockState(p.east(1)).is(Blocks.STONE)
                || !world.getBlockState(p.east(2)).isAir()) {
                throw new AssertionError("Piston block position drift detected at " + p);
            }
        }
    }

    // =========================================================================
    // SUITE 5: PoweredRailBlock vs UlyxRailOptimizations
    // =========================================================================
    private static void runPoweredRailSuite() throws Exception {
        resetShippedConfig();
        HarnessServerLevel level = HarnessServerLevel.create("rail_world");

        // Build 11 EAST_WEST powered rails along X = 10..20 at Y=64, Z=10, solid stone floor at Y=63, REDSTONE_BLOCK at (9, 64, 10)
        for (int x = 9; x <= 21; x++) {
            level.putBlock(new BlockPos(x, 63, 10), Blocks.STONE.defaultBlockState());
        }
        level.putBlock(new BlockPos(9, 64, 10), Blocks.REDSTONE_BLOCK.defaultBlockState());

        // 5.1 Compare Vanilla/Paper (optimiseRails=false) vs UlyxRailOptimizations (optimiseRails=true)
        boolean[][] poweredStates = new boolean[2][11];
        int[] rootSignalQueries = new int[2];
        for (int mode = 0; mode < 2; mode++) {
            boolean opt = mode == 1;
            YamlConfiguration yaml = loadConfigYaml();
            yaml.set("performance.optimiseRails", opt);
            applyConfig(yaml);

            for (int i = 0; i < 11; i++) {
                level.putBlock(new BlockPos(10 + i, 64, 10), Blocks.POWERED_RAIL.defaultBlockState()
                    .setValue(PoweredRailBlock.SHAPE, RailShape.EAST_WEST)
                    .setValue(PoweredRailBlock.POWERED, false));
            }
            // Trigger rail propagation from directly-powered rail at X=10
            level.getBlockState(new BlockPos(10, 64, 10))
                .handleNeighborChanged(level, new BlockPos(10, 64, 10), Blocks.REDSTONE_BLOCK, null, false);
            for (int i = 0; i < 11; i++) {
                poweredStates[mode][i] = level.getBlockState(new BlockPos(10 + i, 64, 10)).getValue(PoweredRailBlock.POWERED);
            }

            // Now measure exact hasNeighborSignal queries when updating the already-powered root rail at X=10!
            level.neighborSignalQueries = 0;
            level.getBlockState(new BlockPos(10, 64, 10))
                .handleNeighborChanged(level, new BlockPos(10, 64, 10), Blocks.STONE, null, false);
            rootSignalQueries[mode] = level.neighborSignalQueries;
        }
        // First 9 rails (index 0..8, distance 0..8 from source rail) must be POWERED=true; index 9..10 POWERED=false
        for (int i = 0; i < 11; i++) {
            boolean expected = i <= 8;
            check(poweredStates[0][i] == expected && poweredStates[1][i] == expected,
                "Rail power mismatch at index " + i + ": vanilla=" + poweredStates[0][i] + ", opt=" + poweredStates[1][i]);
        }
        check(rootSignalQueries[0] == 1 && rootSignalQueries[1] == 2,
            "Expected root hasNeighborSignal queries vanilla=1 vs optimiseRails=2, got " + Arrays.toString(rootSignalQueries));
        recordAnomaly("RAIL-DUPLICATE-ROOT-CHECK-AND-HASHMAP-ALLOC",
            "net/minecraft/world/level/block/PoweredRailBlock.java.patch:130-136 & UlyxRailOptimizations.java:18-32",
            "When `performance.optimiseRails=true`, `PoweredRailBlock.updateState` evaluates `level.hasNeighborSignal(pos)` once and then overwrites `flag` with `UlyxRailOptimizations.computePoweredState`, which allocates a `new HashMap<>()` and calls `level.hasNeighborSignal(pos)` a second time; furthermore `cached == Boolean.TRUE` in `checkedPos` re-runs recursion instead of returning `true`.",
            Map.of("vanilla_root_signal_queries", rootSignalQueries[0], "optimise_rails_root_signal_queries", rootSignalQueries[1]));

        // 5.2 ABBA Benchmark: 40,000 rail neighbor checks across the 9-rail powered line (optimiseRails=false vs true)
        final int railRounds = 4_000; // 4,000 * 10 rails = 40,000 rail updates/round
        final int railOps = railRounds * 10;
        runAbbaBenchmark(
            "powered_rail_9_chain_update",
            "PoweredRailBlock 10-rail chain neighbor update (40k rail updates/round: optimiseRails=false vs true)",
            railOps,
            () -> {
                YamlConfiguration cfg = loadConfigYaml();
                cfg.set("performance.optimiseRails", false);
                applyConfig(cfg);
            },
            () -> {
                for (int r = 0; r < railRounds; r++) {
                    for (int i = 0; i < 10; i++) {
                        BlockPos rp = new BlockPos(10 + i, 64, 10);
                        level.getBlockState(rp).handleNeighborChanged(level, rp, Blocks.STONE, null, false);
                    }
                }
            },
            () -> {
                YamlConfiguration cfg = loadConfigYaml();
                cfg.set("performance.optimiseRails", true);
                applyConfig(cfg);
            },
            () -> {
                for (int r = 0; r < railRounds; r++) {
                    for (int i = 0; i < 10; i++) {
                        BlockPos rp = new BlockPos(10 + i, 64, 10);
                        level.getBlockState(rp).handleNeighborChanged(level, rp, Blocks.STONE, null, false);
                    }
                }
            }
        );
        resetShippedConfig();
    }

    // =========================================================================
    // SUITE 6: Hopper Full/Idle, Redstone Lock, Events & NBT Restart Conservation
    // =========================================================================
    private static void runHopperAndRestartConservationSuite() throws Exception {
        resetShippedConfig();
        HarnessServerLevel level = HarnessServerLevel.create("hopper_world");
        Field skipEventsField = findField(HopperBlockEntity.class, "skipHopperEvents");
        Field fullTargetField = findField(HopperBlockEntity.class, "fullTarget");
        Field idleDelayField = findField(HopperBlockEntity.class, "idleProbeDelay");

        BlockPos destPos = new BlockPos(16, 64, 16);
        BlockPos hopperPos = new BlockPos(16, 65, 16);
        BlockPos srcPos = new BlockPos(16, 66, 16);

        BlockState barrelState = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
        BlockState hopperState = Blocks.HOPPER.defaultBlockState()
            .setValue(HopperBlock.FACING, Direction.DOWN)
            .setValue(HopperBlock.ENABLED, true);

        BarrelBlockEntity destBarrel = new BarrelBlockEntity(destPos, barrelState);
        HopperBlockEntity hopper = new HopperBlockEntity(hopperPos, hopperState);
        BarrelBlockEntity srcBarrel = new BarrelBlockEntity(srcPos, barrelState);

        level.putBlock(destPos, barrelState);
        level.setBlockEntity(destBarrel);
        level.putBlock(hopperPos, hopperState);
        level.setBlockEntity(hopper);
        level.putBlock(srcPos, barrelState);
        level.setBlockEntity(srcBarrel);

        // 6.1 Full-target hopper: prove `throttleFullTargetContainer: 1` dead-zone bug vs `8` active tracking
        for (int slot = 0; slot < destBarrel.getContainerSize(); slot++) {
            destBarrel.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        hopper.setItem(0, new ItemStack(Items.DIAMOND, 1));
        srcBarrel.setItem(0, new ItemStack(Items.DIAMOND, 15));
        if (skipEventsField != null) skipEventsField.setBoolean(null, true);

        YamlConfiguration yaml = loadConfigYaml();
        yaml.set("performance.hoppers.enabled", true);
        yaml.set("performance.hoppers.throttleFullTargetContainer", 1);
        applyConfig(yaml);
        level.currentTick = 700L;
        hopper.setCooldown(0);
        HopperBlockEntity.pushItemsTick(level, hopperPos, hopperState, hopper);
        Object trackedAtOne = fullTargetField.get(hopper);
        check(trackedAtOne == null, "Expected throttleFullTargetContainer=1 dead-zone (fullTarget remains null)");

        yaml.set("performance.hoppers.throttleFullTargetContainer", 8);
        applyConfig(yaml);
        level.currentTick = 710L;
        hopper.setCooldown(0);
        HopperBlockEntity.pushItemsTick(level, hopperPos, hopperState, hopper);
        Object trackedAtEight = fullTargetField.get(hopper);
        check(trackedAtEight == destBarrel, "Expected throttleFullTargetContainer=8 to cache fullTarget=destBarrel");
        // Verify full output did NOT block suction from srcBarrel (1 + 1 pulled = 2 diamonds in hopper, 14 in src)
        int totalDiamonds = countItem(srcBarrel, Items.DIAMOND) + countItem(hopper, Items.DIAMOND) + countItem(destBarrel, Items.DIAMOND);
        check(totalDiamonds == 16 && countItem(hopper, Items.DIAMOND) >= 2,
            "Full target must not block input suction and must conserve 16 diamonds (total=" + totalDiamonds + ")");
        recordAnomaly("HOP-THROTTLE-ONE-DEAD-ZONE",
            "net/minecraft/world/level/block/entity/HopperBlockEntity.java.patch:558",
            "`throttleFullTargetContainer` checks `throttle > 1`, so setting `1` in `ulyxspigot.yml` silently leaves `trackFullTarget=false` with zero effect.",
            Map.of("full_target_cached_at_1", false, "full_target_cached_at_8", true));

        // 6.2 Idle backoff + redstone HopperBlock.ENABLED lock/unlock wake + HopperInventorySearchEvent safety disengagement
        for (int s = 0; s < destBarrel.getContainerSize(); s++) destBarrel.setItem(s, ItemStack.EMPTY);
        for (int s = 0; s < hopper.getContainerSize(); s++) hopper.setItem(s, ItemStack.EMPTY);
        for (int s = 0; s < srcBarrel.getContainerSize(); s++) srcBarrel.setItem(s, ItemStack.EMPTY);

        yaml = loadConfigYaml();
        yaml.set("performance.hoppers.enabled", true);
        yaml.set("performance.hoppers.idle-backoff.enabled", true);
        yaml.set("performance.hoppers.idle-backoff.max-ticks", 8);
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxHopperPerTick", 10);
        applyConfig(yaml);

        List<Integer> observedDelays = new ArrayList<>();
        long t = 800L;
        for (int step = 0; step < 12; step++) {
            level.currentTick = t++;
            HopperBlockEntity.pushItemsTick(level, hopperPos, hopperState, hopper);
            observedDelays.add(idleDelayField.getInt(hopper));
        }
        check(idleDelayField.getInt(hopper) >= 4,
            "Expected idle hopper delay to grow exponentially (>=4 after 12 empty ticks), got " + observedDelays);

        // Lock hopper with redstone (ENABLED=false): must wakeFromIdle without touching cooldownTime!
        hopper.setCooldown(7);
        BlockState lockedHopperState = hopperState.setValue(HopperBlock.ENABLED, false);
        level.putBlock(hopperPos, lockedHopperState);
        hopper.setBlockState(lockedHopperState);
        check(idleDelayField.getInt(hopper) == 0 && hopper.cooldownTime == 7,
            "Redstone lock must reset idleProbeDelay=0 while preserving cooldownTime=7");

        // Restore unlocked state, re-enter idle backoff, then register HopperInventorySearchEvent listener -> must auto-wake!
        level.putBlock(hopperPos, hopperState);
        hopper.setBlockState(hopperState);
        hopper.setCooldown(0);
        level.currentTick = 820L;
        HopperBlockEntity.pushItemsTick(level, hopperPos, hopperState, hopper);
        check(idleDelayField.getInt(hopper) >= 1, "Expected idleProbeDelay >= 1 before registering search listener");

        RegisteredListener searchListener = registerListener(HopperInventorySearchEvent.getHandlerList(), ev -> {});
        try {
            level.currentTick = 821L;
            HopperBlockEntity.pushItemsTick(level, hopperPos, hopperState, hopper);
            check(idleDelayField.getInt(hopper) == 0,
                "Registering HopperInventorySearchEvent listener must immediately disengage idle-backoff");
        } finally {
            HopperInventorySearchEvent.getHandlerList().unregister(searchListener);
        }
        recordCheck("hopper.idle_backoff_redstone_wake_and_search_listener_safety",
            "Verified exponential idle backoff, redstone lock wake preserving cooldownTime, and HopperInventorySearchEvent auto-disengage");

        // 6.3 NBT Save/Load Restart Conservation (16 Diamonds + 12 Gold Ingots across 3-container chain, matching TransferProbe!)
        resetShippedConfig();
        srcBarrel.setItem(0, new ItemStack(Items.DIAMOND, 9));
        srcBarrel.setItem(5, new ItemStack(Items.GOLD_INGOT, 4));
        hopper.setItem(0, new ItemStack(Items.DIAMOND, 3));
        hopper.setItem(2, new ItemStack(Items.GOLD_INGOT, 5));
        hopper.setCooldown(6);
        destBarrel.setItem(1, new ItemStack(Items.DIAMOND, 4));
        destBarrel.setItem(9, new ItemStack(Items.GOLD_INGOT, 3));

        CompoundTag srcTag = srcBarrel.saveWithFullMetadata(REGISTRIES);
        CompoundTag hopperTag = hopper.saveWithFullMetadata(REGISTRIES);
        CompoundTag destTag = destBarrel.saveWithFullMetadata(REGISTRIES);

        BarrelBlockEntity reloadedSrc = (BarrelBlockEntity) Objects.requireNonNull(
            BlockEntity.loadStatic(srcPos, barrelState, srcTag, REGISTRIES));
        HopperBlockEntity reloadedHopper = (HopperBlockEntity) Objects.requireNonNull(
            BlockEntity.loadStatic(hopperPos, hopperState, hopperTag, REGISTRIES));
        BarrelBlockEntity reloadedDest = (BarrelBlockEntity) Objects.requireNonNull(
            BlockEntity.loadStatic(destPos, barrelState, destTag, REGISTRIES));

        int reloadedDiamonds = countItem(reloadedSrc, Items.DIAMOND) + countItem(reloadedHopper, Items.DIAMOND) + countItem(reloadedDest, Items.DIAMOND);
        int reloadedGold = countItem(reloadedSrc, Items.GOLD_INGOT) + countItem(reloadedHopper, Items.GOLD_INGOT) + countItem(reloadedDest, Items.GOLD_INGOT);
        check(reloadedDiamonds == 16 && reloadedGold == 12,
            "Restart NBT round-trip failed conservation: diamonds=" + reloadedDiamonds + "/16, gold=" + reloadedGold + "/12");
        check(reloadedHopper.cooldownTime == 6, "Hopper transfer cooldownTime=6 must survive NBT restart, got " + reloadedHopper.cooldownTime);
        check(idleDelayField.getInt(reloadedHopper) == 0 && fullTargetField.get(reloadedHopper) == null,
            "Transient idleProbeDelay and fullTarget must reset cleanly on loadAdditional");
        recordCheck("hopper.nbt_restart_item_and_cooldown_conservation",
            "Conserved 16 Diamonds + 12 Gold Ingots and TransferCooldown=6 across BlockEntity NBT save/loadStatic restart round-trip");

        // 6.4a ABBA Benchmark: Full-target hopper pushItemsTick (throttleFullTargetContainer: -1 vs 8)
        for (int s = 0; s < destBarrel.getContainerSize(); s++) destBarrel.setItem(s, new ItemStack(Items.COBBLESTONE, 64));
        for (int s = 0; s < hopper.getContainerSize(); s++) hopper.setItem(s, new ItemStack(Items.COBBLESTONE, 64));
        for (int s = 0; s < srcBarrel.getContainerSize(); s++) srcBarrel.setItem(s, ItemStack.EMPTY);
        final int hopperTicksPerRound = 50_000;
        runAbbaBenchmark(
            "hopper_full_target_throttle",
            "Full-target HopperBlockEntity.pushItemsTick (50k ticks/round: throttleFullTargetContainer=-1 vs 8)",
            hopperTicksPerRound,
            () -> {
                YamlConfiguration cfg = loadConfigYaml();
                cfg.set("performance.hoppers.enabled", true);
                cfg.set("performance.hoppers.throttleFullTargetContainer", -1);
                applyConfig(cfg);
                hopper.setCooldown(0);
            },
            () -> {
                for (int i = 0; i < hopperTicksPerRound; i++) {
                    level.currentTick++;
                    HopperBlockEntity.pushItemsTick(level, hopperPos, hopperState, hopper);
                }
            },
            () -> {
                YamlConfiguration cfg = loadConfigYaml();
                cfg.set("performance.hoppers.enabled", true);
                cfg.set("performance.hoppers.throttleFullTargetContainer", 8);
                applyConfig(cfg);
                hopper.setCooldown(0);
            },
            () -> {
                for (int i = 0; i < hopperTicksPerRound; i++) {
                    level.currentTick++;
                    HopperBlockEntity.pushItemsTick(level, hopperPos, hopperState, hopper);
                }
            }
        );

        // 6.4b ABBA Benchmark: Idle empty hopper pushItemsTick (idle-backoff: false vs true, max-ticks=8)
        for (int s = 0; s < destBarrel.getContainerSize(); s++) destBarrel.setItem(s, ItemStack.EMPTY);
        for (int s = 0; s < hopper.getContainerSize(); s++) hopper.setItem(s, ItemStack.EMPTY);
        for (int s = 0; s < srcBarrel.getContainerSize(); s++) srcBarrel.setItem(s, ItemStack.EMPTY);
        runAbbaBenchmark(
            "hopper_idle_empty_backoff",
            "Idle empty HopperBlockEntity.pushItemsTick (50k ticks/round: idle-backoff=false vs true max-ticks=8)",
            hopperTicksPerRound,
            () -> {
                YamlConfiguration cfg = loadConfigYaml();
                cfg.set("performance.hoppers.enabled", true);
                cfg.set("performance.hoppers.idle-backoff.enabled", false);
                applyConfig(cfg);
                hopper.setCooldown(0);
            },
            () -> {
                for (int i = 0; i < hopperTicksPerRound; i++) {
                    level.currentTick++;
                    HopperBlockEntity.pushItemsTick(level, hopperPos, hopperState, hopper);
                }
            },
            () -> {
                YamlConfiguration cfg = loadConfigYaml();
                cfg.set("performance.hoppers.enabled", true);
                cfg.set("performance.hoppers.idle-backoff.enabled", true);
                cfg.set("performance.hoppers.idle-backoff.max-ticks", 8);
                applyConfig(cfg);
                hopper.setCooldown(0);
            },
            () -> {
                for (int i = 0; i < hopperTicksPerRound; i++) {
                    level.currentTick++;
                    HopperBlockEntity.pushItemsTick(level, hopperPos, hopperState, hopper);
                }
            }
        );
        resetShippedConfig();
    }

    // =========================================================================
    // ABBA Interleaved Benchmark Engine
    // =========================================================================
    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static void runAbbaBenchmark(
        String id,
        String description,
        int operationsPerSample,
        ThrowingRunnable setupA,
        ThrowingRunnable runA,
        ThrowingRunnable setupB,
        ThrowingRunnable runB
    ) throws Exception {
        for (int w = 0; w < warmupRounds; w++) {
            setupA.run();
            runA.run();
            setupB.run();
            runB.run();
            setupB.run();
            runB.run();
            setupA.run();
            runA.run();
        }

        List<Double> nsPerOpA = new ArrayList<>(measureRounds * 2);
        List<Double> nsPerOpB = new ArrayList<>(measureRounds * 2);
        List<Double> msTotalA = new ArrayList<>(measureRounds * 2);
        List<Double> msTotalB = new ArrayList<>(measureRounds * 2);

        for (int r = 0; r < measureRounds; r++) {
            // A
            setupA.run();
            long t0 = System.nanoTime();
            runA.run();
            long dA1 = System.nanoTime() - t0;
            nsPerOpA.add((double) dA1 / operationsPerSample);
            msTotalA.add(dA1 / 1_000_000.0);

            // B
            setupB.run();
            long t1 = System.nanoTime();
            runB.run();
            long dB1 = System.nanoTime() - t1;
            nsPerOpB.add((double) dB1 / operationsPerSample);
            msTotalB.add(dB1 / 1_000_000.0);

            // B
            setupB.run();
            long t2 = System.nanoTime();
            runB.run();
            long dB2 = System.nanoTime() - t2;
            nsPerOpB.add((double) dB2 / operationsPerSample);
            msTotalB.add(dB2 / 1_000_000.0);

            // A
            setupA.run();
            long t3 = System.nanoTime();
            runA.run();
            long dA2 = System.nanoTime() - t3;
            nsPerOpA.add((double) dA2 / operationsPerSample);
            msTotalA.add(dA2 / 1_000_000.0);
        }

        double medA = percentile(nsPerOpA, 0.50);
        double medB = percentile(nsPerOpB, 0.50);
        double p95A = percentile(nsPerOpA, 0.95);
        double p95B = percentile(nsPerOpB, 0.95);
        double meanA = nsPerOpA.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double meanB = nsPerOpB.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double deltaPct = medA == 0.0 ? 0.0 : ((medB - medA) / medA) * 100.0;

        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", id);
        entry.put("description", description);
        entry.put("ops_per_sample", operationsPerSample);
        entry.put("samples_per_variant", nsPerOpA.size());
        entry.put("A_median_ns_per_op", round3(medA));
        entry.put("A_mean_ns_per_op", round3(meanA));
        entry.put("A_p95_ns_per_op", round3(p95A));
        entry.put("A_median_batch_ms", round3(percentile(msTotalA, 0.50)));
        entry.put("B_median_ns_per_op", round3(medB));
        entry.put("B_mean_ns_per_op", round3(meanB));
        entry.put("B_p95_ns_per_op", round3(p95B));
        entry.put("B_median_batch_ms", round3(percentile(msTotalB, 0.50)));
        entry.put("B_vs_A_median_delta_pct", round3(deltaPct));
        BENCHMARK_RESULTS.add(entry);

        System.out.printf(Locale.ROOT,
            "[BENCH] %-38s | A med=%8.2f ns/op (p95=%8.2f) | B med=%8.2f ns/op (p95=%8.2f) | delta=%+6.2f%%%n",
            id, medA, p95A, medB, p95B, deltaPct);
    }

    // =========================================================================
    // In-Memory HarnessServerLevel (Real NMS + Paper Chunk + Event Wiring)
    // =========================================================================
    private static final class HarnessServerLevel extends ServerLevel {
        long currentTick = 1L;
        int soundCount;
        int neighborSignalQueries;
        Map<BlockPos, BlockState> blocks;
        Map<BlockPos, BlockEntity> tileEntities;
        Map<Long, LevelChunk> chunks;
        LevelTicks<Block> blockTicks;
        LinkedHashSet<QueuedBlockEvent> queuedBlockEvents;
        WorldBorder border;
        Object moonriseFullChunks;
        Method moonriseFullChunksPut;

        private record QueuedBlockEvent(BlockPos pos, Block block, int id, int param) {}

        private HarnessServerLevel() {
            super(null, null, null, null, null, null, false, 0L, List.of(), false, null, null, null, null);
            throw new AssertionError("Allocated via Unsafe only");
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        static HarnessServerLevel create(String worldName) throws Exception {
            HarnessServerLevel level = (HarnessServerLevel) UNSAFE.allocateInstance(HarnessServerLevel.class);
            level.currentTick = 1L;
            level.blocks = new HashMap<>();
            level.tileEntities = new HashMap<>();
            level.chunks = new HashMap<>();
            level.queuedBlockEvents = new LinkedHashSet<>();
            level.border = new WorldBorder();
            level.blockTicks = new LevelTicks<>(chunkPos -> true);
            for (int cx = -2; cx <= 5; cx++) {
                for (int cz = -2; cz <= 5; cz++) {
                    level.blockTicks.addContainer(new ChunkPos(cx, cz), new LevelChunkTicks<>());
                }
            }

            // Populate Level / ServerLevel backing fields reflectively so Paper final getters work natively
            setIfPresent(Level.class, level, "random", RandomSource.create(42L));
            setIfPresent(Level.class, level, "thread", Thread.currentThread());
            setIfPresent(Level.class, level, "isClientSide", false);
            setIfPresent(Level.class, level, "registryAccess", REGISTRIES);
            setIfPresent(Level.class, level, "chunkPacketBlockController", ChunkPacketBlockController.NO_OPERATION_INSTANCE);
            setIfPresent(Level.class, level, "neighborUpdater", new CollectingNeighborUpdater(level, 1_000_000));
            setIfPresent(Level.class, level, "capturedTileEntities", new HashMap<>());
            setIfPresent(Level.class, level, "capturedBlockStates", new LinkedHashMap<>());
            setIfPresent(Level.class, level, "blockEntityTickers", new ArrayList<>());
            setIfPresent(ServerLevel.class, level, "dragonParts", new Int2ObjectOpenHashMap<>());
            setIfPresent(Level.class, level, "dimension",
                ResourceKey.create(Registries.DIMENSION, Identifier.parse("ulyx:" + worldName)));
            // Initialize height bounds if cached on Level by Moonrise/Paper
            setIfPresent(Level.class, level, "minY", -64);
            setIfPresent(Level.class, level, "height", 384);
            setIfPresent(Level.class, level, "maxY", 319);
            setIfPresent(Level.class, level, "minSectionY", -4);
            setIfPresent(Level.class, level, "maxSectionY", 19);
            setIfPresent(Level.class, level, "sectionsCount", 24);

            // SpigotWorldConfig
            SpigotWorldConfig swc = (SpigotWorldConfig) UNSAFE.allocateInstance(SpigotWorldConfig.class);
            swc.hopperTransfer = 8;
            swc.hopperCheck = 1;
            swc.hopperAmount = 1;
            setIfPresent(Level.class, level, "spigotConfig", swc);

            // WorldConfiguration (recursively instantiate all ConfigurationPart sections with Paper/Ulyx defaults!)
            WorldConfiguration wc = (WorldConfiguration) UNSAFE.allocateInstance(WorldConfiguration.class);
            setIfPresent(WorldConfiguration.class, wc, "spigotConfig", swc);
            populateConfigurationParts(wc);
            setIfPresent(Level.class, level, "paperConfig", wc);

            // LevelData proxy so final/non-final Level.getGameTime() always reads level.currentTick!
            ServerLevelData levelData = (ServerLevelData) Proxy.newProxyInstance(
                ServerLevelData.class.getClassLoader(),
                new Class<?>[]{ServerLevelData.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getGameTime", "getDayTime" -> level.currentTick;
                    case "isRaining", "isThundering", "isHardcore", "isInitialized" -> false;
                    default -> defaultPrimitive(method.getReturnType());
                }
            );
            for (Field f : Level.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && f.getType().isAssignableFrom(levelData.getClass())) {
                    f.setAccessible(true);
                    f.set(level, levelData);
                }
            }
            for (Field f : ServerLevel.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers())) {
                    if (f.getType().isAssignableFrom(levelData.getClass())) {
                        f.setAccessible(true);
                        f.set(level, levelData);
                    } else if (LevelData.class.isAssignableFrom(f.getType()) && !f.getType().isInterface()) {
                        f.setAccessible(true);
                        f.set(level, UNSAFE.allocateInstance(f.getType()));
                    }
                }
            }

            // CraftServer & CraftWorld so CraftBlock.at(level, pos) & BlockPhysicsEvent / BlockRedstoneEvent work cleanly
            CraftServer craftServer = EVENT_BUS.craftServer;
            for (Field f : Level.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && f.getType() == CraftServer.class) {
                    f.setAccessible(true);
                    f.set(level, craftServer);
                }
            }
            CraftWorld craftWorld = (CraftWorld) UNSAFE.allocateInstance(CraftWorld.class);
            setIfPresent(CraftWorld.class, craftWorld, "world", level);
            for (Field f : Level.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && f.getType() == CraftWorld.class) {
                    f.setAccessible(true);
                    f.set(level, craftWorld);
                }
            }

            // ServerChunkCache + fullChunks table for Paper's getBlockStateIfLoaded / getChunkIfLoaded
            ServerChunkCache chunkCache = (ServerChunkCache) UNSAFE.allocateInstance(ServerChunkCache.class);
            setIfPresent(ServerChunkCache.class, chunkCache, "level", level);
            Field fullChunksField = findField(ServerChunkCache.class, "fullChunks");
            if (fullChunksField != null) {
                Constructor<?> tableCtor = fullChunksField.getType().getDeclaredConstructor();
                tableCtor.setAccessible(true);
                Object table = tableCtor.newInstance();
                fullChunksField.set(chunkCache, table);
                level.moonriseFullChunks = table;
                for (Method m : table.getClass().getMethods()) {
                    if (m.getName().equals("put") && m.getParameterCount() == 2 && m.getParameterTypes()[0] == long.class) {
                        level.moonriseFullChunksPut = m;
                        break;
                    }
                }
            }
            for (Field f : ServerLevel.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && f.getType().isAssignableFrom(ServerChunkCache.class)) {
                    f.setAccessible(true);
                    f.set(level, chunkCache);
                }
            }

            // Initialize Moonrise EntityLookup so HopperBlockEntity.idleEntityChunksAreEmpty sees empty loaded chunks
            initEmptyEntityLookup(level);

            // Pre-populate chunks (0..2, 0..2) so getBlockStateIfLoaded works at our test coordinates
            for (int cx = 0; cx <= 2; cx++) {
                for (int cz = 0; cz <= 2; cz++) {
                    level.ensureChunk(cx, cz);
                }
            }
            return level;
        }

        private static void initEmptyEntityLookup(ServerLevel level) throws Exception {
            for (Method m : Level.class.getMethods()) {
                if (m.getName().equals("moonrise$setEntityLookup") && m.getParameterCount() == 1) {
                    Object lookup = null;
                    try {
                        Class<?> serverLookupClass = Class.forName(
                            "ca.spottedleaf.moonrise.patches.chunk_system.level.entity.server.ServerEntityLookup");
                        Class<?> callbacksClass = null;
                        for (Class<?> inner : ServerLevel.class.getDeclaredClasses()) {
                            if (inner.getSimpleName().equals("EntityCallbacks")) {
                                callbacksClass = inner;
                                break;
                            }
                        }
                        if (callbacksClass != null) {
                            Constructor<?> cbCtor = callbacksClass.getDeclaredConstructor(ServerLevel.class);
                            cbCtor.setAccessible(true);
                            Object callbacks = cbCtor.newInstance(level);
                            for (Constructor<?> lCtor : serverLookupClass.getDeclaredConstructors()) {
                                if (lCtor.getParameterCount() == 2) {
                                    lCtor.setAccessible(true);
                                    lookup = lCtor.newInstance(level, callbacks);
                                    break;
                                }
                            }
                        }
                        if (lookup == null) {
                            lookup = UNSAFE.allocateInstance(serverLookupClass);
                            for (Class<?> c = serverLookupClass; c != null && c != Object.class; c = c.getSuperclass()) {
                                for (Field f : c.getDeclaredFields()) {
                                    if (Modifier.isStatic(f.getModifiers())) continue;
                                    f.setAccessible(true);
                                    Class<?> ft = f.getType();
                                    if (ft == SynchronisedLong2ObjectMap.class) {
                                        f.set(lookup, new SynchronisedLong2ObjectMap<>(64));
                                    } else if (ft == Level.class || ft == ServerLevel.class) {
                                        f.set(lookup, level);
                                    } else if (ft == Map.class || ft == HashMap.class) {
                                        f.set(lookup, new HashMap<>());
                                    } else if (ft.isArray()) {
                                        f.set(lookup, java.lang.reflect.Array.newInstance(ft.getComponentType(), 0));
                                    } else if (!ft.isPrimitive() && !ft.isInterface() && !Modifier.isAbstract(ft.getModifiers()) && f.get(lookup) == null) {
                                        try {
                                            Constructor<?> ctor = ft.getDeclaredConstructor();
                                            ctor.setAccessible(true);
                                            f.set(lookup, ctor.newInstance());
                                        } catch (NoSuchMethodException ignored) {
                                        }
                                    }
                                }
                            }
                        }
                    } catch (ClassNotFoundException ignored) {
                    }
                    if (lookup != null) {
                        m.invoke(level, lookup);
                    }
                    break;
                }
            }
        }

        private LevelChunk ensureChunk(int cx, int cz) throws Exception {
            long key = CoordinateUtils.getChunkKey(cx, cz);
            LevelChunk existing = this.chunks.get(key);
            if (existing != null) return existing;

            LevelChunk chunk = (LevelChunk) UNSAFE.allocateInstance(LevelChunk.class);
            setIfPresent(LevelChunk.class, chunk, "level", this);
            setIfPresent(ChunkAccess.class, chunk, "chunkPos", new ChunkPos(cx, cz));
            LevelHeightAccessor heightAccessor = LevelHeightAccessor.create(-64, 384);
            setIfPresent(ChunkAccess.class, chunk, "levelHeightAccessor", heightAccessor);
            setIfPresent(ChunkAccess.class, chunk, "minY", -64);
            setIfPresent(ChunkAccess.class, chunk, "height", 384);

            IdMapper<Holder<Biome>> biomeIds = new IdMapper<>();
            Holder<Biome> biome = Holder.direct(new Biome.BiomeBuilder()
                .temperature(0.8F).downfall(0.4F)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3F76E4).build())
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .mobSpawnSettings(MobSpawnSettings.EMPTY)
                .build());
            biomeIds.add(biome);

            LevelChunkSection[] sections = new LevelChunkSection[24];
            for (int s = 0; s < sections.length; s++) {
                sections[s] = new LevelChunkSection(
                    new PalettedContainer<>(Blocks.AIR.defaultBlockState(), Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY)),
                    new PalettedContainer<>(biome, Strategy.createForBiomes(biomeIds))
                );
            }
            setIfPresent(ChunkAccess.class, chunk, "sections", sections);
            setIfPresent(ChunkAccess.class, chunk, "heightmaps", new EnumMap<>(Heightmap.Types.class));
            setIfPresent(ChunkAccess.class, chunk, "blockEntities", new LinkedHashMap<BlockPos, BlockEntity>());

            this.chunks.put(key, chunk);
            if (this.moonriseFullChunks != null && this.moonriseFullChunksPut != null) {
                this.moonriseFullChunksPut.invoke(this.moonriseFullChunks, key, chunk);
            }
            return chunk;
        }

        void putBlock(BlockPos pos, BlockState state) {
            BlockPos imm = pos.immutable();
            if (state.isAir()) {
                this.blocks.remove(imm);
                this.tileEntities.remove(imm);
            } else {
                this.blocks.put(imm, state);
            }
            try {
                int cx = imm.getX() >> 4;
                int cz = imm.getZ() >> 4;
                LevelChunk chunk = ensureChunk(cx, cz);
                int sectionIndex = (imm.getY() - (-64)) >> 4;
                if (sectionIndex >= 0 && sectionIndex < chunk.getSections().length) {
                    chunk.getSections()[sectionIndex].setBlockState(imm.getX() & 15, imm.getY() & 15, imm.getZ() & 15, state);
                }
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        }

        void runScheduledBlockTicks(int maxTicks) {
            this.blockTicks.tick(this.currentTick, maxTicks, (pos, block) -> {
                BlockState state = this.getBlockState(pos);
                if (state.is(block)) {
                    state.tick(this, pos, this.random);
                }
            });
        }

        void runQueuedBlockEvents() {
            List<QueuedBlockEvent> snapshot = new ArrayList<>(this.queuedBlockEvents);
            this.queuedBlockEvents.clear();
            for (QueuedBlockEvent bed : snapshot) {
                BlockState state = this.getBlockState(bed.pos());
                if (state.is(bed.block())) {
                    state.triggerEvent(this, bed.pos(), bed.id(), bed.param());
                }
            }
        }

        void finalizeAllMovingPistons() {
            for (int tickStep = 0; tickStep < 6; tickStep++) {
                List<BlockEntity> current = new ArrayList<>(this.tileEntities.values());
                boolean any = false;
                for (BlockEntity be : current) {
                    if (be instanceof PistonMovingBlockEntity pmbe && !pmbe.isRemoved()) {
                        any = true;
                        BlockPos pos = pmbe.getBlockPos();
                        PistonMovingBlockEntity.tick(this, pos, this.getBlockState(pos), pmbe);
                    }
                }
                if (!any) break;
            }
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return this.blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public net.minecraft.world.level.material.FluidState getFluidState(BlockPos pos) {
            return this.getBlockState(pos).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return this.tileEntities.get(pos);
        }

        @Override
        public void setBlockEntity(BlockEntity blockEntity) {
            BlockPos imm = blockEntity.getBlockPos().immutable();
            blockEntity.setLevel(this);
            this.tileEntities.put(imm, blockEntity);
            LevelChunk chunk = this.chunks.get(CoordinateUtils.getChunkKey(imm));
            if (chunk != null) {
                chunk.getBlockEntities().put(imm, blockEntity);
            }
        }

        @Override
        public void removeBlockEntity(BlockPos pos) {
            BlockPos imm = pos.immutable();
            BlockEntity removed = this.tileEntities.remove(imm);
            if (removed != null) {
                removed.setRemoved();
            }
            LevelChunk chunk = this.chunks.get(CoordinateUtils.getChunkKey(imm));
            if (chunk != null) {
                chunk.getBlockEntities().remove(imm);
            }
        }

        @Override
        public boolean setBlock(BlockPos pos, BlockState state, int flags, int recursionLeft) {
            BlockState old = this.getBlockState(pos);
            if (old == state) {
                return false;
            }
            if (!old.is(state.getBlock())) {
                this.removeBlockEntity(pos);
            }
            this.putBlock(pos, state);
            if ((flags & 16) == 0 && recursionLeft > 0) {
                int shapeFlags = flags & -34;
                old.updateIndirectNeighbourShapes(this, pos, shapeFlags, recursionLeft - 1);
                state.updateNeighbourShapes(this, pos, shapeFlags, recursionLeft - 1);
                state.updateIndirectNeighbourShapes(this, pos, shapeFlags, recursionLeft - 1);
            }
            if ((flags & 1) != 0) {
                this.updateNeighborsAt(pos, old.getBlock());
            }
            return true;
        }

        @Override
        public boolean removeBlock(BlockPos pos, boolean isMoving) {
            return this.setBlock(pos, Blocks.AIR.defaultBlockState(), 3 | (isMoving ? 64 : 0), 512);
        }

        @Override
        public LevelTicks<Block> getBlockTicks() {
            return this.blockTicks;
        }

        @Override
        public void blockEvent(BlockPos pos, Block block, int id, int param) {
            this.queuedBlockEvents.add(new QueuedBlockEvent(pos.immutable(), block, id, param));
        }

        @Override
        public boolean hasNeighborSignal(BlockPos pos) {
            this.neighborSignalQueries++;
            return super.hasNeighborSignal(pos);
        }

        @Override
        public void playSound(Entity entity, BlockPos pos, SoundEvent sound, SoundSource category, float volume, float pitch) {
            this.soundCount++;
        }

        @Override
        public void gameEvent(Holder<GameEvent> event, Vec3 emitterPos, GameEvent.Context emitter) {
        }

        @Override
        public void levelEvent(Entity entity, int type, BlockPos pos, int data) {
        }

        @Override
        public void sendBlockUpdated(BlockPos pos, BlockState oldState, BlockState newState, int flags) {
        }

        @Override
        public void blockEntityChanged(BlockPos pos) {
        }

        @Override
        public WorldBorder getWorldBorder() {
            return this.border;
        }

        @Override
        public FeatureFlagSet enabledFeatures() {
            return FeatureFlags.DEFAULT_FLAGS;
        }

        @Override
        public RegistryAccess registryAccess() {
            return REGISTRIES;
        }

        @Override
        public List<Entity> getEntities(Entity except, AABB box, Predicate<? super Entity> predicate) {
            return Collections.emptyList();
        }

        @Override
        public <T extends Entity> void getEntities(
            EntityTypeTest<Entity, T> entityTypeTest, AABB boundingBox, Predicate<? super T> predicate, List<? super T> into, int maxCount
        ) {
            // Empty entity slice in deterministic block harness
        }
    }

    // =========================================================================
    // Minimal Bukkit Event Bus & Config Helpers
    // =========================================================================
    private static final class RecordingEventBus {
        CraftServer craftServer;
        int physicsEvents;
        int redstoneEvents;
        int pistonExtendEvents;
        int pistonRetractEvents;
        int inventoryMoveEvents;

        void reset() {
            this.physicsEvents = 0;
            this.redstoneEvents = 0;
            this.pistonExtendEvents = 0;
            this.pistonRetractEvents = 0;
            this.inventoryMoveEvents = 0;
        }

        void dispatch(Event event) {
            if (event instanceof BlockPhysicsEvent) this.physicsEvents++;
            else if (event instanceof BlockRedstoneEvent) this.redstoneEvents++;
            else if (event instanceof BlockPistonExtendEvent) this.pistonExtendEvents++;
            else if (event instanceof BlockPistonRetractEvent) this.pistonRetractEvents++;
            else if (event instanceof InventoryMoveItemEvent) this.inventoryMoveEvents++;

            for (RegisteredListener registration : event.getHandlers().getRegisteredListeners()) {
                try {
                    registration.callEvent(event);
                } catch (Throwable ex) {
                    throw new RuntimeException("Listener failed on " + event.getEventName(), ex);
                }
            }
        }
    }

    private static void populateConfigurationParts(Object root) throws Exception {
        populateConfigurationParts(root, Collections.newSetFromMap(new java.util.IdentityHashMap<>()));
    }

    private static void populateConfigurationParts(Object parent, Set<Object> visited) throws Exception {
        if (parent == null || !visited.add(parent)) return;
        Class<?> parentClass = parent.getClass();
        Class<?> configPartClass = io.papermc.paper.configuration.ConfigurationPart.class;
        for (Field f : parentClass.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || f.isSynthetic()) continue;
            Class<?> ft = f.getType();
            if (!configPartClass.isAssignableFrom(ft) || ft.isInterface() || Modifier.isAbstract(ft.getModifiers())) {
                continue;
            }
            f.setAccessible(true);
            Object child = f.get(parent);
            if (child == null) {
                try {
                    Constructor<?> innerCtor = ft.getDeclaredConstructor(parentClass);
                    innerCtor.setAccessible(true);
                    child = innerCtor.newInstance(parent);
                } catch (ReflectiveOperationException e1) {
                    try {
                        Constructor<?> noArgCtor = ft.getDeclaredConstructor();
                        noArgCtor.setAccessible(true);
                        child = noArgCtor.newInstance();
                    } catch (ReflectiveOperationException e2) {
                        child = UNSAFE.allocateInstance(ft);
                    }
                }
                f.set(parent, child);
            }
            if (child != null) {
                populateConfigurationParts(child, visited);
            }
        }
    }

    private static void installBukkitStubs() throws Exception {
        GlobalConfiguration gc = new GlobalConfiguration();
        populateConfigurationParts(gc);
        Field gcInstance = findField(GlobalConfiguration.class, "instance");
        gcInstance.set(null, gc);

        EVENT_BUS = new RecordingEventBus();
        Logger logger = Logger.getLogger("RedstoneBenchHarness");

        final Server[] serverRef = new Server[1];
        PluginManager pmProxy = (PluginManager) Proxy.newProxyInstance(
            PluginManager.class.getClassLoader(),
            new Class<?>[]{PluginManager.class},
            (proxy, method, args) -> {
                if (method.getName().equals("callEvent") && args != null && args.length == 1) {
                    EVENT_BUS.dispatch((Event) args[0]);
                    return null;
                }
                return defaultPrimitive(method.getReturnType());
            }
        );

        Server serverProxy = (Server) Proxy.newProxyInstance(
            Server.class.getClassLoader(),
            new Class<?>[]{Server.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getPluginManager" -> pmProxy;
                case "getLogger" -> logger;
                case "isPrimaryThread" -> true;
                case "getName", "getVersion", "getBukkitVersion" -> "UlyxSpigot-Bench";
                default -> defaultPrimitive(method.getReturnType());
            }
        );
        serverRef[0] = serverProxy;

        SimplePluginManager spm = (SimplePluginManager) UNSAFE.allocateInstance(SimplePluginManager.class);
        spm.paperPluginManager = pmProxy;

        CraftServer craftServer = (CraftServer) UNSAFE.allocateInstance(CraftServer.class);
        setIfPresent(CraftServer.class, craftServer, "pluginManager", spm);
        setIfPresent(CraftServer.class, craftServer, "logger", logger);
        setIfPresent(CraftServer.class, craftServer, "serverName", "UlyxSpigot");
        setIfPresent(CraftServer.class, craftServer, "warningState", org.bukkit.Warning.WarningState.DEFAULT);
        EVENT_BUS.craftServer = craftServer;

        Field bukkitServer = findField(Bukkit.class, "server");
        bukkitServer.set(null, craftServer);

        DUMMY_PLUGIN = (Plugin) Proxy.newProxyInstance(
            Plugin.class.getClassLoader(),
            new Class<?>[]{Plugin.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "isEnabled" -> true;
                case "getName" -> "RedstoneProbe";
                case "getLogger" -> logger;
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                default -> defaultPrimitive(method.getReturnType());
            }
        );
    }

    private static RegisteredListener registerListener(HandlerList handlers, java.util.function.Consumer<Event> consumer) {
        Listener dummyListener = new Listener() {};
        RegisteredListener rl = new RegisteredListener(
            dummyListener,
            (listener, event) -> consumer.accept(event),
            EventPriority.NORMAL,
            DUMMY_PLUGIN,
            false
        );
        handlers.register(rl);
        return rl;
    }

    private static void resetShippedConfig() throws Exception {
        CONFIG_FILE.getParentFile().mkdirs();
        try (InputStream in = Objects.requireNonNull(
            UlyxConfig.class.getResourceAsStream("/configurations/ulyxspigot.yml"), "Missing bundled ulyxspigot.yml")) {
            Files.write(CONFIG_FILE.toPath(), in.readAllBytes());
        }
        UlyxConfig.reload();
    }

    private static YamlConfiguration loadConfigYaml() {
        return YamlConfiguration.loadConfiguration(CONFIG_FILE);
    }

    private static void applyConfig(YamlConfiguration yaml) throws Exception {
        yaml.save(CONFIG_FILE);
        UlyxConfig.reload();
    }

    private static int countItem(net.minecraft.world.Container container, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack s = container.getItem(i);
            if (!s.isEmpty() && s.is(item)) {
                total += s.getCount();
            }
        }
        return total;
    }

    private static void recordCheck(String id, String summary) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("status", "PASS");
        m.put("summary", summary);
        CHECK_RESULTS.add(m);
        System.out.println("[PASS] " + id + " -> " + summary);
    }

    private static void recordAnomaly(String code, String sourceLocation, String finding, Map<String, Object> evidence) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("source", sourceLocation);
        m.put("finding", finding);
        m.put("evidence", evidence);
        ANOMALIES_PROVEN.add(m);
        System.out.println("[ANOMALY-PROVEN] " + code + " (" + sourceLocation + ") -> " + finding);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static double percentile(List<Double> values, double p) {
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        if (sorted.isEmpty()) return 0.0;
        double idx = p * (sorted.size() - 1);
        int lo = (int) Math.floor(idx);
        int hi = (int) Math.ceil(idx);
        if (lo == hi) return sorted.get(lo);
        return sorted.get(lo) + (sorted.get(hi) - sorted.get(lo)) * (idx - lo);
    }

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }

    private static Unsafe lookupUnsafe() {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (Unsafe) f.get(null);
        } catch (ReflectiveOperationException ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static Field findField(Class<?> owner, String name) {
        for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    private static void setIfPresent(Class<?> owner, Object target, String fieldName, Object value) throws IllegalAccessException {
        Field f = findField(owner, fieldName);
        if (f != null && (value == null || f.getType().isPrimitive() || f.getType().isInstance(value))) {
            f.set(target, value);
        }
    }

    private static Object defaultPrimitive(Class<?> returnType) {
        if (returnType == boolean.class) return false;
        if (returnType == byte.class) return (byte) 0;
        if (returnType == short.class) return (short) 0;
        if (returnType == int.class) return 0;
        if (returnType == long.class) return 0L;
        if (returnType == float.class) return 0.0F;
        if (returnType == double.class) return 0.0D;
        if (returnType == char.class) return '\0';
        return null;
    }

    @SuppressWarnings("unchecked")
    private static String toJson(Object val, int indent) {
        String pad = "  ".repeat(indent);
        String nextPad = "  ".repeat(indent + 1);
        if (val == null) return "null";
        if (val instanceof Boolean || val instanceof Number) return String.valueOf(val);
        if (val instanceof String s) {
            return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\"";
        }
        if (val instanceof Map<?, ?> map) {
            if (map.isEmpty()) return "{}";
            StringBuilder sb = new StringBuilder("{\n");
            Iterator<? extends Map.Entry<?, ?>> it = map.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<?, ?> e = it.next();
                sb.append(nextPad).append(toJson(String.valueOf(e.getKey()), indent + 1))
                    .append(": ").append(toJson(e.getValue(), indent + 1));
                if (it.hasNext()) sb.append(",");
                sb.append("\n");
            }
            sb.append(pad).append("}");
            return sb.toString();
        }
        if (val instanceof Iterable<?> list) {
            Iterator<?> it = list.iterator();
            if (!it.hasNext()) return "[]";
            StringBuilder sb = new StringBuilder("[\n");
            while (it.hasNext()) {
                sb.append(nextPad).append(toJson(it.next(), indent + 1));
                if (it.hasNext()) sb.append(",");
                sb.append("\n");
            }
            sb.append(pad).append("]");
            return sb.toString();
        }
        return toJson(String.valueOf(val), indent);
    }
}
