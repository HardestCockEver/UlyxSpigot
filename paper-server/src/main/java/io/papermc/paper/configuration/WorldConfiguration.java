package io.papermc.paper.configuration;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import com.mojang.logging.LogUtils;
import io.papermc.paper.FeatureHooks;
import io.papermc.paper.configuration.legacy.MaxEntityCollisionsInitializer;
import io.papermc.paper.configuration.legacy.RequiresSpigotInitialization;
import io.papermc.paper.configuration.mapping.MergeMap;
import io.papermc.paper.configuration.serializer.NbtPathSerializer;
import io.papermc.paper.configuration.serializer.collection.map.ThrowExceptions;
import io.papermc.paper.configuration.type.BooleanOrDefault;
import io.papermc.paper.configuration.type.DespawnRange;
import io.papermc.paper.configuration.type.Duration;
import io.papermc.paper.configuration.type.DurationOrDisabled;
import io.papermc.paper.configuration.type.EngineMode;
import io.papermc.paper.configuration.type.DespawnRange.Shape;
import io.papermc.paper.configuration.type.fallback.ArrowDespawnRate;
import io.papermc.paper.configuration.type.fallback.AutosavePeriod;
import io.papermc.paper.configuration.type.number.BelowZeroToEmpty;
import io.papermc.paper.configuration.type.number.DoubleOr.Default;
import io.papermc.paper.configuration.type.number.IntOr.Disabled;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Map.Entry;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.commands.arguments.NbtPathArgument.NbtPath;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import org.slf4j.Logger;
import org.spigotmc.SpigotWorldConfig;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Comment;
import org.spongepowered.configurate.objectmapping.meta.PostProcess;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import org.spongepowered.configurate.serialize.SerializationException;

public class WorldConfiguration extends ConfigurationPart {
    private static final Logger LOGGER = LogUtils.getClassLogger();
    static final int CURRENT_VERSION = 31;
    private final transient SpigotWorldConfig spigotConfig;
    private final transient Identifier worldKey;
    @Setting("_version")
    public int version = 31;
    public WorldConfiguration.Anticheat anticheat;
    public WorldConfiguration.Entities entities;
    public WorldConfiguration.Lootables lootables;
    public WorldConfiguration.MaxGrowthHeight maxGrowthHeight;
    public WorldConfiguration.Scoreboards scoreboards;
    public WorldConfiguration.Environment environment;
    public WorldConfiguration.Spawn spawn;
    public WorldConfiguration.Maps maps;
    public WorldConfiguration.Fixes fixes;
    public WorldConfiguration.UnsupportedSettings unsupportedSettings;
    public WorldConfiguration.Hopper hopper;
    public WorldConfiguration.Collisions collisions;
    public WorldConfiguration.Chunks chunks;
    public WorldConfiguration.FishingTimeRange fishingTimeRange;
    public WorldConfiguration.TickRates tickRates;
    @Setting("feature-seeds")
    public WorldConfiguration.FeatureSeeds featureSeeds;
    public WorldConfiguration.CommandBlocks commandBlocks;
    public WorldConfiguration.Misc misc;

    WorldConfiguration(SpigotWorldConfig spigotConfig, Identifier worldKey) {
        this.spigotConfig = spigotConfig;
        this.worldKey = worldKey;
    }

    public boolean isDefault() {
        return this.worldKey.equals(Configurations.WORLD_DEFAULTS_KEY);
    }

    public class Anticheat extends ConfigurationPart {
        public WorldConfiguration.Anticheat.AntiXray antiXray;

        public class AntiXray extends ConfigurationPart {
            public boolean enabled = false;
            public EngineMode engineMode = EngineMode.HIDE;
            public int maxBlockHeight = 64;
            public int updateRadius = 2;
            public boolean lavaObscures = false;
            public boolean usePermission = false;
            public List<Block> hiddenBlocks = List.of(
                Blocks.COPPER_ORE,
                Blocks.DEEPSLATE_COPPER_ORE,
                Blocks.RAW_COPPER_BLOCK,
                Blocks.GOLD_ORE,
                Blocks.DEEPSLATE_GOLD_ORE,
                Blocks.IRON_ORE,
                Blocks.DEEPSLATE_IRON_ORE,
                Blocks.RAW_IRON_BLOCK,
                Blocks.COAL_ORE,
                Blocks.DEEPSLATE_COAL_ORE,
                Blocks.LAPIS_ORE,
                Blocks.DEEPSLATE_LAPIS_ORE,
                Blocks.MOSSY_COBBLESTONE,
                Blocks.OBSIDIAN,
                Blocks.CHEST,
                Blocks.DIAMOND_ORE,
                Blocks.DEEPSLATE_DIAMOND_ORE,
                Blocks.REDSTONE_ORE,
                Blocks.DEEPSLATE_REDSTONE_ORE,
                Blocks.CLAY,
                Blocks.EMERALD_ORE,
                Blocks.DEEPSLATE_EMERALD_ORE,
                Blocks.ENDER_CHEST
            );
            public List<Block> replacementBlocks = List.of(Blocks.STONE, Blocks.OAK_PLANKS, Blocks.DEEPSLATE);
        }
    }

