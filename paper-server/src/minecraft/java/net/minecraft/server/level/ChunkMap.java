package net.minecraft.server.level;

import ca.spottedleaf.moonrise.common.PlatformHooks;
import ca.spottedleaf.moonrise.common.list.ReferenceList;
import ca.spottedleaf.moonrise.common.misc.NearbyPlayers.NearbyMapType;
import ca.spottedleaf.moonrise.common.misc.NearbyPlayers.TrackedChunk;
import ca.spottedleaf.moonrise.common.util.MoonriseConstants;
import ca.spottedleaf.moonrise.common.util.TickThread;
import ca.spottedleaf.moonrise.patches.chunk_system.io.MoonriseRegionFileIO;
import ca.spottedleaf.moonrise.patches.chunk_system.io.MoonriseRegionFileIO.RegionFileType;
import ca.spottedleaf.moonrise.patches.chunk_system.level.ChunkSystemChunkMap;
import ca.spottedleaf.moonrise.patches.chunk_system.level.chunk.ChunkData;
import ca.spottedleaf.moonrise.patches.chunk_system.level.chunk.ChunkSystemDistanceManager;
import ca.spottedleaf.moonrise.patches.chunk_system.level.entity.server.ServerEntityLookup;
import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.NewChunkHolder;
import ca.spottedleaf.moonrise.patches.entity_tracker.EntityTrackerTrackedEntity;
import com.destroystokyo.paper.event.entity.PlayerNaturallySpawnCreaturesEvent;
import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.DataFixer;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.io.IOException;
import java.io.Writer;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtException;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundChunksBiomesPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ChunkHolder.PlayerProvider;
import net.minecraft.server.level.ServerEntity.Synchronizer;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.util.CsvOutput;
import net.minecraft.util.Mth;
import net.minecraft.util.StaticCache2D;
import net.minecraft.util.Util;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.util.thread.ConsecutiveExecutor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.TicketStorage;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.ChunkType;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.entity.ChunkStatusUpdateListener;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.LegacyStructureDataHandler;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.generator.CustomChunkGenerator;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spigotmc.AsyncCatcher;
import org.spigotmc.TrackingRange;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncTracker;

public class ChunkMap extends SimpleRegionStorage implements PlayerProvider, GeneratingChunkMap, ChunkSystemChunkMap {
    private static final ChunkResult<List<ChunkAccess>> UNLOADED_CHUNK_LIST_RESULT = ChunkResult.error("Unloaded chunks found in range");
    private static final CompletableFuture<ChunkResult<List<ChunkAccess>>> UNLOADED_CHUNK_LIST_FUTURE = CompletableFuture.completedFuture(
        UNLOADED_CHUNK_LIST_RESULT
    );
    private static final byte CHUNK_TYPE_REPLACEABLE = -1;
    private static final byte CHUNK_TYPE_UNKNOWN = 0;
    private static final byte CHUNK_TYPE_FULL = 1;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int CHUNK_SAVED_PER_TICK = 200;
    private static final int CHUNK_SAVED_EAGERLY_PER_TICK = 20;
    private static final int EAGER_CHUNK_SAVE_COOLDOWN_IN_MILLIS = 10000;
    private static final int MAX_ACTIVE_CHUNK_WRITES = 128;
    public static final int MIN_VIEW_DISTANCE = 2;
    public static final int MAX_VIEW_DISTANCE = 32;
    public static final int FORCED_TICKET_LEVEL = ChunkLevel.byStatus(FullChunkStatus.ENTITY_TICKING);
    public final ServerLevel level;
    private final ThreadedLevelLightEngine lightEngine;
    private final BlockableEventLoop<Runnable> mainThreadExecutor;
    private final RandomState randomState;
    private final ChunkGeneratorStructureState chunkGeneratorState;
    private final TicketStorage ticketStorage;
    private final PoiManager poiManager;
    public final LongSet toDrop = new LongOpenHashSet();
    private boolean modified;
    private final ChunkStatusUpdateListener chunkStatusListener;
    public final ChunkMap.DistanceManager distanceManager;
    private final String storageName;
    private final PlayerMap playerMap = new PlayerMap();
    public final Int2ObjectMap<ChunkMap.TrackedEntity> entityMap = new Int2ObjectOpenHashMap();
    private final Long2ByteMap chunkTypeCache = new Long2ByteOpenHashMap();
    public int serverViewDistance;
    public final WorldGenContext worldGenContext;
    public final ChunkMap.CallbackExecutor callbackExecutor = new ChunkMap.CallbackExecutor();

    public final ChunkHolder getUnloadingChunkHolder(int chunkX, int chunkZ) {
        return null;
    }

    public final void moonrise$writeFinishCallback(ChunkPos pos) throws IOException {
        this.markChunkDone(pos);
    }

    public ChunkMap(
        ServerLevel level,
        LevelStorageSource.LevelStorageAccess levelStorageAccess,
        DataFixer fixerUpper,
        StructureTemplateManager structureManager,
        Executor dispatcher,
        BlockableEventLoop<Runnable> mainThreadExecutor,
        LightChunkGetter lightChunk,
        ChunkGenerator generator,
        ChunkStatusUpdateListener chunkStatusListener,
        Supplier<DimensionDataStorage> overworldDataStorage,
        TicketStorage ticketStorage,
        int serverViewDistance,
        boolean sync
    ) {
        super(
            new RegionStorageInfo(levelStorageAccess.getLevelId(), level.dimension(), "chunk"),
            levelStorageAccess.getDimensionPath(level.dimension()).resolve("region"),
            fixerUpper,
            sync,
            DataFixTypes.CHUNK,
            LegacyStructureDataHandler.getLegacyTagFixer(level.dimension(), overworldDataStorage, fixerUpper)
        );
        Path dimensionPath = levelStorageAccess.getDimensionPath(level.dimension());
        this.storageName = dimensionPath.getFileName().toString();
        this.level = level;
        RegistryAccess registryAccess = level.registryAccess();
        long seed = level.getSeed();
        ChunkGenerator randomGenerator = generator;
        if (generator instanceof CustomChunkGenerator customChunkGenerator) {
            randomGenerator = customChunkGenerator.getDelegate();
        }

        if (randomGenerator instanceof NoiseBasedChunkGenerator noiseBasedChunkGenerator) {
            this.randomState = RandomState.create(
                (NoiseGeneratorSettings)noiseBasedChunkGenerator.generatorSettings().value(), registryAccess.lookupOrThrow(Registries.NOISE), seed
            );
        } else {
            this.randomState = RandomState.create(NoiseGeneratorSettings.dummy(), registryAccess.lookupOrThrow(Registries.NOISE), seed);
        }

        this.chunkGeneratorState = generator.createState(registryAccess.lookupOrThrow(Registries.STRUCTURE_SET), this.randomState, seed, level.spigotConfig);
        this.mainThreadExecutor = mainThreadExecutor;
        new ConsecutiveExecutor(dispatcher, "worldgen");
        this.chunkStatusListener = chunkStatusListener;
        ConsecutiveExecutor consecutiveExecutor1 = new ConsecutiveExecutor(dispatcher, "light");
        this.lightEngine = new ThreadedLevelLightEngine(lightChunk, this, this.level.dimensionType().hasSkyLight(), consecutiveExecutor1, null);
        this.distanceManager = new ChunkMap.DistanceManager(ticketStorage, dispatcher, mainThreadExecutor);
        this.ticketStorage = ticketStorage;
        this.poiManager = new PoiManager(
            new RegionStorageInfo(levelStorageAccess.getLevelId(), level.dimension(), "poi"),
            dimensionPath.resolve("poi"),
            fixerUpper,
            sync,
            registryAccess,
            level.getServer(),
            level
        );
        this.setServerViewDistance(serverViewDistance);
        this.worldGenContext = new WorldGenContext(level, generator, structureManager, this.lightEngine, null, this::setChunkUnsaved);
    }

