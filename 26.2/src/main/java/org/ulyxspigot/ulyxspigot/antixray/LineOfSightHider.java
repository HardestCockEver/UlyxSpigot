package org.ulyxspigot.ulyxspigot.antixray;

import ca.spottedleaf.moonrise.common.util.TickThread;
import ca.spottedleaf.moonrise.common.util.WorldUtil;
import ca.spottedleaf.moonrise.patches.chunk_system.player.RegionizedPlayerChunkLoader;
import io.papermc.paper.configuration.WorldConfiguration;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BarrierBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.bukkit.World;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

/**
 * Experimental Folia-safe, fail-open Line-of-Sight (LoS) Anti-Xray hider.
 *
 * <p>Architecture:
 * <ol>
 *   <li><b>Owning thread</b> ({@code ServerPlayer#tick}): drains completed ray-cast results
 *       for the current epoch, verifies live world {@code BlockState}s (both the candidate ore
 *       and its recorded blocking wall voxels), sends delta {@link ClientboundBlockUpdatePacket}s,
 *       and captures a microsecond-bounded {@link ImmutableOcclusionVolume} with zero chunk/world
 *       references.</li>
 *   <li><b>Daemon worker thread</b>: runs 3D Amanatides-Woo DDA ({@link VoxelRayCaster}) on
 *       {@link ImmutableOcclusionVolume} and publishes a pure-primitive
 *       {@link VoxelRayCaster.RayCastResult} back to the session's {@link AtomicReference}.</li>
 *   <li><b>Fail-open</b>: immediately restores real {@code BlockState}s if disabled, player has
 *       {@code paper.antixray.bypass}, player changes dimension, player moves faster than the
 *       snapshot drift limit, snapshot exceeds {@code max-micros-per-tick}, or worker stalls/rejects.</li>
 * </ol>
 */
public final class LineOfSightHider {
    public static final int MAX_ALLOWED_RADIUS = 64;
    public static final int DEFAULT_MAX_WORKER_DELAY_TICKS = 4;
    public static final double MAX_SNAPSHOT_APPLY_DRIFT_BLOCKS = 2.0;
    public static final double MAX_ACTIVE_MASK_DRIFT_BLOCKS = 3.5;
    private static final double MIN_MOVEMENT_RESCAN_DIST_SQ = 0.05 * 0.05;
    private static final double NON_FULL_COLLISION_SAFE_DIST_SQ = 4.5 * 4.5;
    private static final int STATIONARY_REFRESH_INTERVAL_TICKS = 5;
    private static final int WORKER_QUEUE_CAPACITY = 256;

    private static final byte SEC_UNAVAILABLE = 0;
    private static final byte SEC_EMPTY = 1;
    private static final byte SEC_ALL_OCCLUDERS = 2;
    private static final byte SEC_MIXED = 3;

    private static final ConcurrentHashMap<UUID, PlayerSession> SESSIONS = new ConcurrentHashMap<>();
    private static final ReferenceQueue<ServerPlayer> PLAYER_REF_QUEUE = new ReferenceQueue<>();
    private static final ConcurrentHashMap<List<Block>, HiddenBlocksTable> HIDDEN_TABLES = new ConcurrentHashMap<>();
    private static final AtomicInteger WORKER_ID = new AtomicInteger();
    private static final AtomicInteger SWEEP_COUNTER = new AtomicInteger();
    private static volatile @Nullable ThreadPoolExecutor executor;

    private LineOfSightHider() {
    }

    /**
     * Lazy holder for {@link Block#BLOCK_STATE_REGISTRY}-backed tables so {@link #reconfigure(boolean)}
     * can be invoked safely before {@code Bootstrap.bootStrap()} runs in config unit tests.
     */
    private static final class BlockTables {
        static final boolean[] OCCLUDES_BY_ID;
        static final boolean[] NON_FULL_COLLISION_BY_ID;
        static final Predicate<BlockState> NON_OCCLUDER_PREDICATE;
        static final BlockState AIR_STATE = Blocks.AIR.defaultBlockState();
        static final BlockState CAVE_AIR_STATE = Blocks.CAVE_AIR.defaultBlockState();
        static final BlockState STONE_STATE = Blocks.STONE.defaultBlockState();
        static final BlockState DEEPSLATE_STATE = Blocks.DEEPSLATE.defaultBlockState();
        static final BlockState NETHERRACK_STATE = Blocks.NETHERRACK.defaultBlockState();
        static final BlockState END_STONE_STATE = Blocks.END_STONE.defaultBlockState();

        static {
            int size = Block.BLOCK_STATE_REGISTRY.size();
            boolean[] occludes = new boolean[size];
            boolean[] nonFullCollision = new boolean[size];
            for (BlockState state : Block.BLOCK_STATE_REGISTRY) {
                int id = Block.getId(state);
                if (id >= 0 && id < size) {
                    occludes[id] = computeFullOpaqueOccluder(state);
                    nonFullCollision[id] = !state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                }
            }
            OCCLUDES_BY_ID = occludes;
            NON_FULL_COLLISION_BY_ID = nonFullCollision;
            NON_OCCLUDER_PREDICATE = state -> {
                if (state == null) {
                    return true;
                }
                int id = Block.getId(state);
                return id < 0 || id >= occludes.length || !occludes[id];
            };
        }

        private static boolean computeFullOpaqueOccluder(BlockState state) {
            if (state == null || state.isAir() || !state.canOcclude() || !state.isSolidRender()) {
                return false;
            }
            Block block = state.getBlock();
            if (block instanceof LeavesBlock
                || block instanceof ShulkerBoxBlock
                || block instanceof BarrierBlock
                || state.is(Blocks.SPAWNER)
                || state.is(Blocks.MANGROVE_ROOTS)) {
                return false;
            }
            return state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
                && state.isRedstoneConductor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        }
    }

    /**
     * Precomputed lookup table for a world's {@code anti-xray.hidden-blocks} list.
     */
    public static final class HiddenBlocksTable {
        final boolean[] hiddenByStateId;
        final Predicate<BlockState> sectionPredicate;
        final boolean hidesCommonHostRock;

        public HiddenBlocksTable(List<Block> hiddenBlocks) {
            int size = Block.BLOCK_STATE_REGISTRY.size();
            boolean[] table = new boolean[size];
            boolean commonRock = false;
            if (hiddenBlocks != null) {
                for (int i = 0, len = hiddenBlocks.size(); i < len; i++) {
                    Block block = hiddenBlocks.get(i);
                    if (block == null || block.defaultBlockState().isAir()) {
                        continue;
                    }
                    if (block == Blocks.STONE || block == Blocks.DEEPSLATE || block == Blocks.NETHERRACK || block == Blocks.END_STONE) {
                        commonRock = true;
                    }
                    for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                        int id = Block.getId(state);
                        if (id >= 0 && id < size) {
                            table[id] = true;
                        }
                    }
                }
            }
            this.hiddenByStateId = table;
            this.hidesCommonHostRock = commonRock;
            this.sectionPredicate = state -> {
                if (state == null) {
                    return false;
                }
                int id = Block.getId(state);
                return id >= 0 && id < table.length && table[id];
            };
        }