    public class Chunks extends ConfigurationPart {
        public AutosavePeriod autoSaveInterval = AutosavePeriod.def();
        public int maxAutoSaveChunksPerTick = 24;
        public int fixedChunkInhabitedTime = -1;
        public boolean preventMovingIntoUnloadedChunks = false;
        public Duration delayChunkUnloadsBy = Duration.of("10s");
        public Reference2IntMap<EntityType<?>> entityPerChunkSaveLimit = (Reference2IntMap<EntityType<?>>)Util.make(
            new Reference2IntOpenHashMap(BuiltInRegistries.ENTITY_TYPE.size()), map -> {
                map.defaultReturnValue(-1);
                map.put(EntityType.EXPERIENCE_ORB, -1);
                map.put(EntityType.SNOWBALL, -1);
                map.put(EntityType.ENDER_PEARL, -1);
                map.put(EntityType.ARROW, -1);
                map.put(EntityType.FIREBALL, -1);
                map.put(EntityType.SMALL_FIREBALL, -1);
            }
        );
        public boolean flushRegionsOnSave = false;

        @PostProcess
        private void postProcess() {
            FeatureHooks.setPlayerChunkUnloadDelay(this.delayChunkUnloadsBy.ticks());
        }
    }

    public class Collisions extends ConfigurationPart {
        public boolean onlyPlayersCollide = false;
        public boolean allowVehicleCollisions = true;
        public boolean fixClimbingBypassingCrammingRule = false;
        @RequiresSpigotInitialization(MaxEntityCollisionsInitializer.class)
        public int maxEntityCollisions = 8;
        public boolean allowPlayerCrammingDamage = false;
    }

    public class CommandBlocks extends ConfigurationPart {
        public int permissionsLevel = 2;
        public boolean forceFollowPermLevel = true;
    }

    public class Entities extends ConfigurationPart {
        public WorldConfiguration.Entities.MobEffects mobEffects;
        public WorldConfiguration.Entities.ArmorStands armorStands;
        public WorldConfiguration.Entities.Markers markers;
        public WorldConfiguration.Entities.Sniffer sniffer;
        public WorldConfiguration.Entities.Spawning spawning;
        public WorldConfiguration.Entities.Behavior behavior;
        public WorldConfiguration.Entities.TrackingRangeY trackingRangeY;

        public class ArmorStands extends ConfigurationPart {
            public boolean doCollisionEntityLookups = true;
            public boolean tick = true;
        }