    private void setChunkUnsaved(ChunkPos chunkPos) {
    }

    public void updatePlayerMobTypeMap(Entity entity) {
        if (this.level.paperConfig().entities.spawning.perPlayerMobSpawns) {
            int index = entity.getType().getCategory().ordinal();
            ReferenceList<ServerPlayer> inRange = this.level.moonrise$getNearbyPlayers().getPlayers(entity.chunkPosition(), NearbyMapType.TICK_VIEW_DISTANCE);
            if (inRange != null) {
                ServerPlayer[] backingSet = (ServerPlayer[])inRange.getRawDataUnchecked();
                int i = 0;

                for (int len = inRange.size(); i < len; i++) {
                    backingSet[i].mobCounts[index]++;
                }
            }
        }
    }

    public void updateFailurePlayerMobTypeMap(int chunkX, int chunkZ, MobCategory mobCategory) {
        if (this.level.paperConfig().entities.spawning.perPlayerMobSpawns) {
            int idx = mobCategory.ordinal();
            ReferenceList<ServerPlayer> inRange = this.level.moonrise$getNearbyPlayers().getPlayersByChunk(chunkX, chunkZ, NearbyMapType.TICK_VIEW_DISTANCE);
            if (inRange != null) {
                ServerPlayer[] backingSet = (ServerPlayer[])inRange.getRawDataUnchecked();
                int i = 0;

                for (int len = inRange.size(); i < len; i++) {
                    backingSet[i].mobBackoffCounts[idx]++;
                }
            }
        }
    }

    public int getMobCountNear(ServerPlayer player, MobCategory mobCategory) {
        return player.mobCounts[mobCategory.ordinal()] + player.mobBackoffCounts[mobCategory.ordinal()];
    }

    protected ChunkGenerator generator() {
        return this.worldGenContext.generator();
    }

    protected ChunkGeneratorStructureState generatorState() {
        return this.chunkGeneratorState;
    }

    protected RandomState randomState() {
        return this.randomState;
    }

    public boolean isChunkTracked(ServerPlayer player, int x, int z) {
        return this.level.moonrise$getPlayerChunkLoader().isChunkSent(player, x, z);
    }

    private boolean isChunkOnTrackedBorder(ServerPlayer player, int x, int z) {
        return this.level.moonrise$getPlayerChunkLoader().isChunkSent(player, x, z, true);
    }

    protected ThreadedLevelLightEngine getLightEngine() {
        return this.lightEngine;
    }

    public @Nullable ChunkHolder getUpdatingChunkIfPresent(long chunkPos) {
        NewChunkHolder holder = this.level.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(chunkPos);
        return holder == null ? null : holder.vanillaChunkHolder;
    }

    public @Nullable ChunkHolder getVisibleChunkIfPresent(long chunkPos) {
        NewChunkHolder holder = this.level.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(chunkPos);
        return holder == null ? null : holder.vanillaChunkHolder;
    }

    public @Nullable ChunkStatus getLatestStatus(long chunkPos) {
        ChunkHolder visibleChunkIfPresent = this.getVisibleChunkIfPresent(chunkPos);
        return visibleChunkIfPresent != null ? visibleChunkIfPresent.getLatestStatus() : null;
    }

    protected IntSupplier getChunkQueueLevel(long chunkPos) {
        throw new UnsupportedOperationException();
    }

    public String getChunkDebugData(ChunkPos pos) {
        ChunkHolder visibleChunkIfPresent = this.getVisibleChunkIfPresent(pos.toLong());
        if (visibleChunkIfPresent == null) {
            return "null";
        } else {
            String string = visibleChunkIfPresent.getTicketLevel() + "\n";
            ChunkStatus latestStatus = visibleChunkIfPresent.getLatestStatus();
            ChunkAccess latestChunk = visibleChunkIfPresent.getLatestChunk();
            if (latestStatus != null) {
                string = string + "St: §" + latestStatus.getIndex() + latestStatus + "§r\n";
            }

            if (latestChunk != null) {
                string = string + "Ch: §" + latestChunk.getPersistedStatus().getIndex() + latestChunk.getPersistedStatus() + "§r\n";
            }

            FullChunkStatus fullStatus = visibleChunkIfPresent.getFullStatus();
            string = string + "§" + fullStatus.ordinal() + fullStatus;
            return string + "§r";
        }
    }

    CompletableFuture<ChunkResult<List<ChunkAccess>>> getChunkRangeFuture(ChunkHolder chunkHolder, int range, IntFunction<ChunkStatus> statusGetter) {
        throw new UnsupportedOperationException();
    }

