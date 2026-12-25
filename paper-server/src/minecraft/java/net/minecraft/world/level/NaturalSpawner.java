package net.minecraft.world.level;

import ca.spottedleaf.moonrise.common.list.ReferenceList;
import ca.spottedleaf.moonrise.common.misc.NearbyPlayers.NearbyMapType;
import com.destroystokyo.paper.event.entity.PreCreatureSpawnEvent;
import com.destroystokyo.paper.exception.ServerInternalException;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.VisibleForDebug;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MobSpawnSettings.MobSpawnCost;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressStructure;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import net.minecraft.world.phys.Vec3;
import org.bukkit.craftbukkit.entity.CraftEntityType;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.craftbukkit.util.CraftSpawnCategory;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.SpawnCategory;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncMobSpawning;

public final class NaturalSpawner {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MIN_SPAWN_DISTANCE = 24;
    public static final int SPAWN_DISTANCE_CHUNK = 8;
    public static final int SPAWN_DISTANCE_BLOCK = 128;
    public static final int INSCRIBED_SQUARE_SPAWN_DISTANCE_CHUNK = Mth.floor(8.0F / Mth.SQRT_OF_TWO);
    static final int MAGIC_NUMBER = (int)Math.pow(17.0, 2.0);
    public static final MobCategory[] SPAWNING_CATEGORIES = Stream.of(MobCategory.values())
        .filter(category -> category != MobCategory.MISC)
        .toArray(MobCategory[]::new);

    private NaturalSpawner() {
    }

    public static NaturalSpawner.SpawnState createState(
        int spawnableChunkCount, Iterable<Entity> entities, NaturalSpawner.ChunkGetter chunkGetter, LocalMobCapCalculator calculator
    ) {
        return createState(spawnableChunkCount, entities, chunkGetter, calculator, false);
    }

    public static NaturalSpawner.SpawnState createState(
        int spawnableChunkCount, Iterable<Entity> entities, NaturalSpawner.ChunkGetter chunkGetter, LocalMobCapCalculator calculator, boolean countMobs
    ) {
        PotentialCalculator potentialCalculator = new PotentialCalculator();
        Object2IntOpenHashMap<MobCategory> map = new Object2IntOpenHashMap();

        for (Entity entity : entities) {
            if (!(entity instanceof Mob mob && (mob.isPersistenceRequired() || mob.requiresCustomPersistence()))) {
                MobCategory category = entity.getType().getCategory();
                if (category != MobCategory.MISC
                    && (
                        entity.level().paperConfig().entities.spawning.countAllMobsForSpawning
                            || entity.spawnReason == SpawnReason.NATURAL
                            || entity.spawnReason == SpawnReason.CHUNK_GEN
                    )) {
                    BlockPos blockPos = entity.blockPosition();
                    chunkGetter.query(ChunkPos.asLong(blockPos), chunk -> {
                        MobSpawnCost mobSpawnCost = getRoughBiome(blockPos, chunk).getMobSettings().getMobSpawnCost(entity.getType());
                        if (mobSpawnCost != null) {
                            potentialCalculator.addCharge(entity.blockPosition(), mobSpawnCost.charge());
                        }

                        if (calculator != null && entity instanceof Mob) {
                            calculator.addMob(chunk.getPos(), category);
                        }

                        map.addTo(category, 1);
                        if (countMobs) {
                            chunk.level.getChunkSource().chunkMap.updatePlayerMobTypeMap(entity);
                        }
                    });
                }
            }
        }

        return new NaturalSpawner.SpawnState(spawnableChunkCount, map, potentialCalculator, calculator);
    }