        public class Behavior extends ConfigurationPart {
            public boolean disableChestCatDetection = false;
            public boolean spawnerNerfedMobsShouldJump = false;
            public int experienceMergeMaxValue = -1;
            public boolean shouldRemoveDragon = false;
            public boolean zombiesTargetTurtleEggs = true;
            public boolean piglinsGuardChests = true;
            public double babyZombieMovementModifier = 0.5;
            public boolean allowSpiderWorldBorderClimbing = true;
            private static final List<EntityType<?>> ZOMBIE_LIKE = List.of(
                EntityType.ZOMBIE, EntityType.HUSK, EntityType.ZOMBIE_VILLAGER, EntityType.ZOMBIFIED_PIGLIN
            );
            @MergeMap
            public Map<EntityType<?>, List<Difficulty>> doorBreakingDifficulty = (Map<EntityType<?>, List<Difficulty>>)Util.make(
                new IdentityHashMap(), map -> {
                    for (EntityType<?> type : ZOMBIE_LIKE) {
                        map.put(type, Arrays.stream(Difficulty.values()).filter(Zombie.DOOR_BREAKING_PREDICATE).toList());
                    }

                    map.put(EntityType.VINDICATOR, Arrays.stream(Difficulty.values()).filter(Vindicator.DOOR_BREAKING_PREDICATE).toList());
                }
            );
            public boolean disableCreeperLingeringEffect = false;
            public boolean enderDragonsDeathAlwaysPlacesDragonEgg = false;
            public boolean phantomsDoNotSpawnOnCreativePlayers = true;
            public boolean phantomsOnlyAttackInsomniacs = true;
            public int playerInsomniaStartTicks = 72000;
            public int phantomsSpawnAttemptMinSeconds = 60;
            public int phantomsSpawnAttemptMaxSeconds = 119;
            public boolean parrotsAreUnaffectedByPlayerMovement = false;
            @BelowZeroToEmpty
            public Default zombieVillagerInfectionChance = Default.USE_DEFAULT;
            public WorldConfiguration.Entities.Behavior.MobsCanAlwaysPickUpLoot mobsCanAlwaysPickUpLoot;
            public boolean disablePlayerCrits = false;
            public boolean nerfPigmenFromNetherPortals = false;
            @Comment("Prevents merging items that are not on the same y level, preventing potential visual artifacts.")
            public boolean onlyMergeItemsHorizontally = false;
            public WorldConfiguration.Entities.Behavior.PillagerPatrols pillagerPatrols;
            @Comment("Adds a cooldown to bees being released after a failed release, which can occur if the hive is blocked or it being night.")
            public boolean cooldownFailedBeehiveReleases = true;
            @Comment(
                "The delay before retrying POI acquisition when entity navigation is stuck. This will reduce pathfinding performance impact. Measured in ticks."
            )
            public Disabled stuckEntityPoiRetryDelay = new Disabled(OptionalInt.of(200));

            public class MobsCanAlwaysPickUpLoot extends ConfigurationPart {
                public boolean zombies = false;
                public boolean skeletons = false;
            }

            public class PillagerPatrols extends ConfigurationPart {
                public boolean disable = false;
                public double spawnChance = 0.2;
                public WorldConfiguration.Entities.Behavior.PillagerPatrols.SpawnDelay spawnDelay;
                public WorldConfiguration.Entities.Behavior.PillagerPatrols.Start start;

                public class SpawnDelay extends ConfigurationPart {
                    public boolean perPlayer = false;
                    public int ticks = 12000;
                }

                public class Start extends ConfigurationPart {
                    public boolean perPlayer = false;
                    public int day = 5;
                }
            }
        }

        public class Markers extends ConfigurationPart {
            public boolean tick = true;
        }

        public class MobEffects extends ConfigurationPart {
            public boolean spidersImmuneToPoisonEffect = true;
            public WorldConfiguration.Entities.MobEffects.ImmuneToWitherEffect immuneToWitherEffect;

            public class ImmuneToWitherEffect extends ConfigurationPart {
                public boolean wither = true;
                public boolean witherSkeleton = true;
            }
        }

        public class Sniffer extends ConfigurationPart {
            public io.papermc.paper.configuration.type.number.IntOr.Default hatchTime = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;
            public io.papermc.paper.configuration.type.number.IntOr.Default boostedHatchTime = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;
        }