    public ReportedException debugFuturesAndCreateReportedException(IllegalStateException exception, String details) {
        StringBuilder stringBuilder = new StringBuilder();
        Consumer<ChunkHolder> consumer = chunk -> chunk.getAllFutures()
            .forEach(
                pair -> {
                    ChunkStatus chunkStatus = (ChunkStatus)pair.getFirst();
                    CompletableFuture<ChunkResult<ChunkAccess>> completableFuture = (CompletableFuture<ChunkResult<ChunkAccess>>)pair.getSecond();
                    if (completableFuture != null && completableFuture.isDone() && completableFuture.join() == null) {
                        stringBuilder.append(chunk.getPos())
                            .append(" - status: ")
                            .append(chunkStatus)
                            .append(" future: ")
                            .append(completableFuture)
                            .append(System.lineSeparator());
                    }
                }
            );
        stringBuilder.append("Updating:").append(System.lineSeparator());
        PlatformHooks.get().getUpdatingChunkHolders(this.level).forEach(consumer);
        stringBuilder.append("Visible:").append(System.lineSeparator());
        PlatformHooks.get().getVisibleChunkHolders(this.level).forEach(consumer);
        CrashReport crashReport = CrashReport.forThrowable(exception, "Chunk loading");
        CrashReportCategory crashReportCategory = crashReport.addCategory("Chunk loading");
        crashReportCategory.setDetail("Details", details);
        crashReportCategory.setDetail("Futures", stringBuilder);
        return new ReportedException(crashReport);
    }

    public CompletableFuture<ChunkResult<LevelChunk>> prepareEntityTickingChunk(ChunkHolder chunk) {
        throw new UnsupportedOperationException();
    }

    @Nullable ChunkHolder updateChunkScheduling(long chunkPos, int newLevel, @Nullable ChunkHolder holder, int oldLevel) {
        throw new UnsupportedOperationException();
    }

    private void onLevelChange(ChunkPos chunkPos, IntSupplier queueLevelGetter, int ticketLevel, IntConsumer queueLevelSetter) {
        throw new UnsupportedOperationException();
    }

    public void close() throws IOException {
        throw new UnsupportedOperationException("Use ServerChunkCache#close");
    }

    protected void saveAllChunks(boolean flush) {
        this.level.moonrise$getChunkTaskScheduler().chunkHolderManager.saveAllChunks(flush, false, false, false);
    }

    protected void tick(BooleanSupplier hasMoreTime) {
        ProfilerFiller profilerFiller = Profiler.get();
        profilerFiller.push("poi");
        this.poiManager.tick(hasMoreTime);
        profilerFiller.popPush("chunk_unload");
        if (!this.level.noSave()) {
            this.processUnloads(hasMoreTime);
        }

        profilerFiller.pop();
    }

    public boolean hasWork() {
        throw new UnsupportedOperationException();
    }

    private void processUnloads(BooleanSupplier hasMoreTime) {
        this.level.moonrise$getChunkTaskScheduler().chunkHolderManager.processUnloads();
        this.level.moonrise$getChunkTaskScheduler().chunkHolderManager.autoSave();
    }

    private void saveChunksEagerly(BooleanSupplier hasMoreTime) {
        throw new UnsupportedOperationException();
    }

    private void scheduleUnload(long chunkPos, ChunkHolder chunkHolder) {
        throw new UnsupportedOperationException();
    }

    protected boolean promoteChunkMap() {
        throw new UnsupportedOperationException();
    }

    private CompletableFuture<ChunkAccess> scheduleChunkLoad(ChunkPos chunkPos) {
        throw new UnsupportedOperationException();
    }

    private ChunkAccess handleChunkLoadFailure(Throwable exception, ChunkPos chunkPos) {
        Throwable throwable = exception instanceof CompletionException completionException ? completionException.getCause() : exception;
        Throwable throwable1 = throwable instanceof ReportedException reportedException ? reportedException.getCause() : throwable;
        boolean flag = throwable1 instanceof Error;
        boolean flag1 = throwable1 instanceof IOException || throwable1 instanceof NbtException;
        if (!flag) {
            if (!flag1) {
            }

            this.level.getServer().reportChunkLoadFailure(throwable1, this.storageInfo(), chunkPos);
            return this.createEmptyChunk(chunkPos);
        } else {
            CrashReport crashReport = CrashReport.forThrowable(exception, "Exception loading chunk");
            CrashReportCategory crashReportCategory = crashReport.addCategory("Chunk being loaded");
            crashReportCategory.setDetail("pos", chunkPos);
            this.markPositionReplaceable(chunkPos);
            throw new ReportedException(crashReport);
        }
    }

    private ChunkAccess createEmptyChunk(ChunkPos chunkPos) {
        this.markPositionReplaceable(chunkPos);
        return new ProtoChunk(chunkPos, UpgradeData.EMPTY, this.level, this.level.palettedContainerFactory(), null);
    }

    private void markPositionReplaceable(ChunkPos chunkPos) {
        this.chunkTypeCache.put(chunkPos.toLong(), (byte)-1);
    }

    private byte markPosition(ChunkPos chunkPos, ChunkType chunkType) {
        return this.chunkTypeCache.put(chunkPos.toLong(), (byte)(chunkType == ChunkType.PROTOCHUNK ? -1 : 1));
    }

    public GenerationChunkHolder acquireGeneration(long chunkPos) {
        throw new UnsupportedOperationException();
    }

    public void releaseGeneration(GenerationChunkHolder chunk) {
        throw new UnsupportedOperationException();
    }

    public CompletableFuture<ChunkAccess> applyStep(GenerationChunkHolder chunk, ChunkStep step, StaticCache2D<GenerationChunkHolder> cache) {
        throw new UnsupportedOperationException();
    }

    public ChunkGenerationTask scheduleGenerationTask(ChunkStatus targetStatus, ChunkPos pos) {
        throw new UnsupportedOperationException();
    }

    private void runGenerationTask(ChunkGenerationTask task) {
        throw new UnsupportedOperationException();
    }

    public void runGenerationTasks() {
        throw new UnsupportedOperationException();
    }

    public CompletableFuture<ChunkResult<LevelChunk>> prepareTickingChunk(ChunkHolder holder) {
        throw new UnsupportedOperationException();
    }

    private void onChunkReadyToSend(ChunkHolder chunkHolder, LevelChunk chunk) {
        throw new UnsupportedOperationException();
    }

    public CompletableFuture<ChunkResult<LevelChunk>> prepareAccessibleChunk(ChunkHolder chunk) {
        throw new UnsupportedOperationException();
    }

    Stream<ChunkHolder> allChunksWithAtLeastStatus(ChunkStatus status) {
        int i = ChunkLevel.byStatus(status);
        return this.level.moonrise$getChunkTaskScheduler().chunkHolderManager.getOldChunkHolders().stream().filter(holder -> holder.getTicketLevel() <= i);
    }

    private boolean saveChunkIfNeeded(ChunkHolder chunk, long gameTime) {
        throw new UnsupportedOperationException();
    }

    public boolean save(ChunkAccess chunk) {
        throw new UnsupportedOperationException();
    }

