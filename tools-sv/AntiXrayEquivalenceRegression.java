package io.papermc.paper.antixray;

import ca.spottedleaf.concurrentutil.map.ConcurrentLong2ReferenceChainedHashTable;
import com.mojang.serialization.Lifecycle;
import io.papermc.paper.configuration.WorldConfiguration;
import io.papermc.paper.configuration.type.EngineMode;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntSupplier;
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
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.GlobalPalette;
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
 * Bit-for-bit equivalence regression comparing the optimized Anti-Xray engine directly against
 * the unmodified Paper 1.21.11 implementation loaded from {@code work/latest.jar}.
 */
public final class AntiXrayEquivalenceRegression {

    private static final Unsafe UNSAFE;
    private static final long TLR_SEED_OFFSET;
    private static RegistryAccess.Frozen REGISTRIES;
    private static Holder<Biome> PLAINS_HOLDER;
    private static Strategy<Holder<Biome>> BIOME_STRATEGY;
    private static Strategy<BlockState> BLOCK_STRATEGY;
    private static Constructor<?> PALETTED_PRESET_CTOR;
    private static boolean PALETTED_CTOR_DEFAULT_FIRST;

    static {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            UNSAFE = (Unsafe) f.get(null);
            ThreadLocalRandom.current().nextInt();
            TLR_SEED_OFFSET = UNSAFE.objectFieldOffset(Thread.class.getDeclaredField("threadLocalRandomSeed"));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        initRuntimeStubs();

        Path baselineJar = locateBaselineJar();
        try (URLClassLoader baselineLoader = createBaselineLoader(baselineJar)) {
            Class<?> paperCtrlClass = baselineLoader.loadClass("io.papermc.paper.antixray.ChunkPacketBlockControllerAntiXray");
            check(paperCtrlClass != ChunkPacketBlockControllerAntiXray.class, "Baseline loader did not isolate Paper controller");
            check(ChunkPacketBlockController.class.isAssignableFrom(paperCtrlClass), "Baseline controller must extend shared ChunkPacketBlockController");
            Constructor<?> paperCtor = paperCtrlClass.getConstructor(Level.class, Executor.class);

            int totalByteComparisons = 0;
            long totalBytesVerified = 0L;

            // 1. Full matrix: 3 EngineModes x 3 Environments x 4 maxBlockHeights x 2 lavaObscures x multiple seeds & section palette layouts
            EngineMode[] modes = {EngineMode.HIDE, EngineMode.OBFUSCATE, EngineMode.OBFUSCATE_LAYER};
            Environment[] envs = {Environment.NORMAL, Environment.NETHER, Environment.THE_END};
            int[] maxHeights = {-32, 0, 64, 320};
            boolean[] lavaFlags = {false, true};
            long[] rngSeeds = {0x1234_5678_9ABC_DEF0L, 0xCAFE_BABE_DEAD_BEEFL, -7046029254386353131L};

            for (EngineMode mode : modes) {
                for (Environment env : envs) {
                    for (int maxHeight : maxHeights) {
                        for (boolean lavaObscures : lavaFlags) {
                            List<Block> hidden = hiddenBlocksFor(env, mode);
                            List<Block> replacements = replacementBlocksFor(env);
                            TestWorld paperWorld = new TestWorld(env, mode, maxHeight, 2, lavaObscures, hidden, replacements);
                            TestWorld optWorld = new TestWorld(env, mode, maxHeight, 2, lavaObscures, hidden, replacements);

                            ChunkPacketBlockController paperCtrl = (ChunkPacketBlockController) paperCtor.newInstance(paperWorld.level, (Executor) Runnable::run);
                            ChunkPacketBlockControllerAntiXray optCtrl = new ChunkPacketBlockControllerAntiXray(optWorld.level, Runnable::run);
                            paperWorld.setController(paperCtrl);
                            optWorld.setController(optCtrl);

                            // Populate center chunk (0, 0) + 3 loaded neighbors (-1, 0), (1, 0), (0, -1) and 1 unloaded neighbor (0, 1)
                            long layoutSeed = (((long) mode.ordinal() * 31 + env.ordinal()) * 31 + maxHeight) * 31 + (lavaObscures ? 1 : 0);
                            populateDiverseCluster(paperWorld, optWorld, layoutSeed);

                            for (long rngSeed : rngSeeds) {
                                totalBytesVerified += verifyChunkBitIdentical(
                                    paperWorld, optWorld, paperCtrl, optCtrl, rngSeed,
                                    mode + "/" + env + "/maxH=" + maxHeight + "/lava=" + lavaObscures + "/seed=" + Long.toHexString(rngSeed)
                                );
                                totalByteComparisons++;
                            }
                        }
                    }
                }
            }

            // 2. Special palette bit-widths (0-bit single-value, 4-bit, 5-bit, 6-bit, 7-bit, 8-bit, 15-bit GlobalPalette),
            //    weighted duplicate hiddenBlocks, single-block OBFUSCATE/OBFUSCATE_LAYER, negative non-aligned maxBlockHeight (-64, -15)
            totalBytesVerified += verifyAllPaletteBitWidthsAndEdgeConfigs(paperCtor);
            totalByteComparisons += 18;

            // 3. Custom deterministic IntSupplier call-count & call-order verification
            verifyDeterministicIntSupplierOrder(paperCtor);

            // 4. updateNearbyBlocks exact coordinate set & invocation order across updateRadius = 0, 1, 2, 3 and chunk borders
            int updateCases = verifyUpdateNearbyBlocksEquivalence(paperCtor);

            new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
                .println("PASS: AntiXrayEquivalenceRegression verified " + totalByteComparisons
                + " chunk matrix runs (" + totalBytesVerified + " packet bytes bit-for-bit identical) and "
                + updateCases + " updateNearbyBlocks coordinate scenarios");
        }
    }

