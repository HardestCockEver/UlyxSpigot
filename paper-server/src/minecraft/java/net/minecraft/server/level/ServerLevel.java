package net.minecraft.server.level;

import alternate.current.wire.WireHandler;
import ca.spottedleaf.concurrentutil.util.Priority;
import ca.spottedleaf.moonrise.common.PlatformHooks;
import ca.spottedleaf.moonrise.common.list.ReferenceList;
import ca.spottedleaf.moonrise.common.list.ShortList;
import ca.spottedleaf.moonrise.common.misc.NearbyPlayers;
import ca.spottedleaf.moonrise.common.util.CoordinateUtils;
import ca.spottedleaf.moonrise.common.util.SimpleThreadUnsafeRandom;
import ca.spottedleaf.moonrise.common.util.TickThread;
import ca.spottedleaf.moonrise.common.util.WorldUtil;
import ca.spottedleaf.moonrise.patches.chunk_system.io.MoonriseRegionFileIO.RegionDataController;
import ca.spottedleaf.moonrise.patches.chunk_system.io.datacontroller.ChunkDataController;
import ca.spottedleaf.moonrise.patches.chunk_system.io.datacontroller.EntityDataController;
import ca.spottedleaf.moonrise.patches.chunk_system.io.datacontroller.PoiDataController;
import ca.spottedleaf.moonrise.patches.chunk_system.io.datacontroller.EntityDataController.EntityRegionFileStorage;
import ca.spottedleaf.moonrise.patches.chunk_system.level.ChunkSystemLevelReader;
import ca.spottedleaf.moonrise.patches.chunk_system.level.ChunkSystemServerLevel;
import ca.spottedleaf.moonrise.patches.chunk_system.level.entity.server.ServerEntityLookup;
import ca.spottedleaf.moonrise.patches.chunk_system.player.RegionizedPlayerChunkLoader;
import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ChunkHolderManager;
import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ChunkTaskScheduler;
import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.NewChunkHolder;
import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.NewChunkHolder.ChunkCompletion;
import ca.spottedleaf.moonrise.patches.chunk_tick_iteration.ChunkTickServerLevel;
import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.Lists;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import io.papermc.paper.configuration.PaperConfigurations;
import io.papermc.paper.entity.activation.ActivationRange;
import io.papermc.paper.event.block.BlockBreakProgressUpdateEvent;
import io.papermc.paper.threadedregions.TickRegions;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.SectionPos;
import net.minecraft.core.HolderSet.Named;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetDefaultSpawnPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.server.level.progress.LoggingLevelLoadListener;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.server.waypoints.ServerWaypointManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.CsvOutput;
import net.minecraft.util.Mth;
import net.minecraft.util.ProgressListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.util.AbortableIterationConsumer.Continuation;
import net.minecraft.util.debug.DebugSubscriptions;
import net.minecraft.util.debug.LevelDebugSynchronizers;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.random.WeightedList;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.RandomSequences;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ReputationEventHandler;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raids;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.Explosion.BlockInteraction;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biome.Precipitation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FuelValues;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.entity.EntityTickList;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.entity.LevelCallback;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventDispatcher;
import net.minecraft.world.level.gameevent.GameEvent.Context;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathTypeCache;
import net.minecraft.world.level.portal.PortalForcer;
import net.minecraft.world.level.redstone.ExperimentalRedstoneUtils;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapIndex;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.waypoints.WaypointTransmitter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.WeatherType;
import org.bukkit.World.Environment;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.block.CraftBlockState;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.generator.CustomChunkGenerator;
import org.bukkit.craftbukkit.generator.CustomWorldChunkManager;
import org.bukkit.craftbukkit.util.WorldUUID;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.LightningStrike;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.inventory.InventoryCloseEvent.Reason;
import org.bukkit.event.server.MapInitializeEvent;
import org.bukkit.event.weather.LightningStrikeEvent;
import org.bukkit.event.weather.WeatherChangeEvent.Cause;
import org.bukkit.event.world.SpawnChangeEvent;
import org.bukkit.event.world.TimeSkipEvent;
import org.bukkit.event.world.WorldSaveEvent;
import org.bukkit.event.world.TimeSkipEvent.SkipReason;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.Merchant;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spigotmc.AsyncCatcher;
import org.spigotmc.SpigotWorldConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class ServerLevel extends Level implements ServerEntityGetter, WorldGenLevel, ChunkSystemServerLevel, ChunkSystemLevelReader, ChunkTickServerLevel {
    public static final BlockPos END_SPAWN_POINT = new BlockPos(100, 50, 0);
    public static final IntProvider RAIN_DELAY = UniformInt.of(12000, 180000);
    public static final IntProvider RAIN_DURATION = UniformInt.of(12000, 24000);
    private static final IntProvider THUNDER_DELAY = UniformInt.of(12000, 180000);
    public static final IntProvider THUNDER_DURATION = UniformInt.of(3600, 15600);
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int EMPTY_TIME_NO_TICK = 300;
    private static final int MAX_SCHEDULED_TICKS_PER_TICK = 65536;
    final List<ServerPlayer> players = Lists.newArrayList();
    public final ServerChunkCache chunkSource;
    private final MinecraftServer server;
    public final PrimaryLevelData serverLevelData;
    final EntityTickList entityTickList = new EntityTickList();
    private final ServerWaypointManager waypointManager;
    private final EnvironmentAttributeSystem environmentAttributes;
    private final GameEventDispatcher gameEventDispatcher;
    public boolean noSave;
    private final SleepStatus sleepStatus;
    private int emptyTime;
    private final PortalForcer portalForcer;
    private final LevelTicks<Block> blockTicks = new LevelTicks(this::isPositionTickingWithEntitiesLoaded);
    private final LevelTicks<Fluid> fluidTicks = new LevelTicks(this::isPositionTickingWithEntitiesLoaded);
    private final PathTypeCache pathTypesByPosCache = new PathTypeCache();
    final Set<Mob> navigatingMobs = new ObjectOpenHashSet();
    volatile boolean isUpdatingNavigations;
    protected final Raids raids;
    private final ObjectLinkedOpenHashSet<BlockEventData> blockEvents = new ObjectLinkedOpenHashSet();
    private final List<BlockEventData> blockEventsToReschedule = new ArrayList<>(64);
    private boolean handlingTick;
    private final List<CustomSpawner> customSpawners;
    private @Nullable EndDragonFight dragonFight;
    final Int2ObjectMap<EnderDragonPart> dragonParts = new Int2ObjectOpenHashMap();
    private final StructureManager structureManager;
    private final StructureCheck structureCheck;
    private final boolean tickTime;
    private final RandomSequences randomSequences;
    final LevelDebugSynchronizers debugSynchronizers = new LevelDebugSynchronizers(this);
    public final LevelStorageSource.LevelStorageAccess levelStorageAccess;
    public final UUID uuid;
    public final LevelLoadListener levelLoadListener;
    public boolean hasPhysicsEvent = true;
    public boolean hasEntityMoveEvent;
    private final WireHandler wireHandler = new WireHandler(this);
    private final RegionizedPlayerChunkLoader.ViewDistanceHolder viewDistanceHolder = new RegionizedPlayerChunkLoader.ViewDistanceHolder();
    private final RegionizedPlayerChunkLoader chunkLoader = new RegionizedPlayerChunkLoader(this);
    private final EntityDataController entityDataController;
    private final PoiDataController poiDataController;
    private final ChunkDataController chunkDataController;
    private final ChunkTaskScheduler chunkTaskScheduler;
    private long lastMidTickFailure;
    private long tickedBlocksOrFluids;
    private int ulyxBlockBudget = Integer.MAX_VALUE;
    private int ulyxFluidBudget = Integer.MAX_VALUE;
    private final NearbyPlayers nearbyPlayers = new NearbyPlayers(this);
    private static final LevelChunk[] EMPTY_LEVEL_CHUNKS = new LevelChunk[0];
    private final ReferenceList<LevelChunk> loadedChunks = new ReferenceList(EMPTY_LEVEL_CHUNKS);
    private final ReferenceList<LevelChunk> tickingChunks = new ReferenceList(EMPTY_LEVEL_CHUNKS);
    private final ReferenceList<LevelChunk> entityTickingChunks = new ReferenceList(EMPTY_LEVEL_CHUNKS);
    private final ReferenceList<LevelChunk> playerTickingChunks = new ReferenceList(EMPTY_LEVEL_CHUNKS);
    private final Long2IntOpenHashMap playerTickingRequests = new Long2IntOpenHashMap();
    private final SimpleThreadUnsafeRandom simpleRandom = new SimpleThreadUnsafeRandom(RandomSupport.generateUniqueSeed());
    static final AtomicReference<Entity> currentlyTickingEntity = new AtomicReference<>();
    private long lagCompensationTick = MinecraftServer.SERVER_INIT;

    @Override
    public @Nullable LevelChunk getChunkIfLoaded(int x, int z) {
        return this.chunkSource.getChunkAtIfLoadedImmediately(x, z);
    }

    @Override
    public ResourceKey<LevelStem> getTypeKey() {
        return this.levelStorageAccess.dimensionType;
    }

    public final boolean areChunksLoadedForMove(AABB box) {
        int minBlockX = Mth.floor(box.minX - 1.0E-7) - 3;
        int maxBlockX = Mth.floor(box.maxX + 1.0E-7) + 3;
        int minBlockZ = Mth.floor(box.minZ - 1.0E-7) - 3;
        int maxBlockZ = Mth.floor(box.maxZ + 1.0E-7) + 3;
        int minChunkX = minBlockX >> 4;
        int maxChunkX = maxBlockX >> 4;
        int minChunkZ = minBlockZ >> 4;
        int maxChunkZ = maxBlockZ >> 4;
        ServerChunkCache chunkProvider = this.getChunkSource();

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (chunkProvider.getChunkAtIfLoadedImmediately(cx, cz) == null) {
                    return false;
                }
            }
        }

        return true;
    }

    public final void loadChunksForMoveAsync(AABB box, Priority priority, Consumer<List<ChunkAccess>> onLoad) {
        int minBlockX = Mth.floor(box.minX - 1.0E-7) - 3;
        int minBlockZ = Mth.floor(box.minZ - 1.0E-7) - 3;
        int maxBlockX = Mth.floor(box.maxX + 1.0E-7) + 3;
        int maxBlockZ = Mth.floor(box.maxZ + 1.0E-7) + 3;
        int minChunkX = minBlockX >> 4;
        int minChunkZ = minBlockZ >> 4;
        int maxChunkX = maxBlockX >> 4;
        int maxChunkZ = maxBlockZ >> 4;
        this.loadChunks(minChunkX, minChunkZ, maxChunkX, maxChunkZ, priority, onLoad);
    }

    public final void loadChunks(int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ, Priority priority, Consumer<List<ChunkAccess>> onLoad) {
        this.moonrise$loadChunksAsync(minChunkX, maxChunkX, minChunkZ, maxChunkZ, priority, onLoad);
    }

    public @Nullable Player getPlayerByUUID(UUID uuid) {
        Player player = this.getServer().getPlayerList().getPlayer(uuid);
        return player != null && player.level() == this ? player : null;
    }

    @Override
    public final LevelChunk moonrise$getFullChunkIfLoaded(int chunkX, int chunkZ) {
        return this.chunkSource.getChunkNow(chunkX, chunkZ);
    }

    @Override
    public final ChunkAccess moonrise$getAnyChunkIfLoaded(int chunkX, int chunkZ) {
        NewChunkHolder newChunkHolder = this.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(CoordinateUtils.getChunkKey(chunkX, chunkZ));
        if (newChunkHolder == null) {
            return null;
        } else {
            ChunkCompletion lastCompletion = newChunkHolder.getLastChunkCompletion();
            return lastCompletion == null ? null : lastCompletion.chunk();
        }
    }

    @Override
    public final ChunkAccess moonrise$getSpecificChunkIfLoaded(int chunkX, int chunkZ, ChunkStatus leastStatus) {
        NewChunkHolder newChunkHolder = this.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(chunkX, chunkZ);
        return newChunkHolder == null ? null : newChunkHolder.getChunkIfPresentUnchecked(leastStatus);
    }

    @Override
    public final void moonrise$midTickTasks() {
        this.server.moonrise$executeMidTickTasks();
    }

    public final ChunkAccess moonrise$syncLoadNonFull(int chunkX, int chunkZ, ChunkStatus status) {
        return this.moonrise$getChunkTaskScheduler().syncLoadNonFull(chunkX, chunkZ, status);
    }

    public final ChunkTaskScheduler moonrise$getChunkTaskScheduler() {
        return this.chunkTaskScheduler;
    }

    public final RegionDataController moonrise$getChunkDataController() {
        return this.chunkDataController;
    }

    public final RegionDataController moonrise$getPoiChunkDataController() {
        return this.poiDataController;
    }

    public final RegionDataController moonrise$getEntityChunkDataController() {
        return this.entityDataController;
    }

    public final int moonrise$getRegionChunkShift() {
        return TickRegions.getRegionChunkShift();
    }

    public final RegionizedPlayerChunkLoader moonrise$getPlayerChunkLoader() {
        return this.chunkLoader;
    }

    public final void moonrise$loadChunksAsync(BlockPos pos, int radiusBlocks, Priority priority, Consumer<List<ChunkAccess>> onLoad) {
        this.moonrise$loadChunksAsync(
            pos.getX() - radiusBlocks >> 4, pos.getX() + radiusBlocks >> 4, pos.getZ() - radiusBlocks >> 4, pos.getZ() + radiusBlocks >> 4, priority, onLoad
        );
    }

    public final void moonrise$loadChunksAsync(BlockPos pos, int radiusBlocks, ChunkStatus chunkStatus, Priority priority, Consumer<List<ChunkAccess>> onLoad) {
        this.moonrise$loadChunksAsync(
            pos.getX() - radiusBlocks >> 4,
            pos.getX() + radiusBlocks >> 4,
            pos.getZ() - radiusBlocks >> 4,
            pos.getZ() + radiusBlocks >> 4,
            chunkStatus,
            priority,
            onLoad
        );
    }

    public final void moonrise$loadChunksAsync(
        int minChunkX, int maxChunkX, int minChunkZ, int maxChunkZ, Priority priority, Consumer<List<ChunkAccess>> onLoad
    ) {
        this.moonrise$loadChunksAsync(minChunkX, maxChunkX, minChunkZ, maxChunkZ, ChunkStatus.FULL, priority, onLoad);
    }

    public final void moonrise$loadChunksAsync(
        int minChunkX, int maxChunkX, int minChunkZ, int maxChunkZ, ChunkStatus chunkStatus, Priority priority, Consumer<List<ChunkAccess>> onLoad
    ) {
        this.moonrise$loadChunksAsync(minChunkX, maxChunkX, minChunkZ, maxChunkZ, chunkStatus, priority, onLoad, null);
    }

    public final void moonrise$loadChunksAsync(
        int minChunkX,
        int maxChunkX,
        int minChunkZ,
        int maxChunkZ,
        ChunkStatus chunkStatus,
        Priority priority,
        Consumer<List<ChunkAccess>> onLoad,
        Consumer<ChunkAccess> onEachLoad
    ) {
        ChunkTaskScheduler chunkTaskScheduler = this.moonrise$getChunkTaskScheduler();
        ChunkHolderManager chunkHolderManager = chunkTaskScheduler.chunkHolderManager;
        int requiredChunks = (maxChunkX - minChunkX + 1) * (maxChunkZ - minChunkZ + 1);
        AtomicInteger loadedChunks = new AtomicInteger();
        Long holderIdentifier = ChunkTaskScheduler.getNextChunkLoadId();
        int ticketLevel = ChunkTaskScheduler.getTicketLevel(chunkStatus);
        List<ChunkAccess> ret = new ArrayList<>(requiredChunks);
        Consumer<ChunkAccess> consumer = chunk -> {
            if (chunk != null) {
                synchronized (ret) {
                    ret.add(chunk);
                }

                chunkHolderManager.addTicketAtLevel(ChunkTaskScheduler.CHUNK_LOAD, chunk.getPos(), ticketLevel, holderIdentifier);
            }

            if (onEachLoad != null) {
                onEachLoad.accept(chunk);
            }

            if (loadedChunks.incrementAndGet() == requiredChunks) {
                boolean var18x = false /* VF: Semaphore variable */;

                try {
                    var18x = true;
                    if (onLoad != null) {
                        onLoad.accept(Collections.unmodifiableList(ret));
                        var18x = false;
                    } else {
                        var18x = false;
                    }
                } finally {
                    if (var18x) {
                        int i = 0;

                        for (int len = ret.size(); i < len; i++) {
                            ChunkPos chunkPos = ret.get(i).getPos();
                            chunkHolderManager.removeTicketAtLevel(ChunkTaskScheduler.CHUNK_LOAD, chunkPos, ticketLevel, holderIdentifier);
                        }
                    }
                }

                int i = 0;

                for (int len = ret.size(); i < len; i++) {
                    ChunkPos chunkPos = ret.get(i).getPos();
                    chunkHolderManager.removeTicketAtLevel(ChunkTaskScheduler.CHUNK_LOAD, chunkPos, ticketLevel, holderIdentifier);
                }
            }
        };

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                PlatformHooks.get().scheduleChunkLoad(this, cx, cz, ChunkStatus.FULL, true, priority, consumer);
            }
        }
    }

    public final RegionizedPlayerChunkLoader.ViewDistanceHolder moonrise$getViewDistanceHolder() {
        return this.viewDistanceHolder;
    }

    public final long moonrise$getLastMidTickFailure() {
        return this.lastMidTickFailure;
    }

    public final void moonrise$setLastMidTickFailure(long time) {
        this.lastMidTickFailure = time;
    }

    public final NearbyPlayers moonrise$getNearbyPlayers() {
        return this.nearbyPlayers;
    }

    public final ReferenceList<LevelChunk> moonrise$getLoadedChunks() {
        return this.loadedChunks;
    }

    public final ReferenceList<LevelChunk> moonrise$getTickingChunks() {
        return this.tickingChunks;
    }

    public final ReferenceList<LevelChunk> moonrise$getEntityTickingChunks() {
        return this.entityTickingChunks;
    }

    @Override
    public final boolean moonrise$areChunksLoaded(int fromX, int fromZ, int toX, int toZ) {
        ServerChunkCache chunkSource = this.chunkSource;

        for (int currZ = fromZ; currZ <= toZ; currZ++) {
            for (int currX = fromX; currX <= toX; currX++) {
                if (!chunkSource.hasChunk(currX, currZ)) {
                    return false;
                }
            }
        }

        return true;
    }

    public final void moonrise$issueEmergencySave() {
        if (!UlyxConfig.isBehaviorDisableWorldDataSaving()) {
            this.moonrise$getChunkTaskScheduler().chunkHolderManager.saveAllChunks(true, true, true, true);
        }
    }

    public final ReferenceList<LevelChunk> moonrise$getPlayerTickingChunks() {
        return this.playerTickingChunks;
    }

    public final void moonrise$markChunkForPlayerTicking(LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        if (this.playerTickingRequests.containsKey(CoordinateUtils.getChunkKey(pos))) {
            this.playerTickingChunks.add(chunk);
        }
    }

    public final void moonrise$removeChunkForPlayerTicking(LevelChunk chunk) {
        this.playerTickingChunks.remove(chunk);
    }

    public final void moonrise$addPlayerTickingRequest(int chunkX, int chunkZ) {
        TickThread.ensureTickThread(this, chunkX, chunkZ, "Cannot add ticking request async");
        long chunkKey = CoordinateUtils.getChunkKey(chunkX, chunkZ);
        if (this.playerTickingRequests.addTo(chunkKey, 1) == 0) {
            NewChunkHolder chunkHolder = this.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(chunkKey);
            if (chunkHolder != null && chunkHolder.isTickingReady()) {
                this.playerTickingChunks.add((LevelChunk)chunkHolder.getCurrentChunk());
            }
        }
    }

    public final void moonrise$removePlayerTickingRequest(int chunkX, int chunkZ) {
        TickThread.ensureTickThread(this, chunkX, chunkZ, "Cannot remove ticking request async");
        long chunkKey = CoordinateUtils.getChunkKey(chunkX, chunkZ);
        int val = this.playerTickingRequests.addTo(chunkKey, -1);
        if (val <= 0) {
            throw new IllegalStateException("Negative counter");
        } else if (val == 1) {
            NewChunkHolder chunkHolder = this.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(chunkKey);
            if (chunkHolder != null && chunkHolder.isTickingReady()) {
                this.playerTickingChunks.remove((LevelChunk)chunkHolder.getCurrentChunk());
            }
        }
    }

    public ServerLevel(
        MinecraftServer server,
        Executor dispatcher,
        LevelStorageSource.LevelStorageAccess levelStorageAccess,
        PrimaryLevelData serverLevelData,
        ResourceKey<Level> dimension,
        LevelStem levelStem,
        boolean isDebug,
        long biomeZoomSeed,
        List<CustomSpawner> customSpawners,
        boolean tickTime,
        @Nullable RandomSequences randomSequences,
        Environment env,
        ChunkGenerator gen,
        BiomeProvider biomeProvider
    ) {
        super(
            serverLevelData,
            dimension,
            server.registryAccess(),
            levelStem.type(),
            false,
            isDebug,
            biomeZoomSeed,
            server.getMaxChainedNeighborUpdates(),
            gen,
            biomeProvider,
            env,
            spigotConfig -> server.paperConfigurations
                .createWorldConfig(
                    PaperConfigurations.createWorldContextMap(
                        levelStorageAccess.levelDirectory.path(),
                        serverLevelData.getLevelName(),
                        dimension.identifier(),
                        spigotConfig,
                        server.registryAccess(),
                        serverLevelData.getGameRules()
                    )
                ),
            dispatcher
        );
        this.levelStorageAccess = levelStorageAccess;
        this.uuid = WorldUUID.getOrCreate(levelStorageAccess.levelDirectory.path().toFile());
        this.levelLoadListener = new LoggingLevelLoadListener(false, this);
        this.tickTime = tickTime;
        this.server = server;
        this.customSpawners = customSpawners;
        this.serverLevelData = serverLevelData;
        net.minecraft.world.level.chunk.ChunkGenerator chunkGenerator = levelStem.generator();
        this.serverLevelData.setWorld(this);
        if (biomeProvider != null) {
            BiomeSource biomeSource = new CustomWorldChunkManager(
                this.getWorld(), biomeProvider, this.server.registryAccess().lookupOrThrow(Registries.BIOME), chunkGenerator.getBiomeSource()
            );
            if (chunkGenerator instanceof NoiseBasedChunkGenerator noiseBased) {
                chunkGenerator = new NoiseBasedChunkGenerator(biomeSource, noiseBased.settings);
            } else if (chunkGenerator instanceof FlatLevelSource flatLevel) {
                chunkGenerator = new FlatLevelSource(flatLevel.settings(), biomeSource);
            }
        }

        if (gen != null) {
            chunkGenerator = new CustomChunkGenerator(this, chunkGenerator, gen);
        }

        boolean flag = server.forceSynchronousWrites();
        DataFixer fixerUpper = server.getFixerUpper();
        this.chunkSource = new ServerChunkCache(
            this,
            levelStorageAccess,
            fixerUpper,
            server.getStructureManager(),
            dispatcher,
            chunkGenerator,
            super.spigotConfig.viewDistance,
            super.spigotConfig.simulationDistance,
            flag,
            null,
            () -> server.overworld().getDataStorage()
        );
        this.chunkSource.getGeneratorState().ensureStructuresGenerated();
        this.portalForcer = new PortalForcer(this);
        if (this.canHaveWeather()) {
            this.prepareWeather();
        }

        this.raids = (Raids)this.getDataStorage().computeIfAbsent(Raids.getType(this.dimensionTypeRegistration()));
        if (!server.isSingleplayer()) {
            serverLevelData.setGameType(server.getDefaultGameType());
        }

        long seed = server.getWorldData().worldGenOptions().seed();
        this.structureCheck = new StructureCheck(
            this.chunkSource.chunkScanner(),
            this.registryAccess(),
            server.getStructureManager(),
            this.getTypeKey(),
            chunkGenerator,
            this.chunkSource.randomState(),
            this,
            chunkGenerator.getBiomeSource(),
            seed,
            fixerUpper
        );
        this.structureManager = new StructureManager(this, this.serverLevelData.worldGenOptions(), this.structureCheck);
        if ((this.dimension() != Level.END || !this.dimensionTypeRegistration().is(BuiltinDimensionTypes.END)) && env != Environment.THE_END) {
            this.dragonFight = null;
        } else {
            this.dragonFight = new EndDragonFight(this, this.serverLevelData.worldGenOptions().seed(), this.serverLevelData.endDragonFightData());
        }

        this.sleepStatus = new SleepStatus();
        this.gameEventDispatcher = new GameEventDispatcher(this);
        this.randomSequences = Objects.requireNonNullElseGet(
            randomSequences, () -> (RandomSequences)this.getDataStorage().computeIfAbsent(RandomSequences.TYPE)
        );
        this.waypointManager = new ServerWaypointManager();
        this.environmentAttributes = EnvironmentAttributeSystem.builder().addDefaultLayers(this).build();
        if (!UlyxConfig.isBehaviorDisableSkyBrightnessUpdates()) {
            this.updateSkyBrightness();
        }

        this.moonrise$setEntityLookup(new ServerEntityLookup(this, this.new EntityCallbacks()));
        this.chunkTaskScheduler = new ChunkTaskScheduler(this);
        this.entityDataController = new EntityDataController(
            new EntityRegionFileStorage(
                new RegionStorageInfo(levelStorageAccess.getLevelId(), dimension, "entities"),
                levelStorageAccess.getDimensionPath(dimension).resolve("entities"),
                server.forceSynchronousWrites()
            ),
            this.chunkTaskScheduler
        );
        this.poiDataController = new PoiDataController(this, this.chunkTaskScheduler);
        this.chunkDataController = new ChunkDataController(this, this.chunkTaskScheduler);
        this.getCraftServer().addWorld(this.getWorld());
    }

    @Override
    public boolean hasChunk(int chunkX, int chunkZ) {
        return this.getChunkSource().getChunkAtIfLoadedImmediately(chunkX, chunkZ) != null;
    }

    @Deprecated
    @VisibleForTesting
    public void setDragonFight(@Nullable EndDragonFight dragonFight) {
        this.dragonFight = dragonFight;
    }

    public void setWeatherParameters(int clearTime, int weatherTime, boolean isRaining, boolean isThundering) {
        this.serverLevelData.setClearWeatherTime(clearTime);
        this.serverLevelData.setRainTime(weatherTime);
        this.serverLevelData.setThunderTime(weatherTime);
        this.serverLevelData.setRaining(isRaining, Cause.COMMAND);
        this.serverLevelData.setThundering(isThundering, org.bukkit.event.weather.ThunderChangeEvent.Cause.COMMAND);
    }

    @Override
    public Holder<Biome> getUncachedNoiseBiome(int x, int y, int z) {
        return this.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(x, y, z, this.getChunkSource().randomState().sampler());
    }

    public StructureManager structureManager() {
        return this.structureManager;
    }

    @Override
    public EnvironmentAttributeSystem environmentAttributes() {
        return this.environmentAttributes;
    }

    static boolean ulyxTickDue(long tick, int interval) {
        return interval <= 1 || tick % interval == 0L;
    }

    long ulyxTickCadence(long gameTime) {
        return this.tickTime ? gameTime : this.server.getTickCount();
    }

    // Only sample during sustained overload. Sprint/step commands must retain Paper's limits.
    private long ulyxScheduledTickBudget() {
        if (!UlyxConfig.isEfficientTickLimiterEnabled() || this.server.getTickCount() < 100) {
            return 0L;
        }
        var manager = this.server.tickRateManager();
        long target = manager.nanosecondsPerTick();
        if (manager.isFrozen() || manager.isSprinting() || this.server.getAverageTickTimeNanos() <= target
            || this.server.getCurrentSmoothedTickTime() * 1_000_000.0 <= target) {
            return 0L;
        }
        return target / 10L; // per scheduled queue, based on the configured tick rate
    }

    static int ulyxNextTickBudget(long processed, long elapsed, long budget) {
        if (processed == 0L || elapsed <= budget / 2L) {
            return Integer.MAX_VALUE;
        }
        // Estimate throughput from the last batch. Bound the effect of spikes and allow recovery.
        long estimate = (long)(processed * (double)budget / Math.max(1L, elapsed));
        return (int)Math.clamp(estimate, Math.max(1L, processed / 4L), Math.min(Integer.MAX_VALUE, processed * 2L));
    }

    public void tick(BooleanSupplier hasTimeLeft) {
        ProfilerFiller profilerFiller = Profiler.get();
        this.handlingTick = true;
        TickRateManager tickRateManager = this.tickRateManager();
        boolean runsNormally = tickRateManager.runsNormally();
        if (runsNormally) {
            profilerFiller.push("world border");
            this.getWorldBorder().tick();
            profilerFiller.popPush("weather");
            this.advanceWeatherCycle();
            profilerFiller.pop();
        }

        int i = (Integer)this.getGameRules().get(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
        if (this.sleepStatus.areEnoughSleeping(i) && this.sleepStatus.areEnoughDeepSleeping(i, this.players)) {
            long newDayTime = super.levelData.getDayTime() + 24000L;
            TimeSkipEvent event = new TimeSkipEvent(this.getWorld(), SkipReason.NIGHT_SKIP, newDayTime - newDayTime % 24000L - this.getDayTime());
            if ((Boolean)this.getGameRules().get(GameRules.ADVANCE_TIME) && event.callEvent()) {
                this.setDayTime(this.getDayTime() + event.getSkipAmount());
            }

            if (!event.isCancelled()) {
                this.wakeUpAllPlayers();
            }

            if (!UlyxConfig.isBehaviorDisableWeatherCycle() && (Boolean)this.getGameRules().get(GameRules.ADVANCE_WEATHER) && this.isRaining()) {
                this.resetWeatherCycle();
            }
        }

        this.updateSkyBrightness();
        if (runsNormally) {
            this.tickTime();
        }

        profilerFiller.push("tickPending");
        long gameTime = this.getGameTime();
        long cadence = this.ulyxTickCadence(gameTime);
        if (!this.isDebug() && runsNormally) {
            long budget = this.ulyxScheduledTickBudget();
            if (budget == 0L) {
                this.ulyxBlockBudget = this.ulyxFluidBudget = Integer.MAX_VALUE;
            }
            // Limit collection, never interrupt callbacks: LevelTicks retains overdue work and its priority order.
            profilerFiller.push("blockTicks");
            if (ulyxTickDue(cadence, UlyxConfig.worldTickInterval("block"))) {
                long before = this.tickedBlocksOrFluids;
                long start = budget == 0L ? 0L : System.nanoTime();
                this.blockTicks.tick(gameTime, Math.min(this.paperConfig().environment.maxBlockTicks, this.ulyxBlockBudget), this::tickBlock);
                if (budget > 0L) {
                    this.ulyxBlockBudget = ulyxNextTickBudget(this.tickedBlocksOrFluids - before, System.nanoTime() - start, budget);
                }
            }
            profilerFiller.popPush("fluidTicks");
            if (ulyxTickDue(cadence, UlyxConfig.worldTickInterval("fluid"))) {
                long before = this.tickedBlocksOrFluids;
                long start = budget == 0L ? 0L : System.nanoTime();
                this.fluidTicks.tick(gameTime, Math.min(this.paperConfig().environment.maxFluidTicks, this.ulyxFluidBudget), this::tickFluid);
                if (budget > 0L) {
                    this.ulyxFluidBudget = ulyxNextTickBudget(this.tickedBlocksOrFluids - before, System.nanoTime() - start, budget);
                }
            }
            profilerFiller.pop();
        }

        profilerFiller.popPush("raid");
        if (runsNormally) {
            this.raids.tick(this);
        }

        profilerFiller.popPush("chunkSource");
        this.getChunkSource().tick(hasTimeLeft, true);
        profilerFiller.popPush("blockEvents");
        if (runsNormally && ulyxTickDue(cadence, UlyxConfig.worldTickInterval("event"))) {
            this.runBlockEvents();
        }

        this.handlingTick = false;
        profilerFiller.pop();
        boolean hasActiveTickets = !this.paperConfig().unsupportedSettings.disableWorldTickingWhenEmpty || this.chunkSource.hasActiveTickets();
        if (hasActiveTickets) {
            this.resetEmptyTime();
        }

        if (runsNormally) {
            this.emptyTime++;
        }

        if (this.emptyTime < 300) {
            profilerFiller.push("entities");
            if (this.dragonFight != null && runsNormally) {
                profilerFiller.push("dragonFight");
                this.dragonFight.tick();
                profilerFiller.pop();
            }

            ActivationRange.activateEntities(this);
            this.entityTickList.forEach(entity -> {
                entity.activatedPriorityReset = false;
                if (!entity.isRemoved() && !tickRateManager.isEntityFrozen(entity)) {
                    profilerFiller.push("checkDespawn");
                    entity.checkDespawn();
                    profilerFiller.pop();
                    Entity vehicle = entity.getVehicle();
                    if (vehicle != null) {
                        if (!vehicle.isRemoved() && vehicle.hasPassenger(entity)) {
                            return;
                        }

                        entity.stopRiding();
                    }

                    profilerFiller.push("tick");
                    this.guardEntityTick(this::tickNonPassenger, entity);
                    profilerFiller.pop();
                }
            });
            profilerFiller.popPush("blockEntities");
            this.tickBlockEntities();
            profilerFiller.pop();
        }

        profilerFiller.push("entityManagement");
        profilerFiller.pop();
        profilerFiller.push("debugSynchronizers");
        if (this.debugSynchronizers.hasAnySubscriberFor(DebugSubscriptions.NEIGHBOR_UPDATES)) {
            super.neighborUpdater
                .setDebugListener(blockPos -> this.debugSynchronizers.broadcastEventToTracking(blockPos, DebugSubscriptions.NEIGHBOR_UPDATES, blockPos));
        } else {
            super.neighborUpdater.setDebugListener(null);
        }

        this.debugSynchronizers.tick(this.server.debugSubscribers());
        profilerFiller.pop();
        this.environmentAttributes().invalidateTickCache();
    }

    @Override
    public boolean shouldTickBlocksAt(long chunkPos) {
        NewChunkHolder holder = this.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(chunkPos);
        return holder != null && holder.isTickingReady();
    }

    protected void tickTime() {
        if (this.tickTime) {
            long l = super.levelData.getGameTime() + 1L;
            this.serverLevelData.setGameTime(l);
            Profiler.get().push("scheduledFunctions");
            this.serverLevelData.getScheduledEvents().tick(this.server, l);
            Profiler.get().pop();
            if ((Boolean)this.getGameRules().get(GameRules.ADVANCE_TIME)) {
                this.setDayTime(super.levelData.getDayTime() + 1L);
            }
        }
    }

    public void setDayTime(long time) {
        this.serverLevelData.setDayTime(time);
    }

    public long getDayCount() {
        return this.getDayTime() / 24000L;
    }

    public void tickCustomSpawners(boolean spawnEnemies) {
        for (CustomSpawner customSpawner : this.customSpawners) {
            customSpawner.tick(this, spawnEnemies);
        }
    }

    private void wakeUpAllPlayers() {
        this.sleepStatus.removeAllSleepers();
        this.players.stream().filter(LivingEntity::isSleeping).collect(Collectors.toList()).forEach(player -> player.stopSleepInBed(false, false));
    }

    private void optimiseRandomTick(LevelChunk chunk, int tickSpeed) {
        LevelChunkSection[] sections = chunk.getSections();
        int minSection = WorldUtil.getMinSection(this);
        SimpleThreadUnsafeRandom simpleRandom = this.simpleRandom;
        boolean doubleTickFluids = !PlatformHooks.get().configFixMC224294();
        ChunkPos cpos = chunk.getPos();
        int offsetX = cpos.x << 4;
        int offsetZ = cpos.z << 4;
        int sectionIndex = 0;

        for (int sectionsLen = sections.length; sectionIndex < sectionsLen; sectionIndex++) {
            int offsetY = sectionIndex + minSection << 4;
            LevelChunkSection section = sections[sectionIndex];
            PalettedContainer<BlockState> states = section.states;
            if (section.isRandomlyTickingBlocks()) {
                ShortList tickList = section.moonrise$getTickingBlockList();

                for (int i = 0; i < tickSpeed; i++) {
                    int tickingBlocks = tickList.size();
                    int index = simpleRandom.nextInt() & 4095;
                    if (index < tickingBlocks) {
                        int location = tickList.getRaw(index) & '\uffff';
                        BlockState state = (BlockState)states.get(location);
                        BlockPos pos = new BlockPos(location & 15 | offsetX, location >>> 8 & 15 | offsetY, location >>> 4 & 15 | offsetZ);
                        state.randomTick(this, pos, simpleRandom);
                        if (doubleTickFluids) {
                            FluidState fluidState = state.getFluidState();
                            if (fluidState.isRandomlyTicking()) {
                                fluidState.randomTick(this, pos, simpleRandom);
                            }
                        }
                    }
                }
            }
        }
    }

    boolean ulyxPrecipitationDue() {
        return !this.paperConfig().environment.disableIceAndSnow
            && ulyxTickDue(this.ulyxTickCadence(this.getGameTime()), UlyxConfig.getPerformanceTickingWorldTicksBetweenPrecipitationUpdates());
    }

    public void tickChunk(LevelChunk chunk, int randomTickSpeed) {
        this.tickChunk(chunk, randomTickSpeed, this.ulyxPrecipitationDue());
    }

    void tickChunk(LevelChunk chunk, int randomTickSpeed, boolean precipitation) {
        ProfilerFiller profilerFiller = Profiler.get();
        profilerFiller.push("iceandsnow");
        if (precipitation) {
            SimpleThreadUnsafeRandom simpleRandom = this.simpleRandom;
            ChunkPos pos = chunk.getPos();
            int minBlockX = pos.getMinBlockX();
            int minBlockZ = pos.getMinBlockZ();
            for (int i = 0; i < randomTickSpeed; i++) {
                if (simpleRandom.nextInt(48) == 0) {
                    this.tickPrecipitation(this.getBlockRandomPos(minBlockX, 0, minBlockZ, 15));
                }
            }
        }

        profilerFiller.popPush("tickBlocks");
        if (randomTickSpeed > 0) {
            this.optimiseRandomTick(chunk, randomTickSpeed);
        }

        profilerFiller.pop();
    }

    public void tickThunder(LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        boolean isRaining = this.isRaining();
        int minBlockX = pos.getMinBlockX();
        int minBlockZ = pos.getMinBlockZ();
        ProfilerFiller profilerFiller = Profiler.get();
        profilerFiller.push("thunder");
        if (!this.paperConfig().environment.disableThunder
            && isRaining
            && this.isThundering()
            && super.spigotConfig.thunderChance > 0
            && super.random.nextInt(super.spigotConfig.thunderChance) == 0) {
            BlockPos blockPos = this.findLightningTargetAround(this.getBlockRandomPos(minBlockX, 0, minBlockZ, 15));
            if (this.isRainingAt(blockPos)) {
                DifficultyInstance currentDifficultyAt = this.getCurrentDifficultyAt(blockPos);
                boolean flag = (Boolean)this.getGameRules().get(GameRules.SPAWN_MOBS)
                    && super.random.nextDouble()
                        < currentDifficultyAt.getEffectiveDifficulty() * this.paperConfig().entities.spawning.skeletonHorseThunderSpawnChance.or(0.01)
                    && !this.getBlockState(blockPos.below()).is(BlockTags.LIGHTNING_RODS);
                if (flag) {
                    SkeletonHorse skeletonHorse = (SkeletonHorse)EntityType.SKELETON_HORSE.create(this, EntitySpawnReason.EVENT);
                    if (skeletonHorse != null) {
                        skeletonHorse.setTrap(true);
                        skeletonHorse.setAge(0);
                        skeletonHorse.setPos(blockPos.getX(), blockPos.getY(), blockPos.getZ());
                        this.addFreshEntity(skeletonHorse, SpawnReason.LIGHTNING);
                    }
                }

                LightningBolt lightningBolt = (LightningBolt)EntityType.LIGHTNING_BOLT.create(this, EntitySpawnReason.EVENT);
                if (lightningBolt != null) {
                    lightningBolt.snapTo(Vec3.atBottomCenterOf(blockPos));
                    lightningBolt.setVisualOnly(flag);
                    this.strikeLightning(lightningBolt, org.bukkit.event.weather.LightningStrikeEvent.Cause.WEATHER);
                }
            }
        }

        profilerFiller.pop();
    }

    @VisibleForTesting
    public void tickPrecipitation(BlockPos pos) {
        BlockPos heightmapPos = this.getHeightmapPos(Types.MOTION_BLOCKING, pos);
        BlockPos blockPos = heightmapPos.below();
        Biome biome = (Biome)this.getBiome(heightmapPos).value();
        if (biome.shouldFreeze(this, blockPos)) {
            CraftEventFactory.handleBlockFormEvent(this, blockPos, Blocks.ICE.defaultBlockState(), 3, null);
        }

        if (this.isRaining()) {
            int i = (Integer)this.getGameRules().get(GameRules.MAX_SNOW_ACCUMULATION_HEIGHT);
            if (i > 0 && biome.shouldSnow(this, heightmapPos)) {
                BlockState blockState = this.getBlockState(heightmapPos);
                if (blockState.is(Blocks.SNOW)) {
                    int layersValue = (Integer)blockState.getValue(SnowLayerBlock.LAYERS);
                    if (layersValue < Math.min(i, 8)) {
                        BlockState blockState1 = (BlockState)blockState.setValue(SnowLayerBlock.LAYERS, layersValue + 1);
                        Block.pushEntitiesUp(blockState, blockState1, this, heightmapPos);
                        CraftEventFactory.handleBlockFormEvent(this, heightmapPos, blockState1, 3, null);
                    }
                } else {
                    CraftEventFactory.handleBlockFormEvent(this, heightmapPos, Blocks.SNOW.defaultBlockState(), 3, null);
                }
            }

            Precipitation precipitationAt = biome.getPrecipitationAt(blockPos, this.getSeaLevel());
            if (precipitationAt != Precipitation.NONE) {
                BlockState blockState2 = this.getBlockState(blockPos);
                blockState2.getBlock().handlePrecipitation(blockState2, this, blockPos, precipitationAt);
            }
        }
    }

    public Optional<BlockPos> findLightningRod(BlockPos pos) {
        Optional<BlockPos> optional = this.getPoiManager()
            .findClosest(
                poiType -> poiType.is(PoiTypes.LIGHTNING_ROD),
                blockPos -> blockPos.getY() == this.getHeight(Types.WORLD_SURFACE, blockPos.getX(), blockPos.getZ()) - 1,
                pos,
                128,
                Occupancy.ANY
            );
        return optional.map(blockPos -> blockPos.above(1));
    }

    protected BlockPos findLightningTargetAround(BlockPos pos) {
        return this.findLightningTargetAround(pos, false);
    }

    public BlockPos findLightningTargetAround(BlockPos pos, boolean returnNullWhenNoTarget) {
        BlockPos heightmapPos = this.getHeightmapPos(Types.MOTION_BLOCKING, pos);
        Optional<BlockPos> optional = this.findLightningRod(heightmapPos);
        if (optional.isPresent()) {
            return optional.get();
        } else {
            AABB aabb = AABB.encapsulatingFullBlocks(heightmapPos, heightmapPos.atY(this.getMaxY() + 1)).inflate(3.0);
            List<LivingEntity> entitiesOfClass = this.getEntitiesOfClass(
                LivingEntity.class, aabb, entity -> entity.isAlive() && this.canSeeSky(entity.blockPosition()) && !entity.isSpectator()
            );
            if (!entitiesOfClass.isEmpty()) {
                return entitiesOfClass.get(super.random.nextInt(entitiesOfClass.size())).blockPosition();
            } else if (returnNullWhenNoTarget) {
                return null;
            } else {
                if (heightmapPos.getY() == this.getMinY() - 1) {
                    heightmapPos = heightmapPos.above(2);
                }

                return heightmapPos;
            }
        }
    }

    public boolean isHandlingTick() {
        return this.handlingTick;
    }

    public boolean canSleepThroughNights() {
        return (Integer)this.getGameRules().get(GameRules.PLAYERS_SLEEPING_PERCENTAGE) <= 100;
    }

    private void announceSleepStatus() {
        if (this.canSleepThroughNights() && (!this.getServer().isSingleplayer() || this.getServer().isPublished())) {
            int i = (Integer)this.getGameRules().get(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
            Component component;
            if (this.sleepStatus.areEnoughSleeping(i)) {
                component = Component.translatable("sleep.skipping_night");
            } else {
                component = Component.translatable(
                    "sleep.players_sleeping", new Object[]{this.sleepStatus.amountSleeping(), this.sleepStatus.sleepersNeeded(i)}
                );
            }

            for (ServerPlayer serverPlayer : this.players) {
                serverPlayer.displayClientMessage(component, true);
            }
        }
    }

    public void updateSleepingPlayerList() {
        if (!this.players.isEmpty() && this.sleepStatus.update(this.players)) {
            this.announceSleepStatus();
        }
    }

    public ServerScoreboard getScoreboard() {
        return this.server.getScoreboard();
    }

    public ServerWaypointManager getWaypointManager() {
        return this.waypointManager;
    }

    public DifficultyInstance getCurrentDifficultyAt(BlockPos pos) {
        long l = 0L;
        float f = 0.0F;
        ChunkAccess chunk = this.getChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()), ChunkStatus.FULL, false);
        if (chunk != null) {
            l = chunk.getInhabitedTime();
            f = this.getMoonBrightness(pos);
        }

        return new DifficultyInstance(this.getDifficulty(), this.getDayTime(), l, f);
    }

    public float getMoonBrightness(BlockPos pos) {
        MoonPhase moonPhase = (MoonPhase)this.environmentAttributes.getValue(EnvironmentAttributes.MOON_PHASE, pos);
        return DimensionType.MOON_BRIGHTNESS_PER_PHASE[moonPhase.index()];
    }

    private void advanceWeatherCycle() {
        boolean isRaining = this.isRaining();
        if (this.canHaveWeather()) {
            if (!UlyxConfig.isBehaviorDisableWeatherCycle() && (Boolean)this.getGameRules().get(GameRules.ADVANCE_WEATHER)) {
                int clearWeatherTime = this.serverLevelData.getClearWeatherTime();
                int thunderTime = this.serverLevelData.getThunderTime();
                int rainTime = this.serverLevelData.getRainTime();
                boolean isThundering = super.levelData.isThundering();
                boolean isRaining1 = super.levelData.isRaining();
                if (clearWeatherTime > 0) {
                    clearWeatherTime--;
                    thunderTime = isThundering ? 0 : 1;
                    rainTime = isRaining1 ? 0 : 1;
                    isThundering = false;
                    isRaining1 = false;
                } else {
                    if (thunderTime > 0) {
                        if (--thunderTime == 0) {
                            isThundering = !isThundering;
                        }
                    } else if (isThundering) {
                        thunderTime = THUNDER_DURATION.sample(super.random);
                    } else {
                        thunderTime = THUNDER_DELAY.sample(super.random);
                    }

                    if (rainTime > 0) {
                        if (--rainTime == 0) {
                            isRaining1 = !isRaining1;
                        }
                    } else if (isRaining1) {
                        rainTime = RAIN_DURATION.sample(super.random);
                    } else {
                        rainTime = RAIN_DELAY.sample(super.random);
                    }
                }

                this.serverLevelData.setThunderTime(thunderTime);
                this.serverLevelData.setRainTime(rainTime);
                this.serverLevelData.setClearWeatherTime(clearWeatherTime);
                this.serverLevelData.setThundering(isThundering, org.bukkit.event.weather.ThunderChangeEvent.Cause.NATURAL);
                this.serverLevelData.setRaining(isRaining1, Cause.NATURAL);
            }

            super.oThunderLevel = super.thunderLevel;
            if (super.levelData.isThundering()) {
                super.thunderLevel += 0.01F;
            } else {
                super.thunderLevel -= 0.01F;
            }

            super.thunderLevel = Mth.clamp(super.thunderLevel, 0.0F, 1.0F);
            super.oRainLevel = super.rainLevel;
            if (super.levelData.isRaining()) {
                super.rainLevel += 0.01F;
            } else {
                super.rainLevel -= 0.01F;
            }

            super.rainLevel = Mth.clamp(super.rainLevel, 0.0F, 1.0F);
        }

        for (ServerPlayer player : this.players) {
            if (player.level() == this) {
                player.tickWeather();
            }
        }

        if (isRaining != this.isRaining()) {
            for (ServerPlayer playerx : this.players) {
                if (playerx.level() == this) {
                    playerx.setPlayerWeather(!isRaining ? WeatherType.DOWNFALL : WeatherType.CLEAR, false);
                }
            }
        }

        for (ServerPlayer playerxx : this.players) {
            if (playerxx.level() == this) {
                playerxx.updateWeather(super.oRainLevel, super.rainLevel, super.oThunderLevel, super.thunderLevel);
            }
        }
    }

    @VisibleForTesting
    public void resetWeatherCycle() {
        if (UlyxConfig.isBehaviorDisableWeatherCycle()) {
            return;
        }
        this.serverLevelData.setRaining(false, Cause.SLEEP);
        if (!this.serverLevelData.isRaining()) {
            this.serverLevelData.setRainTime(0);
        }

        this.serverLevelData.setThundering(false, org.bukkit.event.weather.ThunderChangeEvent.Cause.SLEEP);
        if (!this.serverLevelData.isThundering()) {
            this.serverLevelData.setThunderTime(0);
        }
    }

    public void resetEmptyTime() {
        this.emptyTime = 0;
    }

    private void tickFluid(BlockPos pos, Fluid fluid) {
        BlockState blockState = this.getBlockState(pos);
        FluidState fluidState = blockState.getFluidState();
        if (fluidState.is(fluid)) {
            fluidState.tick(this, pos, blockState);
        }

        if ((++this.tickedBlocksOrFluids & 7L) != 0L) {
            this.server.moonrise$executeMidTickTasks();
        }
    }

    private void tickBlock(BlockPos pos, Block block) {
        BlockState blockState = this.getBlockState(pos);
        if (blockState.is(block)) {
            blockState.tick(this, pos, super.random);
        }

        if ((++this.tickedBlocksOrFluids & 7L) != 0L) {
            this.server.moonrise$executeMidTickTasks();
        }
    }

    public static List<Entity> getCurrentlyTickingEntities() {
        Entity ticking = currentlyTickingEntity.get();
        return Arrays.asList(ticking == null ? new Entity[0] : new Entity[]{ticking});
    }

    public void tickNonPassenger(Entity entity) {
        TickThread.ensureTickThread("Cannot tick an entity off-main");

        try {
            if (currentlyTickingEntity.get() == null) {
                currentlyTickingEntity.lazySet(entity);
            }

            if (!(entity instanceof Player)) {
                Identifier ulyxEntityTypeKey = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
                if (ulyxEntityTypeKey != null && UlyxConfig.isLimitersNonTickableEntity(ulyxEntityTypeKey.getPath())) {
                    return;
                }
            }

            entity.setOldPosAndRot();
            ProfilerFiller profilerFiller = Profiler.get();
            entity.tickCount++;
            entity.totalEntityAge++;
            profilerFiller.push(() -> BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
            profilerFiller.incrementCounter("tickNonPassenger");
            boolean isActive = ActivationRange.checkIfActive(entity);
            if (isActive) {
                entity.tick();
                entity.postTick();
            } else {
                entity.inactiveTick();
            }

            profilerFiller.pop();

            for (Entity entity1 : entity.getPassengers()) {
                this.tickPassenger(entity, entity1, isActive);
            }
        } finally {
            if (currentlyTickingEntity.get() == entity) {
                currentlyTickingEntity.lazySet(null);
            }
        }
    }

    private void tickPassenger(Entity ridingEntity, Entity passengerEntity, boolean isActive) {
        if (!passengerEntity.isRemoved() && passengerEntity.getVehicle() == ridingEntity) {
            if (passengerEntity instanceof Player || this.entityTickList.contains(passengerEntity)) {
                if (!(passengerEntity instanceof Player)) {
                    Identifier ulyxPassengerTypeKey = BuiltInRegistries.ENTITY_TYPE.getKey(passengerEntity.getType());
                    if (ulyxPassengerTypeKey != null && UlyxConfig.isLimitersNonTickableEntity(ulyxPassengerTypeKey.getPath())) {
                        return;
                    }
                }

                passengerEntity.setOldPosAndRot();
                passengerEntity.tickCount++;
                passengerEntity.totalEntityAge++;
                ProfilerFiller profilerFiller = Profiler.get();
                profilerFiller.push(() -> BuiltInRegistries.ENTITY_TYPE.getKey(passengerEntity.getType()).toString());
                profilerFiller.incrementCounter("tickPassenger");
                if (isActive) {
                    passengerEntity.rideTick();
                    passengerEntity.postTick();
                } else {
                    passengerEntity.setDeltaMovement(Vec3.ZERO);
                    passengerEntity.inactiveTick();
                    ridingEntity.positionRider(passengerEntity);
                }

                profilerFiller.pop();

                for (Entity entity : passengerEntity.getPassengers()) {
                    this.tickPassenger(passengerEntity, entity, isActive);
                }
            }
        } else {
            passengerEntity.stopRiding();
        }
    }

    public void updateNeighboursOnBlockSet(BlockPos pos, BlockState state) {
        BlockState blockState = this.getBlockState(pos);
        Block block = blockState.getBlock();
        boolean flag = !state.is(block);
        if (flag) {
            state.affectNeighborsAfterRemoval(this, pos, false);
        }

        this.updateNeighborsAt(pos, blockState.getBlock());
        if (blockState.hasAnalogOutputSignal()) {
            this.updateNeighbourForOutputSignal(pos, block);
        }
    }

    @Override
    public boolean mayInteract(Entity entity, BlockPos pos) {
        return !(entity instanceof Player player && (this.server.isUnderSpawnProtection(this, pos, player) || !this.getWorldBorder().isWithinBounds(pos)));
    }

    public void saveIncrementally(boolean doFull) {
        if (doFull && !UlyxConfig.isBehaviorDisableWorldDataSaving()) {
            Bukkit.getPluginManager().callEvent(new WorldSaveEvent(this.getWorld()));
            this.saveLevelData(false);
            this.saveWorldDataTag();
        }
    }

    public void save(@Nullable ProgressListener progress, boolean flush, boolean skipSave) {
        this.save(progress, flush, skipSave, false);
    }

    public void save(@Nullable ProgressListener progress, boolean flush, boolean skipSave, boolean close) {
        ServerChunkCache chunkSource = this.getChunkSource();
        boolean disabled = UlyxConfig.isBehaviorDisableWorldDataSaving();
        if (!skipSave && !disabled) {
            Bukkit.getPluginManager().callEvent(new WorldSaveEvent(this.getWorld()));
            if (progress != null) {
                progress.progressStartNoAbort(Component.translatable("menu.savingLevel"));
            }

            this.saveLevelData(flush);
            if (progress != null) {
                progress.progressStage(Component.translatable("menu.savingChunks"));
            }

            if (!close) {
                chunkSource.save(flush);
            }
        } else if (disabled && flush && !close) {
            chunkSource.save(true); // drain already submitted writes
        }

        if (close) {
            try {
                chunkSource.close(!skipSave && !disabled);
            } catch (IOException var7) {
                throw new RuntimeException(var7);
            }
        }

        if (!disabled) {
            this.saveWorldDataTag();
        }
    }

    private void saveWorldDataTag() {
        this.serverLevelData.setCustomBossEvents(this.server.getCustomBossEvents().save(this.registryAccess()));
        this.levelStorageAccess.saveDataTag(this.server.registryAccess(), this.serverLevelData, this.server.getPlayerList().getSingleplayerData());
    }

    private void saveLevelData(boolean join) {
        if (this.dragonFight != null) {
            this.serverLevelData.setEndDragonFightData(this.dragonFight.saveData());
        }

        DimensionDataStorage dataStorage = this.getChunkSource().getDataStorage();
        if (join) {
            dataStorage.saveAndJoin();
        } else {
            dataStorage.scheduleSave();
        }
    }

    public <T extends Entity> List<? extends T> getEntities(EntityTypeTest<Entity, T> typeTest, Predicate<? super T> predicate) {
        List<T> list = Lists.newArrayList();
        this.getEntities(typeTest, predicate, list);
        return list;
    }

    public <T extends Entity> void getEntities(EntityTypeTest<Entity, T> typeTest, Predicate<? super T> predicate, List<? super T> output) {
        this.getEntities(typeTest, predicate, output, Integer.MAX_VALUE);
    }

    public <T extends Entity> void getEntities(EntityTypeTest<Entity, T> typeTest, Predicate<? super T> predicate, List<? super T> output, int maxResults) {
        this.getEntities().get(typeTest, entity -> {
            if (predicate.test((T)entity)) {
                output.add((T)entity);
                if (output.size() >= maxResults) {
                    return Continuation.ABORT;
                }
            }

            return Continuation.CONTINUE;
        });
    }

    public List<? extends EnderDragon> getDragons() {
        return this.getEntities(EntityType.ENDER_DRAGON, LivingEntity::isAlive);
    }

    public List<ServerPlayer> getPlayers(Predicate<? super ServerPlayer> predicate) {
        return this.getPlayers(predicate, Integer.MAX_VALUE);
    }

    public List<ServerPlayer> getPlayers(Predicate<? super ServerPlayer> predicate, int maxResults) {
        List<ServerPlayer> list = Lists.newArrayList();

        for (ServerPlayer serverPlayer : this.players) {
            if (predicate.test(serverPlayer)) {
                list.add(serverPlayer);
                if (list.size() >= maxResults) {
                    return list;
                }
            }
        }

        return list;
    }

    public @Nullable ServerPlayer getRandomPlayer() {
        List<ServerPlayer> players = this.getPlayers(LivingEntity::isAlive);
        return players.isEmpty() ? null : players.get(super.random.nextInt(players.size()));
    }

    public boolean addFreshEntity(Entity entity) {
        return this.addFreshEntity(entity, SpawnReason.DEFAULT);
    }

    public boolean addFreshEntity(Entity entity, @Nullable SpawnReason reason) {
        return this.addEntity(entity, reason);
    }

    public boolean addWithUUID(Entity entity) {
        return this.addWithUUID(entity, SpawnReason.DEFAULT);
    }

    public boolean addWithUUID(Entity entity, @Nullable SpawnReason reason) {
        return this.addEntity(entity, reason);
    }

    public void addDuringTeleport(Entity entity) {
        this.addDuringTeleport(entity, null);
    }

    public void addDuringTeleport(Entity entity, @Nullable SpawnReason reason) {
        if (entity instanceof ServerPlayer serverPlayer) {
            this.addPlayer(serverPlayer);
        } else {
            this.addEntity(entity, reason);
        }
    }

    public void addNewPlayer(ServerPlayer player) {
        this.addPlayer(player);
    }

    public void addRespawnedPlayer(ServerPlayer player) {
        this.addPlayer(player);
    }

    private void addPlayer(ServerPlayer player) {
        Entity entity = this.getEntity(player.getUUID());
        if (entity != null) {
            LOGGER.warn("Force-added player with duplicate UUID {}", player.getUUID());
            entity.unRide();
            this.removePlayerImmediately((ServerPlayer)entity, Entity.RemovalReason.DISCARDED);
        }

        this.moonrise$getEntityLookup().addNewEntity(player);
    }

    private boolean addEntity(Entity entity, @Nullable SpawnReason spawnReason) {
        AsyncCatcher.catchOp("entity add");
        entity.generation = false;
        if (entity.valid) {
            MinecraftServer.LOGGER.error("Attempted Double World add on {}", entity, new Throwable());
            return true;
        } else {
            if (entity.spawnReason == null) {
                entity.spawnReason = spawnReason;
            }

            if (entity.isRemoved()) {
                return false;
            } else if (entity instanceof ItemEntity itemEntity && itemEntity.getItem().isEmpty()) {
                return false;
            } else if (super.captureDrops != null && entity instanceof ItemEntity) {
                super.captureDrops.add((ItemEntity)entity);
                return true;
            } else {
                return spawnReason != null && !CraftEventFactory.doEntityAddEventCalling(this, entity, spawnReason)
                    ? false
                    : this.moonrise$getEntityLookup().addNewEntity(entity);
            }
        }
    }

    public boolean tryAddFreshEntityWithPassengers(Entity entity) {
        return this.tryAddFreshEntityWithPassengers(entity, SpawnReason.DEFAULT);
    }

    public boolean tryAddFreshEntityWithPassengers(Entity entity, SpawnReason reason) {
        if (entity.getSelfAndPassengers().map(Entity::getUUID).anyMatch(this.moonrise$getEntityLookup()::hasEntity)) {
            return false;
        } else {
            this.addFreshEntityWithPassengers(entity, reason);
            return true;
        }
    }

    public void unload(LevelChunk chunk) {
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            if (blockEntity instanceof Container) {
                for (HumanEntity human : Lists.newArrayList(((Container)blockEntity).getViewers())) {
                    ((CraftHumanEntity)human).getHandle().closeUnloadedInventory(Reason.UNLOADED);
                }
            }
        }

        chunk.clearAllBlockEntities();
        chunk.unregisterTickContainerFromLevel(this);
        this.debugSynchronizers.dropChunk(chunk.getPos());
    }

    public void removePlayerImmediately(ServerPlayer player, Entity.RemovalReason reason) {
        player.remove(reason, (org.bukkit.event.entity.EntityRemoveEvent.Cause)null);
    }

    public boolean strikeLightning(Entity entitylightning) {
        return this.strikeLightning(entitylightning, org.bukkit.event.weather.LightningStrikeEvent.Cause.UNKNOWN);
    }

    public boolean strikeLightning(Entity entitylightning, org.bukkit.event.weather.LightningStrikeEvent.Cause cause) {
        LightningStrikeEvent lightning = CraftEventFactory.callLightningStrikeEvent((LightningStrike)entitylightning.getBukkitEntity(), cause);
        return lightning.isCancelled() ? false : this.addFreshEntity(entitylightning);
    }

    @Override
    public void destroyBlockProgress(int breakerId, BlockPos pos, int progress) {
        Player breakerPlayer = null;
        Entity entity = this.getEntity(breakerId);
        if (entity instanceof Player) {
            breakerPlayer = (Player)entity;
        }

        if (entity != null) {
            float progressFloat = Mth.clamp(progress, 0, 10) / 10.0F;
            CraftBlock bukkitBlock = CraftBlock.at(this, pos);
            new BlockBreakProgressUpdateEvent(bukkitBlock, progressFloat, entity.getBukkitEntity()).callEvent();
        }

        for (ServerPlayer serverPlayer : this.server.getPlayerList().getPlayers()) {
            if (serverPlayer.level() == this && serverPlayer.getId() != breakerId) {
                double d = pos.getX() - serverPlayer.getX();
                double d1 = pos.getY() - serverPlayer.getY();
                double d2 = pos.getZ() - serverPlayer.getZ();
                if ((breakerPlayer == null || serverPlayer.getBukkitEntity().canSee(breakerPlayer.getBukkitEntity())) && d * d + d1 * d1 + d2 * d2 < 1024.0) {
                    serverPlayer.connection.send(new ClientboundBlockDestructionPacket(breakerId, pos, progress));
                }
            }
        }
    }

    @Override
    public void playSeededSound(
        @Nullable Entity entity, double x, double y, double z, Holder<SoundEvent> sound, SoundSource source, float volume, float pitch, long seed
    ) {
        this.server
            .getPlayerList()
            .broadcast(
                entity instanceof Player player ? player : null,
                x,
                y,
                z,
                ((SoundEvent)sound.value()).getRange(volume),
                this.dimension(),
                new ClientboundSoundPacket(sound, source, x, y, z, volume, pitch, seed)
            );
    }

    @Override
    public void playSeededSound(
        @Nullable Entity entity, Entity sourceEntity, Holder<SoundEvent> sound, SoundSource source, float volume, float pitch, long seed
    ) {
        this.server
            .getPlayerList()
            .broadcast(
                entity instanceof Player player ? player : null,
                sourceEntity.getX(),
                sourceEntity.getY(),
                sourceEntity.getZ(),
                ((SoundEvent)sound.value()).getRange(volume),
                this.dimension(),
                new ClientboundSoundEntityPacket(sound, source, sourceEntity, volume, pitch, seed)
            );
    }

    @Override
    public void globalLevelEvent(int id, BlockPos pos, int data) {
        if ((Boolean)this.getGameRules().get(GameRules.GLOBAL_SOUND_EVENTS)) {
            this.server.getPlayerList().getPlayers().forEach(player -> {
                Vec3 vec31;
                if (player.level() == this) {
                    Vec3 vec3 = Vec3.atCenterOf(pos);
                    if (player.distanceToSqr(vec3) < Mth.square(32)) {
                        vec31 = vec3;
                    } else {
                        Vec3 vec32 = vec3.subtract(player.position()).normalize();
                        vec31 = player.position().add(vec32.scale(32.0));
                    }
                } else {
                    vec31 = player.position();
                }

                player.connection.send(new ClientboundLevelEventPacket(id, BlockPos.containing(vec31), data, true));
            });
        } else {
            this.levelEvent(null, id, pos, data);
        }
    }

    public void levelEvent(@Nullable Entity entity, int type, BlockPos pos, int data) {
        this.server
            .getPlayerList()
            .broadcast(
                entity instanceof Player player ? player : null,
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                64.0,
                this.dimension(),
                new ClientboundLevelEventPacket(type, pos, data, false)
            );
    }

    public int getLogicalHeight() {
        return this.dimensionType().logicalHeight();
    }

    public void gameEvent(Holder<GameEvent> gameEvent, Vec3 pos, Context context) {
        if (this.getChunkIfLoadedImmediately(Mth.floor(pos.x) >> 4, Mth.floor(pos.z) >> 4) != null) {
            this.gameEventDispatcher.post(gameEvent, pos, context);
        }
    }

    @Override
    public void sendBlockUpdated(BlockPos pos, BlockState oldState, BlockState newState, int flags) {
        if (this.isUpdatingNavigations) {
            String string = "recursive call to sendBlockUpdated";
            Util.logAndPauseIfInIde("recursive call to sendBlockUpdated", new IllegalStateException("recursive call to sendBlockUpdated"));
        }

        this.getChunkSource().blockChanged(pos);
        this.pathTypesByPosCache.invalidate(pos);
        if (this.paperConfig().misc.updatePathfindingOnBlockUpdate) {
            VoxelShape collisionShape = oldState.getCollisionShape(this, pos);
            VoxelShape collisionShape1 = newState.getCollisionShape(this, pos);
            if (Shapes.joinIsNotEmpty(collisionShape, collisionShape1, BooleanOp.NOT_SAME)) {
                List<PathNavigation> list = new ObjectArrayList();

                try {
                    for (Mob mob : this.navigatingMobs) {
                        PathNavigation navigation = mob.getNavigation();
                        if (navigation.shouldRecomputePath(pos)) {
                            list.add(navigation);
                        }
                    }
                } catch (ConcurrentModificationException var15) {
                    this.sendBlockUpdated(pos, oldState, newState, flags);
                    return;
                }

                try {
                    this.isUpdatingNavigations = true;

                    for (PathNavigation pathNavigation : list) {
                        pathNavigation.recomputePath();
                    }
                } finally {
                    this.isUpdatingNavigations = false;
                }
            }
        }
    }

    public void updateNeighborsAt(BlockPos pos, Block block) {
        if (!super.populating) {
            if (!super.captureBlockStates) {
                this.updateNeighborsAt(pos, block, ExperimentalRedstoneUtils.initialOrientation(this, null, null));
            }
        }
    }

    @Override
    public void updateNeighborsAt(BlockPos pos, Block block, @Nullable Orientation orientation) {
        if (!super.captureBlockStates) {
            super.neighborUpdater.updateNeighborsAtExceptFromFacing(pos, block, null, orientation);
        }
    }

    @Override
    public void updateNeighborsAtExceptFromFacing(BlockPos pos, Block block, Direction facing, @Nullable Orientation orientation) {
        super.neighborUpdater.updateNeighborsAtExceptFromFacing(pos, block, facing, orientation);
    }

    @Override
    public void neighborChanged(BlockPos pos, Block block, @Nullable Orientation orientation) {
        super.neighborUpdater.neighborChanged(pos, block, orientation);
    }

    @Override
    public void neighborChanged(BlockState state, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborUpdater.neighborChanged(state, pos, block, orientation, movedByPiston);
    }

    @Override
    public void broadcastEntityEvent(Entity entity, byte state) {
        this.getChunkSource().sendToTrackingPlayersAndSelf(entity, new ClientboundEntityEventPacket(entity, state));
    }

    @Override
    public void broadcastDamageEvent(Entity entity, DamageSource damageSource) {
        this.getChunkSource().sendToTrackingPlayersAndSelf(entity, new ClientboundDamageEventPacket(entity, damageSource));
    }

    public ServerChunkCache getChunkSource() {
        return this.chunkSource;
    }

    @Override
    public void explode(
        @Nullable Entity source,
        @Nullable DamageSource damageSource,
        @Nullable ExplosionDamageCalculator damageCalculator,
        double x,
        double y,
        double z,
        float radius,
        boolean fire,
        Level.ExplosionInteraction explosionInteraction,
        ParticleOptions smallExplosionParticles,
        ParticleOptions largeExplosionParticles,
        WeightedList<ExplosionParticleInfo> blockParticles,
        Holder<SoundEvent> explosionSound
    ) {
        this.explode0(
            source,
            damageSource,
            damageCalculator,
            x,
            y,
            z,
            radius,
            fire,
            explosionInteraction,
            smallExplosionParticles,
            largeExplosionParticles,
            blockParticles,
            explosionSound
        );
    }

    public ServerExplosion explode0(
        @Nullable Entity source,
        @Nullable DamageSource damageSource,
        @Nullable ExplosionDamageCalculator damageCalculator,
        double x,
        double y,
        double z,
        float radius,
        boolean fire,
        Level.ExplosionInteraction explosionInteraction,
        ParticleOptions smallExplosionParticles,
        ParticleOptions largeExplosionParticles,
        WeightedList<ExplosionParticleInfo> blockParticles,
        Holder<SoundEvent> explosionSound
    ) {
        return this.explode0(
            source,
            damageSource,
            damageCalculator,
            x,
            y,
            z,
            radius,
            fire,
            explosionInteraction,
            smallExplosionParticles,
            largeExplosionParticles,
            blockParticles,
            explosionSound,
            null
        );
    }

    public ServerExplosion explode0(
        @Nullable Entity source,
        @Nullable DamageSource damageSource,
        @Nullable ExplosionDamageCalculator damageCalculator,
        double x,
        double y,
        double z,
        float radius,
        boolean fire,
        Level.ExplosionInteraction explosionInteraction,
        ParticleOptions smallExplosionParticles,
        ParticleOptions largeExplosionParticles,
        WeightedList<ExplosionParticleInfo> blockParticles,
        Holder<SoundEvent> explosionSound,
        @Nullable Consumer<ServerExplosion> configurator
    ) {
        BlockInteraction blockInteraction = switch (explosionInteraction) {
            case NONE -> BlockInteraction.KEEP;
            case BLOCK -> this.getDestroyType(GameRules.BLOCK_EXPLOSION_DROP_DECAY);
            case MOB -> this.getGameRules().get(GameRules.MOB_GRIEFING) ? this.getDestroyType(GameRules.MOB_EXPLOSION_DROP_DECAY) : BlockInteraction.KEEP;
            case TNT -> this.getDestroyType(GameRules.TNT_EXPLOSION_DROP_DECAY);
            case TRIGGER -> BlockInteraction.TRIGGER_BLOCK;
            case STANDARD -> BlockInteraction.DESTROY;
        };
        Vec3 vec3 = new Vec3(x, y, z);
        ServerExplosion serverExplosion = new ServerExplosion(this, source, damageSource, damageCalculator, vec3, radius, fire, blockInteraction);
        if (configurator != null) {
            configurator.accept(serverExplosion);
        }

        int i = serverExplosion.explode();
        if (serverExplosion.wasCanceled) {
            return serverExplosion;
        } else {
            ParticleOptions particleOptions = serverExplosion.isSmall() ? smallExplosionParticles : largeExplosionParticles;

            for (ServerPlayer serverPlayer : this.players) {
                if (serverPlayer.distanceToSqr(vec3) < 4096.0) {
                    Optional<Vec3> optional = Optional.ofNullable((Vec3)serverExplosion.getHitPlayers().get(serverPlayer));
                    serverPlayer.connection.send(new ClientboundExplodePacket(vec3, radius, i, optional, particleOptions, explosionSound, blockParticles));
                }
            }

            return serverExplosion;
        }
    }

    private BlockInteraction getDestroyType(GameRule<Boolean> decayGameRule) {
        return this.getGameRules().get(decayGameRule) ? BlockInteraction.DESTROY_WITH_DECAY : BlockInteraction.DESTROY;
    }

    @Override
    public void blockEvent(BlockPos pos, Block block, int eventId, int eventParam) {
        this.blockEvents.add(new BlockEventData(pos, block, eventId, eventParam));
    }

    private void runBlockEvents() {
        this.blockEventsToReschedule.clear();

        while (!this.blockEvents.isEmpty()) {
            BlockEventData blockEventData = (BlockEventData)this.blockEvents.removeFirst();
            if (this.shouldTickBlocksAt(blockEventData.pos())) {
                if (this.doBlockEvent(blockEventData)) {
                    this.server
                        .getPlayerList()
                        .broadcast(
                            null,
                            blockEventData.pos().getX(),
                            blockEventData.pos().getY(),
                            blockEventData.pos().getZ(),
                            64.0,
                            this.dimension(),
                            new ClientboundBlockEventPacket(blockEventData.pos(), blockEventData.block(), blockEventData.paramA(), blockEventData.paramB())
                        );
                }
            } else {
                this.blockEventsToReschedule.add(blockEventData);
            }
        }

        this.blockEvents.addAll(this.blockEventsToReschedule);
    }

    private boolean doBlockEvent(BlockEventData event) {
        BlockState blockState = this.getBlockState(event.pos());
        return blockState.is(event.block()) && blockState.triggerEvent(this, event.pos(), event.paramA(), event.paramB());
    }

    public LevelTicks<Block> getBlockTicks() {
        return this.blockTicks;
    }

    public LevelTicks<Fluid> getFluidTicks() {
        return this.fluidTicks;
    }

    @Override
    public MinecraftServer getServer() {
        return this.server;
    }

    public PortalForcer getPortalForcer() {
        return this.portalForcer;
    }

    public StructureTemplateManager getStructureManager() {
        return this.server.getStructureManager();
    }

    public <T extends ParticleOptions> int sendParticles(
        T options, double x, double y, double z, int count, double xDist, double yDist, double zDist, double speed
    ) {
        return this.sendParticlesSource(null, options, false, false, x, y, z, count, xDist, yDist, zDist, speed);
    }

    public <T extends ParticleOptions> int sendParticles(
        T options, boolean overrideLimiter, boolean alwaysShow, double x, double y, double z, int count, double xDist, double yDist, double zDist, double speed
    ) {
        return this.sendParticlesSource(null, options, overrideLimiter, alwaysShow, x, y, z, count, xDist, yDist, zDist, speed);
    }

    public <T extends ParticleOptions> int sendParticlesSource(
        @Nullable Entity sender,
        T options,
        boolean overrideLimiter,
        boolean alwaysShow,
        double x,
        double y,
        double z,
        int count,
        double xDist,
        double yDist,
        double zDist,
        double speed
    ) {
        return this.sendParticlesSource(this.players, sender, options, overrideLimiter, alwaysShow, x, y, z, count, xDist, yDist, zDist, speed);
    }

    public <T extends ParticleOptions> int sendParticlesSource(
        List<ServerPlayer> receivers,
        @Nullable Entity sender,
        T options,
        boolean overrideLimiter,
        boolean alwaysShow,
        double x,
        double y,
        double z,
        int count,
        double xDist,
        double yDist,
        double zDist,
        double speed
    ) {
        Identifier ulyxParticleKey = BuiltInRegistries.PARTICLE_TYPE.getKey(options.getType());
        String ulyxParticleName = ulyxParticleKey == null ? "" : ulyxParticleKey.getPath();
        if ((UlyxConfig.isCombatDisableSweepingEdge() || UlyxConfig.isParticlesDisableNewCombatParticles()) && "sweep_attack".equals(ulyxParticleName)) {
            return 0;
        } else if (UlyxConfig.isParticlesDisableWaterSplashParticles() && "splash".equals(ulyxParticleName)) {
            return 0;
        } else if (!UlyxConfig.isParticlesDisableBubbleColumnParticles()
            || !"bubble_column_up".equals(ulyxParticleName) && !"current_down".equals(ulyxParticleName)) {
            if (!UlyxConfig.isParticlesDisableEffectParticles()
                || !"entity_effect".equals(ulyxParticleName)
                    && !"ambient_entity_effect".equals(ulyxParticleName)
                    && !"instant_effect".equals(ulyxParticleName)
                    && !"effect".equals(ulyxParticleName)) {
                if (!UlyxConfig.isParticlesDisableBlockBreakParticles()
                    || !(sender instanceof Player)
                    || !"block".equals(ulyxParticleName) && !"block_crumble".equals(ulyxParticleName)) {
                    ClientboundLevelParticlesPacket clientboundLevelParticlesPacket = new ClientboundLevelParticlesPacket(
                        options, overrideLimiter, alwaysShow, x, y, z, (float)xDist, (float)yDist, (float)zDist, (float)speed, count
                    );
                    int i = 0;

                    for (int i1 = 0; i1 < receivers.size(); i1++) {
                        ServerPlayer serverPlayer = receivers.get(i1);
                        if ((sender == null || serverPlayer.getBukkitEntity().canSee(sender.getBukkitEntity()))
                            && this.sendParticles(serverPlayer, overrideLimiter, x, y, z, clientboundLevelParticlesPacket)) {
                            i++;
                        }
                    }

                    return i;
                } else {
                    return 0;
                }
            } else {
                return 0;
            }
        } else {
            return 0;
        }
    }

    public <T extends ParticleOptions> boolean sendParticles(
        ServerPlayer player,
        T particle,
        boolean overrideLimiter,
        boolean alwaysShow,
        double posX,
        double posY,
        double posZ,
        int count,
        double xDist,
        double yDist,
        double zDist,
        double maxSpeed
    ) {
        Packet<?> packet = new ClientboundLevelParticlesPacket(
            particle, overrideLimiter, alwaysShow, posX, posY, posZ, (float)xDist, (float)yDist, (float)zDist, (float)maxSpeed, count
        );
        return this.sendParticles(player, overrideLimiter, posX, posY, posZ, packet);
    }

    private boolean sendParticles(ServerPlayer player, boolean overrideLimiter, double x, double y, double z, Packet<?> packet) {
        if (player.level() != this) {
            return false;
        } else {
            BlockPos blockPos = player.blockPosition();
            if (blockPos.closerToCenterThan(new Vec3(x, y, z), overrideLimiter ? 512.0 : 32.0)) {
                player.connection.send(packet);
                return true;
            } else {
                return false;
            }
        }
    }

    @Override
    public @Nullable Entity getEntity(int id) {
        return (Entity)this.getEntities().get(id);
    }

    @Override
    public @Nullable Entity getEntityInAnyDimension(UUID id) {
        Entity entity = this.getEntity(id);
        if (entity != null) {
            return entity;
        } else {
            for (ServerLevel serverLevel : this.getServer().getAllLevels()) {
                if (serverLevel != this) {
                    Entity entity1 = serverLevel.getEntity(id);
                    if (entity1 != null) {
                        return entity1;
                    }
                }
            }

            return null;
        }
    }

    @Override
    public @Nullable Player getPlayerInAnyDimension(UUID id) {
        return this.getServer().getPlayerList().getPlayer(id);
    }

    @Deprecated
    public @Nullable Entity getEntityOrPart(int id) {
        Entity entity = (Entity)this.getEntities().get(id);
        return entity != null ? entity : (Entity)this.dragonParts.get(id);
    }

    @Override
    public Collection<EnderDragonPart> dragonParts() {
        return this.dragonParts.values();
    }

    public @Nullable BlockPos findNearestMapStructure(TagKey<Structure> structureTag, BlockPos pos, int radius, boolean skipKnownStructures) {
        if (!this.serverLevelData.worldGenOptions().generateStructures()) {
            return null;
        } else {
            Optional<Named<Structure>> optional = this.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(structureTag);
            if (optional.isEmpty()) {
                return null;
            } else {
                Pair<BlockPos, Holder<Structure>> pair = this.getChunkSource()
                    .getGenerator()
                    .findNearestMapStructure(this, (HolderSet)optional.get(), pos, radius, skipKnownStructures);
                return pair != null ? (BlockPos)pair.getFirst() : null;
            }
        }
    }

    public @Nullable Pair<BlockPos, Holder<Biome>> findClosestBiome3d(
        Predicate<Holder<Biome>> biomePredicate, BlockPos pos, int radius, int horizontalStep, int verticalStep
    ) {
        return this.getChunkSource()
            .getGenerator()
            .getBiomeSource()
            .findClosestBiome3d(pos, radius, horizontalStep, verticalStep, biomePredicate, this.getChunkSource().randomState().sampler(), this);
    }

    public WorldBorder getWorldBorder() {
        WorldBorder worldBorder = (WorldBorder)this.getDataStorage().computeIfAbsent(WorldBorder.TYPE);
        worldBorder.applyInitialSettings(super.levelData.getGameTime());
        return worldBorder;
    }

    public RecipeManager recipeAccess() {
        return this.server.getRecipeManager();
    }

    @Override
    public TickRateManager tickRateManager() {
        return this.server.tickRateManager();
    }

    @Override
    public boolean noSave() {
        // Moonrise writes chunk, entity and POI data on unload as well as during autosave.
        return this.noSave || UlyxConfig.isBehaviorDisableWorldDataSaving();
    }

    public DimensionDataStorage getDataStorage() {
        return this.getChunkSource().getDataStorage();
    }

    @Override
    public @Nullable MapItemSavedData getMapData(MapId mapId) {
        DimensionDataStorage storage = this.getServer().overworld().getDataStorage();
        Optional<SavedData> cacheEntry = (Optional<SavedData>)storage.cache.get(MapItemSavedData.type(mapId));
        if (cacheEntry == null) {
            MapItemSavedData mapData = (MapItemSavedData)storage.get(MapItemSavedData.type(mapId));
            if (mapData != null) {
                mapData.id = mapId;
                new MapInitializeEvent(mapData.mapView).callEvent();
                return mapData;
            } else {
                return null;
            }
        } else if (cacheEntry.orElse(null) instanceof MapItemSavedData mapItemSavedData) {
            mapItemSavedData.id = mapId;
            return mapItemSavedData;
        } else {
            return null;
        }
    }

    public void setMapData(MapId mapId, MapItemSavedData data) {
        data.id = mapId;
        MapInitializeEvent event = new MapInitializeEvent(data.mapView);
        event.callEvent();
        this.getServer().overworld().getDataStorage().set(MapItemSavedData.type(mapId), data);
    }

    public MapId getFreeMapId() {
        return ((MapIndex)this.getServer().overworld().getDataStorage().computeIfAbsent(MapIndex.TYPE)).getNextMapId();
    }

    @Override
    public void setRespawnData(RespawnData respawnData) {
        if (!this.serverLevelData.getRespawnData().positionEquals(respawnData)) {
            Location previousLocation = this.getWorld().getSpawnLocation();
            this.serverLevelData.setSpawn(respawnData);
            this.server.getPlayerList().broadcastAll(new ClientboundSetDefaultSpawnPositionPacket(respawnData), this.dimension());
            this.server.updateEffectiveRespawnData();
            new SpawnChangeEvent(this.getWorld(), previousLocation).callEvent();
        }

        if (this.server.overworld().serverLevelData.respawnDimension != this.dimension()) {
            this.server.overworld().serverLevelData.respawnDimension = this.dimension();
            this.server.updateEffectiveRespawnData();
        }
    }

    @Override
    public RespawnData getRespawnData() {
        return this.getServer().getRespawnData();
    }

    public LongSet getForceLoadedChunks() {
        return this.chunkSource.getForceLoadedChunks();
    }

    public boolean setChunkForced(int chunkX, int chunkZ, boolean add) {
        boolean flag = this.chunkSource.updateChunkForced(new ChunkPos(chunkX, chunkZ), add);
        if (add && flag) {
            this.getChunk(chunkX, chunkZ);
        }

        return flag;
    }

    public List<ServerPlayer> players() {
        return this.players;
    }

    @Override
    public void updatePOIOnBlockStateChange(BlockPos pos, BlockState oldState, BlockState newState) {
        Optional<Holder<PoiType>> optional = PoiTypes.forState(oldState);
        Optional<Holder<PoiType>> optional1 = PoiTypes.forState(newState);
        if (!Objects.equals(optional, optional1)) {
            BlockPos blockPos = pos.immutable();
            optional.ifPresent(holder -> this.getServer().execute(() -> {
                this.getPoiManager().remove(blockPos);
                this.debugSynchronizers.dropPoi(blockPos);
            }));
            optional1.ifPresent(holder -> this.getServer().execute(() -> {
                if (optional.isEmpty() && this.getPoiManager().exists(blockPos, ignored -> true)) {
                    this.getPoiManager().remove(blockPos);
                }

                PoiRecord poiRecord = this.getPoiManager().add(blockPos, holder);
                if (poiRecord != null) {
                    this.debugSynchronizers.registerPoi(poiRecord);
                }
            }));
        }
    }

    public PoiManager getPoiManager() {
        return this.getChunkSource().getPoiManager();
    }

    public boolean isVillage(BlockPos pos) {
        return this.isCloseToVillage(pos, 1);
    }

    public boolean isVillage(SectionPos pos) {
        return this.isVillage(pos.center());
    }

    public boolean isCloseToVillage(BlockPos pos, int sections) {
        return sections <= 6 && this.sectionsToVillage(SectionPos.of(pos)) <= sections;
    }

    public int sectionsToVillage(SectionPos pos) {
        return this.getPoiManager().sectionsToVillage(pos);
    }

    public Raids getRaids() {
        return this.raids;
    }

    public @Nullable Raid getRaidAt(BlockPos pos) {
        return this.raids.getNearbyRaid(pos, 9216);
    }

    public boolean isRaided(BlockPos pos) {
        return this.getRaidAt(pos) != null;
    }

    public void onReputationEvent(ReputationEventType type, Entity target, ReputationEventHandler host) {
        host.onReputationEventFrom(type, target);
    }

    public void saveDebugReport(Path path) throws IOException {
        ChunkMap chunkMap = this.getChunkSource().chunkMap;

        try (Writer bufferedWriter = Files.newBufferedWriter(path.resolve("stats.txt"))) {
            bufferedWriter.write(String.format(Locale.ROOT, "spawning_chunks: %d\n", chunkMap.getDistanceManager().getNaturalSpawnChunkCount()));
            NaturalSpawner.SpawnState lastSpawnState = this.getChunkSource().getLastSpawnState();
            if (lastSpawnState != null) {
                ObjectIterator path2 = lastSpawnState.getMobCategoryCounts().object2IntEntrySet().iterator();

                while (path2.hasNext()) {
                    Entry<MobCategory> entry = (Entry<MobCategory>)path2.next();
                    bufferedWriter.write(String.format(Locale.ROOT, "spawn_count.%s: %d\n", ((MobCategory)entry.getKey()).getName(), entry.getIntValue()));
                }
            }

            bufferedWriter.write(String.format(Locale.ROOT, "entities: %s\n", this.moonrise$getEntityLookup().getDebugInfo()));
            bufferedWriter.write(String.format(Locale.ROOT, "block_entity_tickers: %d\n", super.blockEntityTickers.size()));
            bufferedWriter.write(String.format(Locale.ROOT, "block_ticks: %d\n", this.getBlockTicks().count()));
            bufferedWriter.write(String.format(Locale.ROOT, "fluid_ticks: %d\n", this.getFluidTicks().count()));
            bufferedWriter.write("distance_manager: " + chunkMap.getDistanceManager().getDebugStatus() + "\n");
            bufferedWriter.write(String.format(Locale.ROOT, "pending_tasks: %d\n", this.getChunkSource().getPendingTasksCount()));
        }

        CrashReport crashReport = new CrashReport("Level dump", new Exception("dummy"));
        this.fillReportDetails(crashReport);

        try (Writer bufferedWriter1 = Files.newBufferedWriter(path.resolve("example_crash.txt"))) {
            bufferedWriter1.write(crashReport.getFriendlyReport(ReportType.TEST));
        }

        Path path1 = path.resolve("chunks.csv");
        Writer bufferedWriter2 = Files.newBufferedWriter(path1);
        if (bufferedWriter2 != null) {
            bufferedWriter2.close();
        }

        Path path2 = path.resolve("entity_chunks.csv");
        Writer bufferedWriter3 = Files.newBufferedWriter(path2);
        if (bufferedWriter3 != null) {
            bufferedWriter3.close();
        }

        Path path3 = path.resolve("entities.csv");

        try (Writer bufferedWriter4 = Files.newBufferedWriter(path3)) {
            dumpEntities(bufferedWriter4, this.getEntities().getAll());
        }

        Path path4 = path.resolve("block_entities.csv");

        try (Writer bufferedWriter5 = Files.newBufferedWriter(path4)) {
            this.dumpBlockEntityTickers(bufferedWriter5);
        }
    }

    private static void dumpEntities(Writer writer, Iterable<Entity> entities) throws IOException {
        CsvOutput csvOutput = CsvOutput.builder()
            .addColumn("x")
            .addColumn("y")
            .addColumn("z")
            .addColumn("uuid")
            .addColumn("type")
            .addColumn("alive")
            .addColumn("display_name")
            .addColumn("custom_name")
            .build(writer);

        for (Entity entity : entities) {
            Component customName = entity.getCustomName();
            Component displayName = entity.getDisplayName();
            csvOutput.writeRow(
                new Object[]{
                    entity.getX(),
                    entity.getY(),
                    entity.getZ(),
                    entity.getUUID(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),
                    entity.isAlive(),
                    displayName.getString(),
                    customName != null ? customName.getString() : null
                }
            );
        }
    }

    private void dumpBlockEntityTickers(Writer output) throws IOException {
        CsvOutput csvOutput = CsvOutput.builder().addColumn("x").addColumn("y").addColumn("z").addColumn("type").build(output);

        for (TickingBlockEntity tickingBlockEntity : super.blockEntityTickers) {
            BlockPos pos = tickingBlockEntity.getPos();
            csvOutput.writeRow(new Object[]{pos.getX(), pos.getY(), pos.getZ(), tickingBlockEntity.getType()});
        }
    }

    @VisibleForTesting
    public void clearBlockEvents(BoundingBox boundingBox) {
        this.blockEvents.removeIf(blockEventData -> boundingBox.isInside(blockEventData.pos()));
    }

    public float getShade(Direction direction, boolean shade) {
        return 1.0F;
    }

    public Iterable<Entity> getAllEntities() {
        return this.getEntities().getAll();
    }

    @Override
    public String toString() {
        return "ServerLevel[" + this.serverLevelData.getLevelName() + "]";
    }

    public boolean isFlat() {
        return this.serverLevelData.isFlatWorld();
    }

    public long getSeed() {
        return this.serverLevelData.worldGenOptions().seed();
    }

    public @Nullable EndDragonFight getDragonFight() {
        return this.dragonFight;
    }

    public ServerLevel getLevel() {
        return this;
    }

    @VisibleForTesting
    public String getWatchdogStats() {
        return String.format(
            Locale.ROOT,
            "players: %s, entities: %s [%s], block_entities: %d [%s], block_ticks: %d, fluid_ticks: %d, chunk_source: %s",
            this.players.size(),
            this.moonrise$getEntityLookup().getDebugInfo(),
            getTypeCount(this.moonrise$getEntityLookup().getAll(), entity -> BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString()),
            super.blockEntityTickers.size(),
            getTypeCount(super.blockEntityTickers, TickingBlockEntity::getType),
            this.getBlockTicks().count(),
            this.getFluidTicks().count(),
            this.gatherChunkSourceStats()
        );
    }

    private static <T> String getTypeCount(Iterable<T> objects, Function<T, String> typeGetter) {
        try {
            Object2IntOpenHashMap<String> map = new Object2IntOpenHashMap();

            for (T object : objects) {
                String string = typeGetter.apply(object);
                map.addTo(string, 1);
            }

            return map.object2IntEntrySet()
                .stream()
                .sorted(Comparator.comparingInt(Entry<String>::getIntValue).reversed())
                .limit(5L)
                .map(entry -> (String)entry.getKey() + ":" + entry.getIntValue())
                .collect(Collectors.joining(","));
        } catch (Exception var61) {
            return "";
        }
    }

    @Override
    public LevelEntityGetter<Entity> getEntities() {
        AsyncCatcher.catchOp("Chunk getEntities call");
        return this.moonrise$getEntityLookup();
    }

    public void addLegacyChunkEntities(Stream<Entity> entities) {
        this.addLegacyChunkEntities(entities, null);
    }

    public void addLegacyChunkEntities(Stream<Entity> entities, ChunkPos chunkPos) {
        this.moonrise$getEntityLookup().addLegacyChunkEntities(entities.toList(), chunkPos);
    }

    public void addWorldGenChunkEntities(Stream<Entity> entities) {
        this.addWorldGenChunkEntities(entities, null);
    }

    public void addWorldGenChunkEntities(Stream<Entity> entities, ChunkPos chunkPos) {
        this.moonrise$getEntityLookup().addWorldGenChunkEntities(entities.toList(), chunkPos);
    }

    public void startTickingChunk(LevelChunk chunk) {
        chunk.unpackTicks(this.getGameTime());
    }

    public void onStructureStartsAvailable(ChunkAccess chunk) {
        this.server.execute(() -> this.structureCheck.onStructureLoad(chunk.getPos(), chunk.getAllStarts()));
    }

    public PathTypeCache getPathTypeCache() {
        return this.pathTypesByPosCache;
    }

    public void waitForEntities(ChunkPos chunkPos, int radius) {
        List<ChunkPos> list = ChunkPos.rangeClosed(chunkPos, radius).toList();
        this.chunkSource.mainThreadProcessor.managedBlock(() -> {
            for (ChunkPos chunkPos1 : list) {
                if (!this.areEntitiesLoaded(chunkPos1.toLong())) {
                    return false;
                }
            }

            return true;
        });
    }

    public boolean isSpawningMonsters() {
        return this.getLevelData().getDifficulty() != Difficulty.PEACEFUL
            && (Boolean)this.getGameRules().get(GameRules.SPAWN_MOBS)
            && (Boolean)this.getGameRules().get(GameRules.SPAWN_MONSTERS);
    }

    @Override
    public void close() throws IOException {
        super.close();
    }

    @Override
    public String gatherChunkSourceStats() {
        return "Chunks[S] W: " + this.chunkSource.gatherStats() + " E: " + this.moonrise$getEntityLookup().getDebugInfo();
    }

    public boolean areEntitiesLoaded(long chunkPos) {
        return this.moonrise$getAnyChunkIfLoaded(CoordinateUtils.getChunkX(chunkPos), CoordinateUtils.getChunkZ(chunkPos)) != null;
    }

    public boolean isPositionTickingWithEntitiesLoaded(long chunkPos) {
        NewChunkHolder chunkHolder = this.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(chunkPos);
        return chunkHolder != null && chunkHolder.isTickingReady();
    }

    public boolean isPositionEntityTicking(BlockPos pos) {
        NewChunkHolder chunkHolder = this.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(CoordinateUtils.getChunkKey(pos));
        return chunkHolder != null && chunkHolder.isEntityTickingReady();
    }

    public boolean areEntitiesActuallyLoadedAndTicking(ChunkPos chunkPos) {
        NewChunkHolder chunkHolder = this.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(CoordinateUtils.getChunkKey(chunkPos));
        return chunkHolder != null && chunkHolder.isEntityTickingReady();
    }

    public boolean anyPlayerCloseEnoughForSpawning(BlockPos pos) {
        return this.anyPlayerCloseEnoughForSpawning(new ChunkPos(pos));
    }

    public boolean anyPlayerCloseEnoughForSpawning(ChunkPos chunkPos) {
        return this.chunkSource.chunkMap.anyPlayerCloseEnoughForSpawning(chunkPos);
    }

    public boolean canSpreadFireAround(BlockPos pos) {
        int i = (Integer)this.getGameRules().get(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER);
        return i == -1 || this.chunkSource.chunkMap.anyPlayerCloseEnoughTo(pos, i);
    }

    public boolean canSpawnEntitiesInChunk(ChunkPos chunkPos) {
        NewChunkHolder chunkHolder = this.moonrise$getChunkTaskScheduler().chunkHolderManager.getChunkHolder(CoordinateUtils.getChunkKey(chunkPos));
        return chunkHolder != null && chunkHolder.isEntityTickingReady() && this.getWorldBorder().isWithinBounds(chunkPos);
    }

    public FeatureFlagSet enabledFeatures() {
        return this.server.getWorldData().enabledFeatures();
    }

    @Override
    public PotionBrewing potionBrewing() {
        return this.server.potionBrewing();
    }

    @Override
    public FuelValues fuelValues() {
        return this.server.fuelValues();
    }

    public RandomSource getRandomSequence(Identifier location) {
        return this.randomSequences.get(location, this.getSeed());
    }

    public RandomSequences getRandomSequences() {
        return this.randomSequences;
    }

    public GameRules getGameRules() {
        return this.serverLevelData.getGameRules();
    }

    public List<ServerPlayer> getPlayersForGlobalSoundGamerule() {
        return this.getGameRules().get(GameRules.GLOBAL_SOUND_EVENTS) ? this.getServer().getPlayerList().players : this.players();
    }

    public double getGlobalSoundRangeSquared(Function<SpigotWorldConfig, Integer> rangeFunction) {
        double range = rangeFunction.apply(super.spigotConfig).intValue();
        return range <= 0.0 ? 4096.0 : range * range;
    }

    @Deprecated
    public void checkCapturedTreeStateForObserverNotify(BlockPos pos, CraftBlockState craftBlockState) {
        if (craftBlockState.getPosition().getY() == pos.getY() && this.getBlockState(craftBlockState.getPosition()) == craftBlockState.getHandle()) {
            this.notifyAndUpdatePhysics(
                craftBlockState.getPosition(),
                null,
                craftBlockState.getHandle(),
                craftBlockState.getHandle(),
                craftBlockState.getHandle(),
                craftBlockState.getFlags(),
                512
            );
        }
    }

    @Override
    public CrashReportCategory fillReportDetails(CrashReport report) {
        CrashReportCategory crashReportCategory = super.fillReportDetails(report);
        crashReportCategory.setDetail("Loaded entity count", () -> String.valueOf(this.moonrise$getEntityLookup().getEntityCount()));
        return crashReportCategory;
    }

    public int getSeaLevel() {
        return this.chunkSource.getGenerator().getSeaLevel();
    }

    @Override
    public void onBlockEntityAdded(BlockEntity entity) {
        super.onBlockEntityAdded(entity);
        this.debugSynchronizers.registerBlockEntity(entity);
    }

    public LevelDebugSynchronizers debugSynchronizers() {
        return this.debugSynchronizers;
    }

    @Override
    public WireHandler getWireHandler() {
        return this.wireHandler;
    }

    public boolean isAllowedToEnterPortal(Level level) {
        return level.dimension() != Level.NETHER || (Boolean)this.getGameRules().get(GameRules.ALLOW_ENTERING_NETHER_USING_PORTALS);
    }

    public boolean isPvpAllowed() {
        return (Boolean)this.getGameRules().get(GameRules.PVP);
    }

    public boolean isCommandBlockEnabled() {
        return (Boolean)this.getGameRules().get(GameRules.COMMAND_BLOCKS_WORK);
    }

    public boolean isSpawnerBlockEnabled() {
        return (Boolean)this.getGameRules().get(GameRules.SPAWNER_BLOCKS_WORK);
    }

    public @Nullable Player getGlobalPlayerByUUID(UUID uuid) {
        return this.server.getPlayerList().getPlayer(uuid);
    }

    public long getLagCompensationTick() {
        return this.lagCompensationTick;
    }

    public void updateLagCompensationTick() {
        this.lagCompensationTick = (System.nanoTime() - MinecraftServer.SERVER_INIT) / TimeUnit.MILLISECONDS.toNanos(50L);
    }

    final class EntityCallbacks implements LevelCallback<Entity> {
        public void onCreated(Entity entity) {
            if (entity instanceof WaypointTransmitter waypointTransmitter && waypointTransmitter.isTransmittingWaypoint()) {
                ServerLevel.this.getWaypointManager().trackWaypoint(waypointTransmitter);
            }

            entity.setOldPosAndRot();
        }

        public void onDestroyed(Entity entity) {
            if (entity instanceof WaypointTransmitter waypointTransmitter) {
                ServerLevel.this.getWaypointManager().untrackWaypoint(waypointTransmitter);
            }

            ServerLevel.this.getScoreboard().entityRemoved(entity);
        }

        public void onTickingStart(Entity entity) {
            if (!(entity instanceof Marker) || ServerLevel.this.paperConfig().entities.markers.tick) {
                ServerLevel.this.entityTickList.add(entity);
            }
        }

        public void onTickingEnd(Entity entity) {
            ServerLevel.this.entityTickList.remove(entity);
            if (ServerLevel.this.paperConfig().fixes.disableUnloadedChunkEnderpearlExploit
                && ServerLevel.this.paperConfig().misc.legacyEnderPearlBehavior
                && entity instanceof ThrownEnderpearl pearl) {
                pearl.setOwner(null);
            }
        }

        public void onTrackingStart(Entity entity) {
            AsyncCatcher.catchOp("entity register");
            if (entity instanceof ServerPlayer serverPlayer) {
                ServerLevel.this.players.add(serverPlayer);
                if (serverPlayer.isReceivingWaypoints()) {
                    ServerLevel.this.getWaypointManager().addPlayer(serverPlayer);
                }

                ServerLevel.this.updateSleepingPlayerList();
            }

            if (entity instanceof WaypointTransmitter waypointTransmitter && waypointTransmitter.isTransmittingWaypoint()) {
                ServerLevel.this.getWaypointManager().trackWaypoint(waypointTransmitter);
            }

            if (entity instanceof Mob mob) {
                ServerLevel.this.navigatingMobs.add(mob);
            }

            if (entity instanceof EnderDragon enderDragon) {
                for (EnderDragonPart enderDragonPart : enderDragon.getSubEntities()) {
                    ServerLevel.this.dragonParts.put(enderDragonPart.getId(), enderDragonPart);
                }
            }

            entity.updateDynamicGameEventListener(DynamicGameEventListener::add);
            entity.inWorld = true;
            entity.valid = true;
            ServerLevel.this.getChunkSource().addEntity(entity);
            if (entity.origin == null) {
                entity.origin = entity.position();
            }

            if (entity.originWorld == null) {
                entity.originWorld = ServerLevel.this.getWorld().getUID();
            }

            new EntityAddToWorldEvent(entity.getBukkitEntity(), ServerLevel.this.getWorld()).callEvent();
        }

        public void onTrackingEnd(Entity entity) {
            AsyncCatcher.catchOp("entity unregister");
            if (entity instanceof Player player) {
                for (ServerLevel level : ServerLevel.this.getServer().getAllLevels()) {
                    for (Optional<SavedData> savedData : level.getDataStorage().cache.values()) {
                        if (!savedData.isEmpty() && savedData.get() instanceof MapItemSavedData map) {
                            map.carriedByPlayers.remove(player);
                            if (map.carriedBy.removeIf(holdingPlayer -> holdingPlayer.player == player)) {
                                map.decorations.remove(player.getName().getString());
                            }
                        }
                    }
                }
            }

            if (entity.getBukkitEntity() instanceof InventoryHolder
                && (!(entity instanceof ServerPlayer) || entity.getRemovalReason() != Entity.RemovalReason.KILLED)) {
                if (entity.getBukkitEntity() instanceof Merchant merchant && merchant.getTrader() != null) {
                    merchant.getTrader().closeInventory(Reason.UNLOADED);
                }

                for (HumanEntity h : Lists.newArrayList(((InventoryHolder)entity.getBukkitEntity()).getInventory().getViewers())) {
                    h.closeInventory(Reason.UNLOADED);
                }
            }

            ServerLevel.this.getChunkSource().removeEntity(entity);
            if (entity instanceof ServerPlayer serverPlayer) {
                ServerLevel.this.players.remove(serverPlayer);
                ServerLevel.this.getWaypointManager().removePlayer(serverPlayer);
                ServerLevel.this.updateSleepingPlayerList();
            }

            if (entity instanceof Mob mob) {
                ServerLevel.this.navigatingMobs.remove(mob);
            }

            if (entity instanceof EnderDragon enderDragon) {
                for (EnderDragonPart enderDragonPart : enderDragon.getSubEntities()) {
                    ServerLevel.this.dragonParts.remove(enderDragonPart.getId());
                }
            }

            entity.updateDynamicGameEventListener(DynamicGameEventListener::remove);
            ServerLevel.this.debugSynchronizers.dropEntity(entity);
            entity.valid = false;
            if (!(entity instanceof ServerPlayer)) {
                for (ServerPlayer player : ServerLevel.this.server.getPlayerList().players) {
                    player.getBukkitEntity().onEntityRemove(entity);
                }
            }

            new EntityRemoveFromWorldEvent(entity.getBukkitEntity(), ServerLevel.this.getWorld()).callEvent();
        }

        public void onSectionChange(Entity entity) {
            entity.updateDynamicGameEventListener(DynamicGameEventListener::move);
        }
    }
}