    private boolean isExistingChunkFull(ChunkPos chunkPos) {
        throw new UnsupportedOperationException();
    }

    public void setServerViewDistance(int viewDistance) {
        int clamped = Mth.clamp(viewDistance, 2, MoonriseConstants.MAX_VIEW_DISTANCE);
        if (clamped != this.serverViewDistance) {
            this.serverViewDistance = clamped;
            this.level.moonrise$getPlayerChunkLoader().setLoadDistance(this.serverViewDistance + 1);
        }
    }

    int getPlayerViewDistance(ServerPlayer player) {
        return PlatformHooks.get().getSendViewDistance(player);
    }

    private void markChunkPendingToSend(ServerPlayer player, ChunkPos chunkPos) {
        throw new UnsupportedOperationException();
    }

    private static void markChunkPendingToSend(ServerPlayer player, LevelChunk chunk) {
        throw new UnsupportedOperationException();
    }

    private static void dropChunk(ServerPlayer player, ChunkPos chunkPos) {
    }

    public CompletableFuture<Optional<CompoundTag>> read(ChunkPos pos) {
        CompletableFuture<Optional<CompoundTag>> ret = new CompletableFuture<>();
        MoonriseRegionFileIO.loadDataAsync(this.level, pos.x, pos.z, RegionFileType.CHUNK_DATA, (data, thr) -> {
            if (thr != null) {
                ret.completeExceptionally(thr);
            } else {
                ret.complete(Optional.ofNullable(data));
            }
        }, false);
        return ret;
    }

    public CompletableFuture<Void> write(ChunkPos pos, Supplier<CompoundTag> tag) {
        MoonriseRegionFileIO.scheduleSave(this.level, pos.x, pos.z, tag.get(), RegionFileType.CHUNK_DATA);
        return null;
    }

    public CompletableFuture<Void> synchronize(boolean flush) {
        try {
            MoonriseRegionFileIO.flush(this.level);
            if (flush) {
                MoonriseRegionFileIO.flushRegionStorages(this.level);
            }

            return CompletableFuture.completedFuture(null);
        } catch (Exception var3) {
            return CompletableFuture.failedFuture(var3);
        }
    }

    public @Nullable LevelChunk getChunkToSend(long chunkPos) {
        ChunkHolder visibleChunkIfPresent = this.getVisibleChunkIfPresent(chunkPos);
        return visibleChunkIfPresent == null ? null : visibleChunkIfPresent.getChunkToSend();
    }

    public int size() {
        return PlatformHooks.get().getVisibleChunkHolderCount(this.level);
    }

    public net.minecraft.server.level.DistanceManager getDistanceManager() {
        return this.distanceManager;
    }

    void dumpChunks(Writer writer) throws IOException {
        CsvOutput csvOutput = CsvOutput.builder()
            .addColumn("x")
            .addColumn("z")
            .addColumn("level")
            .addColumn("in_memory")
            .addColumn("status")
            .addColumn("full_status")
            .addColumn("accessible_ready")
            .addColumn("ticking_ready")
            .addColumn("entity_ticking_ready")
            .addColumn("ticket")
            .addColumn("spawning")
            .addColumn("block_entity_count")
            .addColumn("ticking_ticket")
            .addColumn("ticking_level")
            .addColumn("block_ticks")
            .addColumn("fluid_ticks")
            .build(writer);

        for (ChunkHolder entry : PlatformHooks.get().getVisibleChunkHolders(this.level)) {
            long longKey = entry.pos.toLong();
            ChunkPos chunkPos = new ChunkPos(longKey);
            Optional<ChunkAccess> optional = Optional.ofNullable(entry.getLatestChunk());
            Optional<LevelChunk> optional1 = optional.flatMap(chunk -> chunk instanceof LevelChunk ? Optional.of((LevelChunk)chunk) : Optional.empty());
            csvOutput.writeRow(
                new Object[]{
                    chunkPos.x,
                    chunkPos.z,
                    entry.getTicketLevel(),
                    optional.isPresent(),
                    optional.map(ChunkAccess::getPersistedStatus).orElse(null),
                    optional1.map(LevelChunk::getFullStatus).orElse(null),
                    printFuture(entry.getFullChunkFuture()),
                    printFuture(entry.getTickingChunkFuture()),
                    printFuture(entry.getEntityTickingChunkFuture()),
                    this.ticketStorage.getTicketDebugString(longKey, false),
                    this.anyPlayerCloseEnoughForSpawning(chunkPos),
                    optional1.<Integer>map(chunk -> chunk.getBlockEntities().size()).orElse(0),
                    this.ticketStorage.getTicketDebugString(longKey, true),
                    this.distanceManager.getChunkLevel(longKey, true),
                    optional1.<Integer>map(chunk -> chunk.getBlockTicks().count()).orElse(0),
                    optional1.<Integer>map(chunk -> chunk.getFluidTicks().count()).orElse(0)
                }
            );
        }
    }

    private static String printFuture(CompletableFuture<ChunkResult<LevelChunk>> future) {
        try {
            ChunkResult<LevelChunk> chunkResult = future.getNow(null);
            if (chunkResult != null) {
                return chunkResult.isSuccess() ? "done" : "unloaded";
            } else {
                return "not completed";
            }
        } catch (CompletionException var2) {
            return "failed " + var2.getCause().getMessage();
        } catch (CancellationException var31) {
            return "cancelled";
        }
    }

    private CompletableFuture<Optional<CompoundTag>> readChunk(ChunkPos pos) {
        return this.read(pos).thenApplyAsync(optional -> optional.map(this::upgradeChunkTag), Util.backgroundExecutor().forName("upgradeChunk"));
    }

    public CompoundTag upgradeChunkTag(CompoundTag tag) {
        return this.upgradeChunkTag(tag, -1, getChunkDataFixContextTag(this.level.getTypeKey(), this.generator().getTypeNameForDataFixer()), this.level);
    }

    public static CompoundTag getChunkDataFixContextTag(ResourceKey<LevelStem> stemKey, Optional<ResourceKey<MapCodec<? extends ChunkGenerator>>> generator) {
        CompoundTag compoundTag = new CompoundTag();
        compoundTag.putString("dimension", stemKey.identifier().toString());
        generator.ifPresent(resourceKey -> compoundTag.putString("generator", resourceKey.identifier().toString()));
        return compoundTag;
    }

