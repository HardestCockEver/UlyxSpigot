package io.papermc.paper.antixray;

import ca.spottedleaf.concurrentutil.map.ConcurrentLong2ReferenceChainedHashTable;
import com.mojang.serialization.Lifecycle;
import com.sun.management.ThreadMXBean;
import io.papermc.paper.configuration.WorldConfiguration;
import io.papermc.paper.configuration.type.EngineMode;
import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.levelgen.Heightmap;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.World.Environment;
import org.bukkit.craftbukkit.CraftWorld;
import sun.misc.Unsafe;

/**
 * Interleaved ABBA microbenchmark comparing unmodified Paper 1.21.11 Anti-Xray (loaded from
 * {@code work/latest.jar} in an isolated {@link URLClassLoader}) against the optimized engine.
 *
 * Measures both {@code ns/chunk} (or {@code ns/op}) and per-thread heap allocations via
 * {@link ThreadMXBean#getThreadAllocatedBytes(long)} across all 3 EngineModes, low/high ore
 * density, all-air sections, solid sections with no hidden blocks, and lavaObscures off/on.
 */
public final class AntiXrayBench {

    private static final long FIXED_WORLD_SEED = 0x5EED_A710_2026L;
    private static final int BATCH_CHUNKS = 48;
    private static final int BATCH_UPDATES = 2048;
    private static final int WARMUP_QUARTETS = 8;
    private static final int MEASURED_QUARTETS = 15;

    private static final Unsafe UNSAFE;
    private static final long TLR_SEED_OFFSET;
    private static final ThreadMXBean THREAD_MX = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    private static RegistryAccess.Frozen REGISTRIES;
    private static Holder<Biome> PLAINS_HOLDER;
    private static Strategy<Holder<Biome>> BIOME_STRATEGY;
    private static Strategy<BlockState> BLOCK_STRATEGY;
    private static Constructor<?> PALETTED_PRESET_CTOR;
    private static boolean PALETTED_CTOR_DEFAULT_FIRST;

    public static volatile int blackhole;