        public class Spawning extends ConfigurationPart {
            public ArrowDespawnRate nonPlayerArrowDespawnRate = ArrowDespawnRate.def(WorldConfiguration.this.spigotConfig);
            public ArrowDespawnRate creativeArrowDespawnRate = ArrowDespawnRate.def(WorldConfiguration.this.spigotConfig);
            public Disabled maxArrowDespawnInvulnerability = new Disabled(OptionalInt.of(200));
            public boolean filterBadTileEntityNbtFromFallingBlocks = true;
            public List<NbtPath> filteredEntityTagNbtPaths = NbtPathSerializer.fromString(List.of("Pos", "Motion", "sleeping_pos"));
            public boolean disableMobSpawnerSpawnEggTransformation = false;
            public boolean perPlayerMobSpawns = true;
            public boolean scanForLegacyEnderDragon = true;
            @MergeMap
            public Reference2IntMap<MobCategory> spawnLimits = (Reference2IntMap<MobCategory>)Util.make(
                new Reference2IntOpenHashMap(NaturalSpawner.SPAWNING_CATEGORIES.length),
                map -> Arrays.stream(NaturalSpawner.SPAWNING_CATEGORIES).forEach(mobCategory -> map.put(mobCategory, -1))
            );
            @MergeMap
            public Map<MobCategory, WorldConfiguration.Entities.Spawning.DespawnRangePair> despawnRanges = Arrays.stream(MobCategory.values())
                .collect(Collectors.toMap(Function.identity(), category -> WorldConfiguration.Entities.Spawning.DespawnRangePair.createDefault()));
            public Shape despawnRangeShape = Shape.ELLIPSOID;
            @MergeMap
            public Reference2IntMap<MobCategory> ticksPerSpawn = (Reference2IntMap<MobCategory>)Util.make(
                new Reference2IntOpenHashMap(NaturalSpawner.SPAWNING_CATEGORIES.length),
                map -> Arrays.stream(NaturalSpawner.SPAWNING_CATEGORIES).forEach(mobCategory -> map.put(mobCategory, -1))
            );
            public @ThrowExceptions Reference2ObjectMap<EntityType<?>, Disabled> despawnTime = (Reference2ObjectMap<EntityType<?>, Disabled>)Util.make(
                new Reference2ObjectOpenHashMap(), map -> {
                    map.put(EntityType.SNOWBALL, Disabled.DISABLED);
                    map.put(EntityType.LLAMA_SPIT, Disabled.DISABLED);
                }
            );
            public WorldConfiguration.Entities.Spawning.WaterAnimalSpawnHeight wateranimalSpawnHeight;
            public WorldConfiguration.Entities.Spawning.SlimeSpawnHeight slimeSpawnHeight;
            public WorldConfiguration.Entities.Spawning.WanderingTrader wanderingTrader;
            public boolean allChunksAreSlimeChunks = false;
            @BelowZeroToEmpty
            public Default skeletonHorseThunderSpawnChance = Default.USE_DEFAULT;
            public boolean ironGolemsCanSpawnInAir = false;
            public boolean countAllMobsForSpawning = false;
            @BelowZeroToEmpty
            public io.papermc.paper.configuration.type.number.IntOr.Default monsterSpawnMaxLightLevel = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;
            public WorldConfiguration.Entities.Spawning.DuplicateUUID duplicateUuid;
            public WorldConfiguration.Entities.Spawning.AltItemDespawnRate altItemDespawnRate;

            @PostProcess
            public void precomputeDespawnDistances() throws SerializationException {
                for (Entry<MobCategory, WorldConfiguration.Entities.Spawning.DespawnRangePair> entry : this.despawnRanges.entrySet()) {
                    MobCategory category = entry.getKey();
                    WorldConfiguration.Entities.Spawning.DespawnRangePair range = entry.getValue();
                    range.hard().preComputed(category.getDespawnDistance(), category.getSerializedName());
                    range.soft().preComputed(category.getNoDespawnDistance(), category.getSerializedName());
                }
            }

            public class AltItemDespawnRate extends ConfigurationPart {
                public boolean enabled = false;
                public Reference2IntMap<Item> items = new Reference2IntOpenHashMap(Map.of(Items.COBBLESTONE, 300));
            }

            @ConfigSerializable
            public record DespawnRangePair(DespawnRange hard, DespawnRange soft) {
                public static WorldConfiguration.Entities.Spawning.DespawnRangePair createDefault() {
                    return new WorldConfiguration.Entities.Spawning.DespawnRangePair(
                        new DespawnRange(io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT),
                        new DespawnRange(io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT)
                    );
                }
            }

            public class DuplicateUUID extends ConfigurationPart {
                public WorldConfiguration.Entities.Spawning.DuplicateUUID.DuplicateUUIDMode mode = WorldConfiguration.Entities.Spawning.DuplicateUUID.DuplicateUUIDMode.SAFE_REGEN;
                public int safeRegenDeleteRange = 32;

                public static enum DuplicateUUIDMode {
                    SAFE_REGEN,
                    DELETE,
                    NOTHING,
                    WARN;
                }
            }

            public class SlimeSpawnHeight extends ConfigurationPart {
                public WorldConfiguration.Entities.Spawning.SlimeSpawnHeight.SurfaceSpawnableSlimeBiome surfaceBiome;
                public WorldConfiguration.Entities.Spawning.SlimeSpawnHeight.SlimeChunk slimeChunk;