    private boolean isChunkNearPlayer(ChunkMap chunkMap, ChunkPos chunkPos, LevelChunk levelChunk) {
        ChunkData chunkData = levelChunk.moonrise$getChunkHolder().holderData;
        TrackedChunk nearbyPlayers = chunkData.nearbyPlayers;
        if (nearbyPlayers == null) {
            return false;
        } else {
            ReferenceList<ServerPlayer> players = nearbyPlayers.getPlayers(NearbyMapType.SPAWN_RANGE);
            if (players == null) {
                return false;
            } else {
                ServerPlayer[] raw = (ServerPlayer[])players.getRawDataUnchecked();
                int len = players.size();
                Objects.checkFromIndexSize(0, len, raw.length);

                for (int i = 0; i < len; i++) {
                    PlayerNaturallySpawnCreaturesEvent event = raw[i].playerNaturallySpawnedEvent;
                    if (event != null && !event.isCancelled()) {
                        double blockRange = (event.getSpawnRadius() << 4) * (event.getSpawnRadius() << 4);
                        if (chunkMap.playerIsCloseEnoughForSpawning(raw[i], chunkPos, blockRange)) {
                            return true;
                        }
                    }
                }

                return false;
            }
        }
    }

    void collectSpawningChunks(List<LevelChunk> output) {
        ReferenceList<LevelChunk> tickingChunks = this.level.moonrise$getPlayerTickingChunks();
        LevelChunk[] raw = (LevelChunk[])tickingChunks.getRawDataUnchecked();
        int size = tickingChunks.size();
        Objects.checkFromToIndex(0, size, raw.length);

        for (int i = 0; i < size; i++) {
            LevelChunk levelChunk = raw[i];
            if (this.isChunkNearPlayer(this, levelChunk.getPos(), levelChunk)) {
                output.add(levelChunk);
            }
        }
    }

    void forEachBlockTickingChunk(Consumer<LevelChunk> action) {
        this.distanceManager.forEachEntityTickingChunk(chunkPos -> {
            ChunkHolder chunkHolder = this.getVisibleChunkIfPresent(chunkPos);
            if (chunkHolder != null) {
                LevelChunk tickingChunk = chunkHolder.getTickingChunk();
                if (tickingChunk != null) {
                    action.accept(tickingChunk);
                }
            }
        });
    }

    public boolean anyPlayerCloseEnoughForSpawning(ChunkPos chunkPos) {
        return this.anyPlayerCloseEnoughForSpawning(chunkPos, false);
    }

    boolean anyPlayerCloseEnoughForSpawning(ChunkPos chunkPos, boolean reducedRange) {
        return this.anyPlayerCloseEnoughForSpawningInternal(chunkPos, reducedRange);
    }

    boolean anyPlayerCloseEnoughTo(BlockPos pos, int radius) {
        Vec3 vec3 = new Vec3(pos);

        for (ServerPlayer serverPlayer : this.playerMap.getAllPlayers()) {
            if (this.playerIsCloseEnoughTo(serverPlayer, vec3, radius)) {
                return true;
            }
        }

        return false;
    }

    private boolean anyPlayerCloseEnoughForSpawningInternal(ChunkPos chunkPos) {
        return this.anyPlayerCloseEnoughForSpawningInternal(chunkPos, false);
    }

    private boolean anyPlayerCloseEnoughForSpawningInternal(ChunkPos chunkPos, boolean reducedRange) {
        ReferenceList<ServerPlayer> players = this.level.moonrise$getNearbyPlayers().getPlayers(chunkPos, NearbyMapType.SPAWN_RANGE);
        if (players == null) {
            return false;
        } else {
            ServerPlayer[] raw = (ServerPlayer[])players.getRawDataUnchecked();
            int len = players.size();
            Objects.checkFromIndexSize(0, len, raw.length);

            for (int i = 0; i < len; i++) {
                ServerPlayer serverPlayer = raw[i];
                double blockRange = 16384.0;
                if (reducedRange) {
                    PlayerNaturallySpawnCreaturesEvent event = serverPlayer.playerNaturallySpawnedEvent;
                    if (event == null || event.isCancelled()) {
                        continue;
                    }

                    blockRange = (event.getSpawnRadius() << 4) * (event.getSpawnRadius() << 4);
                }

                if (this.playerIsCloseEnoughForSpawning(serverPlayer, chunkPos, blockRange)) {
                    return true;
                }
            }

            return false;
        }
    }

    public List<ServerPlayer> getPlayersCloseForSpawning(ChunkPos chunkPos) {
        ReferenceList<ServerPlayer> players = this.level.moonrise$getNearbyPlayers().getPlayers(chunkPos, NearbyMapType.SPAWN_RANGE);
        if (players == null) {
            return new ArrayList<>();
        } else {
            List<ServerPlayer> ret = null;
            ServerPlayer[] raw = (ServerPlayer[])players.getRawDataUnchecked();
            int len = players.size();
            Objects.checkFromIndexSize(0, len, raw.length);

            for (int i = 0; i < len; i++) {
                ServerPlayer player = raw[i];
                if (this.playerIsCloseEnoughForSpawning(player, chunkPos, 16384.0)) {
                    if (ret == null) {
                        ret = new ArrayList<>(len - i);
                        ret.add(player);
                    } else {
                        ret.add(player);
                    }
                }
            }

            return (List<ServerPlayer>)(ret == null ? new ArrayList<>() : ret);
        }
    }

    public boolean playerIsCloseEnoughForSpawning(ServerPlayer player, ChunkPos chunkPos, double range) {
        if (player.isSpectator()) {
            return false;
        } else {
            double d = euclideanDistanceSquared(chunkPos, player.position());
            return d < range;
        }
    }

    private boolean playerIsCloseEnoughTo(ServerPlayer player, Vec3 pos, int radius) {
        if (player.isSpectator()) {
            return false;
        } else {
            double d = player.position().distanceTo(pos);
            return d < radius;
        }
    }

    private static double euclideanDistanceSquared(ChunkPos chunkPos, Vec3 pos) {
        double d = SectionPos.sectionToBlockCoord(chunkPos.x, 8);
        double d1 = SectionPos.sectionToBlockCoord(chunkPos.z, 8);
        double d2 = d - pos.x;
        double d3 = d1 - pos.z;
        return d2 * d2 + d3 * d3;
    }

    private boolean skipPlayer(ServerPlayer player) {
        return player.isSpectator() && !(Boolean)this.level.getGameRules().get(GameRules.SPECTATORS_GENERATE_CHUNKS);
    }

