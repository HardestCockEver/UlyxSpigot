package net.minecraft.world.level;

import alternate.current.wire.WireHandler;
import ca.spottedleaf.concurrentutil.map.ConcurrentLong2ReferenceChainedHashTable;
import ca.spottedleaf.moonrise.common.PlatformHooks;
import ca.spottedleaf.moonrise.common.util.CoordinateUtils;
import ca.spottedleaf.moonrise.common.util.ThreadUnsafeRandom;
import ca.spottedleaf.moonrise.common.util.TickThread;
import ca.spottedleaf.moonrise.common.util.WorldUtil;
import ca.spottedleaf.moonrise.patches.chunk_system.level.ChunkSystemLevel;
import ca.spottedleaf.moonrise.patches.chunk_system.level.chunk.ChunkData;
import ca.spottedleaf.moonrise.patches.chunk_system.level.entity.ChunkEntitySlices;
import ca.spottedleaf.moonrise.patches.chunk_system.level.entity.EntityLookup;
import ca.spottedleaf.moonrise.patches.chunk_system.level.entity.dfl.DefaultEntityLookup;
import ca.spottedleaf.moonrise.patches.chunk_system.world.ChunkSystemEntityGetter;
import ca.spottedleaf.moonrise.patches.collisions.CollisionUtil;
import ca.spottedleaf.moonrise.patches.collisions.CollisionUtil.LazyEntityCollisionContext;
import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import com.destroystokyo.paper.event.server.ServerExceptionEvent;
import com.destroystokyo.paper.exception.ServerInternalException;
import com.google.common.collect.Lists;
import com.mojang.serialization.Codec;
import io.papermc.paper.antixray.ChunkPacketBlockController;
import io.papermc.paper.antixray.ChunkPacketBlockControllerAntiXray;
import io.papermc.paper.configuration.WorldConfiguration;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.AbortableIterationConsumer.Continuation;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.crafting.RecipeAccess;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ServerExplosion.CacheKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biome.Precipitation;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block.UpdateFlags;
import net.minecraft.world.level.block.RedstoneTorchBlock.Toggle;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FuelValues;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.LevelChunk.EntityCreationType;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.entity.LevelEntityGetter;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEvent.Context;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.storage.WritableLevelData;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.scores.Scoreboard;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.bukkit.Bukkit;
import org.bukkit.World.Environment;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CapturedBlockState;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.block.CraftBlockState;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.craftbukkit.util.CraftSpawnCategory;
import org.bukkit.entity.SpawnCategory;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.entity.EntityRemoveEvent.Cause;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.jspecify.annotations.Nullable;
import org.spigotmc.SpigotWorldConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.debug.UlyxDebug;