    private static long verifyChunkBitIdentical(
        TestWorld paperWorld,
        TestWorld optWorld,
        ChunkPacketBlockController paperCtrl,
        ChunkPacketBlockControllerAntiXray optCtrl,
        long tlrSeed,
        String context
    ) throws Exception {
        LevelChunk paperCenter = paperWorld.getChunk(0, 0);
        LevelChunk optCenter = optWorld.getChunk(0, 0);

        ClientboundLevelChunkWithLightPacket paperPkt = allocateDummyPacket();
        ClientboundLevelChunkWithLightPacket optPkt = allocateDummyPacket();

        ChunkPacketInfo<BlockState> paperInfo = paperCtrl.getChunkPacketInfo(paperPkt, paperCenter);
        ChunkPacketInfoAntiXray optInfo = optCtrl.getChunkPacketInfo(optPkt, optCenter);

        ClientboundLevelChunkPacketData paperData = new ClientboundLevelChunkPacketData(paperCenter, paperInfo);
        ClientboundLevelChunkPacketData optData = new ClientboundLevelChunkPacketData(optCenter, optInfo);
        check(paperData != null && optData != null, "Packet data must be created");

        byte[] prePaper = paperInfo.getBuffer().clone();
        byte[] preOpt = optInfo.getBuffer().clone();
        int preMismatch = Arrays.mismatch(prePaper, preOpt);
        check(preMismatch == -1, "Pre-obfuscation serialized buffers diverged at byte " + preMismatch + " in " + context);

        setThreadLocalRandomSeed(tlrSeed);
        paperCtrl.modifyBlocks(paperPkt, paperInfo);
        long postPaperSeed = getThreadLocalRandomSeed();

        setThreadLocalRandomSeed(tlrSeed);
        optCtrl.modifyBlocks(optPkt, optInfo);
        long postOptSeed = getThreadLocalRandomSeed();

        check(paperPkt.isReady() && optPkt.isReady(), "Chunk packet readiness flag was not set in " + context);
        check(postPaperSeed == postOptSeed, "ThreadLocalRandom draw count mismatch in " + context
            + ": paperSeed=" + postPaperSeed + " optSeed=" + postOptSeed);

        byte[] outPaper = paperInfo.getBuffer();
        byte[] outOpt = optInfo.getBuffer();
        check(outPaper.length == outOpt.length, "Buffer length mismatch in " + context);
        int mismatch = Arrays.mismatch(outPaper, outOpt);
        if (mismatch != -1) {
            int bPaper = outPaper[mismatch] & 0xFF;
            int bOpt = outOpt[mismatch] & 0xFF;
            throw new AssertionError("Bit mismatch at byte " + mismatch + "/" + outPaper.length
                + " in " + context + ": expected 0x" + Integer.toHexString(bPaper)
                + " but got 0x" + Integer.toHexString(bOpt)
                + " (xor=0x" + Integer.toHexString(bPaper ^ bOpt) + ")");
        }
        return outOpt.length;
    }