    void updatePlayerStatus(ServerPlayer player, boolean track) {
        boolean flag = this.skipPlayer(player);
        boolean flag1 = this.playerMap.ignoredOrUnknown(player);
        if (track) {
            this.playerMap.addPlayer(player, flag);
            this.updatePlayerPos(player);
            if (!flag) {
                this.distanceManager.addPlayer(SectionPos.of(player), player);
                this.distanceManager.moonrise$addPlayer(player, SectionPos.of(player));
            }

            player.setChunkTrackingView(ChunkTrackingView.EMPTY);
            PlatformHooks.get().addPlayerToDistanceMaps(this.level, player);
        } else {
            SectionPos lastSectionPos = player.getLastSectionPos();
            this.playerMap.removePlayer(player);
            if (!flag1) {
                this.distanceManager.removePlayer(lastSectionPos, player);
                this.distanceManager.moonrise$removePlayer(player, SectionPos.of(player));
            }

            PlatformHooks.get().removePlayerFromDistanceMaps(this.level, player);
        }
    }

    private void updatePlayerPos(ServerPlayer player) {
        SectionPos sectionPos = SectionPos.of(player);
        player.setLastSectionPos(sectionPos);
    }

    public void move(ServerPlayer player) {
        SectionPos lastSectionPos = player.getLastSectionPos();
        SectionPos sectionPos = SectionPos.of(player);
        boolean flag = this.playerMap.ignored(player);
        boolean flag1 = this.skipPlayer(player);
        boolean flag2 = lastSectionPos.asLong() != sectionPos.asLong();
        if (flag2 || flag != flag1) {
            this.updatePlayerPos(player);
            this.distanceManager.moonrise$updatePlayer(player, lastSectionPos, sectionPos, flag, flag1);
            if (!flag) {
                this.distanceManager.removePlayer(lastSectionPos, player);
            }

            if (!flag1) {
                this.distanceManager.addPlayer(sectionPos, player);
            }

            if (!flag && flag1) {
                this.playerMap.ignorePlayer(player);
            }

            if (flag && !flag1) {
                this.playerMap.unIgnorePlayer(player);
            }
        }

        PlatformHooks.get().updateMaps(this.level, player);
    }

    private void updateChunkTracking(ServerPlayer player) {
        throw new UnsupportedOperationException();
    }

    private void applyChunkTrackingView(ServerPlayer player, ChunkTrackingView chunkTrackingView) {
        throw new UnsupportedOperationException();
    }

    public List<ServerPlayer> getPlayers(ChunkPos pos, boolean boundaryOnly) {
        ChunkHolder holder = this.getVisibleChunkIfPresent(pos.toLong());
        return (List<ServerPlayer>)(holder == null ? new ArrayList<>() : holder.moonrise$getPlayers(boundaryOnly));
    }

    public void addEntity(Entity entity) {
        AsyncCatcher.catchOp("entity track");
        if (!entity.valid || entity.level() != this.level || this.entityMap.containsKey(entity.getId())) {
            LOGGER.error(
                "Illegal ChunkMap::addEntity for world "
                    + this.level.getWorld().getName()
                    + ": "
                    + entity
                    + (this.entityMap.containsKey(entity.getId()) ? " ALREADY CONTAINED (This would have crashed your server)" : ""),
                new Throwable()
            );
        } else if (!(entity instanceof ServerPlayer) || !((ServerPlayer)entity).suppressTrackerForLogin) {
            if (!(entity instanceof EnderDragonPart)) {
                EntityType<?> type = entity.getType();
                int i = type.clientTrackingRange() * 16;
                i = TrackingRange.getEntityTrackingRange(entity, i);
                if (i != 0) {
                    int updateInterval = type.updateInterval();
                    String entityTypeName = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath().toUpperCase(Locale.ROOT);
                    updateInterval = UlyxConfig.getEntityUpdateIntervalFor(entityTypeName, updateInterval);
                    if (this.entityMap.containsKey(entity.getId())) {
                        throw (IllegalStateException)Util.pauseInIde(new IllegalStateException("Entity is already tracked!"));
                    }

                    ChunkMap.TrackedEntity trackedEntity = new ChunkMap.TrackedEntity(entity, i, updateInterval, type.trackDeltas());
                    this.entityMap.put(entity.getId(), trackedEntity);
                    if (entity.moonrise$getTrackedEntity() != null) {
                        throw new IllegalStateException("Entity is already tracked");
                    }

                    entity.moonrise$setTrackedEntity(trackedEntity);
                    trackedEntity.updatePlayers(this.level.players());
                    if (entity instanceof ServerPlayer serverPlayer) {
                        this.updatePlayerStatus(serverPlayer, true);
                        ObjectIterator var8 = this.entityMap.values().iterator();

                        while (var8.hasNext()) {
                            ChunkMap.TrackedEntity trackedEntity1 = (ChunkMap.TrackedEntity)var8.next();
                            if (trackedEntity1.entity != serverPlayer) {
                                trackedEntity1.updatePlayer(serverPlayer);
                            }
                        }
                    }
                }
            }
        }
    }

    protected void removeEntity(Entity entity) {
        AsyncCatcher.catchOp("entity untrack");
        if (entity instanceof ServerPlayer serverPlayer) {
            this.updatePlayerStatus(serverPlayer, false);
            ObjectIterator var3 = this.entityMap.values().iterator();

            while (var3.hasNext()) {
                ChunkMap.TrackedEntity trackedEntity = (ChunkMap.TrackedEntity)var3.next();
                trackedEntity.removePlayer(serverPlayer);
            }
        }

        ChunkMap.TrackedEntity trackedEntity1 = (ChunkMap.TrackedEntity)this.entityMap.remove(entity.getId());
        if (trackedEntity1 != null) {
            trackedEntity1.broadcastRemoved();
        }

        entity.moonrise$setTrackedEntity(null);
    }

    private void newTrackerTick() {
        ServerEntityLookup entityLookup = (ServerEntityLookup)this.level.moonrise$getEntityLookup();
        ReferenceList<Entity> trackerEntities = entityLookup.trackerEntities;
        Entity[] trackerEntitiesRaw = (Entity[])trackerEntities.getRawDataUnchecked();
        int i = 0;

        for (int len = trackerEntities.size(); i < len; i++) {
            Entity entity = trackerEntitiesRaw[i];
            ChunkMap.TrackedEntity tracker = entity.moonrise$getTrackedEntity();
            if (tracker != null) {
                tracker.moonrise$tick(entity.moonrise$getChunkData().nearbyPlayers);
                if (tracker.moonrise$hasPlayers() || entity.moonrise$getChunkStatus().isOrAfter(FullChunkStatus.ENTITY_TICKING)) {
                    tracker.serverEntity.sendChanges();
                }
            }
        }
    }