                public class SlimeChunk extends ConfigurationPart {
                    public double maximum = 40.0;
                }

                public class SurfaceSpawnableSlimeBiome extends ConfigurationPart {
                    public double maximum = 70.0;
                    public double minimum = 50.0;
                }
            }

            public class WanderingTrader extends ConfigurationPart {
                public int spawnMinuteLength = 1200;
                public int spawnDayLength = 24000;
                public int spawnChanceFailureIncrement = 25;
                public int spawnChanceMin = 25;
                public int spawnChanceMax = 75;
            }

            public class WaterAnimalSpawnHeight extends ConfigurationPart {
                public io.papermc.paper.configuration.type.number.IntOr.Default maximum = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;
                public io.papermc.paper.configuration.type.number.IntOr.Default minimum = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;
            }
        }

        public class TrackingRangeY extends ConfigurationPart {
            public boolean enabled = false;
            public io.papermc.paper.configuration.type.number.IntOr.Default player = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;
            public io.papermc.paper.configuration.type.number.IntOr.Default animal = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;
            public io.papermc.paper.configuration.type.number.IntOr.Default monster = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;
            public io.papermc.paper.configuration.type.number.IntOr.Default misc = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;
            public io.papermc.paper.configuration.type.number.IntOr.Default display = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;
            public io.papermc.paper.configuration.type.number.IntOr.Default other = io.papermc.paper.configuration.type.number.IntOr.Default.USE_DEFAULT;

            public int get(Entity entity, int def) {
                if (entity instanceof EnderDragon) {
                    return -1;
                } else if (entity instanceof Display) {
                    return this.display.or(def);
                } else if (entity instanceof Player) {
                    return this.player.or(def);
                } else if (!(entity instanceof HangingEntity) && !(entity instanceof ItemEntity) && !(entity instanceof ExperienceOrb)) {
                    switch (entity.activationType) {
                        case ANIMAL:
                        case WATER:
                        case VILLAGER:
                            return this.animal.or(def);
                        case MONSTER:
                        case FLYING_MONSTER:
                        case RAIDER:
                            return this.monster.or(def);
                        default:
                            return this.other.or(def);
                    }
                } else {
                    return this.misc.or(def);
                }
            }
        }
    }

    public class Environment extends ConfigurationPart {
        public boolean disableThunder = false;
        public boolean disableIceAndSnow = false;
        public boolean optimizeExplosions = false;
        public boolean disableExplosionKnockback = false;
        public boolean generateFlatBedrock = false;
        public WorldConfiguration.Environment.FrostedIce frostedIce;
        public io.papermc.paper.configuration.type.number.DoubleOr.Disabled voidDamageAmount = new io.papermc.paper.configuration.type.number.DoubleOr.Disabled(
            OptionalDouble.of(4.0)
        );
        public double voidDamageMinBuildHeightOffset = -64.0;
        public WorldConfiguration.Environment.TreasureMaps treasureMaps;
        public int fireTickDelay = 30;
        public int waterOverLavaFlowSpeed = 5;
        public int portalSearchRadius = 128;
        public int portalCreateRadius = 16;
        public boolean portalSearchVanillaDimensionScaling = true;
        public Disabled netherCeilingVoidDamageHeight = Disabled.DISABLED;
        public int maxFluidTicks = 65536;
        public int maxBlockTicks = 65536;
        public boolean locateStructuresOutsideWorldBorder = false;

        public class FrostedIce extends ConfigurationPart {
            public boolean enabled = true;
            public WorldConfiguration.Environment.FrostedIce.Delay delay;

            public class Delay extends ConfigurationPart {
                public int min = 20;
                public int max = 40;
            }
        }

        public class TreasureMaps extends ConfigurationPart {
            public boolean enabled = true;
            @NestedSetting({"find-already-discovered", "villager-trade"})
            public boolean findAlreadyDiscoveredVillager = false;
            @NestedSetting({"find-already-discovered", "loot-tables"})
            public BooleanOrDefault findAlreadyDiscoveredLootTable = BooleanOrDefault.USE_DEFAULT;
        }
    }

    public class FeatureSeeds extends ConfigurationPart {
        @Setting("generate-random-seeds-for-all")
        public boolean generateRandomSeedsForAll = false;
        @Setting("features")
        public Reference2LongMap<Holder<ConfiguredFeature<?, ?>>> features = new Reference2LongOpenHashMap();