    static Biome getRoughBiome(BlockPos pos, ChunkAccess chunk) {
        return (Biome)chunk.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ())).value();
    }

    public static NaturalSpawner.SpawnState createState(ServerLevel level, Supplier<NaturalSpawner.SpawnState> syncComputer) {
        return UlyxAsyncMobSpawning.createState(level, syncComputer);
    }

    public static List<MobCategory> getFilteredSpawningCategories(
        NaturalSpawner.SpawnState spawnState, boolean spawnFriendlies, boolean spawnEnemies, boolean spawnPassives, ServerLevel level
    ) {
        LevelData worlddata = level.getLevelData();
        List<MobCategory> list = new ArrayList<>(SPAWNING_CATEGORIES.length);

        for (MobCategory mobCategory : SPAWNING_CATEGORIES) {
            boolean spawnThisTick = true;
            int limit = mobCategory.getMaxInstancesPerChunk();
            SpawnCategory spawnCategory = CraftSpawnCategory.toBukkit(mobCategory);
            if (CraftSpawnCategory.isValidForLimits(spawnCategory)) {
                spawnThisTick = level.ticksPerSpawnCategory.getLong(spawnCategory) != 0L
                    && worlddata.getGameTime() % level.ticksPerSpawnCategory.getLong(spawnCategory) == 0L;
                limit = level.getWorld().getSpawnLimit(spawnCategory);
            }

            if (spawnThisTick
                && limit != 0
                && (spawnFriendlies || !mobCategory.isFriendly())
                && (spawnEnemies || mobCategory.isFriendly())
                && (spawnPassives || !mobCategory.isPersistent())
                && (level.paperConfig().entities.spawning.perPlayerMobSpawns || spawnState.canSpawnForCategoryGlobal(mobCategory, limit))) {
                list.add(mobCategory);
            }
        }

        return list;
    }

    public static void spawnForChunk(ServerLevel level, LevelChunk chunk, NaturalSpawner.SpawnState spawnState, List<MobCategory> categories) {
        ProfilerFiller profilerFiller = Profiler.get();
        profilerFiller.push("spawner");

        for (MobCategory mobCategory : categories) {
            int maxSpawns = Integer.MAX_VALUE;
            boolean canSpawn;
            if (level.paperConfig().entities.spawning.perPlayerMobSpawns) {
                int limit = mobCategory.getMaxInstancesPerChunk();
                SpawnCategory spawnCategory = CraftSpawnCategory.toBukkit(mobCategory);
                if (CraftSpawnCategory.isValidForLimits(spawnCategory)) {
                    limit = level.getWorld().getSpawnLimit(spawnCategory);
                }

                int minDiff = Integer.MAX_VALUE;
                ReferenceList<ServerPlayer> inRange = level.moonrise$getNearbyPlayers().getPlayers(chunk.getPos(), NearbyMapType.TICK_VIEW_DISTANCE);
                if (inRange != null) {
                    ServerPlayer[] backingSet = (ServerPlayer[])inRange.getRawDataUnchecked();
                    int k = 0;

                    for (int len = inRange.size(); k < len; k++) {
                        minDiff = Math.min(limit - level.getChunkSource().chunkMap.getMobCountNear(backingSet[k], mobCategory), minDiff);
                    }
                }

                maxSpawns = minDiff == Integer.MAX_VALUE ? 0 : minDiff;
                canSpawn = maxSpawns > 0;
            } else {
                canSpawn = spawnState.canSpawnForCategoryLocal(mobCategory, chunk.getPos());
            }

            if (canSpawn) {
                spawnCategoryForChunk(
                    mobCategory,
                    level,
                    chunk,
                    spawnState::canSpawn,
                    spawnState::afterSpawn,
                    maxSpawns,
                    level.paperConfig().entities.spawning.perPlayerMobSpawns ? level.getChunkSource().chunkMap::updatePlayerMobTypeMap : null
                );
            }
        }

        profilerFiller.pop();
    }

    public static int globalLimitForCategory(ServerLevel level, MobCategory category, int spawnableChunkCount) {
        int categoryLimit = level.getWorld().getSpawnLimitUnsafe(CraftSpawnCategory.toBukkit(category));
        return categoryLimit < 1 ? categoryLimit : categoryLimit * spawnableChunkCount / MAGIC_NUMBER;
    }

    public static void spawnCategoryForChunk(
        MobCategory category, ServerLevel level, LevelChunk chunk, NaturalSpawner.SpawnPredicate filter, NaturalSpawner.AfterSpawnCallback callback
    ) {
        spawnCategoryForChunk(category, level, chunk, filter, callback, Integer.MAX_VALUE, null);
    }

    public static void spawnCategoryForChunk(
        MobCategory category,
        ServerLevel level,
        LevelChunk chunk,
        NaturalSpawner.SpawnPredicate filter,
        NaturalSpawner.AfterSpawnCallback callback,
        int maxSpawns,
        Consumer<Entity> trackEntity
    ) {
        BlockPos randomPosWithin = getRandomPosWithin(level, chunk);
        if (randomPosWithin.getY() >= level.getMinY() + 1) {
            spawnCategoryForPosition(category, level, chunk, randomPosWithin, filter, callback, maxSpawns, trackEntity);
        }
    }

    @VisibleForDebug
    public static void spawnCategoryForPosition(MobCategory category, ServerLevel level, BlockPos pos) {
        spawnCategoryForPosition(category, level, level.getChunk(pos), pos, (entityType, spawnPos, chunk) -> true, (mob, chunk) -> {});
    }

    public static void spawnCategoryForPosition(
        MobCategory category,
        ServerLevel level,
        ChunkAccess chunk,
        BlockPos pos,
        NaturalSpawner.SpawnPredicate filter,
        NaturalSpawner.AfterSpawnCallback callback
    ) {
        spawnCategoryForPosition(category, level, chunk, pos, filter, callback, Integer.MAX_VALUE, null);
    }

    public static void spawnCategoryForPosition(
        MobCategory category,
        ServerLevel level,
        ChunkAccess chunk,
        BlockPos pos,
        NaturalSpawner.SpawnPredicate filter,
        NaturalSpawner.AfterSpawnCallback callback,
        int maxSpawns,
        @Nullable Consumer<Entity> trackEntity
    ) {
        StructureManager structureManager = level.structureManager();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        int y = pos.getY();
        BlockState blockState = level.getBlockStateIfLoadedAndInBounds(pos);
        if (blockState != null && !blockState.isRedstoneConductor(chunk, pos)) {
            MutableBlockPos mutableBlockPos = new MutableBlockPos();
            int i = 0;

            for (int i1 = 0; i1 < 3; i1++) {
                int x = pos.getX();
                int z = pos.getZ();
                int i2 = 6;
                SpawnerData spawnerData = null;
                SpawnGroupData spawnGroupData = null;
                int ceil = Mth.ceil(level.random.nextFloat() * 4.0F);
                int i3 = 0;

                for (int i4 = 0; i4 < ceil; i4++) {
                    x += level.random.nextInt(6) - level.random.nextInt(6);
                    z += level.random.nextInt(6) - level.random.nextInt(6);
                    mutableBlockPos.set(x, y, z);
                    double d = x + 0.5;
                    double d1 = z + 0.5;
                    Player nearestPlayer = level.getNearestPlayer(d, y, d1, -1.0, false);
                    if (nearestPlayer != null) {
                        double d2 = nearestPlayer.distanceToSqr(d, y, d1);
                        if (level.isLoadedAndInBounds(mutableBlockPos) && isRightDistanceToPlayerAndSpawnPoint(level, chunk, mutableBlockPos, d2)) {
                            if (spawnerData == null) {
                                Optional<SpawnerData> randomSpawnMobAt = getRandomSpawnMobAt(
                                    level, structureManager, generator, category, level.random, mutableBlockPos
                                );
                                if (randomSpawnMobAt.isEmpty()) {
                                    break;
                                }

                                spawnerData = randomSpawnMobAt.get();
                                ceil = spawnerData.minCount() + level.random.nextInt(1 + spawnerData.maxCount() - spawnerData.minCount());
                            }

                            NaturalSpawner.PreSpawnStatus doSpawning = isValidSpawnPostitionForType(
                                level, category, structureManager, generator, spawnerData, mutableBlockPos, d2
                            );
                            if (doSpawning == NaturalSpawner.PreSpawnStatus.ABORT || doSpawning == NaturalSpawner.PreSpawnStatus.CANCELLED) {
                                level.getChunkSource()
                                    .chunkMap
                                    .updateFailurePlayerMobTypeMap(mutableBlockPos.getX() >> 4, mutableBlockPos.getZ() >> 4, category);
                            }

                            if (doSpawning == NaturalSpawner.PreSpawnStatus.ABORT) {
                                return;
                            }

                            if (doSpawning == NaturalSpawner.PreSpawnStatus.SUCCESS && filter.test(spawnerData.type(), mutableBlockPos, chunk)) {
                                Mob mobForSpawn = getMobForSpawn(level, spawnerData.type());
                                if (mobForSpawn == null) {
                                    return;
                                }

                                mobForSpawn.snapTo(d, y, d1, level.random.nextFloat() * 360.0F, 0.0F);
                                if (isValidPositionForMob(level, mobForSpawn, d2)) {
                                    spawnGroupData = mobForSpawn.finalizeSpawn(
                                        level, level.getCurrentDifficultyAt(mobForSpawn.blockPosition()), EntitySpawnReason.NATURAL, spawnGroupData
                                    );
                                    level.addFreshEntityWithPassengers(
                                        mobForSpawn,
                                        mobForSpawn instanceof Ocelot && !((Ageable)mobForSpawn.getBukkitEntity()).isAdult()
                                            ? SpawnReason.OCELOT_BABY
                                            : SpawnReason.NATURAL
                                    );
                                    if (!mobForSpawn.isRemoved()) {
                                        i++;
                                        i3++;
                                        callback.run(mobForSpawn, chunk);
                                        if (trackEntity != null) {
                                            trackEntity.accept(mobForSpawn);
                                        }
                                    }

                                    if (i >= mobForSpawn.getMaxSpawnClusterSize() || i >= maxSpawns) {
                                        return;
                                    }

                                    if (mobForSpawn.isMaxGroupSizeReached(i3)) {
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean isRightDistanceToPlayerAndSpawnPoint(ServerLevel level, ChunkAccess chunk, MutableBlockPos pos, double distance) {
        if (distance <= 576.0) {
            return false;
        } else {
            RespawnData respawnData = level.getRespawnData();
            if (respawnData.dimension() == level.dimension()
                && respawnData.pos().closerToCenterThan(new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), 24.0)) {
                return false;
            } else {
                ChunkPos chunkPos = new ChunkPos(pos);
                return Objects.equals(chunkPos, chunk.getPos()) || level.canSpawnEntitiesInChunk(chunkPos);
            }
        }
    }

    private static NaturalSpawner.PreSpawnStatus isValidSpawnPostitionForType(
        ServerLevel level,
        MobCategory category,
        StructureManager structureManager,
        ChunkGenerator generator,
        SpawnerData data,
        MutableBlockPos pos,
        double distance
    ) {
        EntityType<?> entityType = data.type();
        PreCreatureSpawnEvent event = new PreCreatureSpawnEvent(
            CraftLocation.toBukkit(pos, level), CraftEntityType.minecraftToBukkit(entityType), SpawnReason.NATURAL
        );
        if (!event.callEvent()) {
            return event.shouldAbortSpawn() ? NaturalSpawner.PreSpawnStatus.ABORT : NaturalSpawner.PreSpawnStatus.CANCELLED;
        } else {
            boolean success = entityType.getCategory() != MobCategory.MISC
                && (
                    entityType.canSpawnFarFromPlayer()
                        || !(distance > entityType.getCategory().getDespawnDistance() * entityType.getCategory().getDespawnDistance())
                )
                && entityType.canSummon()
                && canSpawnMobAt(level, structureManager, generator, category, data, pos)
                && SpawnPlacements.isSpawnPositionOk(entityType, level, pos)
                && SpawnPlacements.checkSpawnRules(entityType, level, EntitySpawnReason.NATURAL, pos, level.random)
                && level.noCollision(entityType.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
            return success ? NaturalSpawner.PreSpawnStatus.SUCCESS : NaturalSpawner.PreSpawnStatus.FAIL;
        }
    }

    private static @Nullable Mob getMobForSpawn(ServerLevel level, EntityType<?> entityType) {
        try {
            if (entityType.create(level, EntitySpawnReason.NATURAL) instanceof Mob mob) {
                return mob;
            }

            LOGGER.warn("Can't spawn entity of type: {}", BuiltInRegistries.ENTITY_TYPE.getKey(entityType));
        } catch (Exception var41) {
            LOGGER.warn("Failed to create mob", var41);
            ServerInternalException.reportInternalException(var41);
        }

        return null;
    }

    private static boolean isValidPositionForMob(ServerLevel level, Mob mob, double distance) {
        return (
                !(distance > mob.getType().getCategory().getDespawnDistance() * mob.getType().getCategory().getDespawnDistance())
                    || !mob.removeWhenFarAway(distance)
            )
            && mob.checkSpawnRules(level, EntitySpawnReason.NATURAL)
            && mob.checkSpawnObstruction(level);
    }

    private static Optional<SpawnerData> getRandomSpawnMobAt(
        ServerLevel level, StructureManager structureManager, ChunkGenerator generator, MobCategory category, RandomSource random, BlockPos pos
    ) {
        Holder<Biome> biome = level.getBiome(pos);
        return category == MobCategory.WATER_AMBIENT && biome.is(BiomeTags.REDUCED_WATER_AMBIENT_SPAWNS) && random.nextFloat() < 0.98F
            ? Optional.empty()
            : mobsAt(level, structureManager, generator, category, pos, biome).getRandom(random);
    }

    private static boolean canSpawnMobAt(
        ServerLevel level, StructureManager structureManager, ChunkGenerator generator, MobCategory category, SpawnerData data, BlockPos pos
    ) {
        return mobsAt(level, structureManager, generator, category, pos, null).contains(data);
    }

    private static WeightedList<SpawnerData> mobsAt(
        ServerLevel level, StructureManager structureManager, ChunkGenerator generator, MobCategory category, BlockPos pos, @Nullable Holder<Biome> biome
    ) {
        return isInNetherFortressBounds(pos, level, category, structureManager)
            ? NetherFortressStructure.FORTRESS_ENEMIES
            : generator.getMobsAt(biome != null ? biome : level.getBiome(pos), structureManager, category, pos);
    }

    public static boolean isInNetherFortressBounds(BlockPos pos, ServerLevel level, MobCategory category, StructureManager structureManager) {
        if (category == MobCategory.MONSTER && level.getBlockState(pos.below()).is(Blocks.NETHER_BRICKS)) {
            Structure structure = (Structure)structureManager.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(BuiltinStructures.FORTRESS);
            return structure != null && structureManager.getStructureAt(pos, structure).isValid();
        } else {
            return false;
        }
    }

    private static BlockPos getRandomPosWithin(Level level, LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        int i = pos.getMinBlockX() + level.random.nextInt(16);
        int i1 = pos.getMinBlockZ() + level.random.nextInt(16);
        int i2 = chunk.getHeight(Types.WORLD_SURFACE, i, i1) + 1;
        int i3 = Mth.randomBetweenInclusive(level.random, level.getMinY(), i2);
        return new BlockPos(i, i3, i1);
    }

    public static boolean isValidEmptySpawnBlock(BlockGetter level, BlockPos pos, BlockState state, FluidState fluidState, EntityType<?> entityType) {
        return !state.isCollisionShapeFullBlock(level, pos)
            && !state.isSignalSource()
            && fluidState.isEmpty()
            && !state.is(BlockTags.PREVENT_MOB_SPAWNING_INSIDE)
            && !entityType.isBlockDangerous(state);
    }

    public static void spawnMobsForChunkGeneration(ServerLevelAccessor level, Holder<Biome> biome, ChunkPos chunkPos, RandomSource random) {
        MobSpawnSettings mobSettings = ((Biome)biome.value()).getMobSettings();
        WeightedList<SpawnerData> mobs = mobSettings.getMobs(MobCategory.CREATURE);
        if (!mobs.isEmpty() && (Boolean)level.getLevel().getGameRules().get(GameRules.SPAWN_MOBS)) {
            int minBlockX = chunkPos.getMinBlockX();
            int minBlockZ = chunkPos.getMinBlockZ();

            while (random.nextFloat() < mobSettings.getCreatureProbability()) {
                Optional<SpawnerData> random1 = mobs.getRandom(random);
                if (!random1.isEmpty()) {
                    SpawnerData spawnerData = random1.get();
                    int i = spawnerData.minCount() + random.nextInt(1 + spawnerData.maxCount() - spawnerData.minCount());
                    SpawnGroupData spawnGroupData = null;
                    int i1 = minBlockX + random.nextInt(16);
                    int i2 = minBlockZ + random.nextInt(16);
                    int i3 = i1;
                    int i4 = i2;

                    for (int i5 = 0; i5 < i; i5++) {
                        boolean flag = false;

                        for (int i6 = 0; !flag && i6 < 4; i6++) {
                            BlockPos topNonCollidingPos = getTopNonCollidingPos(level, spawnerData.type(), i1, i2);
                            if (spawnerData.type().canSummon() && SpawnPlacements.isSpawnPositionOk(spawnerData.type(), level, topNonCollidingPos)) {
                                float width = spawnerData.type().getWidth();
                                double d = Mth.clamp(i1, (double)minBlockX + width, minBlockX + 16.0 - width);
                                double d1 = Mth.clamp(i2, (double)minBlockZ + width, minBlockZ + 16.0 - width);
                                if (!level.noCollision(spawnerData.type().getSpawnAABB(d, topNonCollidingPos.getY(), d1))
                                    || !SpawnPlacements.checkSpawnRules(
                                        spawnerData.type(),
                                        level,
                                        EntitySpawnReason.CHUNK_GENERATION,
                                        BlockPos.containing(d, topNonCollidingPos.getY(), d1),
                                        level.getRandom()
                                    )) {
                                    continue;
                                }

                                Entity entity;
                                try {
                                    entity = spawnerData.type().create(level.getLevel(), EntitySpawnReason.NATURAL);
                                } catch (Exception var27) {
                                    LOGGER.warn("Failed to create mob", var27);
                                    ServerInternalException.reportInternalException(var27);
                                    continue;
                                }

                                if (entity == null) {
                                    continue;
                                }

                                entity.snapTo(d, topNonCollidingPos.getY(), d1, random.nextFloat() * 360.0F, 0.0F);
                                if (entity instanceof Mob mob
                                    && mob.checkSpawnRules(level, EntitySpawnReason.CHUNK_GENERATION)
                                    && mob.checkSpawnObstruction(level)) {
                                    spawnGroupData = mob.finalizeSpawn(
                                        level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.CHUNK_GENERATION, spawnGroupData
                                    );
                                    level.addFreshEntityWithPassengers(mob, SpawnReason.CHUNK_GEN);
                                    flag = true;
                                }
                            }

                            i1 += random.nextInt(5) - random.nextInt(5);

                            for (i2 += random.nextInt(5) - random.nextInt(5);
                                i1 < minBlockX || i1 >= minBlockX + 16 || i2 < minBlockZ || i2 >= minBlockZ + 16;
                                i2 = i4 + random.nextInt(5) - random.nextInt(5)
                            ) {
                                i1 = i3 + random.nextInt(5) - random.nextInt(5);
                            }
                        }
                    }
                }
            }
        }
    }

    private static BlockPos getTopNonCollidingPos(LevelReader level, EntityType<?> entityType, int x, int z) {
        int height = level.getHeight(SpawnPlacements.getHeightmapType(entityType), x, z);
        MutableBlockPos mutableBlockPos = new MutableBlockPos(x, height, z);
        if (level.dimensionType().hasCeiling()) {
            do {
                mutableBlockPos.move(Direction.DOWN);
            } while (!level.getBlockState(mutableBlockPos).isAir());

            do {
                mutableBlockPos.move(Direction.DOWN);
            } while (level.getBlockState(mutableBlockPos).isAir() && mutableBlockPos.getY() > level.getMinY());
        }

        return SpawnPlacements.getPlacementType(entityType).adjustSpawnPosition(level, mutableBlockPos.immutable());
    }

    @FunctionalInterface
    public interface AfterSpawnCallback {
        void run(Mob var1, ChunkAccess var2);
    }

    @FunctionalInterface
    public interface ChunkGetter {
        void query(long var1, Consumer<LevelChunk> var3);
    }

    private static enum PreSpawnStatus {
        FAIL,
        SUCCESS,
        CANCELLED,
        ABORT;
    }

    @FunctionalInterface
    public interface SpawnPredicate {
        boolean test(EntityType<?> var1, BlockPos var2, ChunkAccess var3);
    }

    public static class SpawnState {
        private final int spawnableChunkCount;
        private final Object2IntOpenHashMap<MobCategory> mobCategoryCounts;
        private final PotentialCalculator spawnPotential;
        private final Object2IntMap<MobCategory> unmodifiableMobCategoryCounts;
        private final LocalMobCapCalculator localMobCapCalculator;
        private @Nullable BlockPos lastCheckedPos;
        private @Nullable EntityType<?> lastCheckedType;
        private double lastCharge;

        SpawnState(
            int spawnableChunkCount,
            Object2IntOpenHashMap<MobCategory> mobCategoryCounts,
            PotentialCalculator spawnPotential,
            LocalMobCapCalculator localMobCapCalculator
        ) {
            this.spawnableChunkCount = spawnableChunkCount;
            this.mobCategoryCounts = mobCategoryCounts;
            this.spawnPotential = spawnPotential;
            this.localMobCapCalculator = localMobCapCalculator;
            this.unmodifiableMobCategoryCounts = Object2IntMaps.unmodifiable(mobCategoryCounts);
        }

        private boolean canSpawn(EntityType<?> entityType, BlockPos pos, ChunkAccess chunk) {
            this.lastCheckedPos = pos;
            this.lastCheckedType = entityType;
            MobSpawnCost mobSpawnCost = NaturalSpawner.getRoughBiome(pos, chunk).getMobSettings().getMobSpawnCost(entityType);
            if (mobSpawnCost == null) {
                this.lastCharge = 0.0;
                return true;
            } else {
                double charge = mobSpawnCost.charge();
                this.lastCharge = charge;
                double potentialEnergyChange = this.spawnPotential.getPotentialEnergyChange(pos, charge);
                return potentialEnergyChange <= mobSpawnCost.energyBudget();
            }
        }

        private void afterSpawn(Mob mob, ChunkAccess chunk) {
            EntityType<?> type = mob.getType();
            BlockPos blockPos = mob.blockPosition();
            double d;
            if (blockPos.equals(this.lastCheckedPos) && type == this.lastCheckedType) {
                d = this.lastCharge;
            } else {
                MobSpawnCost mobSpawnCost = NaturalSpawner.getRoughBiome(blockPos, chunk).getMobSettings().getMobSpawnCost(type);
                if (mobSpawnCost != null) {
                    d = mobSpawnCost.charge();
                } else {
                    d = 0.0;
                }
            }

            this.spawnPotential.addCharge(blockPos, d);
            MobCategory category = type.getCategory();
            this.mobCategoryCounts.addTo(category, 1);
            if (this.localMobCapCalculator != null) {
                this.localMobCapCalculator.addMob(new ChunkPos(blockPos), category);
            }
        }

        public int getSpawnableChunkCount() {
            return this.spawnableChunkCount;
        }

        public Object2IntMap<MobCategory> getMobCategoryCounts() {
            return this.unmodifiableMobCategoryCounts;
        }

        boolean canSpawnForCategoryGlobal(MobCategory category, int limit) {
            int i = limit * this.spawnableChunkCount / NaturalSpawner.MAGIC_NUMBER;
            return this.mobCategoryCounts.getInt(category) < i;
        }

        boolean canSpawnForCategoryLocal(MobCategory category, ChunkPos chunkPos) {
            return this.localMobCapCalculator.canSpawn(category, chunkPos) || SharedConstants.DEBUG_IGNORE_LOCAL_MOB_CAP;
        }
    }
}