    protected void tick() {
        if (UlyxConfig.isAsyncTrackerEnabled() && UlyxAsyncTracker.isEnabled()) {
            UlyxAsyncTracker.tick(this.level);
        } else {
            this.newTrackerTick();
        }
    }

    public void sendToTrackingPlayers(Entity entity, Packet<? super ClientGamePacketListener> packet) {
        ChunkMap.TrackedEntity trackedEntity = (ChunkMap.TrackedEntity)this.entityMap.get(entity.getId());
        if (trackedEntity != null) {
            trackedEntity.sendToTrackingPlayers(packet);
        }
    }

    public void sendToTrackingPlayersFiltered(Entity entity, Packet<? super ClientGamePacketListener> packet, Predicate<ServerPlayer> filter) {
        ChunkMap.TrackedEntity trackedEntity = (ChunkMap.TrackedEntity)this.entityMap.get(entity.getId());
        if (trackedEntity != null) {
            trackedEntity.sendToTrackingPlayersFiltered(packet, filter);
        }
    }

    protected void sendToTrackingPlayersAndSelf(Entity entity, Packet<? super ClientGamePacketListener> packet) {
        ChunkMap.TrackedEntity trackedEntity = (ChunkMap.TrackedEntity)this.entityMap.get(entity.getId());
        if (trackedEntity != null) {
            trackedEntity.sendToTrackingPlayersAndSelf(packet);
        }
    }

    public boolean isTrackedByAnyPlayer(Entity entity) {
        ChunkMap.TrackedEntity trackedEntity = (ChunkMap.TrackedEntity)this.entityMap.get(entity.getId());
        return trackedEntity != null && !trackedEntity.seenBy.isEmpty();
    }

    public void forEachEntityTrackedBy(ServerPlayer player, Consumer<Entity> action) {
        ObjectIterator var3 = this.entityMap.values().iterator();

        while (var3.hasNext()) {
            ChunkMap.TrackedEntity trackedEntity = (ChunkMap.TrackedEntity)var3.next();
            if (trackedEntity.seenBy.contains(player.connection)) {
                action.accept(trackedEntity.entity);
            }
        }
    }

    public void resendBiomesForChunks(List<ChunkAccess> chunks) {
        Map<ServerPlayer, List<LevelChunk>> map = new HashMap<>();

        for (ChunkAccess chunkAccess : chunks) {
            ChunkPos pos = chunkAccess.getPos();
            LevelChunk levelChunk1;
            if (chunkAccess instanceof LevelChunk levelChunk) {
                levelChunk1 = levelChunk;
            } else {
                levelChunk1 = this.level.getChunk(pos.x, pos.z);
            }

            for (ServerPlayer serverPlayer : this.getPlayers(pos, false)) {
                map.computeIfAbsent(serverPlayer, serverPlayer1 -> new ArrayList<>()).add(levelChunk1);
            }
        }

        map.forEach((serverPlayer1, list) -> serverPlayer1.connection.send(ClientboundChunksBiomesPacket.forChunks(list)));
    }

    protected PoiManager getPoiManager() {
        return this.poiManager;
    }

    public String getStorageName() {
        return this.storageName;
    }

    void onFullChunkStatusChange(ChunkPos chunkPos, FullChunkStatus fullChunkStatus) {
        this.chunkStatusListener.onChunkStatusChange(chunkPos, fullChunkStatus);
    }

    public void waitForLightBeforeSending(ChunkPos chunkPos, int range) {
    }

    public void forEachReadyToSendChunk(Consumer<LevelChunk> action) {
        for (ChunkHolder chunkHolder : this.level.moonrise$getChunkTaskScheduler().chunkHolderManager.getOldChunkHolders()) {
            LevelChunk chunkToSend = chunkHolder.getChunkToSend();
            if (chunkToSend != null) {
                action.accept(chunkToSend);
            }
        }
    }

    public static final class CallbackExecutor implements Executor, Runnable {
        private final Queue<Runnable> queue = new ArrayDeque<>();

        @Override
        public void execute(Runnable runnable) {
            this.queue.add(runnable);
        }

        @Override
        public void run() {
            Runnable task;
            while ((task = this.queue.poll()) != null) {
                task.run();
            }
        }
    }

    public class DistanceManager extends net.minecraft.server.level.DistanceManager implements ChunkSystemDistanceManager {
        protected DistanceManager(final TicketStorage ticketStorage, final Executor dispatcher, final Executor mainThreadExecutor) {
            super(ticketStorage, dispatcher, mainThreadExecutor);
        }

        public final ChunkMap moonrise$getChunkMap() {
            return ChunkMap.this;
        }

        protected boolean isChunkToRemove(long chunkPos) {
            throw new UnsupportedOperationException();
        }

        protected @Nullable ChunkHolder getChunk(long chunkPos) {
            return ChunkMap.this.getUpdatingChunkIfPresent(chunkPos);
        }

        protected @Nullable ChunkHolder updateChunkScheduling(long chunkPos, int newLevel, @Nullable ChunkHolder holder, int oldLevel) {
            return ChunkMap.this.updateChunkScheduling(chunkPos, newLevel, holder, oldLevel);
        }
    }

    public class TrackedEntity implements Synchronizer, EntityTrackerTrackedEntity {
        public final ServerEntity serverEntity;
        final Entity entity;
        private final int range;
        SectionPos lastSectionPos;
        public final Set<ServerPlayerConnection> seenBy = new ReferenceOpenHashSet();
        private long lastChunkUpdate = -1L;
        private TrackedChunk lastTrackedChunk;

        public final void moonrise$tick(TrackedChunk chunk) {
            if (chunk == null) {
                this.moonrise$clearPlayers();
            } else {
                ReferenceList<ServerPlayer> players = chunk.getPlayers(NearbyMapType.VIEW_DISTANCE);
                if (players == null) {
                    this.moonrise$clearPlayers();
                } else {
                    long lastChunkUpdate = this.lastChunkUpdate;
                    long currChunkUpdate = chunk.getUpdateCount();
                    TrackedChunk lastTrackedChunk = this.lastTrackedChunk;
                    this.lastChunkUpdate = currChunkUpdate;
                    this.lastTrackedChunk = chunk;
                    ServerPlayer[] playersRaw = (ServerPlayer[])players.getRawDataUnchecked();
                    int i = 0;

                    for (int len = players.size(); i < len; i++) {
                        ServerPlayer player = playersRaw[i];
                        this.updatePlayer(player);
                    }

                    if (lastChunkUpdate != currChunkUpdate || lastTrackedChunk != chunk) {
                        for (ServerPlayerConnection conn : new ArrayList<>(this.seenBy)) {
                            ServerPlayer player = conn.getPlayer();
                            if (!players.contains(player)) {
                                this.removePlayer(player);
                            }
                        }
                    }
                }
            }
        }