        @PostProcess
        private void postProcess() {
            this.features.defaultReturnValue(-1L);
        }
    }

    public class FishingTimeRange extends ConfigurationPart {
        public int minimum = 100;
        public int maximum = 600;
    }

    public class Fixes extends ConfigurationPart {
        public boolean fixItemsMergingThroughWalls = false;
        public boolean disableUnloadedChunkEnderpearlExploit = false;
        public boolean preventTntFromMovingInWater = false;
        public boolean splitOverstackedLoot = true;
        public Disabled fallingBlockHeightNerf = Disabled.DISABLED;
        public Disabled tntEntityHeightNerf = Disabled.DISABLED;
    }

    public class Hopper extends ConfigurationPart {
        public boolean cooldownWhenFull = true;
        public boolean disableMoveEvent = false;
        public boolean ignoreOccludingBlocks = false;
    }

    public class Lootables extends ConfigurationPart {
        public boolean autoReplenish = false;
        public boolean restrictPlayerReloot = true;
        public DurationOrDisabled restrictPlayerRelootTime = DurationOrDisabled.USE_DISABLED;
        public boolean resetSeedOnFill = true;
        public int maxRefills = -1;
        public Duration refreshMin = Duration.of("12h");
        public Duration refreshMax = Duration.of("2d");
        public boolean retainUnlootedShulkerBoxLootTableOnNonPlayerBreak = true;
    }

    public class Maps extends ConfigurationPart {
        public int itemFrameCursorLimit = 128;
        public int itemFrameCursorUpdateInterval = 10;
    }

    public class MaxGrowthHeight extends ConfigurationPart {
        public int cactus = 3;
        public int reeds = 3;
        public WorldConfiguration.MaxGrowthHeight.Bamboo bamboo;

        public class Bamboo extends ConfigurationPart {
            public int max = 16;
            public int min = 11;
        }
    }

    public class Misc extends ConfigurationPart {
        public boolean updatePathfindingOnBlockUpdate = true;
        public boolean showSignClickCommandFailureMsgsToPlayer = false;
        public WorldConfiguration.Misc.RedstoneImplementation redstoneImplementation = WorldConfiguration.Misc.RedstoneImplementation.ALTERNATE_CURRENT;
        public WorldConfiguration.Misc.AlternateCurrentUpdateOrder alternateCurrentUpdateOrder = WorldConfiguration.Misc.AlternateCurrentUpdateOrder.HORIZONTAL_FIRST_OUTWARD;
        public boolean disableEndCredits = false;
        public Default maxLeashDistance = Default.USE_DEFAULT;
        public boolean disableSprintInterruptionOnAttack = false;
        public boolean disableRelativeProjectileVelocity = false;
        public boolean legacyEnderPearlBehavior = false;
        public boolean allowRemoteEnderDragonRespawning = false;

        public static enum AlternateCurrentUpdateOrder {
            HORIZONTAL_FIRST_OUTWARD,
            HORIZONTAL_FIRST_INWARD,
            VERTICAL_FIRST_OUTWARD,
            VERTICAL_FIRST_INWARD;
        }

        public static enum RedstoneImplementation {
            VANILLA,
            EIGENCRAFT,
            ALTERNATE_CURRENT;
        }
    }

    public class Scoreboards extends ConfigurationPart {
        public boolean allowNonPlayerEntitiesOnScoreboards = true;
        public boolean useVanillaWorldScoreboardNameColoring = false;
    }

    public class Spawn extends ConfigurationPart {
        public boolean allowUsingSignsInsideSpawnProtection = false;
    }

    public class TickRates extends ConfigurationPart {
        public int grassSpread = 1;
        public int containerUpdate = 1;
        public int mobSpawner = 1;
        public int wetFarmland = 1;
        public int dryFarmland = 1;
        public Table<EntityType<?>, String, Integer> sensor = Util.make(
            HashBasedTable.create(), table -> table.put(EntityType.VILLAGER, "secondarypoisensor", 40)
        );
        public Table<EntityType<?>, String, Integer> behavior = Util.make(
            HashBasedTable.create(), table -> table.put(EntityType.VILLAGER, "validatenearbypoi", -1)
        );
    }

    public class UnsupportedSettings extends ConfigurationPart {
        public boolean fixInvulnerableEndCrystalExploit = true;
        public boolean disableWorldTickingWhenEmpty = false;
    }
}