    private static long verifyAllPaletteBitWidthsAndEdgeConfigs(Constructor<?> paperCtor) throws Exception {
        long verifiedBytes = 0L;
        List<BlockState> distinctStates = collectDistinctStates(300);
        check(distinctStates.size() >= 280, "Expected at least 280 distinct block states");

        int[][] edgeConfigs = {
            {-64, 1}, {-15, 2}, {64, 1}, {128, 2}, {128, 3}, {320, 3}
        };

        for (int[] cfg : edgeConfigs) {
            int maxH = cfg[0];
            EngineMode mode = EngineMode.valueOf(cfg[1]);
            // Weighted duplicates in hiddenBlocks + single-element fallback check
            List<Block> hidden = (maxH == -15)
                ? List.of(Blocks.DIAMOND_ORE)
                : List.of(
                    Blocks.DIAMOND_ORE,
                    Blocks.COAL_ORE, Blocks.COAL_ORE, Blocks.COAL_ORE,
                    Blocks.IRON_ORE, Blocks.IRON_ORE,
                    Blocks.GOLD_ORE,
                    Blocks.DEEPSLATE_DIAMOND_ORE,
                    Blocks.CHEST,
                    Blocks.ENDER_CHEST
                );
            List<Block> replacements = List.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.ANDESITE);

            TestWorld paperWorld = new TestWorld(Environment.NORMAL, mode, maxH, 2, true, hidden, replacements);
            TestWorld optWorld = new TestWorld(Environment.NORMAL, mode, maxH, 2, true, hidden, replacements);
            ChunkPacketBlockController paperCtrl = (ChunkPacketBlockController) paperCtor.newInstance(paperWorld.level, (Executor) Runnable::run);
            ChunkPacketBlockControllerAntiXray optCtrl = new ChunkPacketBlockControllerAntiXray(optWorld.level, Runnable::run);
            paperWorld.setController(paperCtrl);
            optWorld.setController(optCtrl);

            LevelChunk pCenter = paperWorld.createAndRegisterChunk(0, 0);
            LevelChunk oCenter = optWorld.createAndRegisterChunk(0, 0);
            LevelChunk pWest = paperWorld.createAndRegisterChunk(-1, 0);
            LevelChunk oWest = optWorld.createAndRegisterChunk(-1, 0);
            LevelChunk pEast = paperWorld.createAndRegisterChunk(1, 0);
            LevelChunk oEast = optWorld.createAndRegisterChunk(1, 0);
            LevelChunk pNorth = paperWorld.createAndRegisterChunk(0, -1);
            LevelChunk oNorth = optWorld.createAndRegisterChunk(0, -1);
            LevelChunk pSouth = paperWorld.createAndRegisterChunk(0, 1);
            LevelChunk oSouth = optWorld.createAndRegisterChunk(0, 1);

            Random rng = new Random(0x778899AABBCCDDEEL ^ maxH ^ mode.getId());
            // Section 0 (Y=-64..-49): 0-bit single-value STONE (or DEEPSLATE)
            fillSectionUniform(pCenter, oCenter, 0, Blocks.DEEPSLATE.defaultBlockState());
            // Section 1 (Y=-48..-33): 4-bit solid NO ores (stone/deepslate/andesite/granite/diorite)
            fillSectionPaletteTarget(pCenter, oCenter, 1, distinctStates, 6, false, rng);
            // Section 2 (Y=-32..-17): 5-bit palette (~24 states) WITH ores & stationary/flowing lava
            fillSectionPaletteTarget(pCenter, oCenter, 2, distinctStates, 24, true, rng);
            // Section 3 (Y=-16..-1): 0-bit ALL AIR gap between obfuscated sections!
            // (left empty / all air)
            // Section 4 (Y=0..15): 6-bit palette (~45 states) WITH ores
            fillSectionPaletteTarget(pCenter, oCenter, 4, distinctStates, 45, true, rng);
            // Section 5 (Y=16..31): 7-bit palette (~90 states, valuesPerLong=9, 3840%9=6!) NO ores followed by ores!
            fillSectionPaletteTarget(pCenter, oCenter, 5, distinctStates, 90, false, rng);
            // Section 6 (Y=32..47): 7-bit palette (~95 states) WITH ores
            fillSectionPaletteTarget(pCenter, oCenter, 6, distinctStates, 95, true, rng);
            // Section 7 (Y=48..63): 8-bit palette (~180 states) WITH ores
            fillSectionPaletteTarget(pCenter, oCenter, 7, distinctStates, 180, true, rng);
            // Section 8 (Y=64..79): 15-bit GlobalPalette (>265 distinct states!) WITH ores
            fillSectionPaletteTarget(pCenter, oCenter, 8, distinctStates, 270, true, rng);
            // Section 23 (Y=304..319, top of world): 4-bit WITH ores
            fillSectionPaletteTarget(pCenter, oCenter, 23, distinctStates, 8, true, rng);

            // Populate neighbor border faces with mix of solid, air, stationary lava, flowing lava
            for (int sec : new int[]{0, 1, 2, 4, 5, 6, 7, 8, 23}) {
                fillNeighborBorders(pWest, oWest, pEast, oEast, pNorth, oNorth, pSouth, oSouth, sec, rng);
            }

            if (mode == EngineMode.HIDE && maxH >= 128) {
                // Confirm GlobalPalette was actually exercised on section 8
                ClientboundLevelChunkWithLightPacket probePkt = allocateDummyPacket();
                ChunkPacketInfoAntiXray probeInfo = optCtrl.getChunkPacketInfo(probePkt, oCenter);
                new ClientboundLevelChunkPacketData(oCenter, probeInfo);
                check(probeInfo.getPalette(8) instanceof GlobalPalette, "Section 8 must exercise GlobalPalette");
            }

            for (long seed : new long[]{1111111111111L, 2222222222222L, 3333333333333L}) {
                verifiedBytes += verifyChunkBitIdentical(
                    paperWorld, optWorld, paperCtrl, optCtrl, seed,
                    "edgePalette/mode=" + mode + "/maxH=" + maxH + "/seed=" + seed
                );
            }
        }
        return verifiedBytes;
    }

    private static void verifyDeterministicIntSupplierOrder(Constructor<?> paperCtor) throws Exception {
        List<Block> hidden = List.of(Blocks.DIAMOND_ORE, Blocks.GOLD_ORE, Blocks.IRON_ORE, Blocks.COAL_ORE, Blocks.EMERALD_ORE);
        List<Block> replacements = List.of(Blocks.STONE, Blocks.DEEPSLATE);

        for (EngineMode mode : new EngineMode[]{EngineMode.OBFUSCATE, EngineMode.OBFUSCATE_LAYER}) {
            TestWorld paperWorld = new TestWorld(Environment.NORMAL, mode, 64, 2, false, hidden, replacements);
            TestWorld optWorld = new TestWorld(Environment.NORMAL, mode, 64, 2, false, hidden, replacements);
            ChunkPacketBlockController paperCtrl = (ChunkPacketBlockController) paperCtor.newInstance(paperWorld.level, (Executor) Runnable::run);
            ChunkPacketBlockControllerAntiXray optCtrl = new ChunkPacketBlockControllerAntiXray(optWorld.level, Runnable::run);
            paperWorld.setController(paperCtrl);
            optWorld.setController(optCtrl);

            populateDiverseCluster(paperWorld, optWorld, 0xABCDEF1234L ^ mode.getId());

            // Seed ThreadLocalRandom on Paper so we know the exact initial non-zero int state it receives
            long fixedTlrSeed = 0x55AA_55AA_1234_5678L;
            setThreadLocalRandomSeed(fixedTlrSeed);
            int expectedInitialState = ThreadLocalRandom.current().nextInt();
            check(expectedInitialState != 0, "Expected non-zero initial state");

            LevelChunk pCenter = paperWorld.getChunk(0, 0);
            LevelChunk oCenter = optWorld.getChunk(0, 0);

            ClientboundLevelChunkWithLightPacket pPkt = allocateDummyPacket();
            ChunkPacketInfo<BlockState> pInfo = paperCtrl.getChunkPacketInfo(pPkt, pCenter);
            new ClientboundLevelChunkPacketData(pCenter, pInfo);
            setThreadLocalRandomSeed(fixedTlrSeed);
            paperCtrl.modifyBlocks(pPkt, pInfo);

            // Now pass a deterministic IntSupplier seed source to obfuscateWithSeed
            ClientboundLevelChunkWithLightPacket oPkt = allocateDummyPacket();
            ChunkPacketInfoAntiXray oInfo = optCtrl.getChunkPacketInfo(oPkt, oCenter);
            new ClientboundLevelChunkPacketData(oCenter, oInfo);
            oInfo.setNearbyChunks(optWorld.getChunk(-1, 0), optWorld.getChunk(1, 0), optWorld.getChunk(0, -1), optWorld.getChunk(0, 1));
            AtomicInteger seedCalls = new AtomicInteger();
            optCtrl.obfuscateWithSeed(oInfo, () -> {
                seedCalls.incrementAndGet();
                return expectedInitialState;
            });

            check(seedCalls.get() == 1, "Expected exactly 1 seed draw, got " + seedCalls.get());
            check(Arrays.equals(pInfo.getBuffer(), oInfo.getBuffer()), "obfuscateWithSeed output diverged from Paper in " + mode);

            // Also verify direct per-block IntSupplier in OBFUSCATE mode produces identical bytes when supplying the exact xorshift sequence
            if (mode == EngineMode.OBFUSCATE) {
                ClientboundLevelChunkWithLightPacket oPkt2 = allocateDummyPacket();
                ChunkPacketInfoAntiXray oInfo2 = optCtrl.getChunkPacketInfo(oPkt2, oCenter);
                new ClientboundLevelChunkPacketData(oCenter, oInfo2);
                oInfo2.setNearbyChunks(optWorld.getChunk(-1, 0), optWorld.getChunk(1, 0), optWorld.getChunk(0, -1), optWorld.getChunk(0, 1));
                final int numBlocks = hidden.size();
                IntSupplier xorshiftBlockSupplier = new IntSupplier() {
                    private int st = expectedInitialState;
                    @Override
                    public int getAsInt() {
                        st ^= st << 13;
                        st ^= st >>> 17;
                        st ^= st << 5;
                        return (int) ((Integer.toUnsignedLong(st) * numBlocks) >>> 32);
                    }
                };
                optCtrl.obfuscate(oInfo2, xorshiftBlockSupplier);
                check(Arrays.equals(pInfo.getBuffer(), oInfo2.getBuffer()),
                    "Direct IntSupplier per-block obfuscate diverged in call count or order from Paper");
            }
        }
    }

    private static int verifyUpdateNearbyBlocksEquivalence(Constructor<?> paperCtor) throws Exception {
        int cases = 0;
        List<Block> hidden = List.of(Blocks.DIAMOND_ORE, Blocks.GOLD_ORE, Blocks.IRON_ORE, Blocks.CHEST);
        List<Block> replacements = List.of(Blocks.STONE, Blocks.DEEPSLATE);

        for (EngineMode mode : EngineMode.values()) {
            for (int radius : new int[]{0, 1, 2, 3}) {
                TestWorld paperWorld = new TestWorld(Environment.NORMAL, mode, 64, radius, true, hidden, replacements);
                TestWorld optWorld = new TestWorld(Environment.NORMAL, mode, 64, radius, true, hidden, replacements);
                ChunkPacketBlockController paperCtrl = (ChunkPacketBlockController) paperCtor.newInstance(paperWorld.level, (Executor) Runnable::run);
                ChunkPacketBlockControllerAntiXray optCtrl = new ChunkPacketBlockControllerAntiXray(optWorld.level, Runnable::run);
                paperWorld.setController(paperCtrl);
                optWorld.setController(optCtrl);

                // Create chunks (0,0), (-1,0), (0,-1), (-1,-1); leave (1,0) and (0,1) unloaded to test unloaded border safety
                for (int[] coords : new int[][]{{0, 0}, {-1, 0}, {0, -1}, {-1, -1}}) {
                    paperWorld.createAndRegisterChunk(coords[0], coords[1]);
                    optWorld.createAndRegisterChunk(coords[0], coords[1]);
                }

                Random rng = new Random(0x99887766L ^ (radius * 37L + mode.getId()));
                BlockState[] pool = {
                    Blocks.STONE.defaultBlockState(),
                    Blocks.DIAMOND_ORE.defaultBlockState(),
                    Blocks.GOLD_ORE.defaultBlockState(),
                    Blocks.AIR.defaultBlockState(),
                    Blocks.CHEST.defaultBlockState(),
                    Blocks.LAVA.defaultBlockState()
                };
                for (int[] coords : new int[][]{{0, 0}, {-1, 0}, {0, -1}, {-1, -1}}) {
                    LevelChunk pc = paperWorld.getChunk(coords[0], coords[1]);
                    LevelChunk oc = optWorld.getChunk(coords[0], coords[1]);
                    for (int y : new int[]{-64, -63, 0, 15, 16, 62, 63, 64, 65, 66}) {
                        int secIdx = (y >> 4) - pc.getMinSectionY();
                        for (int z = 0; z < 16; z++) {
                            for (int x = 0; x < 16; x++) {
                                BlockState st = pool[rng.nextInt(pool.length)];
                                pc.getSections()[secIdx].setBlockState(x, y & 15, z, st);
                                oc.getSections()[secIdx].setBlockState(x, y & 15, z, st);
                            }
                        }
                    }
                }

                ServerPlayerGameMode paperGm = allocateGameMode(paperWorld.level);
                ServerPlayerGameMode optGm = allocateGameMode(optWorld.level);

                // Probe interior, all 4 edges, all 4 corners, vertical min/max boundaries, and maxBlockHeightUpdatePosition boundary
                int[][] probeCoords = {
                    {8, 16, 8},    // interior
                    {0, 16, 0},    // NW corner crossing into (-1,0), (0,-1), (-1,-1)
                    {1, 16, 1},    // 1 block from NW border (radius 2 crosses border!)
                    {15, 16, 15},  // SE corner crossing into unloaded (1,0) and (0,1)
                    {14, 16, 14},  // 1 block from unloaded SE border
                    {8, -64, 8},   // bottom of world (below() is outside build height!)
                    {8, -63, 8},   // 1 above bottom (below().below() is outside build height!)
                    {8, 63, 8},    // near maxBlockHeight=64
                    {8, 64, 8},    // at maxBlockHeight
                    {8, 65, 8},    // maxBlockHeight + 1 (boundary for radius=2: 64 + 2 - 1 = 65!)
                    {8, 66, 8}     // above maxBlockHeightUpdatePosition
                };

                BlockState[][] transitions = {
                    {Blocks.STONE.defaultBlockState(), Blocks.AIR.defaultBlockState()},       // solid -> transparent (triggers!)
                    {Blocks.LAVA.defaultBlockState(), Blocks.AIR.defaultBlockState()},        // lava (solid when lavaObscures=true) -> air
                    {Blocks.STONE.defaultBlockState(), Blocks.DEEPSLATE.defaultBlockState()}, // solid -> solid (no trigger)
                    {Blocks.GLASS.defaultBlockState(), Blocks.AIR.defaultBlockState()},       // transparent -> transparent (no trigger)
                    {null, Blocks.AIR.defaultBlockState()}                                    // null oldState (no trigger)
                };

                for (int[] c : probeCoords) {
                    BlockPos pos = new BlockPos(c[0], c[1], c[2]);
                    for (BlockState[] tr : transitions) {
                        paperWorld.chunkCache.changedBlocks.clear();
                        optWorld.chunkCache.changedBlocks.clear();

                        paperCtrl.onBlockChange(paperWorld.level, pos, tr[1], tr[0], 3, 512);
                        optCtrl.onBlockChange(optWorld.level, pos, tr[1], tr[0], 3, 512);

                        if (!paperWorld.chunkCache.changedBlocks.equals(optWorld.chunkCache.changedBlocks)) {
                            throw new AssertionError("onBlockChange mismatch at " + pos + " mode=" + mode + " radius=" + radius
                                + "\n  expected=" + paperWorld.chunkCache.changedBlocks
                                + "\n  actual  =" + optWorld.chunkCache.changedBlocks);
                        }
                        cases++;
                    }

                    paperWorld.chunkCache.changedBlocks.clear();
                    optWorld.chunkCache.changedBlocks.clear();
                    paperCtrl.onPlayerLeftClickBlock(paperGm, pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.UP, 384, 1);
                    optCtrl.onPlayerLeftClickBlock(optGm, pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.UP, 384, 1);
                    if (!paperWorld.chunkCache.changedBlocks.equals(optWorld.chunkCache.changedBlocks)) {
                        throw new AssertionError("onPlayerLeftClickBlock mismatch at " + pos + " mode=" + mode + " radius=" + radius
                            + "\n  expected=" + paperWorld.chunkCache.changedBlocks
                            + "\n  actual  =" + optWorld.chunkCache.changedBlocks);
                    }
                    cases++;
                }
            }
        }
        return cases;
    }

    private static void populateDiverseCluster(TestWorld paperWorld, TestWorld optWorld, long seed) throws Exception {
        Random rng = new Random(seed);
        LevelChunk pCenter = paperWorld.createAndRegisterChunk(0, 0);
        LevelChunk oCenter = optWorld.createAndRegisterChunk(0, 0);
        LevelChunk pWest = paperWorld.createAndRegisterChunk(-1, 0);
        LevelChunk oWest = optWorld.createAndRegisterChunk(-1, 0);
        LevelChunk pEast = paperWorld.createAndRegisterChunk(1, 0);
        LevelChunk oEast = optWorld.createAndRegisterChunk(1, 0);
        LevelChunk pNorth = paperWorld.createAndRegisterChunk(0, -1);
        LevelChunk oNorth = optWorld.createAndRegisterChunk(0, -1);
        // Intentionally leave (0, 1) unloaded (null) so both loaded and unloaded neighbors are tested!

        BlockState baseFill = switch (paperWorld.environment) {
            case NETHER -> Blocks.NETHERRACK.defaultBlockState();
            case THE_END -> Blocks.END_STONE.defaultBlockState();
            default -> Blocks.STONE.defaultBlockState();
        };
        BlockState deepFill = paperWorld.environment == Environment.NORMAL ? Blocks.DEEPSLATE.defaultBlockState() : baseFill;
        BlockState flowingLava = Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 2);
        BlockState[] ores = switch (paperWorld.environment) {
            case NETHER -> new BlockState[]{
                Blocks.NETHER_QUARTZ_ORE.defaultBlockState(),
                Blocks.NETHER_GOLD_ORE.defaultBlockState(),
                Blocks.ANCIENT_DEBRIS.defaultBlockState()
            };
            case THE_END -> new BlockState[]{
                Blocks.OBSIDIAN.defaultBlockState(),
                Blocks.DIAMOND_ORE.defaultBlockState()
            };
            default -> new BlockState[]{
                Blocks.DIAMOND_ORE.defaultBlockState(),
                Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState(),
                Blocks.IRON_ORE.defaultBlockState(),
                Blocks.GOLD_ORE.defaultBlockState(),
                Blocks.REDSTONE_ORE.defaultBlockState(),
                Blocks.CHEST.defaultBlockState()
            };
        };

        int sections = pCenter.getSectionsCount();
        for (int s = 0; s < sections; s++) {
            int secY = s + pCenter.getMinSectionY();
            BlockState fill = secY < 0 ? deepFill : baseFill;
            int pattern = s % 5;
            if (pattern == 0) {
                // Single-value solid section
                fillSectionUniform(pCenter, oCenter, s, fill);
            } else if (pattern == 1) {
                // All-air section
                continue;
            } else if (pattern == 2) {
                // Solid + caves WITHOUT ores (exercises !paletteHasObfuscatable in HIDE mode)
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            int r = rng.nextInt(20);
                            BlockState st = r == 0 ? Blocks.AIR.defaultBlockState()
                                : (r == 1 ? Blocks.ANDESITE.defaultBlockState() : fill);
                            pCenter.getSections()[s].setBlockState(x, y, z, st);
                            oCenter.getSections()[s].setBlockState(x, y, z, st);
                        }
                    }
                }
            } else {
                // Dense caves, ores, lava (stationary + flowing), glass/spawner/slime/barrier non-conductors
                BlockState[] specials = {
                    Blocks.AIR.defaultBlockState(),
                    Blocks.GLASS.defaultBlockState(),
                    Blocks.SPAWNER.defaultBlockState(),
                    Blocks.SLIME_BLOCK.defaultBlockState(),
                    Blocks.BARRIER.defaultBlockState(),
                    Blocks.MANGROVE_ROOTS.defaultBlockState(),
                    Blocks.LAVA.defaultBlockState(),
                    flowingLava
                };
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            int r = rng.nextInt(100);
                            BlockState st;
                            if (r < 25) {
                                st = ores[rng.nextInt(ores.length)];
                            } else if (r < 45) {
                                st = specials[rng.nextInt(specials.length)];
                            } else {
                                st = fill;
                            }
                            pCenter.getSections()[s].setBlockState(x, y, z, st);
                            oCenter.getSections()[s].setBlockState(x, y, z, st);
                        }
                    }
                }
            }
            fillNeighborBorders(pWest, oWest, pEast, oEast, pNorth, oNorth, null, null, s, rng);
        }
    }

    private static void fillSectionUniform(LevelChunk pChunk, LevelChunk oChunk, int secIdx, BlockState state) {
        LevelChunkSection ps = pChunk.getSections()[secIdx];
        LevelChunkSection os = oChunk.getSections()[secIdx];
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    ps.setBlockState(x, y, z, state);
                    os.setBlockState(x, y, z, state);
                }
            }
        }
    }

    private static void fillSectionPaletteTarget(
        LevelChunk pChunk,
        LevelChunk oChunk,
        int secIdx,
        List<BlockState> distinctStates,
        int distinctCount,
        boolean includeOres,
        Random rng
    ) {
        List<BlockState> palettePool = new ArrayList<>(distinctCount + 8);
        for (BlockState st : distinctStates) {
            if (!includeOres && isDefaultHiddenOrOre(st.getBlock())) {
                continue;
            }
            palettePool.add(st);
            if (palettePool.size() >= distinctCount) {
                break;
            }
        }
        if (includeOres) {
            palettePool.add(Blocks.DIAMOND_ORE.defaultBlockState());
            palettePool.add(Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());
            palettePool.add(Blocks.GOLD_ORE.defaultBlockState());
            palettePool.add(Blocks.LAVA.defaultBlockState());
            palettePool.add(Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 1));
        }

        LevelChunkSection ps = pChunk.getSections()[secIdx];
        LevelChunkSection os = oChunk.getSections()[secIdx];
        int idx = 0;
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState st = idx < palettePool.size()
                        ? palettePool.get(idx)
                        : palettePool.get(rng.nextInt(palettePool.size()));
                    idx++;
                    ps.setBlockState(x, y, z, st);
                    os.setBlockState(x, y, z, st);
                }
            }
        }
    }

    private static boolean isDefaultHiddenOrOre(Block b) {
        return b == Blocks.COPPER_ORE || b == Blocks.DEEPSLATE_COPPER_ORE || b == Blocks.RAW_COPPER_BLOCK
            || b == Blocks.GOLD_ORE || b == Blocks.DEEPSLATE_GOLD_ORE
            || b == Blocks.IRON_ORE || b == Blocks.DEEPSLATE_IRON_ORE || b == Blocks.RAW_IRON_BLOCK
            || b == Blocks.COAL_ORE || b == Blocks.DEEPSLATE_COAL_ORE
            || b == Blocks.LAPIS_ORE || b == Blocks.DEEPSLATE_LAPIS_ORE
            || b == Blocks.MOSSY_COBBLESTONE || b == Blocks.OBSIDIAN || b == Blocks.CHEST
            || b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE
            || b == Blocks.REDSTONE_ORE || b == Blocks.DEEPSLATE_REDSTONE_ORE
            || b == Blocks.CLAY || b == Blocks.EMERALD_ORE || b == Blocks.DEEPSLATE_EMERALD_ORE
            || b == Blocks.ENDER_CHEST || b == Blocks.NETHER_QUARTZ_ORE || b == Blocks.NETHER_GOLD_ORE
            || b == Blocks.ANCIENT_DEBRIS;
    }

    private static void fillNeighborBorders(
        LevelChunk pWest, LevelChunk oWest,
        LevelChunk pEast, LevelChunk oEast,
        LevelChunk pNorth, LevelChunk oNorth,
        LevelChunk pSouth, LevelChunk oSouth,
        int secIdx, Random rng
    ) {
        BlockState[] borderPool = {
            Blocks.STONE.defaultBlockState(),
            Blocks.STONE.defaultBlockState(),
            Blocks.AIR.defaultBlockState(),
            Blocks.LAVA.defaultBlockState()
        };
        for (int y = 0; y < 16; y++) {
            for (int i = 0; i < 16; i++) {
                BlockState w = borderPool[rng.nextInt(borderPool.length)];
                pWest.getSections()[secIdx].setBlockState(15, y, i, w);
                oWest.getSections()[secIdx].setBlockState(15, y, i, w);

                BlockState e = borderPool[rng.nextInt(borderPool.length)];
                pEast.getSections()[secIdx].setBlockState(0, y, i, e);
                oEast.getSections()[secIdx].setBlockState(0, y, i, e);

                BlockState n = borderPool[rng.nextInt(borderPool.length)];
                pNorth.getSections()[secIdx].setBlockState(i, y, 15, n);
                oNorth.getSections()[secIdx].setBlockState(i, y, 15, n);

                if (pSouth != null && oSouth != null) {
                    BlockState s = borderPool[rng.nextInt(borderPool.length)];
                    pSouth.getSections()[secIdx].setBlockState(i, y, 0, s);
                    oSouth.getSections()[secIdx].setBlockState(i, y, 0, s);
                }
            }
        }
    }

    private static List<BlockState> collectDistinctStates(int limit) {
        List<BlockState> list = new ArrayList<>(limit);
        for (BlockState state : Block.BLOCK_STATE_REGISTRY) {
            if (!state.isAir()) {
                list.add(state);
                if (list.size() >= limit) {
                    break;
                }
            }
        }
        return list;
    }

    private static List<Block> hiddenBlocksFor(Environment env, EngineMode mode) {
        return switch (env) {
            case NETHER -> List.of(Blocks.NETHER_QUARTZ_ORE, Blocks.NETHER_GOLD_ORE, Blocks.ANCIENT_DEBRIS);
            case THE_END -> mode == EngineMode.HIDE
                ? List.of(Blocks.OBSIDIAN, Blocks.DIAMOND_ORE)
                : List.of(Blocks.OBSIDIAN, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE);
            default -> List.of(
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
        };
    }

    private static List<Block> replacementBlocksFor(Environment env) {
        return switch (env) {
            case NETHER -> List.of(Blocks.NETHERRACK);
            case THE_END -> List.of(Blocks.END_STONE);
            default -> List.of(Blocks.STONE, Blocks.OAK_PLANKS, Blocks.DEEPSLATE);
        };
    }

    static void initRuntimeStubs() throws Exception {
        if (REGISTRIES != null) {
            return;
        }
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
        check(PALETTED_PRESET_CTOR != null, "Could not locate 3-arg PalettedContainer presetValues constructor");

        StubServer stubServer = (StubServer) UNSAFE.allocateInstance(StubServer.class);
        field(MinecraftServer.class, "SERVER").set(null, stubServer);

        org.ulyxspigot.ulyxspigot.UlyxConfig.isExperimentalCompactPalettes();

        Thread mainThread = Thread.currentThread();
        java.util.logging.Logger testLogger = java.util.logging.Logger.getLogger("AntiXrayEquivalenceRegression");
        Server bukkitServer = (Server) Proxy.newProxyInstance(
            Server.class.getClassLoader(),
            new Class<?>[]{Server.class},
            (proxy, method, methodArgs) -> switch (method.getName()) {
                case "isPrimaryThread" -> Thread.currentThread() == mainThread;
                case "getLogger" -> testLogger;
                case "getName", "getVersion", "getBukkitVersion" -> "UlyxSpigot";
                default -> null;
            }
        );
        field(Bukkit.class, "server").set(null, bukkitServer);
    }

    static URLClassLoader createBaselineLoader(Path baselineJar) throws Exception {
        URL url = baselineJar.toUri().toURL();
        ClassLoader parent = AntiXrayEquivalenceRegression.class.getClassLoader();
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

    static Path locateBaselineJar() {
        String prop = System.getProperty("antixray.baselineJar");
        if (prop != null && !prop.isBlank()) {
            Path p = Path.of(prop);
            if (Files.isRegularFile(p)) {
                return p.toAbsolutePath();
            }
        }
        Path direct = Path.of("work/latest.jar");
        if (Files.isRegularFile(direct)) {
            return direct.toAbsolutePath();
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

    static ClientboundLevelChunkWithLightPacket allocateDummyPacket() throws ReflectiveOperationException {
        return (ClientboundLevelChunkWithLightPacket) UNSAFE.allocateInstance(ClientboundLevelChunkWithLightPacket.class);
    }

    private static ServerPlayerGameMode allocateGameMode(ServerLevel level) throws ReflectiveOperationException {
        ServerPlayerGameMode gm = (ServerPlayerGameMode) UNSAFE.allocateInstance(ServerPlayerGameMode.class);
        field(ServerPlayerGameMode.class, "level").set(gm, level);
        return gm;
    }

    @SuppressWarnings("unchecked")
    static PalettedContainer<BlockState> createBlockContainer(BlockState defaultState, BlockState[] presets) throws ReflectiveOperationException {
        if (presets == null) {
            return new PalettedContainer<>(defaultState, BLOCK_STRATEGY);
        }
        return (PalettedContainer<BlockState>) (PALETTED_CTOR_DEFAULT_FIRST
            ? PALETTED_PRESET_CTOR.newInstance(defaultState, BLOCK_STRATEGY, presets)
            : PALETTED_PRESET_CTOR.newInstance(BLOCK_STRATEGY, defaultState, presets));
    }

    static void setThreadLocalRandomSeed(long seed) {
        UNSAFE.putLong(Thread.currentThread(), TLR_SEED_OFFSET, seed);
    }

    static long getThreadLocalRandomSeed() {
        return UNSAFE.getLong(Thread.currentThread(), TLR_SEED_OFFSET);
    }

    static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    static final class StubServer extends DedicatedServer {
        private StubServer() {
            super(null, null, null, null, null, null, null, null, null);
            throw new AssertionError("Allocate via Unsafe");
        }

        @Override
        public RegistryAccess.Frozen registryAccess() {
            return REGISTRIES;
        }
    }

    static final class StubChunkCache extends ServerChunkCache {
        final Map<Long, LevelChunk> chunks = new HashMap<>();
        final List<BlockPos> changedBlocks = new ArrayList<>();
        boolean recordList = true;
        long changeCount;

        private StubChunkCache() {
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
            if (this.recordList) {
                this.changedBlocks.add(pos.immutable());
            }
        }
    }

    static final class TestWorld {
        final Environment environment;
        final ServerLevel level;
        final StubChunkCache chunkCache;
        final int minY;
        final int height;
        ChunkPacketBlockController controller = ChunkPacketBlockController.NO_OPERATION_INSTANCE;

        TestWorld(
            Environment env,
            EngineMode mode,
            int maxBlockHeight,
            int updateRadius,
            boolean lavaObscures,
            List<Block> hiddenBlocks,
            List<Block> replacementBlocks
        ) throws Exception {
            this.environment = env;
            this.minY = env == Environment.NORMAL ? -64 : 0;
            this.height = env == Environment.NORMAL ? 384 : 256;
            int maxY = this.minY + this.height - 1;
            int minSecY = this.minY >> 4;
            int maxSecY = maxY >> 4;
            int secCount = maxSecY - minSecY + 1;

            WorldConfiguration worldCfg = (WorldConfiguration) UNSAFE.allocateInstance(WorldConfiguration.class);
            WorldConfiguration.Anticheat anticheat = (WorldConfiguration.Anticheat) UNSAFE.allocateInstance(WorldConfiguration.Anticheat.class);
            WorldConfiguration.Anticheat.AntiXray ax = (WorldConfiguration.Anticheat.AntiXray) UNSAFE.allocateInstance(WorldConfiguration.Anticheat.AntiXray.class);
            ax.enabled = true;
            ax.engineMode = mode;
            ax.maxBlockHeight = maxBlockHeight;
            ax.updateRadius = updateRadius;
            ax.lavaObscures = lavaObscures;
            ax.usePermission = false;
            ax.hiddenBlocks = hiddenBlocks;
            ax.replacementBlocks = replacementBlocks;
            anticheat.antiXray = ax;
            worldCfg.anticheat = anticheat;

            CraftWorld craftWorld = (CraftWorld) UNSAFE.allocateInstance(CraftWorld.class);
            field(CraftWorld.class, "environment").set(craftWorld, env);

            this.chunkCache = (StubChunkCache) UNSAFE.allocateInstance(StubChunkCache.class);
            field(StubChunkCache.class, "chunks").set(this.chunkCache, new HashMap<Long, LevelChunk>());
            field(StubChunkCache.class, "changedBlocks").set(this.chunkCache, new ArrayList<BlockPos>());
            this.chunkCache.recordList = true;

            this.level = (ServerLevel) UNSAFE.allocateInstance(ServerLevel.class);
            field(Level.class, "paperConfig").set(this.level, worldCfg);
            field(Level.class, "world").set(this.level, craftWorld);
            field(Level.class, "registryAccess").set(this.level, REGISTRIES);
            field(Level.class, "palettedContainerFactory").set(this.level, PalettedContainerFactory.create(REGISTRIES));
            field(Level.class, "thread").set(this.level, Thread.currentThread());
            field(Level.class, "chunkData").set(this.level, new ConcurrentLong2ReferenceChainedHashTable<>());
            field(Level.class, "capturedBlockStates").set(this.level, new LinkedHashMap<>());
            field(Level.class, "capturedTileEntities").set(this.level, new LinkedHashMap<>());
            field(Level.class, "minY").setInt(this.level, this.minY);
            field(Level.class, "height").setInt(this.level, this.height);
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
            field(ChunkAccess.class, "levelHeightAccessor").set(chunk, LevelHeightAccessor.create(this.minY, this.height));
            field(LevelChunk.class, "minSection").setInt(chunk, this.minY >> 4);
            field(ChunkAccess.class, "blockEntities").set(chunk, new LinkedHashMap<>());

            int secCount = this.level.getSectionsCount();
            int minSecY = this.level.getMinSectionY();
            LevelChunkSection[] sections = new LevelChunkSection[secCount];
            for (int i = 0; i < secCount; i++) {
                int sectionY = i + minSecY;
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