        public final void moonrise$removeNonTickThreadPlayers() {
            boolean foundToRemove = false;

            for (ServerPlayerConnection conn : this.seenBy) {
                if (!TickThread.isTickThreadFor(conn.getPlayer())) {
                    foundToRemove = true;
                    break;
                }
            }

            if (foundToRemove) {
                for (ServerPlayerConnection connx : new ArrayList<>(this.seenBy)) {
                    ServerPlayer player = connx.getPlayer();
                    if (!TickThread.isTickThreadFor(player)) {
                        this.removePlayer(player);
                    }
                }
            }
        }

        public final void moonrise$clearPlayers() {
            this.lastChunkUpdate = -1L;
            this.lastTrackedChunk = null;
            if (!this.seenBy.isEmpty()) {
                for (ServerPlayerConnection conn : new ArrayList<>(this.seenBy)) {
                    ServerPlayer player = conn.getPlayer();
                    this.removePlayer(player);
                }
            }
        }

        public final boolean moonrise$hasPlayers() {
            return !this.seenBy.isEmpty();
        }

        public TrackedEntity(final Entity entity, final int range, final int updateInterval, final boolean trackDelta) {
            this.serverEntity = new ServerEntity(ChunkMap.this.level, entity, updateInterval, trackDelta, this, this.seenBy);
            this.entity = entity;
            this.range = range;
            this.lastSectionPos = SectionPos.of(entity);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof ChunkMap.TrackedEntity && ((ChunkMap.TrackedEntity)other).entity.getId() == this.entity.getId();
        }

        @Override
        public int hashCode() {
            return this.entity.getId();
        }

        public void sendToTrackingPlayers(Packet<? super ClientGamePacketListener> packet) {
            for (ServerPlayerConnection serverPlayerConnection : this.seenBy) {
                serverPlayerConnection.send(packet);
            }
        }

        public void sendToTrackingPlayersAndSelf(Packet<? super ClientGamePacketListener> packet) {
            this.sendToTrackingPlayers(packet);
            if (this.entity instanceof ServerPlayer serverPlayer) {
                serverPlayer.connection.send(packet);
            }
        }

        public void sendToTrackingPlayersFiltered(Packet<? super ClientGamePacketListener> packet, Predicate<ServerPlayer> filter) {
            for (ServerPlayerConnection serverPlayerConnection : this.seenBy) {
                if (filter.test(serverPlayerConnection.getPlayer())) {
                    serverPlayerConnection.send(packet);
                }
            }
        }

        public void broadcastRemoved() {
            for (ServerPlayerConnection serverPlayerConnection : this.seenBy) {
                this.serverEntity.removePairing(serverPlayerConnection.getPlayer());
            }
        }

        public void removePlayer(ServerPlayer player) {
            AsyncCatcher.catchOp("player tracker clear");

            if (this.seenBy.remove(player.connection)) {
                this.serverEntity.removePairing(player);
                if (this.seenBy.isEmpty()) {
                    ChunkMap.this.level.debugSynchronizers().dropEntity(this.entity);
                }
            }
        }

        public void updatePlayer(ServerPlayer player) {
            AsyncCatcher.catchOp("player tracker update");

            if (player != this.entity) {
                double vec3_dx = player.getX() - this.entity.getX();
                double vec3_dz = player.getZ() - this.entity.getZ();
                int playerViewDistance = ChunkMap.this.getPlayerViewDistance(player);
                double d = Math.min(this.getEffectiveRange(), playerViewDistance * 16);
                double d1 = vec3_dx * vec3_dx + vec3_dz * vec3_dz;
                double d2 = d * d;
                boolean flag = d1 <= d2;
                if (flag && ChunkMap.this.level.paperConfig().entities.trackingRangeY.enabled) {
                    double rangeY = ChunkMap.this.level.paperConfig().entities.trackingRangeY.get(this.entity, -1);
                    if (rangeY != -1.0) {
                        double vec3_dy = player.getY() - this.entity.getY();
                        flag = vec3_dy * vec3_dy <= rangeY * rangeY;
                    }
                }

                flag = flag
                    && this.entity.broadcastToPlayer(player)
                    && ChunkMap.this.isChunkTracked(player, this.entity.chunkPosition().x, this.entity.chunkPosition().z);
                if (flag && !player.getBukkitEntity().canSee(this.entity.getBukkitEntity())) {
                    flag = false;
                }

                if (flag) {
                    if (this.seenBy.add(player.connection)) {
                        if (PlayerTrackEntityEvent.getHandlerList().getRegisteredListeners().length != 0
                            && !new PlayerTrackEntityEvent(player.getBukkitEntity(), this.entity.getBukkitEntity()).callEvent()) {
                            this.seenBy.remove(player.connection);
                            return;
                        }
                        if (!this.seenBy.contains(player.connection)) return;
                        this.serverEntity.addPairing(player);
                        if (this.seenBy.size() == 1) {
                            ChunkMap.this.level.debugSynchronizers().registerEntity(this.entity);
                        }
                        ChunkMap.this.level.debugSynchronizers().startTrackingEntity(player, this.entity);
                        this.serverEntity.onPlayerAdd();
                    }
                } else {
                    this.removePlayer(player);
                }
            }
        }

        private int scaledRange(int trackingDistance) {
            return ChunkMap.this.level.getServer().getScaledTrackingDistance(trackingDistance);
        }

        private int getEffectiveRange() {
            Entity entity = this.entity;
            int range = this.range;
            if (entity.getPassengers() == ImmutableList.<Entity>of()) {
                return this.scaledRange(range);
            } else {
                List<Entity> passengers = (List<Entity>)entity.getIndirectPassengers();
                int i = 0;

                for (int len = passengers.size(); i < len; i++) {
                    Entity passenger = passengers.get(i);
                    range = Math.max(range, PlatformHooks.get().modifyEntityTrackingRange(passenger, passenger.getType().clientTrackingRange() << 4));
                }

                return this.scaledRange(range);
            }
        }

        public void updatePlayers(List<ServerPlayer> playersList) {
            for (ServerPlayer serverPlayer : playersList) {
                this.updatePlayer(serverPlayer);
            }
        }
    }
}