public abstract class Level implements LevelAccessor, AutoCloseable, ChunkSystemLevel, ChunkSystemEntityGetter {
    public static final Codec<ResourceKey<Level>> RESOURCE_KEY_CODEC = ResourceKey.codec(Registries.DIMENSION);
    public static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("overworld"));
    public static final ResourceKey<Level> NETHER = ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("the_nether"));
    public static final ResourceKey<Level> END = ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("the_end"));
    public static final int MAX_LEVEL_SIZE = 30000000;
    public static final int LONG_PARTICLE_CLIP_RANGE = 512;
    public static final int SHORT_PARTICLE_CLIP_RANGE = 32;
    public static final int MAX_BRIGHTNESS = 15;
    public static final int MAX_ENTITY_SPAWN_Y = 20000000;
    public static final int MIN_ENTITY_SPAWN_Y = -20000000;
    public static final WeightedList<ExplosionParticleInfo> DEFAULT_EXPLOSION_BLOCK_PARTICLES = WeightedList.<ExplosionParticleInfo>builder()
        .add(new ExplosionParticleInfo(ParticleTypes.POOF, 0.5F, 1.0F))
        .add(new ExplosionParticleInfo(ParticleTypes.SMOKE, 1.0F, 1.0F))
        .build();
    public final List<TickingBlockEntity> blockEntityTickers = Lists.newArrayList();
    protected final CollectingNeighborUpdater neighborUpdater;
    private final List<TickingBlockEntity> pendingBlockEntityTickers = Lists.newArrayList();
    private boolean tickingBlockEntities;
    public final Thread thread;
    private final boolean isDebug;
    private int skyDarken;
    protected int randValue = RandomSource.create().nextInt();
    protected final int addend = 1013904223;
    protected float oRainLevel;
    public float rainLevel;
    protected float oThunderLevel;
    public float thunderLevel;
    public final RandomSource random = new ThreadUnsafeRandom(RandomSupport.generateUniqueSeed());
    @Deprecated
    private final RandomSource threadSafeRandom = RandomSource.createThreadSafe();
    private final Holder<DimensionType> dimensionTypeRegistration;
    public final WritableLevelData levelData;
    private final boolean isClientSide;
    private final BiomeManager biomeManager;
    private final ResourceKey<Level> dimension;
    private final RegistryAccess registryAccess;
    private final DamageSources damageSources;
    private final PalettedContainerFactory palettedContainerFactory;
    private long subTickCount;
    public final ChunkPacketBlockController chunkPacketBlockController;
    private final CraftWorld world;
    public @Nullable ChunkGenerator generator;
    public boolean captureBlockStates = false;
    public boolean captureTreeGeneration = false;
    public Map<BlockPos, CraftBlockState> capturedBlockStates = new LinkedHashMap<>();
    public Map<BlockPos, BlockEntity> capturedTileEntities = new LinkedHashMap<>();
    public @Nullable List<ItemEntity> captureDrops;
    public final Object2LongOpenHashMap<SpawnCategory> ticksPerSpawnCategory = new Object2LongOpenHashMap();
    public int wakeupInactiveRemainingAnimals;
    public int wakeupInactiveRemainingFlying;
    public int wakeupInactiveRemainingMonsters;
    public int wakeupInactiveRemainingVillagers;
    public boolean populating;
    public final SpigotWorldConfig spigotConfig;
    private final WorldConfiguration paperConfig;
    public static @Nullable BlockPos lastPhysicsProblem;
    private int tileTickPosition;
    public final Map<CacheKey, Float> explosionDensityCache = new HashMap<>();
    public ArrayDeque<Toggle> redstoneUpdateInfos;
    private EntityLookup entityLookup;
    private final ConcurrentLong2ReferenceChainedHashTable<ChunkData> chunkData = new ConcurrentLong2ReferenceChainedHashTable();
    private static final FluidState AIR_FLUIDSTATE = Fluids.EMPTY.defaultFluidState();
    private final int minY;
    private final int height;
    private final int maxY;
    private final int minSectionY;
    private final int maxSectionY;
    private final int sectionsCount;

    public WorldConfiguration paperConfig() {
        return this.paperConfig;
    }

    public CraftWorld getWorld() {
        return this.world;
    }

    public CraftServer getCraftServer() {
        return (CraftServer)Bukkit.getServer();
    }

    public boolean hasChunk(int chunkX, int chunkZ) {
        return this.getChunkIfLoaded(chunkX, chunkZ) != null;
    }

    private int getTicksPerSpawn(SpawnCategory spawnCategory) {
        int perWorld = this.paperConfig().entities.spawning.ticksPerSpawn.getInt(CraftSpawnCategory.toNMS(spawnCategory));
        return perWorld >= 0 ? perWorld : this.getCraftServer().getTicksPerSpawns(spawnCategory);
    }

    public abstract ResourceKey<LevelStem> getTypeKey();

    public final EntityLookup moonrise$getEntityLookup() {
        return this.entityLookup;
    }

    public final void moonrise$setEntityLookup(EntityLookup entityLookup) {
        if (this.entityLookup != null && !(this.entityLookup instanceof DefaultEntityLookup)) {
            throw new IllegalStateException("Entity lookup already initialised");
        } else {
            this.entityLookup = entityLookup;
        }
    }

    public final <T extends Entity> List<T> getEntitiesOfClass(Class<T> entityClass, AABB boundingBox, Predicate<? super T> predicate) {
        Profiler.get().incrementCounter("getEntities");
        List<T> ret = new ArrayList<>();
        this.moonrise$getEntityLookup().getEntities(entityClass, null, boundingBox, ret, predicate);
        return ret;
    }

    public final List<Entity> moonrise$getHardCollidingEntities(Entity entity, AABB box, Predicate<? super Entity> predicate) {
        Profiler.get().incrementCounter("getEntities");
        List<Entity> ret = new ArrayList<>();
        this.moonrise$getEntityLookup().getHardCollidingEntities(entity, box, ret, predicate);
        return ret;
    }

    public LevelChunk moonrise$getFullChunkIfLoaded(int chunkX, int chunkZ) {
        return (LevelChunk)this.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
    }

    public ChunkAccess moonrise$getAnyChunkIfLoaded(int chunkX, int chunkZ) {
        return this.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.EMPTY, false);
    }

    public ChunkAccess moonrise$getSpecificChunkIfLoaded(int chunkX, int chunkZ, ChunkStatus leastStatus) {
        return this.getChunkSource().getChunk(chunkX, chunkZ, leastStatus, false);
    }

    public void moonrise$midTickTasks() {
    }

    public final ChunkData moonrise$getChunkData(long chunkKey) {
        return (ChunkData)this.chunkData.get(chunkKey);
    }

    public final ChunkData moonrise$getChunkData(int chunkX, int chunkZ) {
        return (ChunkData)this.chunkData.get(CoordinateUtils.getChunkKey(chunkX, chunkZ));
    }

    public final ChunkData moonrise$requestChunkData(long chunkKey) {
        return (ChunkData)this.chunkData.compute(chunkKey, (keyInMap, valueInMap) -> {
            if (valueInMap == null) {
                ChunkData ret = new ChunkData();
                ret.increaseRef();
                return ret;
            } else {
                valueInMap.increaseRef();
                return valueInMap;
            }
        });
    }

    public final ChunkData moonrise$releaseChunkData(long chunkKey) {
        return (ChunkData)this.chunkData.compute(chunkKey, (keyInMap, chunkData) -> chunkData.decreaseRef() == 0 ? null : chunkData);
    }

    public boolean moonrise$areChunksLoaded(int fromX, int fromZ, int toX, int toZ) {
        ChunkSource chunkSource = this.getChunkSource();

        for (int currZ = fromZ; currZ <= toZ; currZ++) {
            for (int currX = fromX; currX <= toX; currX++) {
                if (!chunkSource.hasChunk(currX, currZ)) {
                    return false;
                }
            }
        }

        return true;
    }

    public boolean hasChunksAt(int minBlockX, int minBlockZ, int maxBlockX, int maxBlockZ) {
        return this.moonrise$areChunksLoaded(minBlockX >> 4, minBlockZ >> 4, maxBlockX >> 4, maxBlockZ >> 4);
    }

    public ChunkAccess getChunk(int x, int z, ChunkStatus status) {
        return this.getChunk(x, z, status, true);
    }

    public BlockPos getHeightmapPos(Types types, BlockPos blockPos) {
        return new BlockPos(blockPos.getX(), this.getHeight(types, blockPos.getX(), blockPos.getZ()), blockPos.getZ());
    }

    public boolean isUnobstructed(Entity entity) {
        AABB boundingBox = entity.getBoundingBox();
        if (CollisionUtil.isEmpty(boundingBox)) {
            return true;
        } else {
            List<Entity> entities = this.getEntities(entity, boundingBox.inflate(-1.0E-7, -1.0E-7, -1.0E-7), null);
            int i = 0;

            for (int len = entities.size(); i < len; i++) {
                Entity otherEntity = entities.get(i);
                if (!otherEntity.isSpectator() && !otherEntity.isRemoved() && otherEntity.blocksBuilding && !otherEntity.isPassengerOfSameVehicle(entity)) {
                    return false;
                }
            }

            return true;
        }
    }

    private static BlockHitResult miss(ClipContext clipContext) {
        Vec3 to = clipContext.getTo();
        Vec3 from = clipContext.getFrom();
        return BlockHitResult.miss(to, Direction.getApproximateNearest(from.x - to.x, from.y - to.y, from.z - to.z), BlockPos.containing(to.x, to.y, to.z));
    }

    private static BlockHitResult fastClip(Vec3 from, Vec3 to, Level level, ClipContext clipContext) {
        double adjX = 1.0E-7 * (from.x - to.x);
        double adjY = 1.0E-7 * (from.y - to.y);
        double adjZ = 1.0E-7 * (from.z - to.z);
        if (adjX == 0.0 && adjY == 0.0 && adjZ == 0.0) {
            return miss(clipContext);
        } else {
            double toXAdj = to.x - adjX;
            double toYAdj = to.y - adjY;
            double toZAdj = to.z - adjZ;
            double fromXAdj = from.x + adjX;
            double fromYAdj = from.y + adjY;
            double fromZAdj = from.z + adjZ;
            int currX = Mth.floor(fromXAdj);
            int currY = Mth.floor(fromYAdj);
            int currZ = Mth.floor(fromZAdj);
            MutableBlockPos currPos = new MutableBlockPos();
            double diffX = toXAdj - fromXAdj;
            double diffY = toYAdj - fromYAdj;
            double diffZ = toZAdj - fromZAdj;
            double dxDouble = Math.signum(diffX);
            double dyDouble = Math.signum(diffY);
            double dzDouble = Math.signum(diffZ);
            int dx = (int)dxDouble;
            int dy = (int)dyDouble;
            int dz = (int)dzDouble;
            double normalizedDiffX = diffX == 0.0 ? Double.MAX_VALUE : dxDouble / diffX;
            double normalizedDiffY = diffY == 0.0 ? Double.MAX_VALUE : dyDouble / diffY;
            double normalizedDiffZ = diffZ == 0.0 ? Double.MAX_VALUE : dzDouble / diffZ;
            double normalizedCurrX = normalizedDiffX * (diffX > 0.0 ? 1.0 - Mth.frac(fromXAdj) : Mth.frac(fromXAdj));
            double normalizedCurrY = normalizedDiffY * (diffY > 0.0 ? 1.0 - Mth.frac(fromYAdj) : Mth.frac(fromYAdj));
            double normalizedCurrZ = normalizedDiffZ * (diffZ > 0.0 ? 1.0 - Mth.frac(fromZAdj) : Mth.frac(fromZAdj));
            LevelChunkSection[] lastChunk = null;
            PalettedContainer<BlockState> lastSection = null;
            int lastChunkX = Integer.MIN_VALUE;
            int lastChunkY = Integer.MIN_VALUE;
            int lastChunkZ = Integer.MIN_VALUE;
            int minSection = WorldUtil.getMinSection(level);

            while (true) {
                currPos.set(currX, currY, currZ);
                int newChunkX = currX >> 4;
                int newChunkY = currY >> 4;
                int newChunkZ = currZ >> 4;
                int chunkDiff = newChunkX ^ lastChunkX | newChunkZ ^ lastChunkZ;
                int chunkYDiff = newChunkY ^ lastChunkY;
                if ((chunkDiff | chunkYDiff) != 0) {
                    if (chunkDiff != 0) {
                        lastChunk = level.getChunk(newChunkX, newChunkZ).getSections();
                    }

                    int sectionY = newChunkY - minSection;
                    lastSection = sectionY >= 0 && sectionY < lastChunk.length ? lastChunk[sectionY].states : null;
                    lastChunkX = newChunkX;
                    lastChunkY = newChunkY;
                    lastChunkZ = newChunkZ;
                }

                BlockState blockState;
                if (lastSection != null && !(blockState = (BlockState)lastSection.get(currX & 15 | (currZ & 15) << 4 | (currY & 15) << 8)).isAir()) {
                    VoxelShape blockCollision = clipContext.getBlockShape(blockState, level, currPos);
                    BlockHitResult blockHit = blockCollision.isEmpty()
                        ? null
                        : level.clipWithInteractionOverride(from, to, currPos, blockCollision, blockState);
                    FluidState fluidState;
                    if (clipContext.fluid != Fluid.NONE && (fluidState = blockState.getFluidState()) != AIR_FLUIDSTATE) {
                        VoxelShape fluidCollision = clipContext.getFluidShape(fluidState, level, currPos);
                        BlockHitResult fluidHit = fluidCollision.clip(from, to, currPos);
                        if (fluidHit != null) {
                            if (blockHit == null) {
                                return fluidHit;
                            }

                            return from.distanceToSqr(blockHit.getLocation()) <= from.distanceToSqr(fluidHit.getLocation()) ? blockHit : fluidHit;
                        }
                    }

                    if (blockHit != null) {
                        return blockHit;
                    }
                }

                if (normalizedCurrX > 1.0 && normalizedCurrY > 1.0 && normalizedCurrZ > 1.0) {
                    return miss(clipContext);
                }

                if (normalizedCurrX < normalizedCurrY) {
                    if (normalizedCurrX < normalizedCurrZ) {
                        currX += dx;
                        normalizedCurrX += normalizedDiffX;
                    } else {
                        currZ += dz;
                        normalizedCurrZ += normalizedDiffZ;
                    }
                } else if (normalizedCurrY < normalizedCurrZ) {
                    currY += dy;
                    normalizedCurrY += normalizedDiffY;
                } else {
                    currZ += dz;
                    normalizedCurrZ += normalizedDiffZ;
                }
            }
        }
    }

    public BlockHitResult clip(ClipContext clipContext) {
        return fastClip(clipContext.getFrom(), clipContext.getTo(), this, clipContext);
    }

    public boolean collidesWithSuffocatingBlock(Entity entity, AABB box) {
        return CollisionUtil.getCollisionsForBlocksOrWorldBorder(this, entity, box, null, null, 8, (state, pos) -> state.isSuffocating(this, pos));
    }

    private static VoxelShape inflateAABBToVoxel(AABB aabb, double x, double y, double z) {
        return Shapes.create(aabb.minX - x, aabb.minY - y, aabb.minZ - z, aabb.maxX + x, aabb.maxY + y, aabb.maxZ + z);
    }

    public Optional<Vec3> findFreePosition(Entity entity, VoxelShape boundsShape, Vec3 fromPosition, double rangeX, double rangeY, double rangeZ) {
        if (boundsShape.isEmpty()) {
            return Optional.empty();
        } else {
            double expandByX = rangeX * 0.5;
            double expandByY = rangeY * 0.5;
            double expandByZ = rangeZ * 0.5;
            AABB collectionVolume = boundsShape.bounds().inflate(expandByX, expandByY, expandByZ);
            List<AABB> aabbs = new ArrayList<>();
            List<VoxelShape> voxels = new ArrayList<>();
            CollisionUtil.getCollisionsForBlocksOrWorldBorder(this, entity, collectionVolume, voxels, aabbs, 4, null);
            WorldBorder worldBorder = this.getWorldBorder();
            if (worldBorder != null) {
                aabbs.removeIf(aabb -> !worldBorder.isWithinBounds(aabb));
                voxels.removeIf(shape -> !worldBorder.isWithinBounds(shape.bounds()));
            }

            int i = 0;

            for (int len = voxels.size(); i < len; i++) {
                aabbs.addAll(voxels.get(i).toAabbs());
            }

            VoxelShape first = aabbs.isEmpty() ? Shapes.empty() : inflateAABBToVoxel(aabbs.get(0), expandByX, expandByY, expandByZ);
            VoxelShape[] rest = new VoxelShape[Math.max(0, aabbs.size() - 1)];
            int ix = 1;

            for (int len = aabbs.size(); ix < len; ix++) {
                rest[ix - 1] = inflateAABBToVoxel(aabbs.get(ix), expandByX, expandByY, expandByZ);
            }

            VoxelShape joined = Shapes.or(first, rest);
            VoxelShape freeSpace = Shapes.joinUnoptimized(boundsShape, joined, BooleanOp.ONLY_FIRST);
            return freeSpace.closestPointTo(fromPosition);
        }
    }

    public Optional<BlockPos> findSupportingBlock(Entity entity, AABB aabb) {
        int minSection = WorldUtil.getMinSection(this);
        int minBlockX = Mth.floor(aabb.minX - 1.0E-7) - 1;
        int maxBlockX = Mth.floor(aabb.maxX + 1.0E-7) + 1;
        int minBlockY = Math.max((minSection << 4) - 1, Mth.floor(aabb.minY - 1.0E-7) - 1);
        int maxBlockY = Math.min((WorldUtil.getMaxSection(this) << 4) + 16, Mth.floor(aabb.maxY + 1.0E-7) + 1);
        int minBlockZ = Mth.floor(aabb.minZ - 1.0E-7) - 1;
        int maxBlockZ = Mth.floor(aabb.maxZ + 1.0E-7) + 1;
        MutableBlockPos mutablePos = new MutableBlockPos();
        LazyEntityCollisionContext collisionShape = new LazyEntityCollisionContext(entity);
        BlockPos selected = null;
        double selectedDistance = Double.MAX_VALUE;
        Vec3 entityPos = entity.position();
        if (minBlockY > maxBlockY) {
            return Optional.empty();
        } else {
            int minChunkX = minBlockX >> 4;
            int maxChunkX = maxBlockX >> 4;
            int minChunkY = minBlockY >> 4;
            int maxChunkY = maxBlockY >> 4;
            int minChunkZ = minBlockZ >> 4;
            int maxChunkZ = maxBlockZ >> 4;
            ChunkSource chunkSource = this.getChunkSource();

            for (int currChunkZ = minChunkZ; currChunkZ <= maxChunkZ; currChunkZ++) {
                for (int currChunkX = minChunkX; currChunkX <= maxChunkX; currChunkX++) {
                    ChunkAccess chunk = chunkSource.getChunk(currChunkX, currChunkZ, ChunkStatus.FULL, false);
                    if (chunk != null) {
                        LevelChunkSection[] sections = chunk.getSections();

                        for (int currChunkY = minChunkY; currChunkY <= maxChunkY; currChunkY++) {
                            int sectionIdx = currChunkY - minSection;
                            if (sectionIdx >= 0 && sectionIdx < sections.length) {
                                LevelChunkSection section = sections[sectionIdx];
                                if (!section.hasOnlyAir()) {
                                    boolean hasSpecial = section.moonrise$hasSpecialCollidingBlocks();
                                    int sectionAdjust = !hasSpecial ? 1 : 0;
                                    PalettedContainer<BlockState> blocks = section.states;
                                    int minXIterate = currChunkX == minChunkX ? (minBlockX & 15) + sectionAdjust : 0;
                                    int maxXIterate = currChunkX == maxChunkX ? (maxBlockX & 15) - sectionAdjust : 15;
                                    int minZIterate = currChunkZ == minChunkZ ? (minBlockZ & 15) + sectionAdjust : 0;
                                    int maxZIterate = currChunkZ == maxChunkZ ? (maxBlockZ & 15) - sectionAdjust : 15;
                                    int minYIterate = currChunkY == minChunkY ? (minBlockY & 15) + sectionAdjust : 0;
                                    int maxYIterate = currChunkY == maxChunkY ? (maxBlockY & 15) - sectionAdjust : 15;

                                    for (int currY = minYIterate; currY <= maxYIterate; currY++) {
                                        int blockY = currY | currChunkY << 4;
                                        mutablePos.setY(blockY);

                                        for (int currZ = minZIterate; currZ <= maxZIterate; currZ++) {
                                            int blockZ = currZ | currChunkZ << 4;
                                            mutablePos.setZ(blockZ);

                                            for (int currX = minXIterate; currX <= maxXIterate; currX++) {
                                                int localBlockIndex = currX | currZ << 4 | currY << 8;
                                                int blockX = currX | currChunkX << 4;
                                                mutablePos.setX(blockX);
                                                int edgeCount = hasSpecial
                                                    ? (blockX != minBlockX && blockX != maxBlockX ? 0 : 1)
                                                        + (blockY != minBlockY && blockY != maxBlockY ? 0 : 1)
                                                        + (blockZ != minBlockZ && blockZ != maxBlockZ ? 0 : 1)
                                                    : 0;
                                                if (edgeCount != 3) {
                                                    double distance = mutablePos.distToCenterSqr(entityPos);
                                                    if (!(distance > selectedDistance) && (distance != selectedDistance || selected.compareTo(mutablePos) < 0)) {
                                                        BlockState blockData = (BlockState)blocks.get(localBlockIndex);
                                                        if (!blockData.moonrise$emptyContextCollisionShape()) {
                                                            VoxelShape blockCollision = blockData.moonrise$getConstantContextCollisionShape();
                                                            if (edgeCount == 0
                                                                || (edgeCount != 1 || blockData.hasLargeCollisionShape())
                                                                    && (edgeCount != 2 || blockData.getBlock() == Blocks.MOVING_PISTON)) {
                                                                if (blockCollision == null) {
                                                                    blockCollision = blockData.getCollisionShape(this, mutablePos, collisionShape);
                                                                    if (blockCollision.isEmpty()) {
                                                                        continue;
                                                                    }
                                                                }

                                                                AABB shiftedAABB = aabb.move(-blockX, -blockY, -blockZ);
                                                                AABB singleAABB = blockCollision.moonrise$getSingleAABBRepresentation();
                                                                if (singleAABB != null) {
                                                                    if (CollisionUtil.voxelShapeIntersect(singleAABB, shiftedAABB)) {
                                                                        selected = mutablePos.immutable();
                                                                        selectedDistance = distance;
                                                                    }
                                                                } else if (CollisionUtil.voxelShapeIntersectNoEmpty(blockCollision, shiftedAABB)) {
                                                                    selected = mutablePos.immutable();
                                                                    selectedDistance = distance;
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            return Optional.ofNullable(selected);
        }
    }

    public int getMinY() {
        return this.minY;
    }

    public int getHeight() {
        return this.height;
    }

    public int getMaxY() {
        return this.maxY;
    }

    public int getSectionsCount() {
        return this.sectionsCount;
    }

    public int getMinSectionY() {
        return this.minSectionY;
    }

    public int getMaxSectionY() {
        return this.maxSectionY;
    }

    public boolean isInsideBuildHeight(int blockY) {
        return blockY >= this.minY && blockY <= this.maxY;
    }

    public boolean isOutsideBuildHeight(BlockPos pos) {
        return this.isOutsideBuildHeight(pos.getY());
    }

    public boolean isOutsideBuildHeight(int blockY) {
        return blockY < this.minY || blockY > this.maxY;
    }

    public int getSectionIndex(int blockY) {
        return (blockY >> 4) - this.minSectionY;
    }

    public int getSectionIndexFromSectionY(int sectionY) {
        return sectionY - this.minSectionY;
    }

    public int getSectionYFromSectionIndex(int sectionIdx) {
        return sectionIdx + this.minSectionY;
    }

    public abstract Holder<Biome> getUncachedNoiseBiome(int var1, int var2, int var3);

    public Holder<Biome> getNoiseBiome(int x, int y, int z) {
        ChunkAccess chunk = this.getChunk(x >> 2, z >> 2, ChunkStatus.BIOMES, false);
        return chunk != null ? chunk.getNoiseBiome(x, y, z) : this.getUncachedNoiseBiome(x, y, z);
    }

    protected Level(
        WritableLevelData levelData,
        ResourceKey<Level> dimension,
        RegistryAccess registryAccess,
        Holder<DimensionType> dimensionTypeRegistration,
        boolean isClientSide,
        boolean isDebug,
        long biomeZoomSeed,
        int maxChainedNeighborUpdates,
        @Nullable ChunkGenerator generator,
        @Nullable BiomeProvider biomeProvider,
        Environment environment,
        Function<SpigotWorldConfig, WorldConfiguration> paperWorldConfigCreator,
        Executor executor
    ) {
        DimensionType dimType = (DimensionType)dimensionTypeRegistration.value();
        this.minY = dimType.minY();
        this.height = dimType.height();
        this.maxY = this.minY + this.height - 1;
        this.minSectionY = this.minY >> 4;
        this.maxSectionY = this.maxY >> 4;
        this.sectionsCount = this.maxSectionY - this.minSectionY + 1;
        this.spigotConfig = new SpigotWorldConfig(((PrimaryLevelData)levelData).getLevelName());
        this.paperConfig = paperWorldConfigCreator.apply(this.spigotConfig);
        this.generator = generator;
        this.world = new CraftWorld((ServerLevel)this, generator, biomeProvider, environment);

        for (SpawnCategory spawnCategory : SpawnCategory.values()) {
            if (CraftSpawnCategory.isValidForLimits(spawnCategory)) {
                this.ticksPerSpawnCategory.put(spawnCategory, this.getTicksPerSpawn(spawnCategory));
            }
        }

        this.levelData = levelData;
        this.dimensionTypeRegistration = dimensionTypeRegistration;
        this.dimension = dimension;
        this.isClientSide = isClientSide;
        this.thread = Thread.currentThread();
        this.biomeManager = new BiomeManager(this, biomeZoomSeed);
        this.isDebug = isDebug;
        this.neighborUpdater = new CollectingNeighborUpdater(this, maxChainedNeighborUpdates);
        this.registryAccess = registryAccess;
        this.palettedContainerFactory = PalettedContainerFactory.create(registryAccess);
        this.damageSources = new DamageSources(registryAccess);
        this.entityLookup = new DefaultEntityLookup(this);
        this.chunkPacketBlockController = (ChunkPacketBlockController)(this.paperConfig().anticheat.antiXray.enabled
            ? new ChunkPacketBlockControllerAntiXray(this, executor)
            : ChunkPacketBlockController.NO_OPERATION_INSTANCE);
    }

    public final boolean checkEntityCollision(BlockState state, Entity source, CollisionContext collisionContext, BlockPos position, boolean checkCanSee) {
        VoxelShape collisionShape = state.getCollisionShape(this, position, collisionContext);
        if (collisionShape.isEmpty()) {
            return true;
        } else {
            collisionShape = collisionShape.move(position.getX(), position.getY(), position.getZ());
            if (collisionShape.isEmpty()) {
                return true;
            } else {
                List<Entity> entities = this.getEntities(null, collisionShape.bounds());
                int i = 0;

                for (int len = entities.size(); i < len; i++) {
                    Entity entity = entities.get(i);
                    if ((
                            !checkCanSee
                                || !(source instanceof ServerPlayer)
                                || !(entity instanceof ServerPlayer)
                                || ((ServerPlayer)source).getBukkitEntity().canSee(((ServerPlayer)entity).getBukkitEntity())
                        )
                        && !entity.isRemoved()
                        && entity.blocksBuilding
                        && Shapes.joinIsNotEmpty(collisionShape, Shapes.create(entity.getBoundingBox()), BooleanOp.AND)) {
                        return false;
                    }
                }

                return true;
            }
        }
    }

    public boolean isClientSide() {
        return this.isClientSide;
    }

    public @Nullable MinecraftServer getServer() {
        return null;
    }

    public Type clipDirect(Vec3 start, Vec3 end, CollisionContext context) {
        return this.clip(new ClipContext(start, end, Block.COLLIDER, Fluid.NONE, context)).getType();
    }

    public boolean isInWorldBounds(BlockPos pos) {
        return pos.isInsideBuildHeightAndWorldBoundsHorizontal(this);
    }

    public boolean isInValidBounds(BlockPos blockPos) {
        return !this.isOutsideBuildHeight(blockPos) && isInValidBoundsHorizontal(blockPos);
    }

    public static boolean isInSpawnableBounds(BlockPos pos) {
        return !isOutsideSpawnableHeight(pos.getY()) && isInWorldBoundsHorizontal(pos);
    }

    private static boolean isInWorldBoundsHorizontal(BlockPos pos) {
        return pos.getX() >= -30000000 && pos.getZ() >= -30000000 && pos.getX() < 30000000 && pos.getZ() < 30000000;
    }

    private static boolean isInValidBoundsHorizontal(BlockPos blockPos) {
        int sectionPosX = SectionPos.blockToSectionCoord(blockPos.getX());
        int sectionPosZ = SectionPos.blockToSectionCoord(blockPos.getZ());
        return ChunkPos.isValid(sectionPosX, sectionPosZ);
    }

    private static boolean isOutsideSpawnableHeight(int y) {
        return y < -20000000 || y >= 20000000;
    }

    public final LevelChunk getChunkAt(BlockPos pos) {
        return this.getChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    public final LevelChunk getChunk(int chunkX, int chunkZ) {
        ServerChunkCache cps = ((ServerLevel)this).getChunkSource();
        LevelChunk ifLoaded = cps.getChunkAtIfLoadedImmediately(chunkX, chunkZ);
        return ifLoaded != null ? ifLoaded : (LevelChunk)cps.getChunk(chunkX, chunkZ, ChunkStatus.FULL, true);
    }

    public final @Nullable ChunkAccess getChunkIfLoadedImmediately(int x, int z) {
        return ((ServerLevel)this).chunkSource.getChunkAtIfLoadedImmediately(x, z);
    }

    public final @Nullable BlockState getBlockStateIfLoaded(BlockPos pos) {
        if (this.captureTreeGeneration) {
            CraftBlockState previous = this.capturedBlockStates.get(pos);
            if (previous != null) {
                return previous.getHandle();
            }
        }

        if (this.isOutsideBuildHeight(pos)) {
            return Blocks.VOID_AIR.defaultBlockState();
        } else {
            ChunkAccess chunk = this.getChunkIfLoadedImmediately(pos.getX() >> 4, pos.getZ() >> 4);
            return chunk == null ? null : chunk.getBlockState(pos);
        }
    }

    public final @Nullable FluidState getFluidIfLoaded(BlockPos pos) {
        ChunkAccess chunk = this.getChunkIfLoadedImmediately(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : chunk.getFluidState(pos);
    }

    public final boolean hasChunkAt(BlockPos pos) {
        return this.getChunkIfLoaded(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    public final boolean isLoadedAndInBounds(BlockPos pos) {
        return this.getWorldBorder().isWithinBounds(pos) && this.getChunkIfLoadedImmediately(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    public @Nullable LevelChunk getChunkIfLoaded(int x, int z) {
        return ((ServerLevel)this).getChunkSource().getChunkAtIfLoadedImmediately(x, z);
    }

    public final @Nullable LevelChunk getChunkIfLoaded(BlockPos pos) {
        return ((ServerLevel)this).getChunkSource().getChunkAtIfLoadedImmediately(pos.getX() >> 4, pos.getZ() >> 4);
    }

    public final @Nullable BlockState getBlockStateIfLoadedAndInBounds(BlockPos pos) {
        return this.getWorldBorder().isWithinBounds(pos) ? this.getBlockStateIfLoaded(pos) : null;
    }

    public @Nullable ChunkAccess getChunk(int x, int z, ChunkStatus chunkStatus, boolean requireChunk) {
        ChunkAccess chunk = this.getChunkSource().getChunk(x, z, chunkStatus, requireChunk);
        if (chunk == null && requireChunk) {
            throw new IllegalStateException("Should always be able to create a chunk!");
        } else {
            return chunk;
        }
    }

    public boolean setBlock(BlockPos pos, BlockState state, @UpdateFlags int flags) {
        return this.setBlock(pos, state, flags, 512);
    }

    public boolean setBlock(BlockPos pos, BlockState state, @UpdateFlags int flags, int recursionLeft) {
        if (this.captureTreeGeneration) {
            BlockState type = this.getBlockState(pos);
            if (!type.isDestroyable()) {
                return false;
            } else {
                CraftBlockState blockstate = this.capturedBlockStates.get(pos);
                if (blockstate == null) {
                    blockstate = CapturedBlockState.getTreeBlockState(this, pos, flags);
                    this.capturedBlockStates.put(pos.immutable(), blockstate);
                }

                blockstate.setData(state);
                blockstate.setFlags(flags);
                return true;
            }
        } else if (!this.isInValidBounds(pos)) {
            return false;
        } else if (!this.isClientSide() && this.isDebug()) {
            return false;
        } else {
            LevelChunk chunkAt = this.getChunkAt(pos);
            net.minecraft.world.level.block.Block block = state.getBlock();
            boolean captured = false;
            if (this.captureBlockStates) {
                CraftBlockState snapshot;
                if (!this.capturedBlockStates.containsKey(pos)) {
                    snapshot = (CraftBlockState)CraftBlock.at(this, pos).getState();
                    this.capturedBlockStates.put(pos.immutable(), snapshot);
                    captured = true;
                } else {
                    snapshot = this.capturedBlockStates.get(pos);
                }

                snapshot.setFlags(flags);
            }

            BlockState blockState = chunkAt.setBlockState(pos, state, flags);
            this.chunkPacketBlockController.onBlockChange(this, pos, state, blockState, flags, recursionLeft);
            if (blockState == null) {
                if (this.captureBlockStates && captured) {
                    this.capturedBlockStates.remove(pos);
                }

                return false;
            } else {
                BlockState blockState1 = this.getBlockState(pos);
                if (!this.captureBlockStates) {
                    try {
                        this.notifyAndUpdatePhysics(pos, chunkAt, blockState, state, blockState1, flags, recursionLeft);
                    } catch (StackOverflowError var11) {
                        lastPhysicsProblem = pos.immutable();
                    }
                }

                return true;
            }
        }
    }

    public void notifyAndUpdatePhysics(
        BlockPos pos, LevelChunk chunkAt, BlockState oldState, BlockState newState, BlockState currentState, @UpdateFlags int flags, int recursionLeft
    ) {
        if (currentState == newState) {
            if (oldState != currentState) {
                this.setBlocksDirty(pos, oldState, currentState);
            }

            if ((flags & 2) != 0
                && (!this.isClientSide() || (flags & 4) == 0)
                && (this.isClientSide() || chunkAt == null || chunkAt.getFullStatus() != null && chunkAt.getFullStatus().isOrAfter(FullChunkStatus.FULL))) {
                this.sendBlockUpdated(pos, oldState, newState, flags);
            }

            if ((flags & 1) != 0) {
                this.updateNeighborsAt(pos, oldState.getBlock());
                if (!this.isClientSide() && newState.hasAnalogOutputSignal()) {
                    this.updateNeighbourForOutputSignal(pos, newState.getBlock());
                }
            }

            if ((flags & 16) == 0 && recursionLeft > 0) {
                int i = flags & -34;
                oldState.updateIndirectNeighbourShapes(this, pos, i, recursionLeft - 1);
                boolean cancelledUpdates = false;
                if (((ServerLevel)this).hasPhysicsEvent) {
                    BlockPhysicsEvent event = new BlockPhysicsEvent(CraftBlock.at(this, pos), CraftBlockData.fromData(newState));
                    cancelledUpdates = !event.callEvent();
                }

                if (!cancelledUpdates) {
                    newState.updateNeighbourShapes(this, pos, i, recursionLeft - 1);
                    newState.updateIndirectNeighbourShapes(this, pos, i, recursionLeft - 1);
                }
            }

            this.updatePOIOnBlockStateChange(pos, oldState, currentState);
        }
    }

    public void updatePOIOnBlockStateChange(BlockPos pos, BlockState oldState, BlockState newState) {
    }

    public boolean removeBlock(BlockPos pos, boolean movedByPiston) {
        FluidState fluidState = this.getFluidState(pos);
        return this.setBlock(pos, fluidState.createLegacyBlock(), 3 | (movedByPiston ? 64 : 0));
    }

    public boolean destroyBlock(BlockPos pos, boolean dropBlock, @Nullable Entity entity, int recursionLeft) {
        BlockState blockState = this.getBlockState(pos);
        if (blockState.isAir()) {
            return false;
        } else {
            FluidState fluidState = this.getFluidState(pos);
            boolean playEffect = true;
            BlockState effectType = blockState;
            int xp = blockState.getBlock().getExpDrop(blockState, (ServerLevel)this, pos, ItemStack.EMPTY, true);
            if (BlockDestroyEvent.getHandlerList().getRegisteredListeners().length > 0) {
                BlockDestroyEvent event = new BlockDestroyEvent(
                    CraftBlock.at(this, pos), fluidState.createLegacyBlock().createCraftBlockData(), blockState.createCraftBlockData(), xp, dropBlock
                );
                if (!event.callEvent()) {
                    return false;
                }

                effectType = ((CraftBlockData)event.getEffectBlock()).getState();
                playEffect = event.playEffect();
                dropBlock = event.willDrop();
                xp = event.getExpToDrop();
            }

            if (playEffect && !(blockState.getBlock() instanceof BaseFireBlock)) {
                this.levelEvent(2001, pos, net.minecraft.world.level.block.Block.getId(effectType));
            }

            if (dropBlock) {
                BlockEntity blockEntity = blockState.hasBlockEntity() ? this.getBlockEntity(pos) : null;
                net.minecraft.world.level.block.Block.dropResources(blockState, this, pos, blockEntity, entity, ItemStack.EMPTY, false);
                blockState.getBlock().popExperience((ServerLevel)this, pos, xp, entity);
            }

            boolean flag = this.setBlock(pos, fluidState.createLegacyBlock(), 3, recursionLeft);
            if (flag) {
                this.gameEvent(GameEvent.BLOCK_DESTROY, pos, Context.of(entity, blockState));
            }

            return flag;
        }
    }

    public void addDestroyBlockEffect(BlockPos pos, BlockState state) {
    }

    public boolean setBlockAndUpdate(BlockPos pos, BlockState state) {
        return this.setBlock(pos, state, 3);
    }

    public abstract void sendBlockUpdated(BlockPos var1, BlockState var2, BlockState var3, @UpdateFlags int var4);

    public void setBlocksDirty(BlockPos pos, BlockState oldState, BlockState newState) {
    }

    public void updateNeighborsAt(BlockPos pos, net.minecraft.world.level.block.Block block, @Nullable Orientation orientation) {
    }

    public void updateNeighborsAtExceptFromFacing(
        BlockPos pos, net.minecraft.world.level.block.Block block, Direction facing, @Nullable Orientation orientation
    ) {
    }

    public void neighborChanged(BlockPos pos, net.minecraft.world.level.block.Block block, @Nullable Orientation orientation) {
    }

    public void neighborChanged(
        BlockState state, BlockPos pos, net.minecraft.world.level.block.Block block, @Nullable Orientation orientation, boolean movedByPiston
    ) {
    }

    public void neighborShapeChanged(
        Direction direction, BlockPos pos, BlockPos neighborPos, BlockState neighborState, @UpdateFlags int flags, int recursionLeft
    ) {
        this.neighborUpdater.shapeUpdate(direction, neighborState, pos, neighborPos, flags, recursionLeft);
    }

    public int getHeight(Types heightmapType, int x, int z) {
        int i;
        if (x >= -30000000 && z >= -30000000 && x < 30000000 && z < 30000000) {
            if (this.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
                i = this.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)).getHeight(heightmapType, x & 15, z & 15) + 1;
            } else {
                i = this.getMinY();
            }
        } else {
            i = this.getSeaLevel() + 1;
        }

        return i;
    }

    public LevelLightEngine getLightEngine() {
        return this.getChunkSource().getLightEngine();
    }

    public BlockState getBlockState(BlockPos pos) {
        if (this.captureTreeGeneration) {
            CraftBlockState previous = this.capturedBlockStates.get(pos);
            if (previous != null) {
                return previous.getHandle();
            }
        }

        if (!this.isInValidBounds(pos)) {
            return Blocks.VOID_AIR.defaultBlockState();
        } else {
            ChunkAccess chunk = this.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, true);
            return chunk.getBlockState(pos);
        }
    }

    public FluidState getFluidState(BlockPos pos) {
        if (!this.isInValidBounds(pos)) {
            return Fluids.EMPTY.defaultFluidState();
        } else {
            LevelChunk chunkAt = this.getChunkAt(pos);
            return chunkAt.getFluidState(pos);
        }
    }

    public boolean isBrightOutside() {
        return !this.dimensionType().hasFixedTime() && this.skyDarken < 4;
    }

    public boolean isDarkOutside() {
        return !this.dimensionType().hasFixedTime() && !this.isBrightOutside();
    }

    public void playSound(@Nullable Entity entity, BlockPos pos, SoundEvent sound, SoundSource category, float volume, float pitch) {
        this.playSound(entity, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, category, volume, pitch);
    }

    public abstract void playSeededSound(
        @Nullable Entity var1, double var2, double var4, double var6, Holder<SoundEvent> var8, SoundSource var9, float var10, float var11, long var12
    );

    public void playSeededSound(
        @Nullable Entity entity, double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch, long seed
    ) {
        this.playSeededSound(entity, x, y, z, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), source, volume, pitch, seed);
    }

    public abstract void playSeededSound(@Nullable Entity var1, Entity var2, Holder<SoundEvent> var3, SoundSource var4, float var5, float var6, long var7);

    public void playSound(@Nullable Entity entity, double x, double y, double z, SoundEvent sound, SoundSource source) {
        this.playSound(entity, x, y, z, sound, source, 1.0F, 1.0F);
    }

    public void playSound(@Nullable Entity entity, double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch) {
        this.playSeededSound(entity, x, y, z, sound, source, volume, pitch, this.threadSafeRandom.nextLong());
    }

    public void playSound(@Nullable Entity entity, double x, double y, double z, Holder<SoundEvent> sound, SoundSource source, float volume, float pitch) {
        this.playSeededSound(entity, x, y, z, sound, source, volume, pitch, this.threadSafeRandom.nextLong());
    }

    public void playSound(@Nullable Entity entity, Entity sourceEntity, SoundEvent sound, SoundSource source, float volume, float pitch) {
        this.playSeededSound(entity, sourceEntity, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), source, volume, pitch, this.threadSafeRandom.nextLong());
    }

    public void playLocalSound(BlockPos pos, SoundEvent sound, SoundSource source, float volume, float pitch, boolean distanceDelay) {
        this.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, source, volume, pitch, distanceDelay);
    }

    public void playLocalSound(Entity entity, SoundEvent sound, SoundSource source, float volume, float pitch) {
    }

    public void playLocalSound(double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch, boolean distanceDelay) {
    }

    public void playPlayerSound(SoundEvent sound, SoundSource source, float volume, float pitch) {
    }

    public void addParticle(ParticleOptions options, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
    }

    public void addParticle(
        ParticleOptions options, boolean overrideLimiter, boolean alwaysShow, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed
    ) {
    }

    public void addAlwaysVisibleParticle(ParticleOptions options, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
    }

    public void addAlwaysVisibleParticle(
        ParticleOptions options, boolean overrideLimiter, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed
    ) {
    }

    public void addBlockEntityTicker(TickingBlockEntity ticker) {
        (this.tickingBlockEntities ? this.pendingBlockEntityTickers : this.blockEntityTickers).add(ticker);
    }

    public void tickBlockEntities() {
        this.tickingBlockEntities = true;
        if (!this.pendingBlockEntityTickers.isEmpty()) {
            this.blockEntityTickers.addAll(this.pendingBlockEntityTickers);
            this.pendingBlockEntityTickers.clear();
        }

        boolean runsNormally = this.tickRateManager().runsNormally();
        boolean ulyxDisableBlockEntityTicking = UlyxConfig.isPerformanceDisableBlockEntityTicking();
        boolean ulyxDebugChunkTicking = UlyxDebug.chunkTickingEnabled();
        if (ulyxDebugChunkTicking) {
            UlyxDebug.chunkSummary(
                this,
                "block-entity-loop",
                "runsNormally="
                    + runsNormally
                    + " disableBlockEntityTicking="
                    + ulyxDisableBlockEntityTicking
                    + " tickerCount="
                    + this.blockEntityTickers.size()
            );
        }

        int tickedEntities = 0;
        ReferenceOpenHashSet<TickingBlockEntity> toRemove = new ReferenceOpenHashSet();
        toRemove.add(null);

        for (this.tileTickPosition = 0; this.tileTickPosition < this.blockEntityTickers.size(); this.tileTickPosition++) {
            TickingBlockEntity tickingBlockEntity = this.blockEntityTickers.get(this.tileTickPosition);
            if (tickingBlockEntity.isRemoved()) {
                toRemove.add(tickingBlockEntity);
                if (ulyxDebugChunkTicking) {
                    UlyxDebug.blockEntity(this, tickingBlockEntity.getPos(), tickingBlockEntity.getType(), "removed-ticker", "");
                }
            } else if (runsNormally) {
                BlockPos ulyxTickerPos = tickingBlockEntity.getPos();
                boolean ulyxMovingPiston = this.getBlockState(ulyxTickerPos).is(Blocks.MOVING_PISTON);
                boolean ulyxShouldTickBlockEntity = ulyxMovingPiston || !ulyxDisableBlockEntityTicking && this.shouldTickBlocksAt(ulyxTickerPos);
                if (ulyxDebugChunkTicking && (ulyxMovingPiston || !ulyxShouldTickBlockEntity)) {
                    UlyxDebug.blockEntity(
                        this,
                        ulyxTickerPos,
                        tickingBlockEntity.getType(),
                        ulyxMovingPiston ? "moving-piston-tick" : (ulyxDisableBlockEntityTicking ? "skipped-disabled" : "skipped-outside-block-ticking"),
                        "state=" + this.getBlockState(ulyxTickerPos) + " shouldTick=" + ulyxShouldTickBlockEntity
                    );
                }

                if (ulyxShouldTickBlockEntity) {
                    tickingBlockEntity.tick();
                    if ((++tickedEntities & 7) == 0) {
                        this.moonrise$midTickTasks();
                    }
                }
            }
        }

        this.blockEntityTickers.removeAll(toRemove);
        this.tickingBlockEntities = false;
        this.spigotConfig.currentPrimedTnt = 0;
    }

    public <T extends Entity> void guardEntityTick(Consumer<T> action, T entity) {
        try {
            action.accept(entity);
        } catch (Throwable var5) {
            String msg = String.format(
                "Entity threw exception at %s:%s,%s,%s", entity.level().getWorld().getName(), entity.getX(), entity.getY(), entity.getZ()
            );
            MinecraftServer.LOGGER.error(msg, var5);
            this.getCraftServer().getPluginManager().callEvent(new ServerExceptionEvent(new ServerInternalException(msg, var5)));
            entity.discard(Cause.DISCARD);
        }

        this.moonrise$midTickTasks();
    }

    public boolean noCollision(@Nullable Entity entity, AABB box) {
        if (entity instanceof ArmorStand && !entity.level().paperConfig().entities.armorStands.doCollisionEntityLookups) {
            return false;
        } else {
            int flags = entity == null ? 12 : 8;
            return CollisionUtil.getCollisionsForBlocksOrWorldBorder(this, entity, box, null, null, flags, null)
                ? false
                : !CollisionUtil.getEntityHardCollisions(this, entity, box, null, flags, null);
        }
    }

    public boolean shouldTickDeath(Entity entity) {
        return true;
    }

    public boolean shouldTickBlocksAt(long chunkPos) {
        return true;
    }

    public boolean shouldTickBlocksAt(BlockPos pos) {
        return this.shouldTickBlocksAt(ChunkPos.asLong(pos));
    }

    public void explode(@Nullable Entity source, double x, double y, double z, float radius, Level.ExplosionInteraction explosionInteraction) {
        this.explode(
            source,
            Explosion.getDefaultDamageSource(this, source),
            null,
            x,
            y,
            z,
            radius,
            false,
            explosionInteraction,
            ParticleTypes.EXPLOSION,
            ParticleTypes.EXPLOSION_EMITTER,
            DEFAULT_EXPLOSION_BLOCK_PARTICLES,
            SoundEvents.GENERIC_EXPLODE
        );
    }

    public void explode(@Nullable Entity source, double x, double y, double z, float radius, boolean fire, Level.ExplosionInteraction explosionInteraction) {
        this.explode(
            source,
            Explosion.getDefaultDamageSource(this, source),
            null,
            x,
            y,
            z,
            radius,
            fire,
            explosionInteraction,
            ParticleTypes.EXPLOSION,
            ParticleTypes.EXPLOSION_EMITTER,
            DEFAULT_EXPLOSION_BLOCK_PARTICLES,
            SoundEvents.GENERIC_EXPLODE
        );
    }

    public void explode(
        @Nullable Entity source,
        @Nullable DamageSource damageSource,
        @Nullable ExplosionDamageCalculator damageCalculator,
        Vec3 pos,
        float radius,
        boolean fire,
        Level.ExplosionInteraction explosionInteraction
    ) {
        this.explode(
            source,
            damageSource,
            damageCalculator,
            pos.x(),
            pos.y(),
            pos.z(),
            radius,
            fire,
            explosionInteraction,
            ParticleTypes.EXPLOSION,
            ParticleTypes.EXPLOSION_EMITTER,
            DEFAULT_EXPLOSION_BLOCK_PARTICLES,
            SoundEvents.GENERIC_EXPLODE
        );
    }

    public void explode(
        @Nullable Entity source,
        @Nullable DamageSource damageSource,
        @Nullable ExplosionDamageCalculator damageCalculator,
        double x,
        double y,
        double z,
        float radius,
        boolean fire,
        Level.ExplosionInteraction explosionInteraction
    ) {
        this.explode(
            source,
            damageSource,
            damageCalculator,
            x,
            y,
            z,
            radius,
            fire,
            explosionInteraction,
            ParticleTypes.EXPLOSION,
            ParticleTypes.EXPLOSION_EMITTER,
            DEFAULT_EXPLOSION_BLOCK_PARTICLES,
            SoundEvents.GENERIC_EXPLODE
        );
    }

    public abstract void explode(
        @Nullable Entity var1,
        @Nullable DamageSource var2,
        @Nullable ExplosionDamageCalculator var3,
        double var4,
        double var6,
        double var8,
        float var10,
        boolean var11,
        Level.ExplosionInteraction var12,
        ParticleOptions var13,
        ParticleOptions var14,
        WeightedList<ExplosionParticleInfo> var15,
        Holder<SoundEvent> var16
    );

    public abstract String gatherChunkSourceStats();

    public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
        BlockEntity blockEntity;
        if (!this.capturedTileEntities.isEmpty() && (blockEntity = this.capturedTileEntities.get(pos)) != null) {
            return blockEntity;
        } else if (!this.isInValidBounds(pos)) {
            return null;
        } else {
            return !this.isClientSide() && !TickThread.isTickThread() ? null : this.getChunkAt(pos).getBlockEntity(pos, EntityCreationType.IMMEDIATE);
        }
    }

    public void setBlockEntity(BlockEntity blockEntity) {
        BlockPos blockPos = blockEntity.getBlockPos();
        if (this.isInValidBounds(blockPos)) {
            if (this.captureBlockStates) {
                this.capturedTileEntities.put(blockPos.immutable(), blockEntity);
                return;
            }

            this.getChunkAt(blockPos).addAndRegisterBlockEntity(blockEntity);
        }
    }

    public void removeBlockEntity(BlockPos pos) {
        if (this.isInValidBounds(pos)) {
            this.getChunkAt(pos).removeBlockEntity(pos);
        }
    }

    public boolean isLoaded(BlockPos pos) {
        return this.isInValidBounds(pos)
            && this.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    public boolean loadedAndEntityCanStandOnFace(BlockPos pos, Entity entity, Direction direction) {
        if (!this.isInValidBounds(pos)) {
            return false;
        } else {
            ChunkAccess chunk = this.getChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()), ChunkStatus.FULL, false);
            return chunk != null && chunk.getBlockState(pos).entityCanStandOnFace(this, pos, entity, direction);
        }
    }

    public boolean loadedAndEntityCanStandOn(BlockPos pos, Entity entity) {
        return this.loadedAndEntityCanStandOnFace(pos, entity, Direction.UP);
    }

    public void updateSkyBrightness() {
        this.skyDarken = (int)(15.0F - (Float)this.environmentAttributes().getDimensionValue(EnvironmentAttributes.SKY_LIGHT_LEVEL));
    }

    public void setSpawnSettings(boolean spawnSettings) {
        this.getChunkSource().setSpawnSettings(spawnSettings);
    }

    public abstract void setRespawnData(RespawnData var1);

    public abstract RespawnData getRespawnData();

    public RespawnData getWorldBorderAdjustedRespawnData(RespawnData respawnData) {
        WorldBorder worldBorder = this.getWorldBorder();
        if (!worldBorder.isWithinBounds(respawnData.pos())) {
            BlockPos heightmapPos = this.getHeightmapPos(Types.MOTION_BLOCKING, BlockPos.containing(worldBorder.getCenterX(), 0.0, worldBorder.getCenterZ()));
            return RespawnData.of(respawnData.dimension(), heightmapPos, respawnData.yaw(), respawnData.pitch());
        } else {
            return respawnData;
        }
    }

    protected void prepareWeather() {
        if (this.levelData.isRaining()) {
            this.rainLevel = 1.0F;
            if (this.levelData.isThundering()) {
                this.thunderLevel = 1.0F;
            }
        }
    }

    @Override
    public void close() throws IOException {
        this.getChunkSource().close();
    }

    public @Nullable BlockGetter getChunkForCollisions(int chunkX, int chunkZ) {
        return this.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
    }

    public List<Entity> getEntities(@Nullable Entity entity, AABB boundingBox, Predicate<? super Entity> predicate) {
        Profiler.get().incrementCounter("getEntities");
        List<Entity> list = Lists.newArrayList();
        List<Entity> ret = new ArrayList<>();
        this.moonrise$getEntityLookup().getEntities(entity, boundingBox, ret, predicate);
        PlatformHooks.get().addToGetEntities(this, entity, boundingBox, predicate, ret);
        return ret;
    }

    public <T extends Entity> List<T> getEntities(EntityTypeTest<Entity, T> entityTypeTest, AABB bounds, Predicate<? super T> predicate) {
        List<T> list = Lists.newArrayList();
        this.getEntities(entityTypeTest, bounds, predicate, list);
        return list;
    }

    public <T extends Entity> void getEntities(EntityTypeTest<Entity, T> entityTypeTest, AABB bounds, Predicate<? super T> predicate, List<? super T> output) {
        this.getEntities(entityTypeTest, bounds, predicate, output, Integer.MAX_VALUE);
    }

    @SuppressWarnings("unchecked")
    public <T extends Entity> void getEntities(
        EntityTypeTest<Entity, T> entityTypeTest, AABB boundingBox, Predicate<? super T> predicate, List<? super T> into, int maxCount
    ) {
        Profiler.get().incrementCounter("getEntities");
        if (entityTypeTest instanceof EntityType<T> byType) {
            if (maxCount != Integer.MAX_VALUE) {
                this.moonrise$getEntityLookup().getEntities(byType, boundingBox, into, predicate, maxCount);
                PlatformHooks.get().addToGetEntities(this, entityTypeTest, boundingBox, predicate, into, maxCount);
            } else {
                this.moonrise$getEntityLookup().getEntities(byType, boundingBox, into, predicate);
                PlatformHooks.get().addToGetEntities(this, entityTypeTest, boundingBox, predicate, into, maxCount);
            }
        } else if (entityTypeTest == null) {
            List<Entity> entities = (List<Entity>)(List<?>)into;
            Predicate<? super Entity> entityPredicate = (Predicate<? super Entity>)predicate;
            if (maxCount != Integer.MAX_VALUE) {
                this.moonrise$getEntityLookup().getEntities((Entity)null, boundingBox, entities, entityPredicate, maxCount);
                PlatformHooks.get().addToGetEntities(this, entityTypeTest, boundingBox, predicate, into, maxCount);
            } else {
                this.moonrise$getEntityLookup().getEntities((Entity)null, boundingBox, entities, entityPredicate);
                PlatformHooks.get().addToGetEntities(this, entityTypeTest, boundingBox, predicate, into, maxCount);
            }
        } else {
            Class<? extends Entity> base = entityTypeTest.getBaseClass();
            // The predicate admits only entities that pass the type test before they enter the output list.
            List<Entity> entities = (List<Entity>)(List<?>)into;
            Predicate<Entity> modifiedPredicate;
            if (predicate == null) {
                modifiedPredicate = obj -> entityTypeTest.tryCast(obj) != null;
            } else {
                modifiedPredicate = obj -> {
                    T casted = entityTypeTest.tryCast(obj);
                    return casted == null ? false : predicate.test(casted);
                };
            }

            if (base != null && base != Entity.class) {
                if (maxCount != Integer.MAX_VALUE) {
                    this.moonrise$getEntityLookup().getEntities(base, null, boundingBox, entities, modifiedPredicate, maxCount);
                    PlatformHooks.get().addToGetEntities(this, entityTypeTest, boundingBox, predicate, into, maxCount);
                } else {
                    this.moonrise$getEntityLookup().getEntities(base, null, boundingBox, entities, modifiedPredicate);
                    PlatformHooks.get().addToGetEntities(this, entityTypeTest, boundingBox, predicate, into, maxCount);
                }
            } else if (maxCount != Integer.MAX_VALUE) {
                this.moonrise$getEntityLookup().getEntities((Entity)null, boundingBox, entities, modifiedPredicate, maxCount);
                PlatformHooks.get().addToGetEntities(this, entityTypeTest, boundingBox, predicate, into, maxCount);
            } else {
                this.moonrise$getEntityLookup().getEntities((Entity)null, boundingBox, entities, modifiedPredicate);
                PlatformHooks.get().addToGetEntities(this, entityTypeTest, boundingBox, predicate, into, maxCount);
            }
        }
    }

    public org.bukkit.entity.Entity[] getChunkEntities(int chunkX, int chunkZ) {
        ChunkEntitySlices slices = ((ServerLevel)this).moonrise$getEntityLookup().getChunk(chunkX, chunkZ);
        if (slices == null) {
            return new org.bukkit.entity.Entity[0];
        } else {
            List<org.bukkit.entity.Entity> ret = new ArrayList<>();

            for (Entity entity : slices.getAllEntities()) {
                org.bukkit.entity.Entity bukkit = entity.getBukkitEntity();
                if (bukkit != null && bukkit.isValid()) {
                    ret.add(bukkit);
                }
            }

            return ret.toArray(new org.bukkit.entity.Entity[0]);
        }
    }

    public <T extends Entity> boolean hasEntities(EntityTypeTest<Entity, T> entityTypeTest, AABB bounds, Predicate<? super T> predicate) {
        Profiler.get().incrementCounter("hasEntities");
        MutableBoolean mutableBoolean = new MutableBoolean();
        this.getEntities().get(entityTypeTest, bounds, value -> {
            if (predicate.test((T)value)) {
                mutableBoolean.setTrue();
                return Continuation.ABORT;
            } else {
                if (value instanceof EnderDragon enderDragon) {
                    for (EnderDragonPart enderDragonPart : enderDragon.getSubEntities()) {
                        T entity = (T)entityTypeTest.tryCast(enderDragonPart);
                        if (entity != null && predicate.test(entity)) {
                            mutableBoolean.setTrue();
                            return Continuation.ABORT;
                        }
                    }
                }

                return Continuation.CONTINUE;
            }
        });
        return mutableBoolean.isTrue();
    }

    public List<Entity> getPushableEntities(Entity entity, AABB boundingBox) {
        return this.getEntities(entity, boundingBox, EntitySelector.pushableBy(entity));
    }

    public abstract @Nullable Entity getEntity(int var1);

    public @Nullable Entity getEntity(UUID uuid) {
        return (Entity)this.getEntities().get(uuid);
    }

    public @Nullable Entity getEntityInAnyDimension(UUID id) {
        return this.getEntity(id);
    }

    public @Nullable Player getPlayerInAnyDimension(UUID id) {
        return this.getPlayerByUUID(id);
    }

    public abstract Collection<EnderDragonPart> dragonParts();

    public void blockEntityChanged(BlockPos pos) {
        if (this.hasChunkAt(pos)) {
            this.getChunkAt(pos).markUnsaved();
        }
    }

    public void onBlockEntityAdded(BlockEntity entity) {
    }

    public long getDayTime() {
        return this.levelData.getDayTime();
    }

    public boolean mayInteract(Entity entity, BlockPos pos) {
        return true;
    }

    public void broadcastEntityEvent(Entity entity, byte state) {
    }

    public void broadcastDamageEvent(Entity entity, DamageSource damageSource) {
    }

    public void blockEvent(BlockPos pos, net.minecraft.world.level.block.Block block, int eventId, int eventParam) {
        this.getBlockState(pos).triggerEvent(this, pos, eventId, eventParam);
    }

    public LevelData getLevelData() {
        return this.levelData;
    }

    public abstract TickRateManager tickRateManager();

    public float getThunderLevel(float partialTick) {
        return Mth.lerp(partialTick, this.oThunderLevel, this.thunderLevel) * this.getRainLevel(partialTick);
    }

    public void setThunderLevel(float level) {
        float f = Mth.clamp(level, 0.0F, 1.0F);
        this.oThunderLevel = f;
        this.thunderLevel = f;
    }

    public float getRainLevel(float partialTick) {
        return Mth.lerp(partialTick, this.oRainLevel, this.rainLevel);
    }

    public void setRainLevel(float level) {
        float f = Mth.clamp(level, 0.0F, 1.0F);
        this.oRainLevel = f;
        this.rainLevel = f;
    }

    public boolean canHaveWeather() {
        return this.dimensionType().hasSkyLight() && !this.dimensionType().hasCeiling() && this.dimension() != END;
    }

    public boolean isThundering() {
        return this.canHaveWeather() && this.getThunderLevel(1.0F) > 0.9;
    }

    public boolean isRaining() {
        return this.canHaveWeather() && this.getRainLevel(1.0F) > 0.2;
    }

    public boolean isRainingAt(BlockPos pos) {
        return this.precipitationAt(pos) == Precipitation.RAIN;
    }

    public Precipitation precipitationAt(BlockPos pos) {
        if (!this.isRaining()) {
            return Precipitation.NONE;
        } else if (!this.canSeeSky(pos)) {
            return Precipitation.NONE;
        } else if (this.getHeightmapPos(Types.MOTION_BLOCKING, pos).getY() > pos.getY()) {
            return Precipitation.NONE;
        } else {
            Biome biome = (Biome)this.getBiome(pos).value();
            return biome.getPrecipitationAt(pos, this.getSeaLevel());
        }
    }

    public abstract @Nullable MapItemSavedData getMapData(MapId var1);

    public void globalLevelEvent(int id, BlockPos pos, int data) {
    }

    public CrashReportCategory fillReportDetails(CrashReport report) {
        CrashReportCategory crashReportCategory = report.addCategory("Affected level", 1);
        crashReportCategory.setDetail("All players", () -> {
            List<? extends Player> list = this.players();
            return list.size() + " total; " + list.stream().map(Player::debugInfo).collect(Collectors.joining(", "));
        });
        crashReportCategory.setDetail("Chunk stats", this.getChunkSource()::gatherStats);
        crashReportCategory.setDetail("Level dimension", () -> this.dimension().identifier().toString());

        try {
            this.levelData.fillCrashReportCategory(crashReportCategory, this);
        } catch (Throwable var4) {
            crashReportCategory.setDetailError("Level Data Unobtainable", var4);
        }

        return crashReportCategory;
    }

    public abstract void destroyBlockProgress(int var1, BlockPos var2, int var3);

    public void createFireworks(double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, List<FireworkExplosion> explosions) {
    }

    public abstract Scoreboard getScoreboard();

    public void updateNeighbourForOutputSignal(BlockPos pos, net.minecraft.world.level.block.Block block) {
        for (Direction direction : Plane.HORIZONTAL) {
            BlockPos blockPos = pos.relative(direction);
            if (this.hasChunkAt(blockPos)) {
                BlockState blockState = this.getBlockState(blockPos);
                if (blockState.is(Blocks.COMPARATOR)) {
                    this.neighborChanged(blockState, blockPos, block, null, false);
                } else if (blockState.isRedstoneConductor(this, blockPos)) {
                    blockPos = blockPos.relative(direction);
                    blockState = this.getBlockState(blockPos);
                    if (blockState.is(Blocks.COMPARATOR)) {
                        this.neighborChanged(blockState, blockPos, block, null, false);
                    }
                }
            }
        }
    }

    public int getSkyDarken() {
        return this.skyDarken;
    }

    public void setSkyFlashTime(int timeFlash) {
    }

    public void sendPacketToServer(Packet<?> packet) {
        throw new UnsupportedOperationException("Can't send packets to server unless you're on the client.");
    }

    public DimensionType dimensionType() {
        return (DimensionType)this.dimensionTypeRegistration.value();
    }

    public Holder<DimensionType> dimensionTypeRegistration() {
        return this.dimensionTypeRegistration;
    }

    public ResourceKey<Level> dimension() {
        return this.dimension;
    }

    public RandomSource getRandom() {
        return this.random;
    }

    public boolean isStateAtPosition(BlockPos pos, Predicate<BlockState> state) {
        return state.test(this.getBlockState(pos));
    }

    public boolean isFluidAtPosition(BlockPos pos, Predicate<FluidState> predicate) {
        return predicate.test(this.getFluidState(pos));
    }

    public abstract RecipeAccess recipeAccess();

    public BlockPos getBlockRandomPos(int x, int y, int z, int yMask) {
        this.randValue = this.randValue * 3 + 1013904223;
        int i = this.randValue >> 2;
        return new BlockPos(x + (i & 15), y + (i >> 16 & yMask), z + (i >> 8 & 15));
    }

    public boolean noSave() {
        return false;
    }

    public BiomeManager getBiomeManager() {
        return this.biomeManager;
    }

    public final boolean isDebug() {
        return this.isDebug;
    }

    public abstract LevelEntityGetter<Entity> getEntities();

    public long nextSubTickCount() {
        return this.subTickCount++;
    }

    public RegistryAccess registryAccess() {
        return this.registryAccess;
    }

    public DamageSources damageSources() {
        return this.damageSources;
    }

    public abstract EnvironmentAttributeSystem environmentAttributes();

    public abstract PotionBrewing potionBrewing();

    public abstract FuelValues fuelValues();

    public int getClientLeafTintColor(BlockPos pos) {
        return 0;
    }

    public PalettedContainerFactory palettedContainerFactory() {
        return this.palettedContainerFactory;
    }

    public WireHandler getWireHandler() {
        return null;
    }

    public final int getEntityCount() {
        return this.moonrise$getEntityLookup().getEntityCount();
    }

    public static enum ExplosionInteraction implements StringRepresentable {
        NONE("none"),
        BLOCK("block"),
        MOB("mob"),
        TNT("tnt"),
        TRIGGER("trigger"),
        STANDARD("standard");

        public static final Codec<Level.ExplosionInteraction> CODEC = StringRepresentable.fromEnum(Level.ExplosionInteraction::values);
        private final String id;

        private ExplosionInteraction(final String id) {
            this.id = id;
        }

        public String getSerializedName() {
            return this.id;
        }
    }
}