    static {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            UNSAFE = (Unsafe) f.get(null);
            ThreadLocalRandom.current().nextInt();
            TLR_SEED_OFFSET = UNSAFE.objectFieldOffset(Thread.class.getDeclaredField("threadLocalRandomSeed"));
            if (THREAD_MX.isThreadAllocatedMemorySupported() && !THREAD_MX.isThreadAllocatedMemoryEnabled()) {
                THREAD_MX.setThreadAllocatedMemoryEnabled(true);
            }
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private enum Profile {
        LOW_ORE,
        HIGH_ORE,
        ALL_AIR,
        SOLID_NO_ORES,
        LAVA_POCKETS
    }

    private record BenchRow(
        String category,
        String name,
        EngineMode mode,
        String profile,
        boolean lavaObscures,
        double paperMedianNs,
        double optMedianNs,
        double paperMeanNs,
        double optMeanNs,
        double speedup,
        long paperBytesPerOp,
        long optBytesPerOp
    ) {}

    public static void main(String[] args) throws Exception {
        Path jsonOut = null;
        for (int i = 0; i < args.length - 1; i++) {
            if ("--json".equals(args[i])) {
                jsonOut = Path.of(args[i + 1]);
            }
        }

        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        initStubs();

        Path baselineJar = locateBaselineJar();
        List<BenchRow> rows = new ArrayList<>();

        try (URLClassLoader baselineLoader = createBaselineLoader(baselineJar)) {
            Class<?> paperCtrlClass = baselineLoader.loadClass("io.papermc.paper.antixray.ChunkPacketBlockControllerAntiXray");
            Constructor<?> paperCtor = paperCtrlClass.getConstructor(Level.class, Executor.class);

            // Define modifyBlocks scenarios covering all 3 EngineModes, low/high ore, all-air, solid-no-ores, lavaObscures=false/true
            record ChunkScenario(String name, EngineMode mode, Profile profile, boolean lavaObscures) {}
            List<ChunkScenario> scenarios = List.of(
                new ChunkScenario("hide_low_ore", EngineMode.HIDE, Profile.LOW_ORE, false),
                new ChunkScenario("hide_high_ore", EngineMode.HIDE, Profile.HIGH_ORE, false),
                new ChunkScenario("hide_all_air", EngineMode.HIDE, Profile.ALL_AIR, false),
                new ChunkScenario("hide_solid_no_ores", EngineMode.HIDE, Profile.SOLID_NO_ORES, false),
                new ChunkScenario("hide_lava_off", EngineMode.HIDE, Profile.LAVA_POCKETS, false),
                new ChunkScenario("hide_lava_on", EngineMode.HIDE, Profile.LAVA_POCKETS, true),

                new ChunkScenario("obfuscate_low_ore", EngineMode.OBFUSCATE, Profile.LOW_ORE, false),
                new ChunkScenario("obfuscate_high_ore", EngineMode.OBFUSCATE, Profile.HIGH_ORE, false),
                new ChunkScenario("obfuscate_all_air", EngineMode.OBFUSCATE, Profile.ALL_AIR, false),
                new ChunkScenario("obfuscate_solid_no_ores", EngineMode.OBFUSCATE, Profile.SOLID_NO_ORES, false),
                new ChunkScenario("obfuscate_lava_off", EngineMode.OBFUSCATE, Profile.LAVA_POCKETS, false),
                new ChunkScenario("obfuscate_lava_on", EngineMode.OBFUSCATE, Profile.LAVA_POCKETS, true),

                new ChunkScenario("obf_layer_low_ore", EngineMode.OBFUSCATE_LAYER, Profile.LOW_ORE, false),
                new ChunkScenario("obf_layer_high_ore", EngineMode.OBFUSCATE_LAYER, Profile.HIGH_ORE, false),
                new ChunkScenario("obf_layer_all_air", EngineMode.OBFUSCATE_LAYER, Profile.ALL_AIR, false),
                new ChunkScenario("obf_layer_solid_no_ores", EngineMode.OBFUSCATE_LAYER, Profile.SOLID_NO_ORES, false),
                new ChunkScenario("obf_layer_lava_off", EngineMode.OBFUSCATE_LAYER, Profile.LAVA_POCKETS, false),
                new ChunkScenario("obf_layer_lava_on", EngineMode.OBFUSCATE_LAYER, Profile.LAVA_POCKETS, true)
            );

            for (ChunkScenario sc : scenarios) {
                rows.add(runChunkScenarioABBA(paperCtor, sc.name(), sc.mode(), sc.profile(), sc.lavaObscures()));
            }

            // Benchmark updateNearbyBlocks (mining stone without adjacent ore vs mining stone adjacent to ore Cluster)
            rows.add(runUpdateScenarioABBA(paperCtor, "update_r2_stone_no_ore", EngineMode.HIDE, 2, false));
            rows.add(runUpdateScenarioABBA(paperCtor, "update_r2_adjacent_ores", EngineMode.HIDE, 2, true));
            rows.add(runUpdateScenarioABBA(paperCtor, "update_r2_obfuscate_mode", EngineMode.OBFUSCATE, 2, false));
            rows.add(runUpdateScenarioABBA(paperCtor, "update_r1_adjacent_ores", EngineMode.HIDE, 1, true));
        }

        printMarkdownTable(rows);
        if (jsonOut != null) {
            if (jsonOut.getParent() != null) {
                Files.createDirectories(jsonOut.getParent());
            }
            Files.writeString(jsonOut, toJson(rows), StandardCharsets.UTF_8);
            System.out.println("Wrote benchmark JSON to " + jsonOut.toAbsolutePath());
        }
    }

    @SuppressWarnings("unchecked")
    private static BenchRow runChunkScenarioABBA(
        Constructor<?> paperCtor,
        String name,
        EngineMode mode,
        Profile profile,
        boolean lavaObscures
    ) throws Exception {
        BenchWorld paperWorld = new BenchWorld(mode, 64, 2, lavaObscures);
        BenchWorld optWorld = new BenchWorld(mode, 64, 2, lavaObscures);
        ChunkPacketBlockController paperCtrl = (ChunkPacketBlockController) paperCtor.newInstance(paperWorld.level, (Executor) Runnable::run);
        ChunkPacketBlockControllerAntiXray optCtrl = new ChunkPacketBlockControllerAntiXray(optWorld.level, Runnable::run);
        paperWorld.setController(paperCtrl);
        optWorld.setController(optCtrl);

        long scenarioSeed = FIXED_WORLD_SEED ^ ((long) mode.getId() * 0x9E3779B97F4A7C15L) ^ profile.ordinal();
        populateRealisticWorld(paperWorld, optWorld, profile, scenarioSeed);

        LevelChunk paperCenter = paperWorld.getChunk(0, 0);
        LevelChunk optCenter = optWorld.getChunk(0, 0);

        // Pre-build BATCH_CHUNKS independent ChunkPacketInfo rings + clean serialized template buffer
        // so the timed window measures 100% pure controller.modifyBlocks(packet, info) with zero harness noise!
        ClientboundLevelChunkWithLightPacket[] paperPkts = new ClientboundLevelChunkWithLightPacket[BATCH_CHUNKS];
        ClientboundLevelChunkWithLightPacket[] optPkts = new ClientboundLevelChunkWithLightPacket[BATCH_CHUNKS];
        ChunkPacketInfo<BlockState>[] paperInfos = new ChunkPacketInfo[BATCH_CHUNKS];
        ChunkPacketInfoAntiXray[] optInfos = new ChunkPacketInfoAntiXray[BATCH_CHUNKS];
        byte[][] paperWorkBufs = new byte[BATCH_CHUNKS][];
        byte[][] optWorkBufs = new byte[BATCH_CHUNKS][];

        byte[] cleanTemplate = null;
        for (int i = 0; i < BATCH_CHUNKS; i++) {
            paperPkts[i] = (ClientboundLevelChunkWithLightPacket) UNSAFE.allocateInstance(ClientboundLevelChunkWithLightPacket.class);
            optPkts[i] = (ClientboundLevelChunkWithLightPacket) UNSAFE.allocateInstance(ClientboundLevelChunkWithLightPacket.class);
            paperInfos[i] = paperCtrl.getChunkPacketInfo(paperPkts[i], paperCenter);
            optInfos[i] = optCtrl.getChunkPacketInfo(optPkts[i], optCenter);
            new ClientboundLevelChunkPacketData(paperCenter, paperInfos[i]);
            new ClientboundLevelChunkPacketData(optCenter, optInfos[i]);
            if (cleanTemplate == null) {
                cleanTemplate = paperInfos[i].getBuffer().clone();
                if (!Arrays.equals(cleanTemplate, optInfos[i].getBuffer())) {
                    throw new AssertionError("Initial serialized chunk mismatch in " + name);
                }
            }
            paperWorkBufs[i] = cleanTemplate.clone();
            optWorkBufs[i] = cleanTemplate.clone();
            paperInfos[i].setBuffer(paperWorkBufs[i]);
            optInfos[i].setBuffer(optWorkBufs[i]);
        }

        // Equivalence sanity check before timing
        System.arraycopy(cleanTemplate, 0, paperWorkBufs[0], 0, cleanTemplate.length);
        System.arraycopy(cleanTemplate, 0, optWorkBufs[0], 0, cleanTemplate.length);
        UNSAFE.putLong(Thread.currentThread(), TLR_SEED_OFFSET, 0xCAFE_1234_5678L);
        paperCtrl.modifyBlocks(paperPkts[0], paperInfos[0]);
        UNSAFE.putLong(Thread.currentThread(), TLR_SEED_OFFSET, 0xCAFE_1234_5678L);
        optCtrl.modifyBlocks(optPkts[0], optInfos[0]);
        if (!Arrays.equals(paperWorkBufs[0], optWorkBufs[0])) {
            throw new AssertionError("Equivalence sanity check failed before benchmark for " + name);
        }

        final long tid = Thread.currentThread().threadId();
        final int samplesCount = MEASURED_QUARTETS * 2;
        double[] paperSamplesNs = new double[samplesCount];
        double[] optSamplesNs = new double[samplesCount];
        long[] paperSamplesAlloc = new long[samplesCount];
        long[] optSamplesAlloc = new long[samplesCount];
        int sampleIdx = 0;

        for (int q = -WARMUP_QUARTETS; q < MEASURED_QUARTETS; q++) {
            // Genuine A-B-B-A interleaved quartet
            long rngSeed = 0x1000_0000_0000L + (q + WARMUP_QUARTETS) * 977L;

            // Leg 1: A (Paper)
            resetBuffers(cleanTemplate, paperWorkBufs);
            UNSAFE.putLong(Thread.currentThread(), TLR_SEED_OFFSET, rngSeed);
            long a0Mem0 = THREAD_MX.getThreadAllocatedBytes(tid);
            long a0T0 = System.nanoTime();
            for (int i = 0; i < BATCH_CHUNKS; i++) {
                paperCtrl.modifyBlocks(paperPkts[i], paperInfos[i]);
            }
            long a0Dt = System.nanoTime() - a0T0;
            long a0Da = THREAD_MX.getThreadAllocatedBytes(tid) - a0Mem0;
            blackhole ^= paperWorkBufs[BATCH_CHUNKS - 1][0];

            // Leg 2: B (Optimized)
            resetBuffers(cleanTemplate, optWorkBufs);
            UNSAFE.putLong(Thread.currentThread(), TLR_SEED_OFFSET, rngSeed);
            long b0Mem0 = THREAD_MX.getThreadAllocatedBytes(tid);
            long b0T0 = System.nanoTime();
            for (int i = 0; i < BATCH_CHUNKS; i++) {
                optCtrl.modifyBlocks(optPkts[i], optInfos[i]);
            }
            long b0Dt = System.nanoTime() - b0T0;
            long b0Da = THREAD_MX.getThreadAllocatedBytes(tid) - b0Mem0;
            blackhole ^= optWorkBufs[BATCH_CHUNKS - 1][0];

            // Leg 3: B (Optimized)
            long rngSeed2 = rngSeed + 31L;
            resetBuffers(cleanTemplate, optWorkBufs);
            UNSAFE.putLong(Thread.currentThread(), TLR_SEED_OFFSET, rngSeed2);
            long b1Mem0 = THREAD_MX.getThreadAllocatedBytes(tid);
            long b1T0 = System.nanoTime();
            for (int i = 0; i < BATCH_CHUNKS; i++) {
                optCtrl.modifyBlocks(optPkts[i], optInfos[i]);
            }
            long b1Dt = System.nanoTime() - b1T0;
            long b1Da = THREAD_MX.getThreadAllocatedBytes(tid) - b1Mem0;
            blackhole ^= optWorkBufs[0][0];

            // Leg 4: A (Paper)
            resetBuffers(cleanTemplate, paperWorkBufs);
            UNSAFE.putLong(Thread.currentThread(), TLR_SEED_OFFSET, rngSeed2);
            long a1Mem0 = THREAD_MX.getThreadAllocatedBytes(tid);
            long a1T0 = System.nanoTime();
            for (int i = 0; i < BATCH_CHUNKS; i++) {
                paperCtrl.modifyBlocks(paperPkts[i], paperInfos[i]);
            }
            long a1Dt = System.nanoTime() - a1T0;
            long a1Da = THREAD_MX.getThreadAllocatedBytes(tid) - a1Mem0;
            blackhole ^= paperWorkBufs[0][0];

            if (q >= 0) {
                paperSamplesNs[sampleIdx] = a0Dt / (double) BATCH_CHUNKS;
                optSamplesNs[sampleIdx] = b0Dt / (double) BATCH_CHUNKS;
                paperSamplesAlloc[sampleIdx] = a0Da / BATCH_CHUNKS;
                optSamplesAlloc[sampleIdx] = b0Da / BATCH_CHUNKS;
                sampleIdx++;

                paperSamplesNs[sampleIdx] = a1Dt / (double) BATCH_CHUNKS;
                optSamplesNs[sampleIdx] = b1Dt / (double) BATCH_CHUNKS;
                paperSamplesAlloc[sampleIdx] = a1Da / BATCH_CHUNKS;
                optSamplesAlloc[sampleIdx] = b1Da / BATCH_CHUNKS;
                sampleIdx++;
            }
        }

        return summarize("modifyBlocks", name, mode, profile.name(), lavaObscures,
            paperSamplesNs, optSamplesNs, paperSamplesAlloc, optSamplesAlloc);
    }

    private static BenchRow runUpdateScenarioABBA(
        Constructor<?> paperCtor,
        String name,
        EngineMode mode,
        int updateRadius,
        boolean withAdjacentOres
    ) throws Exception {
        BenchWorld paperWorld = new BenchWorld(mode, 64, updateRadius, false);
        BenchWorld optWorld = new BenchWorld(mode, 64, updateRadius, false);
        ChunkPacketBlockController paperCtrl = (ChunkPacketBlockController) paperCtor.newInstance(paperWorld.level, (Executor) Runnable::run);
        ChunkPacketBlockControllerAntiXray optCtrl = new ChunkPacketBlockControllerAntiXray(optWorld.level, Runnable::run);
        paperWorld.setController(paperCtrl);
        optWorld.setController(optCtrl);

        populateRealisticWorld(paperWorld, optWorld, withAdjacentOres ? Profile.HIGH_ORE : Profile.SOLID_NO_ORES, FIXED_WORLD_SEED ^ 0x4455L);
        paperWorld.chunkCache.recordList = false;
        optWorld.chunkCache.recordList = false;

        BlockPos[] positions = new BlockPos[BATCH_UPDATES];
        Random posRng = new Random(FIXED_WORLD_SEED ^ 0x9911L);
        for (int i = 0; i < BATCH_UPDATES; i++) {
            positions[i] = new BlockPos(posRng.nextInt(16), -48 + posRng.nextInt(96), posRng.nextInt(16));
        }
        BlockState oldStone = Blocks.STONE.defaultBlockState();
        BlockState newAir = Blocks.AIR.defaultBlockState();

        final long tid = Thread.currentThread().threadId();
        final int samplesCount = MEASURED_QUARTETS * 2;
        double[] paperSamplesNs = new double[samplesCount];
        double[] optSamplesNs = new double[samplesCount];
        long[] paperSamplesAlloc = new long[samplesCount];
        long[] optSamplesAlloc = new long[samplesCount];
        int sampleIdx = 0;

        for (int q = -WARMUP_QUARTETS; q < MEASURED_QUARTETS; q++) {
            // A
            long a0Mem0 = THREAD_MX.getThreadAllocatedBytes(tid);
            long a0T0 = System.nanoTime();
            for (int i = 0; i < BATCH_UPDATES; i++) {
                paperCtrl.onBlockChange(paperWorld.level, positions[i], newAir, oldStone, 3, 512);
            }
            long a0Dt = System.nanoTime() - a0T0;
            long a0Da = THREAD_MX.getThreadAllocatedBytes(tid) - a0Mem0;

            // B
            long b0Mem0 = THREAD_MX.getThreadAllocatedBytes(tid);
            long b0T0 = System.nanoTime();
            for (int i = 0; i < BATCH_UPDATES; i++) {
                optCtrl.onBlockChange(optWorld.level, positions[i], newAir, oldStone, 3, 512);
            }
            long b0Dt = System.nanoTime() - b0T0;
            long b0Da = THREAD_MX.getThreadAllocatedBytes(tid) - b0Mem0;

            // B
            long b1Mem0 = THREAD_MX.getThreadAllocatedBytes(tid);
            long b1T0 = System.nanoTime();
            for (int i = 0; i < BATCH_UPDATES; i++) {
                optCtrl.onBlockChange(optWorld.level, positions[i], newAir, oldStone, 3, 512);
            }
            long b1Dt = System.nanoTime() - b1T0;
            long b1Da = THREAD_MX.getThreadAllocatedBytes(tid) - b1Mem0;

            // A
            long a1Mem0 = THREAD_MX.getThreadAllocatedBytes(tid);
            long a1T0 = System.nanoTime();
            for (int i = 0; i < BATCH_UPDATES; i++) {
                paperCtrl.onBlockChange(paperWorld.level, positions[i], newAir, oldStone, 3, 512);
            }
            long a1Dt = System.nanoTime() - a1T0;
            long a1Da = THREAD_MX.getThreadAllocatedBytes(tid) - a1Mem0;

            if (paperWorld.chunkCache.changeCount != optWorld.chunkCache.changeCount) {
                throw new AssertionError("blockChanged count diverged in " + name);
            }
            blackhole ^= (int) optWorld.chunkCache.changeCount;

            if (q >= 0) {
                paperSamplesNs[sampleIdx] = a0Dt / (double) BATCH_UPDATES;
                optSamplesNs[sampleIdx] = b0Dt / (double) BATCH_UPDATES;
                paperSamplesAlloc[sampleIdx] = a0Da / BATCH_UPDATES;
                optSamplesAlloc[sampleIdx] = b0Da / BATCH_UPDATES;
                sampleIdx++;

                paperSamplesNs[sampleIdx] = a1Dt / (double) BATCH_UPDATES;
                optSamplesNs[sampleIdx] = b1Dt / (double) BATCH_UPDATES;
                paperSamplesAlloc[sampleIdx] = a1Da / BATCH_UPDATES;
                optSamplesAlloc[sampleIdx] = b1Da / BATCH_UPDATES;
                sampleIdx++;
            }
        }

        return summarize("updateNearbyBlocks", name, mode, "radius=" + updateRadius + (withAdjacentOres ? ",ores" : ",stone"), false,
            paperSamplesNs, optSamplesNs, paperSamplesAlloc, optSamplesAlloc);
    }

    private static BenchRow summarize(
        String category,
        String name,
        EngineMode mode,
        String profile,
        boolean lavaObscures,
        double[] paperNs,
        double[] optNs,
        long[] paperAlloc,
        long[] optAlloc
    ) {
        double pMed = median(paperNs);
        double oMed = median(optNs);
        double pMean = mean(paperNs);
        double oMean = mean(optNs);
        long pBytes = medianLong(paperAlloc);
        long oBytes = medianLong(optAlloc);
        double speedup = oMed > 0.0 ? (pMed / oMed) : 1.0;
        return new BenchRow(category, name, mode, profile, lavaObscures, pMed, oMed, pMean, oMean, speedup, pBytes, oBytes);
    }

    private static double median(double[] arr) {
        double[] copy = arr.clone();
        Arrays.sort(copy);
        int mid = copy.length / 2;
        return (copy.length & 1) == 0 ? 0.5 * (copy[mid - 1] + copy[mid]) : copy[mid];
    }

    private static double mean(double[] arr) {
        double sum = 0.0;
        for (double v : arr) {
            sum += v;
        }
        return sum / arr.length;
    }

    private static long medianLong(long[] arr) {
        long[] copy = arr.clone();
        Arrays.sort(copy);
        return copy[copy.length / 2];
    }

    private static void resetBuffers(byte[] template, byte[][] bufs) {
        int len = template.length;
        for (byte[] buf : bufs) {
            System.arraycopy(template, 0, buf, 0, len);
        }
    }

    private static void populateRealisticWorld(BenchWorld paperWorld, BenchWorld optWorld, Profile profile, long seed) throws Exception {
        Random rng = new Random(seed);
        int[][] coords = {{0, 0}, {-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int[] c : coords) {
            paperWorld.createAndRegisterChunk(c[0], c[1]);
            optWorld.createAndRegisterChunk(c[0], c[1]);
        }

        if (profile == Profile.ALL_AIR) {
            return;
        }

        BlockState[] nonOreVariants = {
            Blocks.STONE.defaultBlockState(),
            Blocks.ANDESITE.defaultBlockState(),
            Blocks.GRANITE.defaultBlockState(),
            Blocks.DIORITE.defaultBlockState(),
            Blocks.TUFF.defaultBlockState(),
            Blocks.GRAVEL.defaultBlockState(),
            Blocks.DIRT.defaultBlockState()
        };
        BlockState[] oreVariants = {
            Blocks.COAL_ORE.defaultBlockState(),
            Blocks.IRON_ORE.defaultBlockState(),
            Blocks.COPPER_ORE.defaultBlockState(),
            Blocks.GOLD_ORE.defaultBlockState(),
            Blocks.REDSTONE_ORE.defaultBlockState(),
            Blocks.LAPIS_ORE.defaultBlockState(),
            Blocks.DIAMOND_ORE.defaultBlockState(),
            Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(),
            Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState(),
            Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState()
        };

        for (int[] c : coords) {
            LevelChunk pc = paperWorld.getChunk(c[0], c[1]);
            LevelChunk oc = optWorld.getChunk(c[0], c[1]);
            // Populate underground sections Y = -64..63 (sections 0..7 in Overworld)
            for (int sec = 0; sec < 8; sec++) {
                boolean deep = (sec + pc.getMinSectionY()) < 0;
                BlockState primary = deep ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                LevelChunkSection ps = pc.getSections()[sec];
                LevelChunkSection os = oc.getSections()[sec];

                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            BlockState st;
                            if (sec == 0 && y == 0) {
                                st = Blocks.BEDROCK.defaultBlockState();
                            } else if (profile == Profile.SOLID_NO_ORES) {
                                int r = rng.nextInt(16);
                                st = r < 4 ? nonOreVariants[r % nonOreVariants.length] : primary;
                            } else if (profile == Profile.LOW_ORE) {
                                int r = rng.nextInt(1000);
                                if (r < 45) {
                                    st = Blocks.AIR.defaultBlockState(); // realistic cave pockets (~4.5%)
                                } else if (r < 55) {
                                    st = oreVariants[rng.nextInt(oreVariants.length)]; // ~1.0% ores
                                } else if (r < 140) {
                                    st = nonOreVariants[rng.nextInt(nonOreVariants.length)];
                                } else {
                                    st = primary;
                                }
                            } else if (profile == Profile.HIGH_ORE) {
                                int r = rng.nextInt(1000);
                                if (r < 50) {
                                    st = Blocks.AIR.defaultBlockState();
                                } else if (r < 160) {
                                    st = oreVariants[rng.nextInt(oreVariants.length)]; // ~11% ores
                                } else if (r < 240) {
                                    st = nonOreVariants[rng.nextInt(nonOreVariants.length)];
                                } else {
                                    st = primary;
                                }
                            } else { // LAVA_POCKETS
                                int r = rng.nextInt(1000);
                                if (r < 120) {
                                    st = Blocks.LAVA.defaultBlockState(); // 12% stationary lava pools
                                } else if (r < 145) {
                                    st = Blocks.AIR.defaultBlockState();
                                } else if (r < 195) {
                                    st = oreVariants[rng.nextInt(oreVariants.length)];
                                } else {
                                    st = primary;
                                }
                            }
                            ps.setBlockState(x, y, z, st);
                            os.setBlockState(x, y, z, st);
                        }
                    }
                }
            }
        }
    }

    private static void printMarkdownTable(List<BenchRow> rows) {
        System.out.println();
        System.out.println("=== AntiXrayBench ABBA Results (Paper 1.21.11 Baseline vs UlyxSpigot Optimized) ===");
        System.out.println("| Category | Scenario | Mode | Profile | Lava | Paper median (ns) | Opt median (ns) | Speedup | Paper alloc (B) | Opt alloc (B) |");
        System.out.println("|---|---|---|---|---|---:|---:|---:|---:|---:|");
        for (BenchRow r : rows) {
            System.out.printf(
                Locale.ROOT,
                "| %s | %s | %s | %s | %s | %.1f | %.1f | %.2fx | %d | %d |%n",
                r.category(), r.name(), r.mode().name(), r.profile(), r.lavaObscures(),
                r.paperMedianNs(), r.optMedianNs(), r.speedup(),
                r.paperBytesPerOp(), r.optBytesPerOp()
            );
        }
        System.out.println();
    }

    private static String toJson(List<BenchRow> rows) {
        StringBuilder sb = new StringBuilder(4096);
        sb.append("{\n");
        sb.append("  \"seed\": \"").append(Long.toHexString(FIXED_WORLD_SEED)).append("\",\n");
        sb.append("  \"batch_chunks\": ").append(BATCH_CHUNKS).append(",\n");
        sb.append("  \"batch_updates\": ").append(BATCH_UPDATES).append(",\n");
        sb.append("  \"warmup_quartets\": ").append(WARMUP_QUARTETS).append(",\n");
        sb.append("  \"measured_quartets\": ").append(MEASURED_QUARTETS).append(",\n");
        sb.append("  \"java_version\": \"").append(System.getProperty("java.version")).append("\",\n");
        sb.append("  \"rows\": [\n");
        for (int i = 0; i < rows.size(); i++) {
            BenchRow r = rows.get(i);
            sb.append("    {")
                .append("\"category\":\"").append(r.category()).append("\",")
                .append("\"scenario\":\"").append(r.name()).append("\",")
                .append("\"mode\":\"").append(r.mode().name()).append("\",")
                .append("\"profile\":\"").append(r.profile()).append("\",")
                .append("\"lava_obscures\":").append(r.lavaObscures()).append(",")
                .append("\"paper_median_ns\":").append(String.format(Locale.ROOT, "%.2f", r.paperMedianNs())).append(",")
                .append("\"opt_median_ns\":").append(String.format(Locale.ROOT, "%.2f", r.optMedianNs())).append(",")
                .append("\"paper_mean_ns\":").append(String.format(Locale.ROOT, "%.2f", r.paperMeanNs())).append(",")
                .append("\"opt_mean_ns\":").append(String.format(Locale.ROOT, "%.2f", r.optMeanNs())).append(",")
                .append("\"speedup\":").append(String.format(Locale.ROOT, "%.4f", r.speedup())).append(",")
                .append("\"paper_bytes_per_op\":").append(r.paperBytesPerOp()).append(",")
                .append("\"opt_bytes_per_op\":").append(r.optBytesPerOp())
                .append("}").append(i + 1 < rows.size() ? "," : "").append("\n");
        }
        sb.append("  ]\n}\n");
        return sb.toString();
    }

    private static void initStubs() throws Exception {
        MappedRegistry<Biome> biomeRegistry = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
        Biome plains = new Biome.BiomeBuilder()
            .temperature(0.8F)
            .downfall(0.4F)
            .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3F76E4).build())
            .generationSettings(BiomeGenerationSettings.EMPTY)
            .mobSpawnSettings(MobSpawnSettings.EMPTY)
            .build();
        PLAINS_HOLDER = biomeRegistry.register(Biomes.PLAINS, plains, RegistrationInfo.BUILT_IN);
        biomeRegistry.freeze();
        REGISTRIES = new RegistryAccess.ImmutableRegistryAccess(List.of(biomeRegistry, BuiltInRegistries.BLOCK_ENTITY_TYPE)).freeze();

        IdMapper<Holder<Biome>> biomeIds = new IdMapper<>();
        biomeIds.add(PLAINS_HOLDER);
        BIOME_STRATEGY = Strategy.createForBiomes(biomeIds);
        BLOCK_STRATEGY = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);

        for (Constructor<?> ctor : PalettedContainer.class.getDeclaredConstructors()) {
            Class<?>[] params = ctor.getParameterTypes();
            if (params.length == 3 && params[2].isArray()) {
                ctor.setAccessible(true);
                PALETTED_PRESET_CTOR = ctor;
                PALETTED_CTOR_DEFAULT_FIRST = params[1] == Strategy.class;
                break;
            }
        }

        StubServer stubServer = (StubServer) UNSAFE.allocateInstance(StubServer.class);
        field(MinecraftServer.class, "SERVER").set(null, stubServer);

        org.ulyxspigot.ulyxspigot.UlyxConfig.isExperimentalCompactPalettes();

        Thread mainThread = Thread.currentThread();
        java.util.logging.Logger benchLogger = java.util.logging.Logger.getLogger("AntiXrayBench");
        Server bukkitServer = (Server) Proxy.newProxyInstance(
            Server.class.getClassLoader(),
            new Class<?>[]{Server.class},
            (proxy, method, methodArgs) -> switch (method.getName()) {
                case "isPrimaryThread" -> Thread.currentThread() == mainThread;
                case "getLogger" -> benchLogger;
                case "getName", "getVersion", "getBukkitVersion" -> "UlyxSpigot";
                default -> null;
            }
        );
        field(Bukkit.class, "server").set(null, bukkitServer);
    }

    private static URLClassLoader createBaselineLoader(Path baselineJar) throws Exception {
        URL url = baselineJar.toUri().toURL();
        ClassLoader parent = AntiXrayBench.class.getClassLoader();
        return new URLClassLoader(new URL[]{url}, parent) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.startsWith("io.papermc.paper.antixray.")
                    && !name.equals("io.papermc.paper.antixray.ChunkPacketBlockController")
                    && !name.equals("io.papermc.paper.antixray.ChunkPacketInfo")) {
                    synchronized (getClassLoadingLock(name)) {
                        Class<?> c = findLoadedClass(name);
                        if (c == null) {
                            c = findClass(name);
                        }
                        if (resolve) {
                            resolveClass(c);
                        }
                        return c;
                    }
                }
                return super.loadClass(name, resolve);
            }
        };
    }

    private static Path locateBaselineJar() {
        for (String rel : new String[]{"work/1.21.11/latest.jar", "work/latest.jar"}) {
            Path direct = Path.of(rel);
            if (Files.isRegularFile(direct)) {
                return direct.toAbsolutePath();
            }
        }
        for (String entry : System.getProperty("java.class.path", "").split(File.pathSeparator)) {
            if (entry.endsWith("source.jar")) {
                Path candidate = Path.of(entry).toAbsolutePath().getParent().resolve("latest.jar");
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
        }
        throw new IllegalStateException("Could not locate baseline work/latest.jar");
    }

    @SuppressWarnings("unchecked")
    private static PalettedContainer<BlockState> createBlockContainer(BlockState defaultState, BlockState[] presets) throws ReflectiveOperationException {
        if (presets == null) {
            return new PalettedContainer<>(defaultState, BLOCK_STRATEGY);
        }
        return (PalettedContainer<BlockState>) (PALETTED_CTOR_DEFAULT_FIRST
            ? PALETTED_PRESET_CTOR.newInstance(defaultState, BLOCK_STRATEGY, presets)
            : PALETTED_PRESET_CTOR.newInstance(BLOCK_STRATEGY, defaultState, presets));
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static final class StubServer extends DedicatedServer {
        private StubServer() {
            super(null, null, null, null, null, null, null, null, null);
            throw new AssertionError("Allocate via Unsafe");
        }

        @Override
        public RegistryAccess.Frozen registryAccess() {
            return REGISTRIES;
        }
    }

    private static final class BenchChunkCache extends ServerChunkCache {
        final Map<Long, LevelChunk> chunks = new HashMap<>();
        boolean recordList;
        long changeCount;

        private BenchChunkCache() {
            super(null, null, null, null, null, null, 0, 0, false, null, null);
            throw new AssertionError("Allocate via Unsafe");
        }

        @Override
        public LevelChunk getChunkAtIfLoadedImmediately(int x, int z) {
            return this.chunks.get(ChunkPos.asLong(x, z));
        }

        @Override
        public void blockChanged(BlockPos pos) {
            this.changeCount++;
        }
    }

    private static final class BenchWorld {
        final ServerLevel level;
        final BenchChunkCache chunkCache;
        ChunkPacketBlockController controller = ChunkPacketBlockController.NO_OPERATION_INSTANCE;

        BenchWorld(EngineMode mode, int maxBlockHeight, int updateRadius, boolean lavaObscures) throws Exception {
            int minY = -64;
            int height = 384;
            int maxY = 319;
            int minSecY = -4;
            int maxSecY = 19;
            int secCount = 24;

            WorldConfiguration worldCfg = (WorldConfiguration) UNSAFE.allocateInstance(WorldConfiguration.class);
            WorldConfiguration.Anticheat anticheat = (WorldConfiguration.Anticheat) UNSAFE.allocateInstance(WorldConfiguration.Anticheat.class);
            WorldConfiguration.Anticheat.AntiXray ax = (WorldConfiguration.Anticheat.AntiXray) UNSAFE.allocateInstance(WorldConfiguration.Anticheat.AntiXray.class);
            ax.enabled = true;
            ax.engineMode = mode;
            ax.maxBlockHeight = maxBlockHeight;
            ax.updateRadius = updateRadius;
            ax.lavaObscures = lavaObscures;
            ax.usePermission = false;
            ax.hiddenBlocks = List.of(
                Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE, Blocks.RAW_COPPER_BLOCK,
                Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE,
                Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.RAW_IRON_BLOCK,
                Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE,
                Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE,
                Blocks.MOSSY_COBBLESTONE, Blocks.OBSIDIAN, Blocks.CHEST,
                Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE,
                Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE,
                Blocks.CLAY, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE, Blocks.ENDER_CHEST
            );
            ax.replacementBlocks = List.of(Blocks.STONE, Blocks.OAK_PLANKS, Blocks.DEEPSLATE);
            anticheat.antiXray = ax;
            worldCfg.anticheat = anticheat;

            CraftWorld craftWorld = (CraftWorld) UNSAFE.allocateInstance(CraftWorld.class);
            field(CraftWorld.class, "environment").set(craftWorld, Environment.NORMAL);

            this.chunkCache = (BenchChunkCache) UNSAFE.allocateInstance(BenchChunkCache.class);
            field(BenchChunkCache.class, "chunks").set(this.chunkCache, new HashMap<Long, LevelChunk>());

            this.level = (ServerLevel) UNSAFE.allocateInstance(ServerLevel.class);
            field(Level.class, "paperConfig").set(this.level, worldCfg);
            field(Level.class, "world").set(this.level, craftWorld);
            field(Level.class, "registryAccess").set(this.level, REGISTRIES);
            field(Level.class, "palettedContainerFactory").set(this.level, PalettedContainerFactory.create(REGISTRIES));
            field(Level.class, "thread").set(this.level, Thread.currentThread());
            field(Level.class, "chunkData").set(this.level, new ConcurrentLong2ReferenceChainedHashTable<>());
            field(Level.class, "capturedBlockStates").set(this.level, new LinkedHashMap<>());
            field(Level.class, "capturedTileEntities").set(this.level, new LinkedHashMap<>());
            field(Level.class, "minY").setInt(this.level, minY);
            field(Level.class, "height").setInt(this.level, height);
            field(Level.class, "maxY").setInt(this.level, maxY);
            field(Level.class, "minSectionY").setInt(this.level, minSecY);
            field(Level.class, "maxSectionY").setInt(this.level, maxSecY);
            field(Level.class, "sectionsCount").setInt(this.level, secCount);
            field(Level.class, "chunkPacketBlockController").set(this.level, ChunkPacketBlockController.NO_OPERATION_INSTANCE);
            field(ServerLevel.class, "chunkSource").set(this.level, this.chunkCache);
        }

        void setController(ChunkPacketBlockController ctrl) throws ReflectiveOperationException {
            this.controller = ctrl;
            field(Level.class, "chunkPacketBlockController").set(this.level, ctrl);
        }

        LevelChunk createAndRegisterChunk(int cx, int cz) throws ReflectiveOperationException {
            LevelChunk chunk = (LevelChunk) UNSAFE.allocateInstance(LevelChunk.class);
            ChunkPos pos = new ChunkPos(cx, cz);
            field(LevelChunk.class, "level").set(chunk, this.level);
            field(ChunkAccess.class, "chunkPos").set(chunk, pos);
            field(ChunkAccess.class, "levelHeightAccessor").set(chunk, LevelHeightAccessor.create(-64, 384));
            field(ChunkAccess.class, "blockEntities").set(chunk, new LinkedHashMap<>());

            LevelChunkSection[] sections = new LevelChunkSection[24];
            for (int i = 0; i < 24; i++) {
                int sectionY = i - 4;
                BlockState[] presets = this.controller.getPresetBlockStates(this.level, pos, sectionY);
                PalettedContainer<BlockState> states = createBlockContainer(Blocks.AIR.defaultBlockState(), presets);
                PalettedContainer<Holder<Biome>> biomes = new PalettedContainer<>(PLAINS_HOLDER, BIOME_STRATEGY);
                sections[i] = new LevelChunkSection(states, biomes);
            }
            field(ChunkAccess.class, "sections").set(chunk, sections);

            Heightmap hm = new Heightmap(chunk, Heightmap.Types.MOTION_BLOCKING);
            EnumMap<Heightmap.Types, Heightmap> heightmaps = new EnumMap<>(Heightmap.Types.class);
            heightmaps.put(Heightmap.Types.MOTION_BLOCKING, hm);
            field(ChunkAccess.class, "heightmaps").set(chunk, heightmaps);

            this.chunkCache.chunks.put(pos.toLong(), chunk);
            return chunk;
        }

        LevelChunk getChunk(int cx, int cz) {
            return this.chunkCache.chunks.get(ChunkPos.asLong(cx, cz));
        }
    }
}