        public boolean isHidden(BlockState state) {
            if (state == null) {
                return false;
            }
            int id = Block.getId(state);
            return id >= 0 && id < this.hiddenByStateId.length && this.hiddenByStateId[id];
        }

        public boolean isHiddenStateId(int stateId) {
            return stateId >= 0 && stateId < this.hiddenByStateId.length && this.hiddenByStateId[stateId];
        }
    }

    /**
     * Returns {@code true} strictly for opaque full-cube blocks that completely occlude sightlines.
     * Glass, stained/tinted glass, leaves, water, lava, fences, torches, slabs (except double opaque slabs),
     * stairs, chests, shulker boxes, spawners, and barriers return {@code false}.
     */
    public static boolean isFullOpaqueOccluder(@Nullable BlockState state) {
        if (state == null) {
            return false;
        }
        int id = Block.getId(state);
        boolean[] table = BlockTables.OCCLUDES_BY_ID;
        return id >= 0 && id < table.length && table[id];
    }

    public static boolean isFullOpaqueOccluderStateId(int stateId) {
        boolean[] table = BlockTables.OCCLUDES_BY_ID;
        return stateId >= 0 && stateId < table.length && table[stateId];
    }

    public static boolean isNonFullCollisionStateId(int stateId) {
        boolean[] table = BlockTables.NON_FULL_COLLISION_BY_ID;
        return stateId >= 0 && stateId < table.length && table[stateId];
    }

    public static HiddenBlocksTable hiddenBlocksTableFor(List<Block> hiddenBlocks) {
        List<Block> safeList = hiddenBlocks == null ? List.of() : hiddenBlocks;
        HiddenBlocksTable existing = HIDDEN_TABLES.get(safeList);
        if (existing != null) {
            return existing;
        }
        List<Block> immutableKey = List.copyOf(safeList);
        return HIDDEN_TABLES.computeIfAbsent(immutableKey, HiddenBlocksTable::new);
    }

    public static BlockState disguiseBlockState(World.Environment environment, int y) {
        return switch (environment) {
            case NETHER -> Blocks.NETHERRACK.defaultBlockState();
            case THE_END -> Blocks.END_STONE.defaultBlockState();
            default -> y < 0 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
        };
    }

    public static synchronized void reconfigure(boolean shouldEnable) {
        if (shouldEnable && executor == null) {
            int threads = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 4);
            ThreadPoolExecutor pool = new ThreadPoolExecutor(
                threads,
                threads,
                30L,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(WORKER_QUEUE_CAPACITY),
                task -> {
                    Thread thread = new Thread(task, "Ulyx AntiXray LoS Worker - #" + WORKER_ID.incrementAndGet());
                    thread.setDaemon(true);
                    return thread;
                }
            );
            pool.allowCoreThreadTimeOut(true);
            executor = pool;
        } else if (!shouldEnable && executor != null) {
            ThreadPoolExecutor previous = executor;
            executor = null;
            previous.shutdownNow();
        }
    }

    public static void shutdown() {
        reconfigure(false);
        SESSIONS.clear();
        while (PLAYER_REF_QUEUE.poll() != null) {
            // drain queue
        }
    }

    private static void drainDisconnectedSessions() {
        Reference<? extends ServerPlayer> polled;
        while ((polled = PLAYER_REF_QUEUE.poll()) != null) {
            if (polled instanceof TrackedPlayerRef tracked) {
                PlayerSession removed = SESSIONS.remove(tracked.uuid);
                if (removed != null) {
                    removed.invalidateOnQuit();
                }
            }
        }
        if ((SWEEP_COUNTER.incrementAndGet() & 255) == 0) {
            for (var entry : SESSIONS.entrySet()) {
                PlayerSession s = entry.getValue();
                ServerPlayer p = s.boundPlayer();
                if (p != null && (p.hasDisconnected() || p.isRemoved())) {
                    if (SESSIONS.remove(entry.getKey(), s)) {
                        s.invalidateOnQuit();
                    }
                }
            }
        }
    }

    private static final class TrackedPlayerRef extends WeakReference<ServerPlayer> {
        final UUID uuid;

        TrackedPlayerRef(UUID uuid, ServerPlayer referent) {
            super(referent, PLAYER_REF_QUEUE);
            this.uuid = uuid;
        }
    }

    public static boolean isWorkerRunning() {
        return executor != null;
    }

    /**
     * Hook called from {@code ServerPlayer#disconnect()} on player quit.
     */
    public static void onPlayerDisconnect(ServerPlayer player) {
        if (player == null) {
            return;
        }
        PlayerSession removed = SESSIONS.remove(player.getUUID());
        if (removed != null) {
            removed.invalidateOnQuit();
        }
    }

    /**
     * Minimal Folia-safe hook called once per tick at the end of {@code ServerPlayer#tick()}
     * on the player's owning region thread.
     */
    public static void onPlayerTick(ServerPlayer player) {
        if (player == null) {
            return;
        }
        boolean enabled = UlyxConfig.isAntiXrayLineOfSightEnabledFast();
        UUID uuid = player.getUUID();
        if (!enabled) {
            if (!SESSIONS.isEmpty()) {
                drainDisconnectedSessions();
            }
            PlayerSession existing = SESSIONS.get(uuid);
            if (existing == null) {
                return; // Zero-overhead fast path when feature is disabled (default).
            }
            if (player.hasDisconnected() || player.isRemoved() || player.connection == null) {
                SESSIONS.remove(uuid, existing);
                existing.invalidateOnQuit();
                return;
            }
            ServerPlayerWorldView view = new ServerPlayerWorldView(player);
            existing.failOpenAndReset(view);
            SESSIONS.remove(uuid, existing);
            return;
        }

        drainDisconnectedSessions();
        if (player.hasDisconnected() || player.isRemoved() || player.connection == null) {
            PlayerSession removed = SESSIONS.remove(uuid);
            if (removed != null) {
                removed.invalidateOnQuit();
            }
            return;
        }

        ThreadPoolExecutor pool = executor;
        if (pool == null) {
            reconfigure(true);
            pool = executor;
        }

        PlayerSession session = SESSIONS.computeIfAbsent(uuid, id -> new PlayerSession(new TrackedPlayerRef(id, player)));
        session.rebindIfReplaced(uuid, player);
        UlyxConfig.LineOfSightConfig cfg = UlyxConfig.antiXrayLineOfSightFast();
        ServerPlayerWorldView view = new ServerPlayerWorldView(player);
        session.tick(
            view,
            player.getX(),
            player.getEyeY(),
            player.getZ(),
            player.tickCount,
            cfg.enabled(),
            cfg.radius(),
            cfg.maxMicrosPerTick() * 1000L,
            cfg.raysPerBlock(),
            DEFAULT_MAX_WORKER_DELAY_TICKS,
            pool,
            System::nanoTime
        );
    }

    /**
     * Provider of loaded, owned, and client-sent chunk sections for {@link #captureFromSections}.
     */
    @FunctionalInterface
    public interface SectionProvider {
        LevelChunkSection @Nullable [] getChunkSections(int chunkX, int chunkZ);
    }

    /**
     * Captures an {@link ImmutableOcclusionVolume} directly from {@link LevelChunkSection}s
     * within {@code budgetNanos} on the owning thread.
     *
     * @return immutable snapshot, or {@code null} if {@code budgetExceededOut[0]} was tripped
     *         (caller immediately fails open) or if no candidate Y-levels exist in range.
     */
    public static @Nullable ImmutableOcclusionVolume captureFromSections(
        long epoch,
        double eyeX,
        double eyeY,
        double eyeZ,
        int configuredRadius,
        int worldMinY,
        int worldMaxYInclusive,
        int maxBlockHeight,
        HiddenBlocksTable hiddenTable,
        SectionProvider sectionProvider,
        long budgetNanos,
        LongSupplier nanoClock,
        boolean[] budgetExceededOut
    ) {
        budgetExceededOut[0] = false;
        long startNanos = nanoClock.getAsLong();
        long deadlineNanos = budgetNanos <= 0L ? Long.MIN_VALUE : startNanos + budgetNanos;
        if (budgetNanos <= 0L) {
            budgetExceededOut[0] = true;
            return null;
        }

        int r = Math.clamp(configuredRadius, 1, MAX_ALLOWED_RADIUS);
        int eyeBx = Mth.floor(eyeX);
        int eyeBy = Mth.floor(eyeY);
        int eyeBz = Mth.floor(eyeZ);

        int effectiveMaxHeight = (maxBlockHeight >> 4) << 4;
        int candMinX = eyeBx - r;
        int candMaxX = eyeBx + r;
        int candMinZ = eyeBz - r;
        int candMaxZ = eyeBz + r;
        int candMinY = Math.max(worldMinY, eyeBy - r);
        int candMaxY = Math.min(worldMaxYInclusive, Math.min(eyeBy + r, effectiveMaxHeight - 1));
        if (candMinY > candMaxY) {
            // Player is entirely above maxBlockHeight + radius; return an empty volume so any old masks clear cleanly.
            return new ImmutableOcclusionVolume(
                epoch, eyeBx, Math.clamp(eyeBy, worldMinY, worldMaxYInclusive), eyeBz,
                1, 1, 1, eyeX, eyeY, eyeZ, r, new long[1], new int[0], new int[0]
            );
        }

        int clampedEyeY = Math.clamp(eyeBy, worldMinY, worldMaxYInclusive);
        int volMinX = candMinX - 1;
        int volMaxX = candMaxX + 1;
        int volMinZ = candMinZ - 1;
        int volMaxZ = candMaxZ + 1;
        int volMinY = Math.max(worldMinY, Math.min(candMinY - 1, clampedEyeY));
        int volMaxY = Math.min(worldMaxYInclusive, Math.max(candMaxY + 1, clampedEyeY));

        int sizeX = volMaxX - volMinX + 1;
        int sizeY = volMaxY - volMinY + 1;
        int sizeZ = volMaxZ - volMinZ + 1;
        long totalVoxels = (long) sizeX * (long) sizeY * (long) sizeZ;
        long[] occluderBits = new long[(int) ((totalVoxels + 63L) >>> 6)];

        int worldMinSecY = worldMinY >> 4;
        int minChunkX = volMinX >> 4;
        int maxChunkX = volMaxX >> 4;
        int minChunkZ = volMinZ >> 4;
        int maxChunkZ = volMaxZ >> 4;
        int minSecY = volMinY >> 4;
        int maxSecY = volMaxY >> 4;

        int gridSizeX = maxChunkX - minChunkX + 1;
        int gridSizeY = maxSecY - minSecY + 1;
        int gridSizeZ = maxChunkZ - minChunkZ + 1;
        int totalSections = gridSizeX * gridSizeY * gridSizeZ;

        LevelChunkSection[] capturedSections = new LevelChunkSection[totalSections];
        byte[] sectionModes = new byte[totalSections];
        boolean[] sectionHasHidden = new boolean[totalSections];

        Predicate<BlockState> nonOccluderPred = BlockTables.NON_OCCLUDER_PREDICATE;
        Predicate<BlockState> hiddenPred = hiddenTable.sectionPredicate;
        int activeSphereRadius = r + 4;
        int activeSphereSq = activeSphereRadius * activeSphereRadius;

        // Pass 1: Lightweight palette classification per 16x16x16 section (culling outer cube corners beyond r + 4).
        for (int gcz = 0; gcz < gridSizeZ; gcz++) {
            int cz = minChunkZ + gcz;
            int chunkWorldZ = cz << 4;
            int cdz = eyeBz < chunkWorldZ ? (chunkWorldZ - eyeBz) : (eyeBz > chunkWorldZ + 15 ? (eyeBz - (chunkWorldZ + 15)) : 0);
            int cdzSq = cdz * cdz;
            if (cdzSq > activeSphereSq) {
                continue;
            }
            for (int gcx = 0; gcx < gridSizeX; gcx++) {
                int cx = minChunkX + gcx;
                int chunkWorldX = cx << 4;
                int cdx = eyeBx < chunkWorldX ? (chunkWorldX - eyeBx) : (eyeBx > chunkWorldX + 15 ? (eyeBx - (chunkWorldX + 15)) : 0);
                int cdxzSq = cdzSq + cdx * cdx;
                if (cdxzSq > activeSphereSq) {
                    continue;
                }
                if (nanoClock.getAsLong() >= deadlineNanos) {
                    budgetExceededOut[0] = true;
                    return null;
                }
                LevelChunkSection[] chunkSections = sectionProvider.getChunkSections(cx, cz);
                if (chunkSections == null) {
                    continue;
                }
                boolean chunkOverlapsCandidates = (chunkWorldX + 15 >= candMinX && chunkWorldX <= candMaxX
                    && chunkWorldZ + 15 >= candMinZ && chunkWorldZ <= candMaxZ);

                for (int gsy = 0; gsy < gridSizeY; gsy++) {
                    int sy = minSecY + gsy;
                    int secWorldY = sy << 4;
                    int cdy = eyeBy < secWorldY ? (secWorldY - eyeBy) : (eyeBy > secWorldY + 15 ? (eyeBy - (secWorldY + 15)) : 0);
                    if (cdxzSq + cdy * cdy > activeSphereSq) {
                        continue;
                    }
                    int secArrayIdx = sy - worldMinSecY;
                    if (secArrayIdx < 0 || secArrayIdx >= chunkSections.length) {
                        continue;
                    }
                    LevelChunkSection sec = chunkSections[secArrayIdx];
                    int flatSecIdx = (gsy * gridSizeZ + gcz) * gridSizeX + gcx;
                    if (sec == null || sec.hasOnlyAir()) {
                        sectionModes[flatSecIdx] = SEC_EMPTY;
                        continue;
                    }
                    capturedSections[flatSecIdx] = sec;
                    PalettedContainer<BlockState> states = sec.getStates();
                    boolean allOccluders = !states.maybeHas(nonOccluderPred);
                    sectionModes[flatSecIdx] = allOccluders ? SEC_ALL_OCCLUDERS : SEC_MIXED;
                    if (chunkOverlapsCandidates && secWorldY + 15 >= candMinY && secWorldY <= candMaxY) {
                        sectionHasHidden[flatSecIdx] = states.maybeHas(hiddenPred);
                    }
                }
            }
        }

        boolean[] occludesTable = BlockTables.OCCLUDES_BY_ID;
        boolean[] hiddenById = hiddenTable.hiddenByStateId;
        boolean hidesHostRock = hiddenTable.hidesCommonHostRock;
        BlockState airState = BlockTables.AIR_STATE;
        BlockState caveAirState = BlockTables.CAVE_AIR_STATE;
        BlockState stoneState = BlockTables.STONE_STATE;
        BlockState deepslateState = BlockTables.DEEPSLATE_STATE;
        BlockState netherrackState = BlockTables.NETHERRACK_STATE;
        BlockState endStoneState = BlockTables.END_STONE_STATE;
        int radiusSq = r * r;

        int[] rawCandPos = new int[64];
        int[] rawCandState = new int[64];
        int rawCandCount = 0;

        // Pass 2: Populate occluderBits (using 64-bit span fills for ALL_OCCLUDERS sections)
        // and gather raw hidden-block candidates inside spherical radius.
        for (int gsy = 0; gsy < gridSizeY; gsy++) {
            int sy = minSecY + gsy;
            int secWorldY = sy << 4;
            int yStart = Math.max(volMinY, secWorldY);
            int yEnd = Math.min(volMaxY, secWorldY + 15);
            int localYMin = yStart & 15;
            int localYMax = yEnd & 15;

            for (int gcz = 0; gcz < gridSizeZ; gcz++) {
                int cz = minChunkZ + gcz;
                int chunkWorldZ = cz << 4;
                int zStart = Math.max(volMinZ, chunkWorldZ);
                int zEnd = Math.min(volMaxZ, chunkWorldZ + 15);
                int localZMin = zStart & 15;
                int localZMax = zEnd & 15;

                for (int gcx = 0; gcx < gridSizeX; gcx++) {
                    int flatSecIdx = (gsy * gridSizeZ + gcz) * gridSizeX + gcx;
                    byte mode = sectionModes[flatSecIdx];
                    if (mode == SEC_UNAVAILABLE || mode == SEC_EMPTY) {
                        continue;
                    }
                    if (nanoClock.getAsLong() >= deadlineNanos) {
                        budgetExceededOut[0] = true;
                        return null;
                    }

                    int cx = minChunkX + gcx;
                    int chunkWorldX = cx << 4;
                    int xStart = Math.max(volMinX, chunkWorldX);
                    int xEnd = Math.min(volMaxX, chunkWorldX + 15);
                    int localXMin = xStart & 15;
                    int localXMax = xEnd & 15;
                    int xSpanCount = localXMax - localXMin + 1;
                    int volLxBase = xStart - volMinX;
                    boolean hasHidden = sectionHasHidden[flatSecIdx];
                    LevelChunkSection sec = capturedSections[flatSecIdx];
                    PalettedContainer<BlockState> states = sec.getStates();

                    if (mode == SEC_ALL_OCCLUDERS) {
                        for (int ly = localYMin; ly <= localYMax; ly++) {
                            int volLy = (secWorldY + ly) - volMinY;
                            int yRowOffset = volLy * sizeZ;
                            for (int lz = localZMin; lz <= localZMax; lz++) {
                                int volLz = (chunkWorldZ + lz) - volMinZ;
                                int startBit = (yRowOffset + volLz) * sizeX + volLxBase;
                                ImmutableOcclusionVolume.setBitSpan(occluderBits, startBit, xSpanCount);
                            }
                        }

                        if (!hasHidden) {
                            continue;
                        }

                        // Interior voxels (1..14)^3 of an ALL_OCCLUDERS section have 6 solid neighbors;
                        // only faces bordering a non-ALL_OCCLUDERS neighbor section can be air-exposed!
                        boolean checkNegX = gcx == 0 || sectionModes[flatSecIdx - 1] != SEC_ALL_OCCLUDERS;
                        boolean checkPosX = gcx + 1 >= gridSizeX || sectionModes[flatSecIdx + 1] != SEC_ALL_OCCLUDERS;
                        boolean checkNegZ = gcz == 0 || sectionModes[flatSecIdx - gridSizeX] != SEC_ALL_OCCLUDERS;
                        boolean checkPosZ = gcz + 1 >= gridSizeZ || sectionModes[flatSecIdx + gridSizeX] != SEC_ALL_OCCLUDERS;
                        int yStride = gridSizeZ * gridSizeX;
                        boolean checkNegY = gsy == 0 || sectionModes[flatSecIdx - yStride] != SEC_ALL_OCCLUDERS;
                        boolean checkPosY = gsy + 1 >= gridSizeY || sectionModes[flatSecIdx + yStride] != SEC_ALL_OCCLUDERS;

                        if (!checkNegX && !checkPosX && !checkNegY && !checkPosY && !checkNegZ && !checkPosZ) {
                            continue;
                        }

                        int cYMin = Math.max(localYMin, candMinY - secWorldY);
                        int cYMax = Math.min(localYMax, candMaxY - secWorldY);
                        int cZMin = Math.max(localZMin, candMinZ - chunkWorldZ);
                        int cZMax = Math.min(localZMax, candMaxZ - chunkWorldZ);
                        int cXMin = Math.max(localXMin, candMinX - chunkWorldX);
                        int cXMax = Math.min(localXMax, candMaxX - chunkWorldX);

                        for (int ly = cYMin; ly <= cYMax; ly++) {
                            boolean yFace = (ly == 0 && checkNegY) || (ly == 15 && checkPosY);
                            int wy = secWorldY + ly;
                            int dy = wy - eyeBy;
                            int dySq = dy * dy;
                            if (dySq > radiusSq) {
                                continue;
                            }
                            for (int lz = cZMin; lz <= cZMax; lz++) {
                                boolean yzFace = yFace || (lz == 0 && checkNegZ) || (lz == 15 && checkPosZ);
                                int wz = chunkWorldZ + lz;
                                int dz = wz - eyeBz;
                                int dyzSq = dySq + dz * dz;
                                if (dyzSq > radiusSq) {
                                    continue;
                                }
                                int yzIdx = (ly << 8) | (lz << 4);
                                for (int lx = cXMin; lx <= cXMax; lx++) {
                                    if (!yzFace && !(lx == 0 && checkNegX) && !(lx == 15 && checkPosX)) {
                                        continue;
                                    }
                                    int wx = chunkWorldX + lx;
                                    int dx = wx - eyeBx;
                                    if (dyzSq + dx * dx > radiusSq) {
                                        continue;
                                    }
                                    int stateId = Block.getId(states.get(yzIdx | lx));
                                    if (stateId >= 0 && stateId < hiddenById.length && hiddenById[stateId]) {
                                        if (rawCandCount == rawCandPos.length) {
                                            int nextCap = rawCandPos.length << 1;
                                            rawCandPos = Arrays.copyOf(rawCandPos, nextCap);
                                            rawCandState = Arrays.copyOf(rawCandState, nextCap);
                                        }
                                        rawCandPos[rawCandCount] = ImmutableOcclusionVolume.packLocal(
                                            wx - volMinX, wy - volMinY, wz - volMinZ
                                        );
                                        rawCandState[rawCandCount] = stateId;
                                        rawCandCount++;
                                    }
                                }
                            }
                        }
                    } else {
                        // SEC_MIXED: walk X innermost matching both PalettedContainer and occluderBits layout.
                        for (int ly = localYMin; ly <= localYMax; ly++) {
                            int wy = secWorldY + ly;
                            int volLy = wy - volMinY;
                            boolean yInCand = hasHidden && wy >= candMinY && wy <= candMaxY;
                            int dy = wy - eyeBy;
                            int dySq = dy * dy;
                            if (yInCand && dySq > radiusSq) {
                                yInCand = false;
                            }
                            int yRowOffset = volLy * sizeZ;
                            int secYOffset = ly << 8;

                            for (int lz = localZMin; lz <= localZMax; lz++) {
                                int wz = chunkWorldZ + lz;
                                int volLz = wz - volMinZ;
                                boolean yzInCand = yInCand && wz >= candMinZ && wz <= candMaxZ;
                                int dz = wz - eyeBz;
                                int dyzSq = dySq + dz * dz;
                                if (yzInCand && dyzSq > radiusSq) {
                                    yzInCand = false;
                                }
                                int rowBitBase = (yRowOffset + volLz) * sizeX + volLxBase;
                                int secYZOffset = secYOffset | (lz << 4);
                                long rowMask = 0L;

                                for (int lx = localXMin; lx <= localXMax; lx++) {
                                    BlockState state = states.get(secYZOffset | lx);
                                    if (state == airState || state == caveAirState) {
                                        continue;
                                    }
                                    if (!hidesHostRock
                                        && (state == stoneState || state == deepslateState || state == netherrackState || state == endStoneState)) {
                                        rowMask |= (1L << (lx - localXMin));
                                        continue;
                                    }
                                    if (!yzInCand && !state.canOcclude()) {
                                        continue;
                                    }
                                    int stateId = Block.getId(state);
                                    if (stateId >= 0 && stateId < occludesTable.length && occludesTable[stateId]) {
                                        rowMask |= (1L << (lx - localXMin));
                                    }
                                    if (yzInCand && stateId >= 0 && stateId < hiddenById.length && hiddenById[stateId]) {
                                        int wx = chunkWorldX + lx;
                                        if (wx >= candMinX && wx <= candMaxX) {
                                            int dx = wx - eyeBx;
                                            if (dyzSq + dx * dx <= radiusSq) {
                                                int volLx = wx - volMinX;
                                                if (rawCandCount == rawCandPos.length) {
                                                    int nextCap = rawCandPos.length << 1;
                                                    rawCandPos = Arrays.copyOf(rawCandPos, nextCap);
                                                    rawCandState = Arrays.copyOf(rawCandState, nextCap);
                                                }
                                                rawCandPos[rawCandCount] = ImmutableOcclusionVolume.packLocal(volLx, volLy, volLz);
                                                rawCandState[rawCandCount] = stateId;
                                                rawCandCount++;
                                            }
                                        }
                                    }
                                }
                                if (rowMask != 0L) {
                                    ImmutableOcclusionVolume.orBitMask(occluderBits, rowBitBase, rowMask, xSpanCount);
                                }
                            }
                        }
                    }
                }
            }
        }

        if (nanoClock.getAsLong() >= deadlineNanos) {
            budgetExceededOut[0] = true;
            return null;
        }

        // Pass 3: Keep only candidates exposed to at least one non-occluder neighbor
        // (buried ores surrounded by 6 full-cube occluders are already hidden by Paper's chunk engine).
        int[] keptPos = new int[rawCandCount];
        int[] keptStates = new int[rawCandCount];
        int keptCount = 0;
        for (int i = 0; i < rawCandCount; i++) {
            int packed = rawCandPos[i];
            int lx = ImmutableOcclusionVolume.unpackLocalX(packed);
            int ly = ImmutableOcclusionVolume.unpackLocalY(packed);
            int lz = ImmutableOcclusionVolume.unpackLocalZ(packed);
            if (ImmutableOcclusionVolume.hasNonOccluderNeighbor(occluderBits, sizeX, sizeY, sizeZ, lx, ly, lz)) {
                keptPos[keptCount] = packed;
                keptStates[keptCount] = rawCandState[i];
                keptCount++;
            }
        }

        if (keptCount != keptPos.length) {
            keptPos = Arrays.copyOf(keptPos, keptCount);
            keptStates = Arrays.copyOf(keptStates, keptCount);
        }

        return new ImmutableOcclusionVolume(
            epoch,
            volMinX,
            volMinY,
            volMinZ,
            sizeX,
            sizeY,
            sizeZ,
            eyeX,
            eyeY,
            eyeZ,
            r,
            occluderBits,
            keptPos,
            keptStates
        );
    }

    /**
     * Owning-thread world adapter abstraction so the complete lifecycle, epoch checks,
     * race rejections, and fail-open transitions can be deterministically verified in regression tests.
     */
    public interface WorldView {
        Object dimensionToken();

        boolean isWorldAntiXrayEnabled();

        int maxBlockHeight();

        boolean shouldBypassPlayer();

        BlockState disguiseFor(int y);

        boolean isChunkAccessibleAndSent(int chunkX, int chunkZ);

        @Nullable BlockState getLoadedBlockState(int x, int y, int z);

        @Nullable ImmutableOcclusionVolume captureVolume(
            long epoch,
            double eyeX,
            double eyeY,
            double eyeZ,
            int radius,
            long budgetNanos,
            LongSupplier nanoClock,
            boolean[] budgetExceededOut
        );

        void sendBlockUpdate(int x, int y, int z, BlockState state, boolean includeBlockEntityData);
    }

    /**
     * Production Folia-safe {@link WorldView} backed by a live {@link ServerPlayer} on its owning region thread.
     */
    private static final class ServerPlayerWorldView implements WorldView {
        private final ServerPlayer player;
        private final ServerLevel level;
        private final WorldConfiguration.Anticheat.AntiXray antiXray;
        private final RegionizedPlayerChunkLoader chunkLoader;
        private final World.Environment environment;

        ServerPlayerWorldView(ServerPlayer player) {
            this.player = player;
            this.level = player.level();
            this.antiXray = this.level.paperConfig().anticheat.antiXray;
            this.chunkLoader = this.level.moonrise$getPlayerChunkLoader();
            this.environment = this.level.getWorld().getEnvironment();
        }

        @Override
        public Object dimensionToken() {
            return this.level.dimension();
        }

        @Override
        public boolean isWorldAntiXrayEnabled() {
            return this.antiXray.enabled;
        }

        @Override
        public int maxBlockHeight() {
            return this.antiXray.maxBlockHeight;
        }

        @Override
        public boolean shouldBypassPlayer() {
            return this.antiXray.usePermission && this.player.getBukkitEntity().hasPermission("paper.antixray.bypass");
        }

        @Override
        public BlockState disguiseFor(int y) {
            return disguiseBlockState(this.environment, y);
        }

        @Override
        public boolean isChunkAccessibleAndSent(int chunkX, int chunkZ) {
            return TickThread.isTickThreadFor(this.level, chunkX, chunkZ)
                && this.chunkLoader.isChunkSent(this.player, chunkX, chunkZ)
                && this.level.moonrise$getFullChunkIfLoaded(chunkX, chunkZ) != null;
        }

        @Override
        public @Nullable BlockState getLoadedBlockState(int x, int y, int z) {
            if (y < this.level.getMinY() || y > this.level.getMaxY()) {
                return null;
            }
            int cx = x >> 4;
            int cz = z >> 4;
            if (!TickThread.isTickThreadFor(this.level, cx, cz) || !this.chunkLoader.isChunkSent(this.player, cx, cz)) {
                return null;
            }
            LevelChunk chunk = this.level.moonrise$getFullChunkIfLoaded(cx, cz);
            if (chunk == null) {
                return null;
            }
            LevelChunkSection[] sections = chunk.getSections();
            int secIdx = (y >> 4) - WorldUtil.getMinSection(this.level);
            if (secIdx < 0 || secIdx >= sections.length) {
                return null;
            }
            LevelChunkSection section = sections[secIdx];
            if (section == null || section.hasOnlyAir()) {
                return Blocks.AIR.defaultBlockState();
            }
            return section.getStates().get(((y & 15) << 8) | ((z & 15) << 4) | (x & 15));
        }

        @Override
        public @Nullable ImmutableOcclusionVolume captureVolume(
            long epoch,
            double eyeX,
            double eyeY,
            double eyeZ,
            int radius,
            long budgetNanos,
            LongSupplier nanoClock,
            boolean[] budgetExceededOut
        ) {
            HiddenBlocksTable hiddenTable = hiddenBlocksTableFor(this.antiXray.hiddenBlocks);
            SectionProvider provider = (cx, cz) -> {
                if (!TickThread.isTickThreadFor(this.level, cx, cz) || !this.chunkLoader.isChunkSent(this.player, cx, cz)) {
                    return null;
                }
                LevelChunk chunk = this.level.moonrise$getFullChunkIfLoaded(cx, cz);
                return chunk == null ? null : chunk.getSections();
            };
            return captureFromSections(
                epoch,
                eyeX,
                eyeY,
                eyeZ,
                radius,
                this.level.getMinY(),
                this.level.getMaxY(),
                this.antiXray.maxBlockHeight,
                hiddenTable,
                provider,
                budgetNanos,
                nanoClock,
                budgetExceededOut
            );
        }

        @Override
        public void sendBlockUpdate(int x, int y, int z, BlockState state, boolean includeBlockEntityData) {
            if (this.player.connection == null || this.player.hasDisconnected()) {
                return;
            }
            BlockPos pos = new BlockPos(x, y, z);
            this.player.connection.send(new ClientboundBlockUpdatePacket(pos, state));
            if (includeBlockEntityData && state.hasBlockEntity()) {
                BlockEntity blockEntity = this.level.getBlockEntity(pos);
                if (blockEntity != null) {
                    Packet<?> updatePacket = blockEntity.getUpdatePacket();
                    if (updatePacket != null) {
                        this.player.connection.send(updatePacket);
                    }
                }
            }
        }
    }

    /**
     * Per-player state machine mutated exclusively on the player's owning thread.
     * Cross-thread handoff with the daemon worker uses ONLY {@link #workerInFlight}
     * and {@link #completedResult}.
     */
    public static final class PlayerSession {
        private final LongOpenHashSet maskedPositions = new LongOpenHashSet();
        private final AtomicBoolean workerInFlight = new AtomicBoolean(false);
        private final AtomicReference<VoxelRayCaster.@Nullable RayCastResult> completedResult = new AtomicReference<>();

        private volatile @Nullable TrackedPlayerRef playerRef;
        private @Nullable Object lastDimensionToken;
        private long epoch = 1L;
        private long awaitingEpoch = -1L;
        private int submittedTick;
        private int lastCaptureTick = Integer.MIN_VALUE;
        private double lastCaptureEyeX = Double.NaN;
        private double lastCaptureEyeY = Double.NaN;
        private double lastCaptureEyeZ = Double.NaN;
        private double lastAppliedEyeX = Double.NaN;
        private double lastAppliedEyeY = Double.NaN;
        private double lastAppliedEyeZ = Double.NaN;
        private boolean hasValidAppliedSnapshot;
        private int failOpenCooldownUntilTick = Integer.MIN_VALUE;
        public static final int FAIL_OPEN_COOLDOWN_TICKS = 20;

        public PlayerSession() {
            this(null);
        }

        PlayerSession(@Nullable TrackedPlayerRef playerRef) {
            this.playerRef = playerRef;
        }

        @Nullable ServerPlayer boundPlayer() {
            TrackedPlayerRef ref = this.playerRef;
            return ref == null ? null : ref.get();
        }

        void rebindIfReplaced(UUID uuid, ServerPlayer current) {
            TrackedPlayerRef ref = this.playerRef;
            if (ref == null || ref.get() != current) {
                this.playerRef = new TrackedPlayerRef(uuid, current);
            }
        }

        public int maskedCount() {
            return this.maskedPositions.size();
        }

        public long currentEpoch() {
            return this.epoch;
        }

        public boolean isMasked(int x, int y, int z) {
            return this.maskedPositions.contains(ImmutableOcclusionVolume.packWorldPos(x, y, z));
        }

        void invalidateOnQuit() {
            this.epoch++;
            this.awaitingEpoch = -1L;
            this.completedResult.set(null);
            this.maskedPositions.clear();
            this.hasValidAppliedSnapshot = false;
            this.failOpenCooldownUntilTick = Integer.MIN_VALUE;
        }

        /**
         * Immediately restores all currently disguised blocks to their real live {@code BlockState}
         * and invalidates any in-flight worker result.
         */
        public void failOpenAndReset(WorldView view) {
            this.epoch++;
            this.awaitingEpoch = -1L;
            this.completedResult.set(null);
            this.hasValidAppliedSnapshot = false;
            this.lastCaptureEyeX = Double.NaN;
            if (this.maskedPositions.isEmpty()) {
                return;
            }
            LongIterator iter = this.maskedPositions.iterator();
            while (iter.hasNext()) {
                long packed = iter.nextLong();
                int bx = ImmutableOcclusionVolume.unpackWorldX(packed);
                int by = ImmutableOcclusionVolume.unpackWorldY(packed);
                int bz = ImmutableOcclusionVolume.unpackWorldZ(packed);
                BlockState live = view.getLoadedBlockState(bx, by, bz);
                if (live != null) {
                    view.sendBlockUpdate(bx, by, bz, live, true);
                }
            }
            this.maskedPositions.clear();
        }

        public void tick(
            WorldView view,
            double eyeX,
            double eyeY,
            double eyeZ,
            int currentTick,
            boolean featureEnabled,
            int radius,
            long budgetNanos,
            int raysPerBlock,
            int maxWorkerDelayTicks,
            @Nullable Executor workerExecutor,
            LongSupplier nanoClock
        ) {
            // 1. Dimension change -> client received RespawnPacket (new world chunks); drop stale masks immediately.
            Object dim = view.dimensionToken();
            if (this.lastDimensionToken != null && !this.lastDimensionToken.equals(dim)) {
                this.lastDimensionToken = dim;
                this.epoch++;
                this.awaitingEpoch = -1L;
                this.completedResult.set(null);
                this.maskedPositions.clear();
                this.hasValidAppliedSnapshot = false;
                this.lastCaptureEyeX = Double.NaN;
                this.failOpenCooldownUntilTick = Integer.MIN_VALUE;
            } else {
                this.lastDimensionToken = dim;
            }

            // 2. Immediate fail-open on disable, world anti-xray off, bypass permission, or missing executor.
            if (!featureEnabled || !view.isWorldAntiXrayEnabled() || view.shouldBypassPlayer() || workerExecutor == null) {
                this.failOpenAndReset(view);
                return;
            }

            // 3. Immediate fail-open if player moved rapidly past active mask drift tolerance (teleport / pearl / elytra).
            if (!this.maskedPositions.isEmpty() && !Double.isNaN(this.lastAppliedEyeX)) {
                double driftSq = distSq(eyeX, eyeY, eyeZ, this.lastAppliedEyeX, this.lastAppliedEyeY, this.lastAppliedEyeZ);
                if (driftSq > MAX_ACTIVE_MASK_DRIFT_BLOCKS * MAX_ACTIVE_MASK_DRIFT_BLOCKS) {
                    this.failOpenAndReset(view);
                }
            }

            // 4. Drain completed worker result if present.
            VoxelRayCaster.RayCastResult ready = this.completedResult.getAndSet(null);
            if (ready != null) {
                if (ready.epoch() == this.epoch) {
                    this.awaitingEpoch = -1L;
                    double snapshotDriftSq = distSq(eyeX, eyeY, eyeZ, ready.eyeX(), ready.eyeY(), ready.eyeZ());
                    if (snapshotDriftSq > MAX_SNAPSHOT_APPLY_DRIFT_BLOCKS * MAX_SNAPSHOT_APPLY_DRIFT_BLOCKS) {
                        // Player moved too fast while worker was ray-casting -> fail-open!
                        this.failOpenAndReset(view);
                    } else {
                        this.applyVerifiedResult(view, ready, eyeX, eyeY, eyeZ);
                        this.lastAppliedEyeX = ready.eyeX();
                        this.lastAppliedEyeY = ready.eyeY();
                        this.lastAppliedEyeZ = ready.eyeZ();
                        this.hasValidAppliedSnapshot = true;
                    }
                }
            } else if (this.awaitingEpoch == this.epoch) {
                // 5. Worker still running for our current epoch -> check timeout / stall fail-open.
                if (currentTick - this.submittedTick > maxWorkerDelayTicks) {
                    this.failOpenAndReset(view);
                    this.failOpenCooldownUntilTick = currentTick + FAIL_OPEN_COOLDOWN_TICKS;
                }
                return;
            }

            // 6. Decide if a fresh snapshot is due on this tick.
            if (this.workerInFlight.get()) {
                // Previous abandoned worker task has not exited yet; if we have active masks and waited too long, fail open.
                if (!this.maskedPositions.isEmpty() && currentTick - this.submittedTick > maxWorkerDelayTicks) {
                    this.failOpenAndReset(view);
                    this.failOpenCooldownUntilTick = currentTick + FAIL_OPEN_COOLDOWN_TICKS;
                }
                return;
            }

            if (currentTick < this.failOpenCooldownUntilTick) {
                return;
            }

            boolean movedEnough = Double.isNaN(this.lastCaptureEyeX)
                || distSq(eyeX, eyeY, eyeZ, this.lastCaptureEyeX, this.lastCaptureEyeY, this.lastCaptureEyeZ) >= MIN_MOVEMENT_RESCAN_DIST_SQ;
            boolean periodicDue = (currentTick - this.lastCaptureTick) >= STATIONARY_REFRESH_INTERVAL_TICKS;
            if (this.hasValidAppliedSnapshot && !movedEnough && !periodicDue) {
                return;
            }

            // 7. Capture bounded immutable snapshot on the owning thread.
            boolean[] budgetExceeded = new boolean[1];
            long snapshotEpoch = ++this.epoch;
            ImmutableOcclusionVolume volume = view.captureVolume(
                snapshotEpoch,
                eyeX,
                eyeY,
                eyeZ,
                Math.clamp(radius, 1, MAX_ALLOWED_RADIUS),
                budgetNanos,
                nanoClock,
                budgetExceeded
            );

            if (budgetExceeded[0] || volume == null) {
                // Hard microsecond budget exceeded -> fail-open immediately with 20-tick cooldown!
                this.failOpenAndReset(view);
                this.failOpenCooldownUntilTick = currentTick + FAIL_OPEN_COOLDOWN_TICKS;
                return;
            }

            this.lastCaptureTick = currentTick;
            this.lastCaptureEyeX = eyeX;
            this.lastCaptureEyeY = eyeY;
            this.lastCaptureEyeZ = eyeZ;

            // Fast path when 0 exposed hidden-blocks candidates exist in the volume.
            if (volume.candidateCount() == 0) {
                if (!this.maskedPositions.isEmpty()) {
                    this.restoreAllMasked(view);
                }
                this.lastAppliedEyeX = eyeX;
                this.lastAppliedEyeY = eyeY;
                this.lastAppliedEyeZ = eyeZ;
                this.hasValidAppliedSnapshot = true;
                return;
            }

            // 8. Submit pure-primitive volume to daemon worker thread without blocking.
            if (!this.workerInFlight.compareAndSet(false, true)) {
                this.failOpenAndReset(view);
                return;
            }
            this.awaitingEpoch = snapshotEpoch;
            this.submittedTick = currentTick;
            int clampedRays = Math.clamp(raysPerBlock, VoxelRayCaster.MIN_RAYS_PER_BLOCK, VoxelRayCaster.MAX_RAYS_PER_BLOCK);
            try {
                workerExecutor.execute(() -> {
                    try {
                        if (this.epoch != snapshotEpoch) {
                            return;
                        }
                        VoxelRayCaster.RayCastResult computed = VoxelRayCaster.evaluate(volume, clampedRays);
                        if (this.epoch == snapshotEpoch) {
                            this.completedResult.set(computed);
                        }
                    } finally {
                        this.workerInFlight.set(false);
                    }
                });
            } catch (RejectedExecutionException rejected) {
                this.workerInFlight.set(false);
                this.failOpenAndReset(view);
                this.failOpenCooldownUntilTick = currentTick + FAIL_OPEN_COOLDOWN_TICKS;
            }
        }

        private void applyVerifiedResult(
            WorldView view,
            VoxelRayCaster.RayCastResult result,
            double currentEyeX,
            double currentEyeY,
            double currentEyeZ
        ) {
            int count = result.candidateCount();
            LongOpenHashSet nextMasked = new LongOpenHashSet(Math.max(16, count));

            for (int i = 0; i < count; i++) {
                int bx = result.candidateWorldX(i);
                int by = result.candidateWorldY(i);
                int bz = result.candidateWorldZ(i);
                long packedWorld = ImmutableOcclusionVolume.packWorldPos(bx, by, bz);
                boolean wasMasked = this.maskedPositions.remove(packedWorld);

                BlockState liveState = view.getLoadedBlockState(bx, by, bz);
                if (liveState == null) {
                    // Chunk unloaded or no longer sent to client; drop tracking without sending stray packet.
                    continue;
                }

                int expectedStateId = result.candidateExpectedStateId(i);
                int liveStateId = Block.getId(liveState);
                if (liveStateId != expectedStateId) {
                    // Race protection A: candidate block was mined or replaced between snapshot and apply!
                    // Never overwrite the new block with a stale fake disguise OR stale ore state.
                    if (wasMasked) {
                        view.sendBlockUpdate(bx, by, bz, liveState, true);
                    }
                    continue;
                }

                boolean shouldMask = result.isOccluded(i);
                if (shouldMask && isNonFullCollisionStateId(expectedStateId)) {
                    // GrimAC / CultAC collision safety: never disguise non-full-cube blocks (e.g. chests) within 4.5 blocks.
                    double dSq = distSq(currentEyeX, currentEyeY, currentEyeZ, bx + 0.5, by + 0.5, bz + 0.5);
                    if (dSq <= NON_FULL_COLLISION_SAFE_DIST_SQ) {
                        shouldMask = false;
                    }
                }

                if (shouldMask) {
                    // Race protection B: verify every recorded blocking wall voxel is STILL an opaque full-cube occluder!
                    int bStart = result.blockerOffsetStart(i);
                    int bEnd = result.blockerOffsetEnd(i);
                    for (int b = bStart; b < bEnd; b++) {
                        int wallX = result.blockerWorldX(b);
                        int wallY = result.blockerWorldY(b);
                        int wallZ = result.blockerWorldZ(b);
                        BlockState liveWall = view.getLoadedBlockState(wallX, wallY, wallZ);
                        if (!isFullOpaqueOccluder(liveWall)) {
                            // A blocking wall block was broken/opened between snapshot and apply -> reveal immediately!
                            shouldMask = false;
                            break;
                        }
                    }
                }

                if (shouldMask) {
                    nextMasked.add(packedWorld);
                    if (!wasMasked) {
                        BlockState disguise = view.disguiseFor(by);
                        if (disguise != liveState) {
                            view.sendBlockUpdate(bx, by, bz, disguise, false);
                        }
                    }
                } else if (wasMasked) {
                    view.sendBlockUpdate(bx, by, bz, liveState, true);
                }
            }

            // Any entries remaining in maskedPositions exited the candidate set (e.g. out of radius or sealed); restore them.
            if (!this.maskedPositions.isEmpty()) {
                this.restoreAllMasked(view);
            }

            this.maskedPositions.addAll(nextMasked);
        }

        private void restoreAllMasked(WorldView view) {
            LongIterator iter = this.maskedPositions.iterator();
            while (iter.hasNext()) {
                long packed = iter.nextLong();
                int bx = ImmutableOcclusionVolume.unpackWorldX(packed);
                int by = ImmutableOcclusionVolume.unpackWorldY(packed);
                int bz = ImmutableOcclusionVolume.unpackWorldZ(packed);
                if (view.isChunkAccessibleAndSent(bx >> 4, bz >> 4)) {
                    BlockState live = view.getLoadedBlockState(bx, by, bz);
                    if (live != null) {
                        view.sendBlockUpdate(bx, by, bz, live, true);
                    }
                }
            }
            this.maskedPositions.clear();
        }

        private static double distSq(double x1, double y1, double z1, double x2, double y2, double z2) {
            double dx = x1 - x2;
            double dy = y1 - y2;
            double dz = z1 - z2;
            return dx * dx + dy * dy + dz * dz;
        }
    }
}
