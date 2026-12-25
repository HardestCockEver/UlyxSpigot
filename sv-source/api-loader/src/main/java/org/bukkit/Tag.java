package org.bukkit;

import java.util.Set;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.NotNull;

public interface Tag<T extends Keyed> extends Keyed {
    String REGISTRY_BLOCKS = "blocks";
    Tag<Material> ACACIA_LOGS;
    Tag<Material> AIR;
    Tag<Material> ALL_HANGING_SIGNS;
    Tag<Material> ALL_SIGNS;
    Tag<Material> ANCIENT_CITY_REPLACEABLE;
    Tag<Material> ANIMALS_SPAWNABLE_ON;
    Tag<Material> ANVIL;
    Tag<Material> ARMADILLO_SPAWNABLE_ON;
    Tag<Material> AXOLOTLS_SPAWNABLE_ON;
    Tag<Material> AZALEA_GROWS_ON;
    Tag<Material> AZALEA_ROOT_REPLACEABLE;
    Tag<Material> BADLANDS_TERRACOTTA;
    Tag<Material> BAMBOO_BLOCKS;
    Tag<Material> BAMBOO_PLANTABLE_ON;
    Tag<Material> BANNERS;
    Tag<Material> BARS;
    Tag<Material> BASE_STONE_NETHER;
    Tag<Material> BASE_STONE_OVERWORLD;
    Tag<Material> BATS_SPAWNABLE_ON;
    Tag<Material> BEACON_BASE_BLOCKS;
    Tag<Material> BEDS;
    Tag<Material> BEE_ATTRACTIVE;
    Tag<Material> BEE_GROWABLES;
    Tag<Material> BEEHIVES;
    Tag<Material> BIG_DRIPLEAF_PLACEABLE;
    Tag<Material> BIRCH_LOGS;
    Tag<Material> BLOCKS_WIND_CHARGE_EXPLOSIONS;
    Tag<Material> BUTTONS;
    Tag<Material> CAMEL_SAND_STEP_SOUND_BLOCKS;
    Tag<Material> CAMELS_SPAWNABLE_ON;
    Tag<Material> CAMPFIRES;
    Tag<Material> CAN_GLIDE_THROUGH;
    Tag<Material> CANDLE_CAKES;
    Tag<Material> CANDLES;
    Tag<Material> CAULDRONS;
    Tag<Material> CAVE_VINES;
    Tag<Material> CEILING_HANGING_SIGNS;
    Tag<Material> CHAINS;
    Tag<Material> CHERRY_LOGS;
    Tag<Material> CLIMBABLE;
    Tag<Material> COAL_ORES;
    Tag<Material> COMBINATION_STEP_SOUND_BLOCKS;
    Tag<Material> COMPLETES_FIND_TREE_TUTORIAL;
    Tag<Material> CONCRETE_POWDER;
    Tag<Material> CONVERTABLE_TO_MUD;
    Tag<Material> COPPER;
    Tag<Material> COPPER_CHESTS;
    Tag<Material> COPPER_GOLEM_STATUES;
    Tag<Material> COPPER_ORES;
    Tag<Material> CORAL_BLOCKS;
    Tag<Material> CORAL_PLANTS;
    Tag<Material> CORALS;
    Tag<Material> CRIMSON_STEMS;
    Tag<Material> CROPS;
    Tag<Material> CRYSTAL_SOUND_BLOCKS;
    Tag<Material> DAMPENS_VIBRATIONS;
    Tag<Material> DARK_OAK_LOGS;
    Tag<Material> DEEPSLATE_ORE_REPLACEABLES;
    Tag<Material> DIAMOND_ORES;
    Tag<Material> DIRT;
    Tag<Material> DOES_NOT_BLOCK_HOPPERS;
    Tag<Material> DOORS;
    Tag<Material> DRAGON_IMMUNE;
    Tag<Material> DRAGON_TRANSPARENT;
    Tag<Material> DRIPSTONE_REPLACEABLE_BLOCKS;
    Tag<Material> DRY_VEGETATION_MAY_PLACE_ON;
    Tag<Material> EDIBLE_FOR_SHEEP;
    Tag<Material> EMERALD_ORES;
    Tag<Material> ENCHANTMENT_POWER_PROVIDER;
    Tag<Material> ENCHANTMENT_POWER_TRANSMITTER;
    Tag<Material> ENDERMAN_HOLDABLE;
    Tag<Material> FALL_DAMAGE_RESETTING;
    Tag<Material> FEATURES_CANNOT_REPLACE;
    Tag<Material> FENCE_GATES;
    Tag<Material> FENCES;
    Tag<Material> FIRE;
    Tag<Material> FLOWER_POTS;
    Tag<Material> FLOWERS;
    Tag<Material> FOXES_SPAWNABLE_ON;
    Tag<Material> FROG_PREFER_JUMP_TO;
    Tag<Material> FROGS_SPAWNABLE_ON;
    Tag<Material> GEODE_INVALID_BLOCKS;
    Tag<Material> GOATS_SPAWNABLE_ON;
    Tag<Material> GOLD_ORES;
    Tag<Material> GUARDED_BY_PIGLINS;
    Tag<Material> HAPPY_GHAST_AVOIDS;
    Tag<Material> HOGLIN_REPELLENTS;
    Tag<Material> ICE;
    Tag<Material> IMPERMEABLE;
    Tag<Material> INCORRECT_FOR_COPPER_TOOL;
    Tag<Material> INCORRECT_FOR_DIAMOND_TOOL;
    Tag<Material> INCORRECT_FOR_GOLD_TOOL;
    Tag<Material> INCORRECT_FOR_IRON_TOOL;
    Tag<Material> INCORRECT_FOR_NETHERITE_TOOL;
    Tag<Material> INCORRECT_FOR_STONE_TOOL;
    Tag<Material> INCORRECT_FOR_WOODEN_TOOL;
    Tag<Material> INFINIBURN_END;
    Tag<Material> INFINIBURN_NETHER;
    Tag<Material> INFINIBURN_OVERWORLD;
    Tag<Material> INSIDE_STEP_SOUND_BLOCKS;
    Tag<Material> INVALID_SPAWN_INSIDE;
    Tag<Material> IRON_ORES;
    Tag<Material> JUNGLE_LOGS;
    Tag<Material> LANTERNS;
    Tag<Material> LAPIS_ORES;
    Tag<Material> LAVA_POOL_STONE_CANNOT_REPLACE;
    Tag<Material> LEAVES;
    Tag<Material> LIGHTNING_RODS;
    Tag<Material> LOGS;
    Tag<Material> LOGS_THAT_BURN;
    Tag<Material> LUSH_GROUND_REPLACEABLE;
    Tag<Material> MAINTAINS_FARMLAND;
    Tag<Material> MANGROVE_LOGS;
    Tag<Material> MANGROVE_LOGS_CAN_GROW_THROUGH;
    Tag<Material> MANGROVE_ROOTS_CAN_GROW_THROUGH;
    Tag<Material> MINEABLE_AXE;
    Tag<Material> MINEABLE_HOE;
    Tag<Material> MINEABLE_PICKAXE;
    Tag<Material> MINEABLE_SHOVEL;
    Tag<Material> MOB_INTERACTABLE_DOORS;
    Tag<Material> MOOSHROOMS_SPAWNABLE_ON;
    Tag<Material> MOSS_REPLACEABLE;
    Tag<Material> MUSHROOM_GROW_BLOCK;
    Tag<Material> NEEDS_DIAMOND_TOOL;
    Tag<Material> NEEDS_IRON_TOOL;
    Tag<Material> NEEDS_STONE_TOOL;
    Tag<Material> NETHER_CARVER_REPLACEABLES;
    Tag<Material> NYLIUM;
    Tag<Material> OAK_LOGS;
    Tag<Material> OCCLUDES_VIBRATION_SIGNALS;
    Tag<Material> OVERWORLD_CARVER_REPLACEABLES;
    Tag<Material> OVERWORLD_NATURAL_LOGS;
    Tag<Material> PALE_OAK_LOGS;
    Tag<Material> PARROTS_SPAWNABLE_ON;
    Tag<Material> PIGLIN_REPELLENTS;
    Tag<Material> PLANKS;
    Tag<Material> POLAR_BEARS_SPAWNABLE_ON_ALTERNATE;
    Tag<Material> PORTALS;
    Tag<Material> PRESSURE_PLATES;
    Tag<Material> PREVENT_MOB_SPAWNING_INSIDE;
    Tag<Material> RABBITS_SPAWNABLE_ON;
    Tag<Material> RAILS;
    Tag<Material> REDSTONE_ORES;
    Tag<Material> REPLACEABLE;
    Tag<Material> REPLACEABLE_BY_MUSHROOMS;
    Tag<Material> REPLACEABLE_BY_TREES;
    Tag<Material> SAND;
    Tag<Material> SAPLINGS;
    Tag<Material> SCULK_REPLACEABLE;
    Tag<Material> SCULK_REPLACEABLE_WORLD_GEN;
    Tag<Material> SHULKER_BOXES;
    Tag<Material> SIGNS;
    Tag<Material> SLABS;
    Tag<Material> SMALL_DRIPLEAF_PLACEABLE;
    Tag<Material> SMALL_FLOWERS;
    Tag<Material> SMELTS_TO_GLASS;
    Tag<Material> SNAPS_GOAT_HORN;
    Tag<Material> SNIFFER_DIGGABLE_BLOCK;
    Tag<Material> SNIFFER_EGG_HATCH_BOOST;
    Tag<Material> SNOW;
    Tag<Material> SNOW_LAYER_CAN_SURVIVE_ON;
    Tag<Material> SNOW_LAYER_CANNOT_SURVIVE_ON;
    Tag<Material> SOUL_FIRE_BASE_BLOCKS;
    Tag<Material> SOUL_SPEED_BLOCKS;
    Tag<Material> SPRUCE_LOGS;
    Tag<Material> STAIRS;
    Tag<Material> STANDING_SIGNS;
    Tag<Material> STONE_BRICKS;
    Tag<Material> STONE_BUTTONS;
    Tag<Material> STONE_ORE_REPLACEABLES;
    Tag<Material> STONE_PRESSURE_PLATES;
    Tag<Material> STRIDER_WARM_BLOCKS;
    Tag<Material> SWORD_EFFICIENT;
    Tag<Material> SWORD_INSTANTLY_MINES;
    Tag<Material> TERRACOTTA;
    Tag<Material> TRAIL_RUINS_REPLACEABLE;
    Tag<Material> TRAPDOORS;
    Tag<Material> TRIGGERS_AMBIENT_DESERT_DRY_VEGETATION_BLOCK_SOUNDS;
    Tag<Material> TRIGGERS_AMBIENT_DESERT_SAND_BLOCK_SOUNDS;
    Tag<Material> TRIGGERS_AMBIENT_DRIED_GHAST_BLOCK_SOUNDS;
    Tag<Material> UNDERWATER_BONEMEALS;
    Tag<Material> UNSTABLE_BOTTOM_CENTER;
    Tag<Material> VALID_SPAWN;
    Tag<Material> VIBRATION_RESONATORS;
    Tag<Material> WALL_CORALS;
    Tag<Material> WALL_HANGING_SIGNS;
    Tag<Material> WALL_POST_OVERRIDE;
    Tag<Material> WALL_SIGNS;
    Tag<Material> WALLS;
    Tag<Material> WARPED_STEMS;
    Tag<Material> WART_BLOCKS;
    Tag<Material> WITHER_IMMUNE;
    Tag<Material> WITHER_SUMMON_BASE_BLOCKS;
    Tag<Material> WOLVES_SPAWNABLE_ON;
    Tag<Material> WOODEN_BUTTONS;
    Tag<Material> WOODEN_DOORS;
    Tag<Material> WOODEN_FENCES;
    Tag<Material> WOODEN_PRESSURE_PLATES;
    Tag<Material> WOODEN_SHELVES;
    Tag<Material> WOODEN_SLABS;
    Tag<Material> WOODEN_STAIRS;
    Tag<Material> WOODEN_TRAPDOORS;
    Tag<Material> WOOL;
    Tag<Material> WOOL_CARPETS;
    String REGISTRY_ITEMS = "items";
    Tag<Material> ITEMS_ACACIA_LOGS;
    Tag<Material> ITEMS_ANVIL;
    Tag<Material> ITEMS_ARMADILLO_FOOD;
    Tag<Material> ITEMS_ARROWS;
    Tag<Material> ITEMS_AXES;
    Tag<Material> ITEMS_AXOLOTL_FOOD;
    Tag<Material> ITEMS_BAMBOO_BLOCKS;
    Tag<Material> ITEMS_BANNERS;
    Tag<Material> ITEMS_BARS;
    Tag<Material> ITEMS_BEACON_PAYMENT_ITEMS;
    Tag<Material> ITEMS_BEDS;
    Tag<Material> ITEMS_BEE_FOOD;
    Tag<Material> ITEMS_BIRCH_LOGS;
    Tag<Material> ITEMS_BOATS;
    Tag<Material> ITEMS_BOOK_CLONING_TARGET;
    Tag<Material> ITEMS_BOOKSHELF_BOOKS;
    Tag<Material> ITEMS_BREAKS_DECORATED_POTS;
    Tag<Material> ITEMS_BREWING_FUEL;
    Tag<Material> ITEMS_BUNDLES;
    Tag<Material> ITEMS_BUTTONS;
    Tag<Material> ITEMS_CAMEL_FOOD;
    Tag<Material> ITEMS_CAMEL_HUSK_FOOD;
    Tag<Material> ITEMS_CANDLES;
    Tag<Material> ITEMS_CAT_FOOD;
    Tag<Material> ITEMS_CHAINS;
    Tag<Material> ITEMS_CHERRY_LOGS;
    Tag<Material> ITEMS_CHEST_ARMOR;
    Tag<Material> ITEMS_CHEST_BOATS;
    Tag<Material> ITEMS_CHICKEN_FOOD;
    Tag<Material> ITEMS_CLUSTER_MAX_HARVESTABLES;
    Tag<Material> ITEMS_COAL_ORES;
    Tag<Material> ITEMS_COALS;
    Tag<Material> ITEMS_COMPASSES;
    Tag<Material> ITEMS_COMPLETES_FIND_TREE_TUTORIAL;
    Tag<Material> ITEMS_COPPER;
    Tag<Material> ITEMS_COPPER_CHESTS;
    Tag<Material> ITEMS_COPPER_GOLEM_STATUES;
    Tag<Material> ITEMS_COPPER_ORES;
    Tag<Material> ITEMS_COPPER_TOOL_MATERIALS;
    Tag<Material> ITEMS_COW_FOOD;
    Tag<Material> ITEMS_CREEPER_DROP_MUSIC_DISCS;
    Tag<Material> ITEMS_CREEPER_IGNITERS;
    Tag<Material> ITEMS_CRIMSON_STEMS;
    Tag<Material> ITEMS_DAMPENS_VIBRATIONS;
    Tag<Material> ITEMS_DARK_OAK_LOGS;
    Tag<Material> ITEMS_DECORATED_POT_INGREDIENTS;
    Tag<Material> ITEMS_DECORATED_POT_SHERDS;
    Tag<Material> ITEMS_DIAMOND_ORES;
    Tag<Material> ITEMS_DIAMOND_TOOL_MATERIALS;
    Tag<Material> ITEMS_DIRT;
    Tag<Material> ITEMS_DOORS;
    Tag<Material> ITEMS_DROWNED_PREFERRED_WEAPONS;
    Tag<Material> ITEMS_DUPLICATES_ALLAYS;
    Tag<Material> ITEMS_DYEABLE;
    Tag<Material> ITEMS_EGGS;
    Tag<Material> ITEMS_EMERALD_ORES;
    Tag<Material> ITEMS_ENCHANTABLE_ARMOR;
    Tag<Material> ITEMS_ENCHANTABLE_BOW;
    Tag<Material> ITEMS_ENCHANTABLE_CHEST_ARMOR;
    Tag<Material> ITEMS_ENCHANTABLE_CROSSBOW;
    Tag<Material> ITEMS_ENCHANTABLE_DURABILITY;
    Tag<Material> ITEMS_ENCHANTABLE_EQUIPPABLE;
    Tag<Material> ITEMS_ENCHANTABLE_FIRE_ASPECT;
    Tag<Material> ITEMS_ENCHANTABLE_FISHING;
    Tag<Material> ITEMS_ENCHANTABLE_FOOT_ARMOR;
    Tag<Material> ITEMS_ENCHANTABLE_HEAD_ARMOR;
    Tag<Material> ITEMS_ENCHANTABLE_LEG_ARMOR;
    Tag<Material> ITEMS_ENCHANTABLE_LUNGE;
    Tag<Material> ITEMS_ENCHANTABLE_MACE;
    Tag<Material> ITEMS_ENCHANTABLE_MELEE_WEAPON;
    Tag<Material> ITEMS_ENCHANTABLE_MINING;
    Tag<Material> ITEMS_ENCHANTABLE_MINING_LOOT;
    Tag<Material> ITEMS_ENCHANTABLE_SHARP_WEAPON;
    Tag<Material> ITEMS_ENCHANTABLE_SWEEPING;
    Tag<Material> ITEMS_ENCHANTABLE_TRIDENT;
    Tag<Material> ITEMS_ENCHANTABLE_VANISHING;
    Tag<Material> ITEMS_ENCHANTABLE_WEAPON;
    Tag<Material> ITEMS_FENCE_GATES;
    Tag<Material> ITEMS_FENCES;
    Tag<Material> ITEMS_FISHES;
    Tag<Material> ITEMS_FLOWERS;
    Tag<Material> ITEMS_FOOT_ARMOR;
    Tag<Material> ITEMS_FOX_FOOD;
    Tag<Material> ITEMS_FREEZE_IMMUNE_WEARABLES;
    Tag<Material> ITEMS_FROG_FOOD;
    Tag<Material> ITEMS_FURNACE_MINECART_FUEL;
    Tag<Material> ITEMS_GAZE_DISGUISE_EQUIPMENT;
    Tag<Material> ITEMS_GOAT_FOOD;
    Tag<Material> ITEMS_GOLD_ORES;
    Tag<Material> ITEMS_GOLD_TOOL_MATERIALS;
    Tag<Material> ITEMS_HANGING_SIGNS;
    Tag<Material> ITEMS_HAPPY_GHAST_FOOD;
    Tag<Material> ITEMS_HAPPY_GHAST_TEMPT_ITEMS;
    Tag<Material> ITEMS_HARNESSES;
    Tag<Material> ITEMS_HEAD_ARMOR;
    Tag<Material> ITEMS_HOES;
    Tag<Material> ITEMS_HOGLIN_FOOD;
    Tag<Material> ITEMS_HORSE_FOOD;
    Tag<Material> ITEMS_HORSE_TEMPT_ITEMS;
    Tag<Material> ITEMS_IGNORED_BY_PIGLIN_BABIES;
    Tag<Material> ITEMS_IRON_ORES;
    Tag<Material> ITEMS_IRON_TOOL_MATERIALS;
    Tag<Material> ITEMS_JUNGLE_LOGS;
    Tag<Material> ITEMS_LANTERNS;
    Tag<Material> ITEMS_LAPIS_ORES;
    Tag<Material> ITEMS_LEAVES;
    Tag<Material> ITEMS_LECTERN_BOOKS;
    Tag<Material> ITEMS_LEG_ARMOR;
    Tag<Material> ITEMS_LIGHTNING_RODS;
    Tag<Material> ITEMS_LLAMA_FOOD;
    Tag<Material> ITEMS_LLAMA_TEMPT_ITEMS;
    Tag<Material> ITEMS_LOGS;
    Tag<Material> ITEMS_LOGS_THAT_BURN;
    Tag<Material> ITEMS_MANGROVE_LOGS;
    Tag<Material> ITEMS_MAP_INVISIBILITY_EQUIPMENT;
    Tag<Material> ITEMS_MEAT;
    Tag<Material> ITEMS_NAUTILUS_BUCKET_FOOD;
    Tag<Material> ITEMS_NAUTILUS_FOOD;
    Tag<Material> ITEMS_NAUTILUS_TAMING_ITEMS;
    Tag<Material> ITEMS_NETHERITE_TOOL_MATERIALS;
    Tag<Material> ITEMS_NON_FLAMMABLE_WOOD;
    Tag<Material> ITEMS_NOTEBLOCK_TOP_INSTRUMENTS;
    Tag<Material> ITEMS_OAK_LOGS;
    Tag<Material> ITEMS_OCELOT_FOOD;
    Tag<Material> ITEMS_PALE_OAK_LOGS;
    Tag<Material> ITEMS_PANDA_EATS_FROM_GROUND;
    Tag<Material> ITEMS_PANDA_FOOD;
    Tag<Material> ITEMS_PARROT_FOOD;
    Tag<Material> ITEMS_PARROT_POISONOUS_FOOD;
    Tag<Material> ITEMS_PICKAXES;
    Tag<Material> ITEMS_PIG_FOOD;
    Tag<Material> ITEMS_PIGLIN_FOOD;
    Tag<Material> ITEMS_PIGLIN_LOVED;
    Tag<Material> ITEMS_PIGLIN_PREFERRED_WEAPONS;
    Tag<Material> ITEMS_PIGLIN_REPELLENTS;
    Tag<Material> ITEMS_PIGLIN_SAFE_ARMOR;
    Tag<Material> ITEMS_PILLAGER_PREFERRED_WEAPONS;
    Tag<Material> ITEMS_PLANKS;
    Tag<Material> ITEMS_RABBIT_FOOD;
    Tag<Material> ITEMS_RAILS;
    Tag<Material> ITEMS_REDSTONE_ORES;
    Tag<Material> ITEMS_REPAIRS_CHAIN_ARMOR;
    Tag<Material> ITEMS_REPAIRS_COPPER_ARMOR;
    Tag<Material> ITEMS_REPAIRS_DIAMOND_ARMOR;
    Tag<Material> ITEMS_REPAIRS_GOLD_ARMOR;
    Tag<Material> ITEMS_REPAIRS_IRON_ARMOR;
    Tag<Material> ITEMS_REPAIRS_LEATHER_ARMOR;
    Tag<Material> ITEMS_REPAIRS_NETHERITE_ARMOR;
    Tag<Material> ITEMS_REPAIRS_TURTLE_HELMET;
    Tag<Material> ITEMS_REPAIRS_WOLF_ARMOR;
    Tag<Material> ITEMS_SAND;
    Tag<Material> ITEMS_SAPLINGS;
    Tag<Material> ITEMS_SHEARABLE_FROM_COPPER_GOLEM;
    Tag<Material> ITEMS_SHEEP_FOOD;
    Tag<Material> ITEMS_SHOVELS;
    Tag<Material> ITEMS_SHULKER_BOXES;
    Tag<Material> ITEMS_SIGNS;
    Tag<Material> ITEMS_SKELETON_PREFERRED_WEAPONS;
    Tag<Material> ITEMS_SKULLS;
    Tag<Material> ITEMS_SLABS;
    Tag<Material> ITEMS_SMALL_FLOWERS;
    Tag<Material> ITEMS_SMELTS_TO_GLASS;
    Tag<Material> ITEMS_SNIFFER_FOOD;
    Tag<Material> ITEMS_SOUL_FIRE_BASE_BLOCKS;
    Tag<Material> ITEMS_SPEARS;
    Tag<Material> ITEMS_SPRUCE_LOGS;
    Tag<Material> ITEMS_STAIRS;
    Tag<Material> ITEMS_STONE_BRICKS;
    Tag<Material> ITEMS_STONE_BUTTONS;
    Tag<Material> ITEMS_STONE_CRAFTING_MATERIALS;
    Tag<Material> ITEMS_STONE_TOOL_MATERIALS;
    Tag<Material> ITEMS_STRIDER_FOOD;
    Tag<Material> ITEMS_STRIDER_TEMPT_ITEMS;
    Tag<Material> ITEMS_SWORDS;
    Tag<Material> ITEMS_TERRACOTTA;
    Tag<Material> ITEMS_TRAPDOORS;
    Tag<Material> ITEMS_TRIM_MATERIALS;
    Tag<Material> ITEMS_TRIMMABLE_ARMOR;
    Tag<Material> ITEMS_TURTLE_FOOD;
    Tag<Material> ITEMS_VILLAGER_PICKS_UP;
    Tag<Material> ITEMS_VILLAGER_PLANTABLE_SEEDS;
    Tag<Material> ITEMS_WALLS;
    Tag<Material> ITEMS_WARPED_STEMS;
    Tag<Material> ITEMS_WART_BLOCKS;
    Tag<Material> ITEMS_WITHER_SKELETON_DISLIKED_WEAPONS;
    Tag<Material> ITEMS_WOLF_FOOD;
    Tag<Material> ITEMS_WOODEN_BUTTONS;
    Tag<Material> ITEMS_WOODEN_DOORS;
    Tag<Material> ITEMS_WOODEN_FENCES;
    Tag<Material> ITEMS_WOODEN_PRESSURE_PLATES;
    Tag<Material> ITEMS_WOODEN_SHELVES;
    Tag<Material> ITEMS_WOODEN_SLABS;
    Tag<Material> ITEMS_WOODEN_STAIRS;
    Tag<Material> ITEMS_WOODEN_TOOL_MATERIALS;
    Tag<Material> ITEMS_WOODEN_TRAPDOORS;
    Tag<Material> ITEMS_WOOL;
    Tag<Material> ITEMS_WOOL_CARPETS;
    Tag<Material> ITEMS_ZOMBIE_HORSE_FOOD;
    String REGISTRY_FLUIDS = "fluids";
    Tag<Fluid> FLUIDS_LAVA;
    Tag<Fluid> FLUIDS_WATER;
    String REGISTRY_ENTITY_TYPES = "entity_types";
    Tag<EntityType> ENTITY_TYPES_ACCEPTS_IRON_GOLEM_GIFT;
    Tag<EntityType> ENTITY_TYPES_AQUATIC;
    Tag<EntityType> ENTITY_TYPES_ARROWS;
    Tag<EntityType> ENTITY_TYPES_ARTHROPOD;
    Tag<EntityType> ENTITY_TYPES_AXOLOTL_ALWAYS_HOSTILES;
    Tag<EntityType> ENTITY_TYPES_AXOLOTL_HUNT_TARGETS;
    Tag<EntityType> ENTITY_TYPES_BEEHIVE_INHABITORS;
    Tag<EntityType> ENTITY_TYPES_BOAT;
    Tag<EntityType> ENTITY_TYPES_BURN_IN_DAYLIGHT;
    Tag<EntityType> ENTITY_TYPES_CAN_BREATHE_UNDER_WATER;
    Tag<EntityType> ENTITY_TYPES_CAN_EQUIP_HARNESS;
    Tag<EntityType> ENTITY_TYPES_CAN_EQUIP_SADDLE;
    Tag<EntityType> ENTITY_TYPES_CAN_FLOAT_WHILE_RIDDEN;
    Tag<EntityType> ENTITY_TYPES_CAN_TURN_IN_BOATS;
    Tag<EntityType> ENTITY_TYPES_CAN_WEAR_HORSE_ARMOR;
    Tag<EntityType> ENTITY_TYPES_CAN_WEAR_NAUTILUS_ARMOR;
    Tag<EntityType> ENTITY_TYPES_CANDIDATE_FOR_IRON_GOLEM_GIFT;
    Tag<EntityType> ENTITY_TYPES_CANNOT_BE_PUSHED_ONTO_BOATS;
    Tag<EntityType> ENTITY_TYPES_DEFLECTS_PROJECTILES;
    Tag<EntityType> ENTITY_TYPES_DISMOUNTS_UNDERWATER;
    Tag<EntityType> ENTITY_TYPES_FALL_DAMAGE_IMMUNE;
    Tag<EntityType> ENTITY_TYPES_FOLLOWABLE_FRIENDLY_MOBS;
    Tag<EntityType> ENTITY_TYPES_FREEZE_HURTS_EXTRA_TYPES;
    Tag<EntityType> ENTITY_TYPES_FREEZE_IMMUNE_ENTITY_TYPES;
    Tag<EntityType> ENTITY_TYPES_FROG_FOOD;
    Tag<EntityType> ENTITY_TYPES_IGNORES_POISON_AND_REGEN;
    Tag<EntityType> ENTITY_TYPES_ILLAGER;
    Tag<EntityType> ENTITY_TYPES_ILLAGER_FRIENDS;
    Tag<EntityType> ENTITY_TYPES_IMMUNE_TO_INFESTED;
    Tag<EntityType> ENTITY_TYPES_IMMUNE_TO_OOZING;
    Tag<EntityType> ENTITY_TYPES_IMPACT_PROJECTILES;
    Tag<EntityType> ENTITY_TYPES_INVERTED_HEALING_AND_HARM;
    Tag<EntityType> ENTITY_TYPES_NAUTILUS_HOSTILES;
    Tag<EntityType> ENTITY_TYPES_NO_ANGER_FROM_WIND_CHARGE;
    Tag<EntityType> ENTITY_TYPES_NON_CONTROLLING_RIDER;
    Tag<EntityType> ENTITY_TYPES_NOT_SCARY_FOR_PUFFERFISH;
    Tag<EntityType> ENTITY_TYPES_POWDER_SNOW_WALKABLE_MOBS;
    Tag<EntityType> ENTITY_TYPES_RAIDERS;
    Tag<EntityType> ENTITY_TYPES_REDIRECTABLE_PROJECTILE;
    Tag<EntityType> ENTITY_TYPES_SENSITIVE_TO_BANE_OF_ARTHROPODS;
    Tag<EntityType> ENTITY_TYPES_SENSITIVE_TO_IMPALING;
    Tag<EntityType> ENTITY_TYPES_SENSITIVE_TO_SMITE;
    Tag<EntityType> ENTITY_TYPES_SKELETONS;
    Tag<EntityType> ENTITY_TYPES_UNDEAD;
    Tag<EntityType> ENTITY_TYPES_WITHER_FRIENDS;
    Tag<EntityType> ENTITY_TYPES_ZOMBIES;
    String REGISTRY_GAME_EVENTS = "game_events";
    Tag<GameEvent> GAME_EVENT_ALLAY_CAN_LISTEN;
    Tag<GameEvent> GAME_EVENT_IGNORE_VIBRATIONS_SNEAKING;
    Tag<GameEvent> GAME_EVENT_SHRIEKER_CAN_LISTEN;
    Tag<GameEvent> GAME_EVENT_VIBRATIONS;
    Tag<GameEvent> GAME_EVENT_WARDEN_CAN_LISTEN;
    @Deprecated(since = "1.19")
    Tag<Material> CARPETS;
    @Deprecated(since = "1.21.5", forRemoval = true)
    Tag<Material> DEAD_BUSH_MAY_PLACE_ON;
    @Deprecated(since = "1.21.6", forRemoval = true)
    Tag<Material> PLAYS_AMBIENT_DESERT_BLOCK_SOUNDS;
    @Deprecated(since = "1.21.4", forRemoval = true)
    Tag<Material> DRIPSTONE_REPLACEABLE;
    @Deprecated(since = "1.20.5")
    Tag<Material> PIGLIN_FOOD;
    @Deprecated(since = "1.20.5")
    Tag<Material> FOX_FOOD;
    @Deprecated(since = "1.16.2", forRemoval = true)
    Tag<Material> ITEMS_FURNACE_MATERIALS;
    @Deprecated(since = "1.21.4", forRemoval = true)
    Tag<Material> ITEMS_NOTE_BLOCK_TOP_INSTRUMENTS;
    @Deprecated(since = "1.20.6", forRemoval = true)
    Tag<Material> ITEMS_TOOLS;
    @Deprecated(since = "1.20.5")
    Tag<Material> AXOLOTL_TEMPT_ITEMS;
    @Deprecated(since = "1.20.5")
    Tag<EntityType> ENTITY_TYPES_DEFLECTS_ARROWS;

    boolean isTagged(@NotNull T var1);

    @NotNull
    Set<T> getValues();

    static {
        // $VF: Couldn't be decompiled
        // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
        // java.lang.OutOfMemoryError: Java heap space
        //   at java.base/jdk.internal.misc.Unsafe.allocateUninitializedArray(Unsafe.java:1380)
        //   at java.base/java.lang.StringConcatHelper.newArray(StringConcatHelper.java:511)
        //   at java.base/java.lang.invoke.DirectMethodHandle$Holder.invokeStatic(DirectMethodHandle$Holder)
        //   at java.base/java.lang.invoke.LambdaForm$MH/0x0000000100130400.invoke(LambdaForm$MH)
        //   at java.base/java.lang.invoke.Invokers$Holder.linkToTargetMethod(Invokers$Holder)
        //   at org.jetbrains.java.decompiler.modules.decompiler.exps.Exprent.getAllExprents(Exprent.java:132)
        //   at org.jetbrains.java.decompiler.modules.decompiler.exps.Exprent.getAllExprents(Exprent.java:136)
        //   at org.jetbrains.java.decompiler.modules.decompiler.exps.Exprent.getAllExprents(Exprent.java:136)
        //   at org.jetbrains.java.decompiler.modules.decompiler.exps.Exprent.getAllExprents(Exprent.java:136)
        //   at org.jetbrains.java.decompiler.modules.decompiler.exps.Exprent.getAllExprents(Exprent.java:119)
        //   at org.jetbrains.java.decompiler.modules.decompiler.exps.Exprent.getAllExprents(Exprent.java:114)
        //   at org.jetbrains.java.decompiler.modules.decompiler.vars.VarTypeProcessor.checkTypeExprent(VarTypeProcessor.java:120)
        //   at org.jetbrains.java.decompiler.modules.decompiler.vars.VarTypeProcessor.lambda$processVarTypes$2(VarTypeProcessor.java:114)
        //   at org.jetbrains.java.decompiler.modules.decompiler.vars.VarTypeProcessor$$Lambda/0x0000000100134448.processExprent(Unknown Source)
        //   at org.jetbrains.java.decompiler.modules.decompiler.flow.DirectGraph.iterateExprents(DirectGraph.java:107)
        //   at org.jetbrains.java.decompiler.modules.decompiler.vars.VarTypeProcessor.processVarTypes(VarTypeProcessor.java:114)
        //   at org.jetbrains.java.decompiler.modules.decompiler.vars.VarTypeProcessor.calculateVarTypes(VarTypeProcessor.java:44)
        //   at org.jetbrains.java.decompiler.modules.decompiler.vars.VarVersionsProcessor.setVarVersions(VarVersionsProcessor.java:68)
        //   at org.jetbrains.java.decompiler.modules.decompiler.vars.VarProcessor.setVarVersions(VarProcessor.java:47)
        //   at org.jetbrains.java.decompiler.main.rels.MethodProcessor.codeToJava(MethodProcessor.java:234)
        //
        // Bytecode:
        // 0000: ldc "blocks"
        // 0002: ldc "acacia_logs"
        // 0004: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0007: ldc org/bukkit/Material
        // 0009: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 000c: putstatic org/bukkit/Tag.ACACIA_LOGS Lorg/bukkit/Tag;
        // 000f: ldc "blocks"
        // 0011: ldc "air"
        // 0013: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0016: ldc org/bukkit/Material
        // 0018: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 001b: putstatic org/bukkit/Tag.AIR Lorg/bukkit/Tag;
        // 001e: ldc "blocks"
        // 0020: ldc "all_hanging_signs"
        // 0022: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0025: ldc org/bukkit/Material
        // 0027: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 002a: putstatic org/bukkit/Tag.ALL_HANGING_SIGNS Lorg/bukkit/Tag;
        // 002d: ldc "blocks"
        // 002f: ldc "all_signs"
        // 0031: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0034: ldc org/bukkit/Material
        // 0036: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0039: putstatic org/bukkit/Tag.ALL_SIGNS Lorg/bukkit/Tag;
        // 003c: ldc "blocks"
        // 003e: ldc "ancient_city_replaceable"
        // 0040: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0043: ldc org/bukkit/Material
        // 0045: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0048: putstatic org/bukkit/Tag.ANCIENT_CITY_REPLACEABLE Lorg/bukkit/Tag;
        // 004b: ldc "blocks"
        // 004d: ldc "animals_spawnable_on"
        // 004f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0052: ldc org/bukkit/Material
        // 0054: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0057: putstatic org/bukkit/Tag.ANIMALS_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 005a: ldc "blocks"
        // 005c: ldc "anvil"
        // 005e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0061: ldc org/bukkit/Material
        // 0063: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0066: putstatic org/bukkit/Tag.ANVIL Lorg/bukkit/Tag;
        // 0069: ldc "blocks"
        // 006b: ldc "armadillo_spawnable_on"
        // 006d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0070: ldc org/bukkit/Material
        // 0072: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0075: putstatic org/bukkit/Tag.ARMADILLO_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 0078: ldc "blocks"
        // 007a: ldc "axolotls_spawnable_on"
        // 007c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 007f: ldc org/bukkit/Material
        // 0081: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0084: putstatic org/bukkit/Tag.AXOLOTLS_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 0087: ldc "blocks"
        // 0089: ldc "azalea_grows_on"
        // 008b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 008e: ldc org/bukkit/Material
        // 0090: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0093: putstatic org/bukkit/Tag.AZALEA_GROWS_ON Lorg/bukkit/Tag;
        // 0096: ldc "blocks"
        // 0098: ldc "azalea_root_replaceable"
        // 009a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 009d: ldc org/bukkit/Material
        // 009f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 00a2: putstatic org/bukkit/Tag.AZALEA_ROOT_REPLACEABLE Lorg/bukkit/Tag;
        // 00a5: ldc "blocks"
        // 00a7: ldc "badlands_terracotta"
        // 00a9: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 00ac: ldc org/bukkit/Material
        // 00ae: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 00b1: putstatic org/bukkit/Tag.BADLANDS_TERRACOTTA Lorg/bukkit/Tag;
        // 00b4: ldc "blocks"
        // 00b6: ldc "bamboo_blocks"
        // 00b8: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 00bb: ldc org/bukkit/Material
        // 00bd: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 00c0: putstatic org/bukkit/Tag.BAMBOO_BLOCKS Lorg/bukkit/Tag;
        // 00c3: ldc "blocks"
        // 00c5: ldc "bamboo_plantable_on"
        // 00c7: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 00ca: ldc org/bukkit/Material
        // 00cc: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 00cf: putstatic org/bukkit/Tag.BAMBOO_PLANTABLE_ON Lorg/bukkit/Tag;
        // 00d2: ldc "blocks"
        // 00d4: ldc "banners"
        // 00d6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 00d9: ldc org/bukkit/Material
        // 00db: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 00de: putstatic org/bukkit/Tag.BANNERS Lorg/bukkit/Tag;
        // 00e1: ldc "blocks"
        // 00e3: ldc "bars"
        // 00e5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 00e8: ldc org/bukkit/Material
        // 00ea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 00ed: putstatic org/bukkit/Tag.BARS Lorg/bukkit/Tag;
        // 00f0: ldc "blocks"
        // 00f2: ldc "base_stone_nether"
        // 00f4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 00f7: ldc org/bukkit/Material
        // 00f9: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 00fc: putstatic org/bukkit/Tag.BASE_STONE_NETHER Lorg/bukkit/Tag;
        // 00ff: ldc "blocks"
        // 0101: ldc "base_stone_overworld"
        // 0103: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0106: ldc org/bukkit/Material
        // 0108: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 010b: putstatic org/bukkit/Tag.BASE_STONE_OVERWORLD Lorg/bukkit/Tag;
        // 010e: ldc "blocks"
        // 0110: ldc "bats_spawnable_on"
        // 0112: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0115: ldc org/bukkit/Material
        // 0117: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 011a: putstatic org/bukkit/Tag.BATS_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 011d: ldc "blocks"
        // 011f: ldc "beacon_base_blocks"
        // 0121: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0124: ldc org/bukkit/Material
        // 0126: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0129: putstatic org/bukkit/Tag.BEACON_BASE_BLOCKS Lorg/bukkit/Tag;
        // 012c: ldc "blocks"
        // 012e: ldc "beds"
        // 0130: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0133: ldc org/bukkit/Material
        // 0135: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0138: putstatic org/bukkit/Tag.BEDS Lorg/bukkit/Tag;
        // 013b: ldc "blocks"
        // 013d: ldc "bee_attractive"
        // 013f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0142: ldc org/bukkit/Material
        // 0144: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0147: putstatic org/bukkit/Tag.BEE_ATTRACTIVE Lorg/bukkit/Tag;
        // 014a: ldc "blocks"
        // 014c: ldc "bee_growables"
        // 014e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0151: ldc org/bukkit/Material
        // 0153: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0156: putstatic org/bukkit/Tag.BEE_GROWABLES Lorg/bukkit/Tag;
        // 0159: ldc "blocks"
        // 015b: ldc "beehives"
        // 015d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0160: ldc org/bukkit/Material
        // 0162: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0165: putstatic org/bukkit/Tag.BEEHIVES Lorg/bukkit/Tag;
        // 0168: ldc "blocks"
        // 016a: ldc "big_dripleaf_placeable"
        // 016c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 016f: ldc org/bukkit/Material
        // 0171: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0174: putstatic org/bukkit/Tag.BIG_DRIPLEAF_PLACEABLE Lorg/bukkit/Tag;
        // 0177: ldc "blocks"
        // 0179: ldc "birch_logs"
        // 017b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 017e: ldc org/bukkit/Material
        // 0180: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0183: putstatic org/bukkit/Tag.BIRCH_LOGS Lorg/bukkit/Tag;
        // 0186: ldc "blocks"
        // 0188: ldc "blocks_wind_charge_explosions"
        // 018a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 018d: ldc org/bukkit/Material
        // 018f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0192: putstatic org/bukkit/Tag.BLOCKS_WIND_CHARGE_EXPLOSIONS Lorg/bukkit/Tag;
        // 0195: ldc "blocks"
        // 0197: ldc "buttons"
        // 0199: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 019c: ldc org/bukkit/Material
        // 019e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 01a1: putstatic org/bukkit/Tag.BUTTONS Lorg/bukkit/Tag;
        // 01a4: ldc "blocks"
        // 01a6: ldc "camel_sand_step_sound_blocks"
        // 01a8: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 01ab: ldc org/bukkit/Material
        // 01ad: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 01b0: putstatic org/bukkit/Tag.CAMEL_SAND_STEP_SOUND_BLOCKS Lorg/bukkit/Tag;
        // 01b3: ldc "blocks"
        // 01b5: ldc "camels_spawnable_on"
        // 01b7: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 01ba: ldc org/bukkit/Material
        // 01bc: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 01bf: putstatic org/bukkit/Tag.CAMELS_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 01c2: ldc "blocks"
        // 01c4: ldc "campfires"
        // 01c6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 01c9: ldc org/bukkit/Material
        // 01cb: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 01ce: putstatic org/bukkit/Tag.CAMPFIRES Lorg/bukkit/Tag;
        // 01d1: ldc "blocks"
        // 01d3: ldc "can_glide_through"
        // 01d5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 01d8: ldc org/bukkit/Material
        // 01da: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 01dd: putstatic org/bukkit/Tag.CAN_GLIDE_THROUGH Lorg/bukkit/Tag;
        // 01e0: ldc "blocks"
        // 01e2: ldc "candle_cakes"
        // 01e4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 01e7: ldc org/bukkit/Material
        // 01e9: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 01ec: putstatic org/bukkit/Tag.CANDLE_CAKES Lorg/bukkit/Tag;
        // 01ef: ldc "blocks"
        // 01f1: ldc "candles"
        // 01f3: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 01f6: ldc org/bukkit/Material
        // 01f8: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 01fb: putstatic org/bukkit/Tag.CANDLES Lorg/bukkit/Tag;
        // 01fe: ldc "blocks"
        // 0200: ldc "cauldrons"
        // 0202: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0205: ldc org/bukkit/Material
        // 0207: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 020a: putstatic org/bukkit/Tag.CAULDRONS Lorg/bukkit/Tag;
        // 020d: ldc "blocks"
        // 020f: ldc "cave_vines"
        // 0211: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0214: ldc org/bukkit/Material
        // 0216: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0219: putstatic org/bukkit/Tag.CAVE_VINES Lorg/bukkit/Tag;
        // 021c: ldc "blocks"
        // 021e: ldc "ceiling_hanging_signs"
        // 0220: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0223: ldc org/bukkit/Material
        // 0225: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0228: putstatic org/bukkit/Tag.CEILING_HANGING_SIGNS Lorg/bukkit/Tag;
        // 022b: ldc "blocks"
        // 022d: ldc "chains"
        // 022f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0232: ldc org/bukkit/Material
        // 0234: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0237: putstatic org/bukkit/Tag.CHAINS Lorg/bukkit/Tag;
        // 023a: ldc "blocks"
        // 023c: ldc "cherry_logs"
        // 023e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0241: ldc org/bukkit/Material
        // 0243: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0246: putstatic org/bukkit/Tag.CHERRY_LOGS Lorg/bukkit/Tag;
        // 0249: ldc "blocks"
        // 024b: ldc "climbable"
        // 024d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0250: ldc org/bukkit/Material
        // 0252: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0255: putstatic org/bukkit/Tag.CLIMBABLE Lorg/bukkit/Tag;
        // 0258: ldc "blocks"
        // 025a: ldc "coal_ores"
        // 025c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 025f: ldc org/bukkit/Material
        // 0261: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0264: putstatic org/bukkit/Tag.COAL_ORES Lorg/bukkit/Tag;
        // 0267: ldc "blocks"
        // 0269: ldc "combination_step_sound_blocks"
        // 026b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 026e: ldc org/bukkit/Material
        // 0270: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0273: putstatic org/bukkit/Tag.COMBINATION_STEP_SOUND_BLOCKS Lorg/bukkit/Tag;
        // 0276: ldc "blocks"
        // 0278: ldc "completes_find_tree_tutorial"
        // 027a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 027d: ldc org/bukkit/Material
        // 027f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0282: putstatic org/bukkit/Tag.COMPLETES_FIND_TREE_TUTORIAL Lorg/bukkit/Tag;
        // 0285: ldc "blocks"
        // 0287: ldc "concrete_powder"
        // 0289: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 028c: ldc org/bukkit/Material
        // 028e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0291: putstatic org/bukkit/Tag.CONCRETE_POWDER Lorg/bukkit/Tag;
        // 0294: ldc "blocks"
        // 0296: ldc "convertable_to_mud"
        // 0298: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 029b: ldc org/bukkit/Material
        // 029d: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 02a0: putstatic org/bukkit/Tag.CONVERTABLE_TO_MUD Lorg/bukkit/Tag;
        // 02a3: ldc "blocks"
        // 02a5: ldc "copper"
        // 02a7: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 02aa: ldc org/bukkit/Material
        // 02ac: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 02af: putstatic org/bukkit/Tag.COPPER Lorg/bukkit/Tag;
        // 02b2: ldc "blocks"
        // 02b4: ldc "copper_chests"
        // 02b6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 02b9: ldc org/bukkit/Material
        // 02bb: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 02be: putstatic org/bukkit/Tag.COPPER_CHESTS Lorg/bukkit/Tag;
        // 02c1: ldc "blocks"
        // 02c3: ldc "copper_golem_statues"
        // 02c5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 02c8: ldc org/bukkit/Material
        // 02ca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 02cd: putstatic org/bukkit/Tag.COPPER_GOLEM_STATUES Lorg/bukkit/Tag;
        // 02d0: ldc "blocks"
        // 02d2: ldc_w "copper_ores"
        // 02d5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 02d8: ldc org/bukkit/Material
        // 02da: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 02dd: putstatic org/bukkit/Tag.COPPER_ORES Lorg/bukkit/Tag;
        // 02e0: ldc "blocks"
        // 02e2: ldc_w "coral_blocks"
        // 02e5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 02e8: ldc org/bukkit/Material
        // 02ea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 02ed: putstatic org/bukkit/Tag.CORAL_BLOCKS Lorg/bukkit/Tag;
        // 02f0: ldc "blocks"
        // 02f2: ldc_w "coral_plants"
        // 02f5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 02f8: ldc org/bukkit/Material
        // 02fa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 02fd: putstatic org/bukkit/Tag.CORAL_PLANTS Lorg/bukkit/Tag;
        // 0300: ldc "blocks"
        // 0302: ldc_w "corals"
        // 0305: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0308: ldc org/bukkit/Material
        // 030a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 030d: putstatic org/bukkit/Tag.CORALS Lorg/bukkit/Tag;
        // 0310: ldc "blocks"
        // 0312: ldc_w "crimson_stems"
        // 0315: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0318: ldc org/bukkit/Material
        // 031a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 031d: putstatic org/bukkit/Tag.CRIMSON_STEMS Lorg/bukkit/Tag;
        // 0320: ldc "blocks"
        // 0322: ldc_w "crops"
        // 0325: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0328: ldc org/bukkit/Material
        // 032a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 032d: putstatic org/bukkit/Tag.CROPS Lorg/bukkit/Tag;
        // 0330: ldc "blocks"
        // 0332: ldc_w "crystal_sound_blocks"
        // 0335: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0338: ldc org/bukkit/Material
        // 033a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 033d: putstatic org/bukkit/Tag.CRYSTAL_SOUND_BLOCKS Lorg/bukkit/Tag;
        // 0340: ldc "blocks"
        // 0342: ldc_w "dampens_vibrations"
        // 0345: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0348: ldc org/bukkit/Material
        // 034a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 034d: putstatic org/bukkit/Tag.DAMPENS_VIBRATIONS Lorg/bukkit/Tag;
        // 0350: ldc "blocks"
        // 0352: ldc_w "dark_oak_logs"
        // 0355: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0358: ldc org/bukkit/Material
        // 035a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 035d: putstatic org/bukkit/Tag.DARK_OAK_LOGS Lorg/bukkit/Tag;
        // 0360: ldc "blocks"
        // 0362: ldc_w "deepslate_ore_replaceables"
        // 0365: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0368: ldc org/bukkit/Material
        // 036a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 036d: putstatic org/bukkit/Tag.DEEPSLATE_ORE_REPLACEABLES Lorg/bukkit/Tag;
        // 0370: ldc "blocks"
        // 0372: ldc_w "diamond_ores"
        // 0375: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0378: ldc org/bukkit/Material
        // 037a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 037d: putstatic org/bukkit/Tag.DIAMOND_ORES Lorg/bukkit/Tag;
        // 0380: ldc "blocks"
        // 0382: ldc_w "dirt"
        // 0385: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0388: ldc org/bukkit/Material
        // 038a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 038d: putstatic org/bukkit/Tag.DIRT Lorg/bukkit/Tag;
        // 0390: ldc "blocks"
        // 0392: ldc_w "does_not_block_hoppers"
        // 0395: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0398: ldc org/bukkit/Material
        // 039a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 039d: putstatic org/bukkit/Tag.DOES_NOT_BLOCK_HOPPERS Lorg/bukkit/Tag;
        // 03a0: ldc "blocks"
        // 03a2: ldc_w "doors"
        // 03a5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 03a8: ldc org/bukkit/Material
        // 03aa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 03ad: putstatic org/bukkit/Tag.DOORS Lorg/bukkit/Tag;
        // 03b0: ldc "blocks"
        // 03b2: ldc_w "dragon_immune"
        // 03b5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 03b8: ldc org/bukkit/Material
        // 03ba: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 03bd: putstatic org/bukkit/Tag.DRAGON_IMMUNE Lorg/bukkit/Tag;
        // 03c0: ldc "blocks"
        // 03c2: ldc_w "dragon_transparent"
        // 03c5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 03c8: ldc org/bukkit/Material
        // 03ca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 03cd: putstatic org/bukkit/Tag.DRAGON_TRANSPARENT Lorg/bukkit/Tag;
        // 03d0: ldc "blocks"
        // 03d2: ldc_w "dripstone_replaceable_blocks"
        // 03d5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 03d8: ldc org/bukkit/Material
        // 03da: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 03dd: putstatic org/bukkit/Tag.DRIPSTONE_REPLACEABLE_BLOCKS Lorg/bukkit/Tag;
        // 03e0: ldc "blocks"
        // 03e2: ldc_w "dry_vegetation_may_place_on"
        // 03e5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 03e8: ldc org/bukkit/Material
        // 03ea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 03ed: putstatic org/bukkit/Tag.DRY_VEGETATION_MAY_PLACE_ON Lorg/bukkit/Tag;
        // 03f0: ldc "blocks"
        // 03f2: ldc_w "edible_for_sheep"
        // 03f5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 03f8: ldc org/bukkit/Material
        // 03fa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 03fd: putstatic org/bukkit/Tag.EDIBLE_FOR_SHEEP Lorg/bukkit/Tag;
        // 0400: ldc "blocks"
        // 0402: ldc_w "emerald_ores"
        // 0405: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0408: ldc org/bukkit/Material
        // 040a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 040d: putstatic org/bukkit/Tag.EMERALD_ORES Lorg/bukkit/Tag;
        // 0410: ldc "blocks"
        // 0412: ldc_w "enchantment_power_provider"
        // 0415: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0418: ldc org/bukkit/Material
        // 041a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 041d: putstatic org/bukkit/Tag.ENCHANTMENT_POWER_PROVIDER Lorg/bukkit/Tag;
        // 0420: ldc "blocks"
        // 0422: ldc_w "enchantment_power_transmitter"
        // 0425: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0428: ldc org/bukkit/Material
        // 042a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 042d: putstatic org/bukkit/Tag.ENCHANTMENT_POWER_TRANSMITTER Lorg/bukkit/Tag;
        // 0430: ldc "blocks"
        // 0432: ldc_w "enderman_holdable"
        // 0435: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0438: ldc org/bukkit/Material
        // 043a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 043d: putstatic org/bukkit/Tag.ENDERMAN_HOLDABLE Lorg/bukkit/Tag;
        // 0440: ldc "blocks"
        // 0442: ldc_w "fall_damage_resetting"
        // 0445: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0448: ldc org/bukkit/Material
        // 044a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 044d: putstatic org/bukkit/Tag.FALL_DAMAGE_RESETTING Lorg/bukkit/Tag;
        // 0450: ldc "blocks"
        // 0452: ldc_w "features_cannot_replace"
        // 0455: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0458: ldc org/bukkit/Material
        // 045a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 045d: putstatic org/bukkit/Tag.FEATURES_CANNOT_REPLACE Lorg/bukkit/Tag;
        // 0460: ldc "blocks"
        // 0462: ldc_w "fence_gates"
        // 0465: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0468: ldc org/bukkit/Material
        // 046a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 046d: putstatic org/bukkit/Tag.FENCE_GATES Lorg/bukkit/Tag;
        // 0470: ldc "blocks"
        // 0472: ldc_w "fences"
        // 0475: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0478: ldc org/bukkit/Material
        // 047a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 047d: putstatic org/bukkit/Tag.FENCES Lorg/bukkit/Tag;
        // 0480: ldc "blocks"
        // 0482: ldc_w "fire"
        // 0485: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0488: ldc org/bukkit/Material
        // 048a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 048d: putstatic org/bukkit/Tag.FIRE Lorg/bukkit/Tag;
        // 0490: ldc "blocks"
        // 0492: ldc_w "flower_pots"
        // 0495: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0498: ldc org/bukkit/Material
        // 049a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 049d: putstatic org/bukkit/Tag.FLOWER_POTS Lorg/bukkit/Tag;
        // 04a0: ldc "blocks"
        // 04a2: ldc_w "flowers"
        // 04a5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 04a8: ldc org/bukkit/Material
        // 04aa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 04ad: putstatic org/bukkit/Tag.FLOWERS Lorg/bukkit/Tag;
        // 04b0: ldc "blocks"
        // 04b2: ldc_w "foxes_spawnable_on"
        // 04b5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 04b8: ldc org/bukkit/Material
        // 04ba: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 04bd: putstatic org/bukkit/Tag.FOXES_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 04c0: ldc "blocks"
        // 04c2: ldc_w "frog_prefer_jump_to"
        // 04c5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 04c8: ldc org/bukkit/Material
        // 04ca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 04cd: putstatic org/bukkit/Tag.FROG_PREFER_JUMP_TO Lorg/bukkit/Tag;
        // 04d0: ldc "blocks"
        // 04d2: ldc_w "frogs_spawnable_on"
        // 04d5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 04d8: ldc org/bukkit/Material
        // 04da: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 04dd: putstatic org/bukkit/Tag.FROGS_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 04e0: ldc "blocks"
        // 04e2: ldc_w "geode_invalid_blocks"
        // 04e5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 04e8: ldc org/bukkit/Material
        // 04ea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 04ed: putstatic org/bukkit/Tag.GEODE_INVALID_BLOCKS Lorg/bukkit/Tag;
        // 04f0: ldc "blocks"
        // 04f2: ldc_w "goats_spawnable_on"
        // 04f5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 04f8: ldc org/bukkit/Material
        // 04fa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 04fd: putstatic org/bukkit/Tag.GOATS_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 0500: ldc "blocks"
        // 0502: ldc_w "gold_ores"
        // 0505: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0508: ldc org/bukkit/Material
        // 050a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 050d: putstatic org/bukkit/Tag.GOLD_ORES Lorg/bukkit/Tag;
        // 0510: ldc "blocks"
        // 0512: ldc_w "guarded_by_piglins"
        // 0515: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0518: ldc org/bukkit/Material
        // 051a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 051d: putstatic org/bukkit/Tag.GUARDED_BY_PIGLINS Lorg/bukkit/Tag;
        // 0520: ldc "blocks"
        // 0522: ldc_w "happy_ghast_avoids"
        // 0525: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0528: ldc org/bukkit/Material
        // 052a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 052d: putstatic org/bukkit/Tag.HAPPY_GHAST_AVOIDS Lorg/bukkit/Tag;
        // 0530: ldc "blocks"
        // 0532: ldc_w "hoglin_repellents"
        // 0535: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0538: ldc org/bukkit/Material
        // 053a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 053d: putstatic org/bukkit/Tag.HOGLIN_REPELLENTS Lorg/bukkit/Tag;
        // 0540: ldc "blocks"
        // 0542: ldc_w "ice"
        // 0545: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0548: ldc org/bukkit/Material
        // 054a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 054d: putstatic org/bukkit/Tag.ICE Lorg/bukkit/Tag;
        // 0550: ldc "blocks"
        // 0552: ldc_w "impermeable"
        // 0555: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0558: ldc org/bukkit/Material
        // 055a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 055d: putstatic org/bukkit/Tag.IMPERMEABLE Lorg/bukkit/Tag;
        // 0560: ldc "blocks"
        // 0562: ldc_w "incorrect_for_copper_tool"
        // 0565: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0568: ldc org/bukkit/Material
        // 056a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 056d: putstatic org/bukkit/Tag.INCORRECT_FOR_COPPER_TOOL Lorg/bukkit/Tag;
        // 0570: ldc "blocks"
        // 0572: ldc_w "incorrect_for_diamond_tool"
        // 0575: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0578: ldc org/bukkit/Material
        // 057a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 057d: putstatic org/bukkit/Tag.INCORRECT_FOR_DIAMOND_TOOL Lorg/bukkit/Tag;
        // 0580: ldc "blocks"
        // 0582: ldc_w "incorrect_for_gold_tool"
        // 0585: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0588: ldc org/bukkit/Material
        // 058a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 058d: putstatic org/bukkit/Tag.INCORRECT_FOR_GOLD_TOOL Lorg/bukkit/Tag;
        // 0590: ldc "blocks"
        // 0592: ldc_w "incorrect_for_iron_tool"
        // 0595: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0598: ldc org/bukkit/Material
        // 059a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 059d: putstatic org/bukkit/Tag.INCORRECT_FOR_IRON_TOOL Lorg/bukkit/Tag;
        // 05a0: ldc "blocks"
        // 05a2: ldc_w "incorrect_for_netherite_tool"
        // 05a5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 05a8: ldc org/bukkit/Material
        // 05aa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 05ad: putstatic org/bukkit/Tag.INCORRECT_FOR_NETHERITE_TOOL Lorg/bukkit/Tag;
        // 05b0: ldc "blocks"
        // 05b2: ldc_w "incorrect_for_stone_tool"
        // 05b5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 05b8: ldc org/bukkit/Material
        // 05ba: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 05bd: putstatic org/bukkit/Tag.INCORRECT_FOR_STONE_TOOL Lorg/bukkit/Tag;
        // 05c0: ldc "blocks"
        // 05c2: ldc_w "incorrect_for_wooden_tool"
        // 05c5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 05c8: ldc org/bukkit/Material
        // 05ca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 05cd: putstatic org/bukkit/Tag.INCORRECT_FOR_WOODEN_TOOL Lorg/bukkit/Tag;
        // 05d0: ldc "blocks"
        // 05d2: ldc_w "infiniburn_end"
        // 05d5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 05d8: ldc org/bukkit/Material
        // 05da: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 05dd: putstatic org/bukkit/Tag.INFINIBURN_END Lorg/bukkit/Tag;
        // 05e0: ldc "blocks"
        // 05e2: ldc_w "infiniburn_nether"
        // 05e5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 05e8: ldc org/bukkit/Material
        // 05ea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 05ed: putstatic org/bukkit/Tag.INFINIBURN_NETHER Lorg/bukkit/Tag;
        // 05f0: ldc "blocks"
        // 05f2: ldc_w "infiniburn_overworld"
        // 05f5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 05f8: ldc org/bukkit/Material
        // 05fa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 05fd: putstatic org/bukkit/Tag.INFINIBURN_OVERWORLD Lorg/bukkit/Tag;
        // 0600: ldc "blocks"
        // 0602: ldc_w "inside_step_sound_blocks"
        // 0605: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0608: ldc org/bukkit/Material
        // 060a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 060d: putstatic org/bukkit/Tag.INSIDE_STEP_SOUND_BLOCKS Lorg/bukkit/Tag;
        // 0610: ldc "blocks"
        // 0612: ldc_w "invalid_spawn_inside"
        // 0615: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0618: ldc org/bukkit/Material
        // 061a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 061d: putstatic org/bukkit/Tag.INVALID_SPAWN_INSIDE Lorg/bukkit/Tag;
        // 0620: ldc "blocks"
        // 0622: ldc_w "iron_ores"
        // 0625: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0628: ldc org/bukkit/Material
        // 062a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 062d: putstatic org/bukkit/Tag.IRON_ORES Lorg/bukkit/Tag;
        // 0630: ldc "blocks"
        // 0632: ldc_w "jungle_logs"
        // 0635: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0638: ldc org/bukkit/Material
        // 063a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 063d: putstatic org/bukkit/Tag.JUNGLE_LOGS Lorg/bukkit/Tag;
        // 0640: ldc "blocks"
        // 0642: ldc_w "lanterns"
        // 0645: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0648: ldc org/bukkit/Material
        // 064a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 064d: putstatic org/bukkit/Tag.LANTERNS Lorg/bukkit/Tag;
        // 0650: ldc "blocks"
        // 0652: ldc_w "lapis_ores"
        // 0655: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0658: ldc org/bukkit/Material
        // 065a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 065d: putstatic org/bukkit/Tag.LAPIS_ORES Lorg/bukkit/Tag;
        // 0660: ldc "blocks"
        // 0662: ldc_w "lava_pool_stone_cannot_replace"
        // 0665: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0668: ldc org/bukkit/Material
        // 066a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 066d: putstatic org/bukkit/Tag.LAVA_POOL_STONE_CANNOT_REPLACE Lorg/bukkit/Tag;
        // 0670: ldc "blocks"
        // 0672: ldc_w "leaves"
        // 0675: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0678: ldc org/bukkit/Material
        // 067a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 067d: putstatic org/bukkit/Tag.LEAVES Lorg/bukkit/Tag;
        // 0680: ldc "blocks"
        // 0682: ldc_w "lightning_rods"
        // 0685: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0688: ldc org/bukkit/Material
        // 068a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 068d: putstatic org/bukkit/Tag.LIGHTNING_RODS Lorg/bukkit/Tag;
        // 0690: ldc "blocks"
        // 0692: ldc_w "logs"
        // 0695: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0698: ldc org/bukkit/Material
        // 069a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 069d: putstatic org/bukkit/Tag.LOGS Lorg/bukkit/Tag;
        // 06a0: ldc "blocks"
        // 06a2: ldc_w "logs_that_burn"
        // 06a5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 06a8: ldc org/bukkit/Material
        // 06aa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 06ad: putstatic org/bukkit/Tag.LOGS_THAT_BURN Lorg/bukkit/Tag;
        // 06b0: ldc "blocks"
        // 06b2: ldc_w "lush_ground_replaceable"
        // 06b5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 06b8: ldc org/bukkit/Material
        // 06ba: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 06bd: putstatic org/bukkit/Tag.LUSH_GROUND_REPLACEABLE Lorg/bukkit/Tag;
        // 06c0: ldc "blocks"
        // 06c2: ldc_w "maintains_farmland"
        // 06c5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 06c8: ldc org/bukkit/Material
        // 06ca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 06cd: putstatic org/bukkit/Tag.MAINTAINS_FARMLAND Lorg/bukkit/Tag;
        // 06d0: ldc "blocks"
        // 06d2: ldc_w "mangrove_logs"
        // 06d5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 06d8: ldc org/bukkit/Material
        // 06da: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 06dd: putstatic org/bukkit/Tag.MANGROVE_LOGS Lorg/bukkit/Tag;
        // 06e0: ldc "blocks"
        // 06e2: ldc_w "mangrove_logs_can_grow_through"
        // 06e5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 06e8: ldc org/bukkit/Material
        // 06ea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 06ed: putstatic org/bukkit/Tag.MANGROVE_LOGS_CAN_GROW_THROUGH Lorg/bukkit/Tag;
        // 06f0: ldc "blocks"
        // 06f2: ldc_w "mangrove_roots_can_grow_through"
        // 06f5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 06f8: ldc org/bukkit/Material
        // 06fa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 06fd: putstatic org/bukkit/Tag.MANGROVE_ROOTS_CAN_GROW_THROUGH Lorg/bukkit/Tag;
        // 0700: ldc "blocks"
        // 0702: ldc_w "mineable/axe"
        // 0705: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0708: ldc org/bukkit/Material
        // 070a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 070d: putstatic org/bukkit/Tag.MINEABLE_AXE Lorg/bukkit/Tag;
        // 0710: ldc "blocks"
        // 0712: ldc_w "mineable/hoe"
        // 0715: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0718: ldc org/bukkit/Material
        // 071a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 071d: putstatic org/bukkit/Tag.MINEABLE_HOE Lorg/bukkit/Tag;
        // 0720: ldc "blocks"
        // 0722: ldc_w "mineable/pickaxe"
        // 0725: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0728: ldc org/bukkit/Material
        // 072a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 072d: putstatic org/bukkit/Tag.MINEABLE_PICKAXE Lorg/bukkit/Tag;
        // 0730: ldc "blocks"
        // 0732: ldc_w "mineable/shovel"
        // 0735: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0738: ldc org/bukkit/Material
        // 073a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 073d: putstatic org/bukkit/Tag.MINEABLE_SHOVEL Lorg/bukkit/Tag;
        // 0740: ldc "blocks"
        // 0742: ldc_w "mob_interactable_doors"
        // 0745: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0748: ldc org/bukkit/Material
        // 074a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 074d: putstatic org/bukkit/Tag.MOB_INTERACTABLE_DOORS Lorg/bukkit/Tag;
        // 0750: ldc "blocks"
        // 0752: ldc_w "mooshrooms_spawnable_on"
        // 0755: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0758: ldc org/bukkit/Material
        // 075a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 075d: putstatic org/bukkit/Tag.MOOSHROOMS_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 0760: ldc "blocks"
        // 0762: ldc_w "moss_replaceable"
        // 0765: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0768: ldc org/bukkit/Material
        // 076a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 076d: putstatic org/bukkit/Tag.MOSS_REPLACEABLE Lorg/bukkit/Tag;
        // 0770: ldc "blocks"
        // 0772: ldc_w "mushroom_grow_block"
        // 0775: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0778: ldc org/bukkit/Material
        // 077a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 077d: putstatic org/bukkit/Tag.MUSHROOM_GROW_BLOCK Lorg/bukkit/Tag;
        // 0780: ldc "blocks"
        // 0782: ldc_w "needs_diamond_tool"
        // 0785: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0788: ldc org/bukkit/Material
        // 078a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 078d: putstatic org/bukkit/Tag.NEEDS_DIAMOND_TOOL Lorg/bukkit/Tag;
        // 0790: ldc "blocks"
        // 0792: ldc_w "needs_iron_tool"
        // 0795: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0798: ldc org/bukkit/Material
        // 079a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 079d: putstatic org/bukkit/Tag.NEEDS_IRON_TOOL Lorg/bukkit/Tag;
        // 07a0: ldc "blocks"
        // 07a2: ldc_w "needs_stone_tool"
        // 07a5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 07a8: ldc org/bukkit/Material
        // 07aa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 07ad: putstatic org/bukkit/Tag.NEEDS_STONE_TOOL Lorg/bukkit/Tag;
        // 07b0: ldc "blocks"
        // 07b2: ldc_w "nether_carver_replaceables"
        // 07b5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 07b8: ldc org/bukkit/Material
        // 07ba: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 07bd: putstatic org/bukkit/Tag.NETHER_CARVER_REPLACEABLES Lorg/bukkit/Tag;
        // 07c0: ldc "blocks"
        // 07c2: ldc_w "nylium"
        // 07c5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 07c8: ldc org/bukkit/Material
        // 07ca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 07cd: putstatic org/bukkit/Tag.NYLIUM Lorg/bukkit/Tag;
        // 07d0: ldc "blocks"
        // 07d2: ldc_w "oak_logs"
        // 07d5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 07d8: ldc org/bukkit/Material
        // 07da: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 07dd: putstatic org/bukkit/Tag.OAK_LOGS Lorg/bukkit/Tag;
        // 07e0: ldc "blocks"
        // 07e2: ldc_w "occludes_vibration_signals"
        // 07e5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 07e8: ldc org/bukkit/Material
        // 07ea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 07ed: putstatic org/bukkit/Tag.OCCLUDES_VIBRATION_SIGNALS Lorg/bukkit/Tag;
        // 07f0: ldc "blocks"
        // 07f2: ldc_w "overworld_carver_replaceables"
        // 07f5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 07f8: ldc org/bukkit/Material
        // 07fa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 07fd: putstatic org/bukkit/Tag.OVERWORLD_CARVER_REPLACEABLES Lorg/bukkit/Tag;
        // 0800: ldc "blocks"
        // 0802: ldc_w "overworld_natural_logs"
        // 0805: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0808: ldc org/bukkit/Material
        // 080a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 080d: putstatic org/bukkit/Tag.OVERWORLD_NATURAL_LOGS Lorg/bukkit/Tag;
        // 0810: ldc "blocks"
        // 0812: ldc_w "pale_oak_logs"
        // 0815: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0818: ldc org/bukkit/Material
        // 081a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 081d: putstatic org/bukkit/Tag.PALE_OAK_LOGS Lorg/bukkit/Tag;
        // 0820: ldc "blocks"
        // 0822: ldc_w "parrots_spawnable_on"
        // 0825: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0828: ldc org/bukkit/Material
        // 082a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 082d: putstatic org/bukkit/Tag.PARROTS_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 0830: ldc "blocks"
        // 0832: ldc_w "piglin_repellents"
        // 0835: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0838: ldc org/bukkit/Material
        // 083a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 083d: putstatic org/bukkit/Tag.PIGLIN_REPELLENTS Lorg/bukkit/Tag;
        // 0840: ldc "blocks"
        // 0842: ldc_w "planks"
        // 0845: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0848: ldc org/bukkit/Material
        // 084a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 084d: putstatic org/bukkit/Tag.PLANKS Lorg/bukkit/Tag;
        // 0850: ldc "blocks"
        // 0852: ldc_w "polar_bears_spawnable_on_alternate"
        // 0855: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0858: ldc org/bukkit/Material
        // 085a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 085d: putstatic org/bukkit/Tag.POLAR_BEARS_SPAWNABLE_ON_ALTERNATE Lorg/bukkit/Tag;
        // 0860: ldc "blocks"
        // 0862: ldc_w "portals"
        // 0865: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0868: ldc org/bukkit/Material
        // 086a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 086d: putstatic org/bukkit/Tag.PORTALS Lorg/bukkit/Tag;
        // 0870: ldc "blocks"
        // 0872: ldc_w "pressure_plates"
        // 0875: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0878: ldc org/bukkit/Material
        // 087a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 087d: putstatic org/bukkit/Tag.PRESSURE_PLATES Lorg/bukkit/Tag;
        // 0880: ldc "blocks"
        // 0882: ldc_w "prevent_mob_spawning_inside"
        // 0885: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0888: ldc org/bukkit/Material
        // 088a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 088d: putstatic org/bukkit/Tag.PREVENT_MOB_SPAWNING_INSIDE Lorg/bukkit/Tag;
        // 0890: ldc "blocks"
        // 0892: ldc_w "rabbits_spawnable_on"
        // 0895: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0898: ldc org/bukkit/Material
        // 089a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 089d: putstatic org/bukkit/Tag.RABBITS_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 08a0: ldc "blocks"
        // 08a2: ldc_w "rails"
        // 08a5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 08a8: ldc org/bukkit/Material
        // 08aa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 08ad: putstatic org/bukkit/Tag.RAILS Lorg/bukkit/Tag;
        // 08b0: ldc "blocks"
        // 08b2: ldc_w "redstone_ores"
        // 08b5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 08b8: ldc org/bukkit/Material
        // 08ba: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 08bd: putstatic org/bukkit/Tag.REDSTONE_ORES Lorg/bukkit/Tag;
        // 08c0: ldc "blocks"
        // 08c2: ldc_w "replaceable"
        // 08c5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 08c8: ldc org/bukkit/Material
        // 08ca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 08cd: putstatic org/bukkit/Tag.REPLACEABLE Lorg/bukkit/Tag;
        // 08d0: ldc "blocks"
        // 08d2: ldc_w "replaceable_by_mushrooms"
        // 08d5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 08d8: ldc org/bukkit/Material
        // 08da: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 08dd: putstatic org/bukkit/Tag.REPLACEABLE_BY_MUSHROOMS Lorg/bukkit/Tag;
        // 08e0: ldc "blocks"
        // 08e2: ldc_w "replaceable_by_trees"
        // 08e5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 08e8: ldc org/bukkit/Material
        // 08ea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 08ed: putstatic org/bukkit/Tag.REPLACEABLE_BY_TREES Lorg/bukkit/Tag;
        // 08f0: ldc "blocks"
        // 08f2: ldc_w "sand"
        // 08f5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 08f8: ldc org/bukkit/Material
        // 08fa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 08fd: putstatic org/bukkit/Tag.SAND Lorg/bukkit/Tag;
        // 0900: ldc "blocks"
        // 0902: ldc_w "saplings"
        // 0905: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0908: ldc org/bukkit/Material
        // 090a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 090d: putstatic org/bukkit/Tag.SAPLINGS Lorg/bukkit/Tag;
        // 0910: ldc "blocks"
        // 0912: ldc_w "sculk_replaceable"
        // 0915: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0918: ldc org/bukkit/Material
        // 091a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 091d: putstatic org/bukkit/Tag.SCULK_REPLACEABLE Lorg/bukkit/Tag;
        // 0920: ldc "blocks"
        // 0922: ldc_w "sculk_replaceable_world_gen"
        // 0925: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0928: ldc org/bukkit/Material
        // 092a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 092d: putstatic org/bukkit/Tag.SCULK_REPLACEABLE_WORLD_GEN Lorg/bukkit/Tag;
        // 0930: ldc "blocks"
        // 0932: ldc_w "shulker_boxes"
        // 0935: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0938: ldc org/bukkit/Material
        // 093a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 093d: putstatic org/bukkit/Tag.SHULKER_BOXES Lorg/bukkit/Tag;
        // 0940: ldc "blocks"
        // 0942: ldc_w "signs"
        // 0945: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0948: ldc org/bukkit/Material
        // 094a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 094d: putstatic org/bukkit/Tag.SIGNS Lorg/bukkit/Tag;
        // 0950: ldc "blocks"
        // 0952: ldc_w "slabs"
        // 0955: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0958: ldc org/bukkit/Material
        // 095a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 095d: putstatic org/bukkit/Tag.SLABS Lorg/bukkit/Tag;
        // 0960: ldc "blocks"
        // 0962: ldc_w "small_dripleaf_placeable"
        // 0965: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0968: ldc org/bukkit/Material
        // 096a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 096d: putstatic org/bukkit/Tag.SMALL_DRIPLEAF_PLACEABLE Lorg/bukkit/Tag;
        // 0970: ldc "blocks"
        // 0972: ldc_w "small_flowers"
        // 0975: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0978: ldc org/bukkit/Material
        // 097a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 097d: putstatic org/bukkit/Tag.SMALL_FLOWERS Lorg/bukkit/Tag;
        // 0980: ldc "blocks"
        // 0982: ldc_w "smelts_to_glass"
        // 0985: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0988: ldc org/bukkit/Material
        // 098a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 098d: putstatic org/bukkit/Tag.SMELTS_TO_GLASS Lorg/bukkit/Tag;
        // 0990: ldc "blocks"
        // 0992: ldc_w "snaps_goat_horn"
        // 0995: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0998: ldc org/bukkit/Material
        // 099a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 099d: putstatic org/bukkit/Tag.SNAPS_GOAT_HORN Lorg/bukkit/Tag;
        // 09a0: ldc "blocks"
        // 09a2: ldc_w "sniffer_diggable_block"
        // 09a5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 09a8: ldc org/bukkit/Material
        // 09aa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 09ad: putstatic org/bukkit/Tag.SNIFFER_DIGGABLE_BLOCK Lorg/bukkit/Tag;
        // 09b0: ldc "blocks"
        // 09b2: ldc_w "sniffer_egg_hatch_boost"
        // 09b5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 09b8: ldc org/bukkit/Material
        // 09ba: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 09bd: putstatic org/bukkit/Tag.SNIFFER_EGG_HATCH_BOOST Lorg/bukkit/Tag;
        // 09c0: ldc "blocks"
        // 09c2: ldc_w "snow"
        // 09c5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 09c8: ldc org/bukkit/Material
        // 09ca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 09cd: putstatic org/bukkit/Tag.SNOW Lorg/bukkit/Tag;
        // 09d0: ldc "blocks"
        // 09d2: ldc_w "snow_layer_can_survive_on"
        // 09d5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 09d8: ldc org/bukkit/Material
        // 09da: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 09dd: putstatic org/bukkit/Tag.SNOW_LAYER_CAN_SURVIVE_ON Lorg/bukkit/Tag;
        // 09e0: ldc "blocks"
        // 09e2: ldc_w "snow_layer_cannot_survive_on"
        // 09e5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 09e8: ldc org/bukkit/Material
        // 09ea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 09ed: putstatic org/bukkit/Tag.SNOW_LAYER_CANNOT_SURVIVE_ON Lorg/bukkit/Tag;
        // 09f0: ldc "blocks"
        // 09f2: ldc_w "soul_fire_base_blocks"
        // 09f5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 09f8: ldc org/bukkit/Material
        // 09fa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 09fd: putstatic org/bukkit/Tag.SOUL_FIRE_BASE_BLOCKS Lorg/bukkit/Tag;
        // 0a00: ldc "blocks"
        // 0a02: ldc_w "soul_speed_blocks"
        // 0a05: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0a08: ldc org/bukkit/Material
        // 0a0a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0a0d: putstatic org/bukkit/Tag.SOUL_SPEED_BLOCKS Lorg/bukkit/Tag;
        // 0a10: ldc "blocks"
        // 0a12: ldc_w "spruce_logs"
        // 0a15: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0a18: ldc org/bukkit/Material
        // 0a1a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0a1d: putstatic org/bukkit/Tag.SPRUCE_LOGS Lorg/bukkit/Tag;
        // 0a20: ldc "blocks"
        // 0a22: ldc_w "stairs"
        // 0a25: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0a28: ldc org/bukkit/Material
        // 0a2a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0a2d: putstatic org/bukkit/Tag.STAIRS Lorg/bukkit/Tag;
        // 0a30: ldc "blocks"
        // 0a32: ldc_w "standing_signs"
        // 0a35: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0a38: ldc org/bukkit/Material
        // 0a3a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0a3d: putstatic org/bukkit/Tag.STANDING_SIGNS Lorg/bukkit/Tag;
        // 0a40: ldc "blocks"
        // 0a42: ldc_w "stone_bricks"
        // 0a45: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0a48: ldc org/bukkit/Material
        // 0a4a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0a4d: putstatic org/bukkit/Tag.STONE_BRICKS Lorg/bukkit/Tag;
        // 0a50: ldc "blocks"
        // 0a52: ldc_w "stone_buttons"
        // 0a55: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0a58: ldc org/bukkit/Material
        // 0a5a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0a5d: putstatic org/bukkit/Tag.STONE_BUTTONS Lorg/bukkit/Tag;
        // 0a60: ldc "blocks"
        // 0a62: ldc_w "stone_ore_replaceables"
        // 0a65: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0a68: ldc org/bukkit/Material
        // 0a6a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0a6d: putstatic org/bukkit/Tag.STONE_ORE_REPLACEABLES Lorg/bukkit/Tag;
        // 0a70: ldc "blocks"
        // 0a72: ldc_w "stone_pressure_plates"
        // 0a75: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0a78: ldc org/bukkit/Material
        // 0a7a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0a7d: putstatic org/bukkit/Tag.STONE_PRESSURE_PLATES Lorg/bukkit/Tag;
        // 0a80: ldc "blocks"
        // 0a82: ldc_w "strider_warm_blocks"
        // 0a85: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0a88: ldc org/bukkit/Material
        // 0a8a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0a8d: putstatic org/bukkit/Tag.STRIDER_WARM_BLOCKS Lorg/bukkit/Tag;
        // 0a90: ldc "blocks"
        // 0a92: ldc_w "sword_efficient"
        // 0a95: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0a98: ldc org/bukkit/Material
        // 0a9a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0a9d: putstatic org/bukkit/Tag.SWORD_EFFICIENT Lorg/bukkit/Tag;
        // 0aa0: ldc "blocks"
        // 0aa2: ldc_w "sword_instantly_mines"
        // 0aa5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0aa8: ldc org/bukkit/Material
        // 0aaa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0aad: putstatic org/bukkit/Tag.SWORD_INSTANTLY_MINES Lorg/bukkit/Tag;
        // 0ab0: ldc "blocks"
        // 0ab2: ldc_w "terracotta"
        // 0ab5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0ab8: ldc org/bukkit/Material
        // 0aba: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0abd: putstatic org/bukkit/Tag.TERRACOTTA Lorg/bukkit/Tag;
        // 0ac0: ldc "blocks"
        // 0ac2: ldc_w "trail_ruins_replaceable"
        // 0ac5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0ac8: ldc org/bukkit/Material
        // 0aca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0acd: putstatic org/bukkit/Tag.TRAIL_RUINS_REPLACEABLE Lorg/bukkit/Tag;
        // 0ad0: ldc "blocks"
        // 0ad2: ldc_w "trapdoors"
        // 0ad5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0ad8: ldc org/bukkit/Material
        // 0ada: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0add: putstatic org/bukkit/Tag.TRAPDOORS Lorg/bukkit/Tag;
        // 0ae0: ldc "blocks"
        // 0ae2: ldc_w "triggers_ambient_desert_dry_vegetation_block_sounds"
        // 0ae5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0ae8: ldc org/bukkit/Material
        // 0aea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0aed: putstatic org/bukkit/Tag.TRIGGERS_AMBIENT_DESERT_DRY_VEGETATION_BLOCK_SOUNDS Lorg/bukkit/Tag;
        // 0af0: ldc "blocks"
        // 0af2: ldc_w "triggers_ambient_desert_sand_block_sounds"
        // 0af5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0af8: ldc org/bukkit/Material
        // 0afa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0afd: putstatic org/bukkit/Tag.TRIGGERS_AMBIENT_DESERT_SAND_BLOCK_SOUNDS Lorg/bukkit/Tag;
        // 0b00: ldc "blocks"
        // 0b02: ldc_w "triggers_ambient_dried_ghast_block_sounds"
        // 0b05: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0b08: ldc org/bukkit/Material
        // 0b0a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0b0d: putstatic org/bukkit/Tag.TRIGGERS_AMBIENT_DRIED_GHAST_BLOCK_SOUNDS Lorg/bukkit/Tag;
        // 0b10: ldc "blocks"
        // 0b12: ldc_w "underwater_bonemeals"
        // 0b15: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0b18: ldc org/bukkit/Material
        // 0b1a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0b1d: putstatic org/bukkit/Tag.UNDERWATER_BONEMEALS Lorg/bukkit/Tag;
        // 0b20: ldc "blocks"
        // 0b22: ldc_w "unstable_bottom_center"
        // 0b25: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0b28: ldc org/bukkit/Material
        // 0b2a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0b2d: putstatic org/bukkit/Tag.UNSTABLE_BOTTOM_CENTER Lorg/bukkit/Tag;
        // 0b30: ldc "blocks"
        // 0b32: ldc_w "valid_spawn"
        // 0b35: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0b38: ldc org/bukkit/Material
        // 0b3a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0b3d: putstatic org/bukkit/Tag.VALID_SPAWN Lorg/bukkit/Tag;
        // 0b40: ldc "blocks"
        // 0b42: ldc_w "vibration_resonators"
        // 0b45: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0b48: ldc org/bukkit/Material
        // 0b4a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0b4d: putstatic org/bukkit/Tag.VIBRATION_RESONATORS Lorg/bukkit/Tag;
        // 0b50: ldc "blocks"
        // 0b52: ldc_w "wall_corals"
        // 0b55: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0b58: ldc org/bukkit/Material
        // 0b5a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0b5d: putstatic org/bukkit/Tag.WALL_CORALS Lorg/bukkit/Tag;
        // 0b60: ldc "blocks"
        // 0b62: ldc_w "wall_hanging_signs"
        // 0b65: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0b68: ldc org/bukkit/Material
        // 0b6a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0b6d: putstatic org/bukkit/Tag.WALL_HANGING_SIGNS Lorg/bukkit/Tag;
        // 0b70: ldc "blocks"
        // 0b72: ldc_w "wall_post_override"
        // 0b75: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0b78: ldc org/bukkit/Material
        // 0b7a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0b7d: putstatic org/bukkit/Tag.WALL_POST_OVERRIDE Lorg/bukkit/Tag;
        // 0b80: ldc "blocks"
        // 0b82: ldc_w "wall_signs"
        // 0b85: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0b88: ldc org/bukkit/Material
        // 0b8a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0b8d: putstatic org/bukkit/Tag.WALL_SIGNS Lorg/bukkit/Tag;
        // 0b90: ldc "blocks"
        // 0b92: ldc_w "walls"
        // 0b95: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0b98: ldc org/bukkit/Material
        // 0b9a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0b9d: putstatic org/bukkit/Tag.WALLS Lorg/bukkit/Tag;
        // 0ba0: ldc "blocks"
        // 0ba2: ldc_w "warped_stems"
        // 0ba5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0ba8: ldc org/bukkit/Material
        // 0baa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0bad: putstatic org/bukkit/Tag.WARPED_STEMS Lorg/bukkit/Tag;
        // 0bb0: ldc "blocks"
        // 0bb2: ldc_w "wart_blocks"
        // 0bb5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0bb8: ldc org/bukkit/Material
        // 0bba: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0bbd: putstatic org/bukkit/Tag.WART_BLOCKS Lorg/bukkit/Tag;
        // 0bc0: ldc "blocks"
        // 0bc2: ldc_w "wither_immune"
        // 0bc5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0bc8: ldc org/bukkit/Material
        // 0bca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0bcd: putstatic org/bukkit/Tag.WITHER_IMMUNE Lorg/bukkit/Tag;
        // 0bd0: ldc "blocks"
        // 0bd2: ldc_w "wither_summon_base_blocks"
        // 0bd5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0bd8: ldc org/bukkit/Material
        // 0bda: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0bdd: putstatic org/bukkit/Tag.WITHER_SUMMON_BASE_BLOCKS Lorg/bukkit/Tag;
        // 0be0: ldc "blocks"
        // 0be2: ldc_w "wolves_spawnable_on"
        // 0be5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0be8: ldc org/bukkit/Material
        // 0bea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0bed: putstatic org/bukkit/Tag.WOLVES_SPAWNABLE_ON Lorg/bukkit/Tag;
        // 0bf0: ldc "blocks"
        // 0bf2: ldc_w "wooden_buttons"
        // 0bf5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0bf8: ldc org/bukkit/Material
        // 0bfa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0bfd: putstatic org/bukkit/Tag.WOODEN_BUTTONS Lorg/bukkit/Tag;
        // 0c00: ldc "blocks"
        // 0c02: ldc_w "wooden_doors"
        // 0c05: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0c08: ldc org/bukkit/Material
        // 0c0a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0c0d: putstatic org/bukkit/Tag.WOODEN_DOORS Lorg/bukkit/Tag;
        // 0c10: ldc "blocks"
        // 0c12: ldc_w "wooden_fences"
        // 0c15: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0c18: ldc org/bukkit/Material
        // 0c1a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0c1d: putstatic org/bukkit/Tag.WOODEN_FENCES Lorg/bukkit/Tag;
        // 0c20: ldc "blocks"
        // 0c22: ldc_w "wooden_pressure_plates"
        // 0c25: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0c28: ldc org/bukkit/Material
        // 0c2a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0c2d: putstatic org/bukkit/Tag.WOODEN_PRESSURE_PLATES Lorg/bukkit/Tag;
        // 0c30: ldc "blocks"
        // 0c32: ldc_w "wooden_shelves"
        // 0c35: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0c38: ldc org/bukkit/Material
        // 0c3a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0c3d: putstatic org/bukkit/Tag.WOODEN_SHELVES Lorg/bukkit/Tag;
        // 0c40: ldc "blocks"
        // 0c42: ldc_w "wooden_slabs"
        // 0c45: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0c48: ldc org/bukkit/Material
        // 0c4a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0c4d: putstatic org/bukkit/Tag.WOODEN_SLABS Lorg/bukkit/Tag;
        // 0c50: ldc "blocks"
        // 0c52: ldc_w "wooden_stairs"
        // 0c55: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0c58: ldc org/bukkit/Material
        // 0c5a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0c5d: putstatic org/bukkit/Tag.WOODEN_STAIRS Lorg/bukkit/Tag;
        // 0c60: ldc "blocks"
        // 0c62: ldc_w "wooden_trapdoors"
        // 0c65: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0c68: ldc org/bukkit/Material
        // 0c6a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0c6d: putstatic org/bukkit/Tag.WOODEN_TRAPDOORS Lorg/bukkit/Tag;
        // 0c70: ldc "blocks"
        // 0c72: ldc_w "wool"
        // 0c75: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0c78: ldc org/bukkit/Material
        // 0c7a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0c7d: putstatic org/bukkit/Tag.WOOL Lorg/bukkit/Tag;
        // 0c80: ldc "blocks"
        // 0c82: ldc_w "wool_carpets"
        // 0c85: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0c88: ldc org/bukkit/Material
        // 0c8a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0c8d: putstatic org/bukkit/Tag.WOOL_CARPETS Lorg/bukkit/Tag;
        // 0c90: ldc_w "items"
        // 0c93: ldc "acacia_logs"
        // 0c95: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0c98: ldc org/bukkit/Material
        // 0c9a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0c9d: putstatic org/bukkit/Tag.ITEMS_ACACIA_LOGS Lorg/bukkit/Tag;
        // 0ca0: ldc_w "items"
        // 0ca3: ldc "anvil"
        // 0ca5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0ca8: ldc org/bukkit/Material
        // 0caa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0cad: putstatic org/bukkit/Tag.ITEMS_ANVIL Lorg/bukkit/Tag;
        // 0cb0: ldc_w "items"
        // 0cb3: ldc_w "armadillo_food"
        // 0cb6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0cb9: ldc org/bukkit/Material
        // 0cbb: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0cbe: putstatic org/bukkit/Tag.ITEMS_ARMADILLO_FOOD Lorg/bukkit/Tag;
        // 0cc1: ldc_w "items"
        // 0cc4: ldc_w "arrows"
        // 0cc7: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0cca: ldc org/bukkit/Material
        // 0ccc: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0ccf: putstatic org/bukkit/Tag.ITEMS_ARROWS Lorg/bukkit/Tag;
        // 0cd2: ldc_w "items"
        // 0cd5: ldc_w "axes"
        // 0cd8: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0cdb: ldc org/bukkit/Material
        // 0cdd: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0ce0: putstatic org/bukkit/Tag.ITEMS_AXES Lorg/bukkit/Tag;
        // 0ce3: ldc_w "items"
        // 0ce6: ldc_w "axolotl_food"
        // 0ce9: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0cec: ldc org/bukkit/Material
        // 0cee: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0cf1: putstatic org/bukkit/Tag.ITEMS_AXOLOTL_FOOD Lorg/bukkit/Tag;
        // 0cf4: ldc_w "items"
        // 0cf7: ldc "bamboo_blocks"
        // 0cf9: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0cfc: ldc org/bukkit/Material
        // 0cfe: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0d01: putstatic org/bukkit/Tag.ITEMS_BAMBOO_BLOCKS Lorg/bukkit/Tag;
        // 0d04: ldc_w "items"
        // 0d07: ldc "banners"
        // 0d09: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0d0c: ldc org/bukkit/Material
        // 0d0e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0d11: putstatic org/bukkit/Tag.ITEMS_BANNERS Lorg/bukkit/Tag;
        // 0d14: ldc_w "items"
        // 0d17: ldc "bars"
        // 0d19: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0d1c: ldc org/bukkit/Material
        // 0d1e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0d21: putstatic org/bukkit/Tag.ITEMS_BARS Lorg/bukkit/Tag;
        // 0d24: ldc_w "items"
        // 0d27: ldc_w "beacon_payment_items"
        // 0d2a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0d2d: ldc org/bukkit/Material
        // 0d2f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0d32: putstatic org/bukkit/Tag.ITEMS_BEACON_PAYMENT_ITEMS Lorg/bukkit/Tag;
        // 0d35: ldc_w "items"
        // 0d38: ldc "beds"
        // 0d3a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0d3d: ldc org/bukkit/Material
        // 0d3f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0d42: putstatic org/bukkit/Tag.ITEMS_BEDS Lorg/bukkit/Tag;
        // 0d45: ldc_w "items"
        // 0d48: ldc_w "bee_food"
        // 0d4b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0d4e: ldc org/bukkit/Material
        // 0d50: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0d53: putstatic org/bukkit/Tag.ITEMS_BEE_FOOD Lorg/bukkit/Tag;
        // 0d56: ldc_w "items"
        // 0d59: ldc "birch_logs"
        // 0d5b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0d5e: ldc org/bukkit/Material
        // 0d60: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0d63: putstatic org/bukkit/Tag.ITEMS_BIRCH_LOGS Lorg/bukkit/Tag;
        // 0d66: ldc_w "items"
        // 0d69: ldc_w "boats"
        // 0d6c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0d6f: ldc org/bukkit/Material
        // 0d71: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0d74: putstatic org/bukkit/Tag.ITEMS_BOATS Lorg/bukkit/Tag;
        // 0d77: ldc_w "items"
        // 0d7a: ldc_w "book_cloning_target"
        // 0d7d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0d80: ldc org/bukkit/Material
        // 0d82: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0d85: putstatic org/bukkit/Tag.ITEMS_BOOK_CLONING_TARGET Lorg/bukkit/Tag;
        // 0d88: ldc_w "items"
        // 0d8b: ldc_w "bookshelf_books"
        // 0d8e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0d91: ldc org/bukkit/Material
        // 0d93: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0d96: putstatic org/bukkit/Tag.ITEMS_BOOKSHELF_BOOKS Lorg/bukkit/Tag;
        // 0d99: ldc_w "items"
        // 0d9c: ldc_w "breaks_decorated_pots"
        // 0d9f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0da2: ldc org/bukkit/Material
        // 0da4: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0da7: putstatic org/bukkit/Tag.ITEMS_BREAKS_DECORATED_POTS Lorg/bukkit/Tag;
        // 0daa: ldc_w "items"
        // 0dad: ldc_w "brewing_fuel"
        // 0db0: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0db3: ldc org/bukkit/Material
        // 0db5: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0db8: putstatic org/bukkit/Tag.ITEMS_BREWING_FUEL Lorg/bukkit/Tag;
        // 0dbb: ldc_w "items"
        // 0dbe: ldc_w "bundles"
        // 0dc1: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0dc4: ldc org/bukkit/Material
        // 0dc6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0dc9: putstatic org/bukkit/Tag.ITEMS_BUNDLES Lorg/bukkit/Tag;
        // 0dcc: ldc_w "items"
        // 0dcf: ldc "buttons"
        // 0dd1: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0dd4: ldc org/bukkit/Material
        // 0dd6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0dd9: putstatic org/bukkit/Tag.ITEMS_BUTTONS Lorg/bukkit/Tag;
        // 0ddc: ldc_w "items"
        // 0ddf: ldc_w "camel_food"
        // 0de2: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0de5: ldc org/bukkit/Material
        // 0de7: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0dea: putstatic org/bukkit/Tag.ITEMS_CAMEL_FOOD Lorg/bukkit/Tag;
        // 0ded: ldc_w "items"
        // 0df0: ldc_w "camel_husk_food"
        // 0df3: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0df6: ldc org/bukkit/Material
        // 0df8: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0dfb: putstatic org/bukkit/Tag.ITEMS_CAMEL_HUSK_FOOD Lorg/bukkit/Tag;
        // 0dfe: ldc_w "items"
        // 0e01: ldc "candles"
        // 0e03: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0e06: ldc org/bukkit/Material
        // 0e08: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0e0b: putstatic org/bukkit/Tag.ITEMS_CANDLES Lorg/bukkit/Tag;
        // 0e0e: ldc_w "items"
        // 0e11: ldc_w "cat_food"
        // 0e14: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0e17: ldc org/bukkit/Material
        // 0e19: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0e1c: putstatic org/bukkit/Tag.ITEMS_CAT_FOOD Lorg/bukkit/Tag;
        // 0e1f: ldc_w "items"
        // 0e22: ldc "chains"
        // 0e24: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0e27: ldc org/bukkit/Material
        // 0e29: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0e2c: putstatic org/bukkit/Tag.ITEMS_CHAINS Lorg/bukkit/Tag;
        // 0e2f: ldc_w "items"
        // 0e32: ldc "cherry_logs"
        // 0e34: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0e37: ldc org/bukkit/Material
        // 0e39: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0e3c: putstatic org/bukkit/Tag.ITEMS_CHERRY_LOGS Lorg/bukkit/Tag;
        // 0e3f: ldc_w "items"
        // 0e42: ldc_w "chest_armor"
        // 0e45: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0e48: ldc org/bukkit/Material
        // 0e4a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0e4d: putstatic org/bukkit/Tag.ITEMS_CHEST_ARMOR Lorg/bukkit/Tag;
        // 0e50: ldc_w "items"
        // 0e53: ldc_w "chest_boats"
        // 0e56: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0e59: ldc org/bukkit/Material
        // 0e5b: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0e5e: putstatic org/bukkit/Tag.ITEMS_CHEST_BOATS Lorg/bukkit/Tag;
        // 0e61: ldc_w "items"
        // 0e64: ldc_w "chicken_food"
        // 0e67: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0e6a: ldc org/bukkit/Material
        // 0e6c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0e6f: putstatic org/bukkit/Tag.ITEMS_CHICKEN_FOOD Lorg/bukkit/Tag;
        // 0e72: ldc_w "items"
        // 0e75: ldc_w "cluster_max_harvestables"
        // 0e78: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0e7b: ldc org/bukkit/Material
        // 0e7d: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0e80: putstatic org/bukkit/Tag.ITEMS_CLUSTER_MAX_HARVESTABLES Lorg/bukkit/Tag;
        // 0e83: ldc_w "items"
        // 0e86: ldc "coal_ores"
        // 0e88: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0e8b: ldc org/bukkit/Material
        // 0e8d: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0e90: putstatic org/bukkit/Tag.ITEMS_COAL_ORES Lorg/bukkit/Tag;
        // 0e93: ldc_w "items"
        // 0e96: ldc_w "coals"
        // 0e99: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0e9c: ldc org/bukkit/Material
        // 0e9e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0ea1: putstatic org/bukkit/Tag.ITEMS_COALS Lorg/bukkit/Tag;
        // 0ea4: ldc_w "items"
        // 0ea7: ldc_w "compasses"
        // 0eaa: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0ead: ldc org/bukkit/Material
        // 0eaf: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0eb2: putstatic org/bukkit/Tag.ITEMS_COMPASSES Lorg/bukkit/Tag;
        // 0eb5: ldc_w "items"
        // 0eb8: ldc "completes_find_tree_tutorial"
        // 0eba: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0ebd: ldc org/bukkit/Material
        // 0ebf: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0ec2: putstatic org/bukkit/Tag.ITEMS_COMPLETES_FIND_TREE_TUTORIAL Lorg/bukkit/Tag;
        // 0ec5: ldc_w "items"
        // 0ec8: ldc "copper"
        // 0eca: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0ecd: ldc org/bukkit/Material
        // 0ecf: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0ed2: putstatic org/bukkit/Tag.ITEMS_COPPER Lorg/bukkit/Tag;
        // 0ed5: ldc_w "items"
        // 0ed8: ldc "copper_chests"
        // 0eda: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0edd: ldc org/bukkit/Material
        // 0edf: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0ee2: putstatic org/bukkit/Tag.ITEMS_COPPER_CHESTS Lorg/bukkit/Tag;
        // 0ee5: ldc_w "items"
        // 0ee8: ldc "copper_golem_statues"
        // 0eea: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0eed: ldc org/bukkit/Material
        // 0eef: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0ef2: putstatic org/bukkit/Tag.ITEMS_COPPER_GOLEM_STATUES Lorg/bukkit/Tag;
        // 0ef5: ldc_w "items"
        // 0ef8: ldc_w "copper_ores"
        // 0efb: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0efe: ldc org/bukkit/Material
        // 0f00: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0f03: putstatic org/bukkit/Tag.ITEMS_COPPER_ORES Lorg/bukkit/Tag;
        // 0f06: ldc_w "items"
        // 0f09: ldc_w "copper_tool_materials"
        // 0f0c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0f0f: ldc org/bukkit/Material
        // 0f11: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0f14: putstatic org/bukkit/Tag.ITEMS_COPPER_TOOL_MATERIALS Lorg/bukkit/Tag;
        // 0f17: ldc_w "items"
        // 0f1a: ldc_w "cow_food"
        // 0f1d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0f20: ldc org/bukkit/Material
        // 0f22: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0f25: putstatic org/bukkit/Tag.ITEMS_COW_FOOD Lorg/bukkit/Tag;
        // 0f28: ldc_w "items"
        // 0f2b: ldc_w "creeper_drop_music_discs"
        // 0f2e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0f31: ldc org/bukkit/Material
        // 0f33: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0f36: putstatic org/bukkit/Tag.ITEMS_CREEPER_DROP_MUSIC_DISCS Lorg/bukkit/Tag;
        // 0f39: ldc_w "items"
        // 0f3c: ldc_w "creeper_igniters"
        // 0f3f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0f42: ldc org/bukkit/Material
        // 0f44: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0f47: putstatic org/bukkit/Tag.ITEMS_CREEPER_IGNITERS Lorg/bukkit/Tag;
        // 0f4a: ldc_w "items"
        // 0f4d: ldc_w "crimson_stems"
        // 0f50: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0f53: ldc org/bukkit/Material
        // 0f55: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0f58: putstatic org/bukkit/Tag.ITEMS_CRIMSON_STEMS Lorg/bukkit/Tag;
        // 0f5b: ldc_w "items"
        // 0f5e: ldc_w "dampens_vibrations"
        // 0f61: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0f64: ldc org/bukkit/Material
        // 0f66: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0f69: putstatic org/bukkit/Tag.ITEMS_DAMPENS_VIBRATIONS Lorg/bukkit/Tag;
        // 0f6c: ldc_w "items"
        // 0f6f: ldc_w "dark_oak_logs"
        // 0f72: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0f75: ldc org/bukkit/Material
        // 0f77: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0f7a: putstatic org/bukkit/Tag.ITEMS_DARK_OAK_LOGS Lorg/bukkit/Tag;
        // 0f7d: ldc_w "items"
        // 0f80: ldc_w "decorated_pot_ingredients"
        // 0f83: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0f86: ldc org/bukkit/Material
        // 0f88: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0f8b: putstatic org/bukkit/Tag.ITEMS_DECORATED_POT_INGREDIENTS Lorg/bukkit/Tag;
        // 0f8e: ldc_w "items"
        // 0f91: ldc_w "decorated_pot_sherds"
        // 0f94: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0f97: ldc org/bukkit/Material
        // 0f99: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0f9c: putstatic org/bukkit/Tag.ITEMS_DECORATED_POT_SHERDS Lorg/bukkit/Tag;
        // 0f9f: ldc_w "items"
        // 0fa2: ldc_w "diamond_ores"
        // 0fa5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0fa8: ldc org/bukkit/Material
        // 0faa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0fad: putstatic org/bukkit/Tag.ITEMS_DIAMOND_ORES Lorg/bukkit/Tag;
        // 0fb0: ldc_w "items"
        // 0fb3: ldc_w "diamond_tool_materials"
        // 0fb6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0fb9: ldc org/bukkit/Material
        // 0fbb: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0fbe: putstatic org/bukkit/Tag.ITEMS_DIAMOND_TOOL_MATERIALS Lorg/bukkit/Tag;
        // 0fc1: ldc_w "items"
        // 0fc4: ldc_w "dirt"
        // 0fc7: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0fca: ldc org/bukkit/Material
        // 0fcc: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0fcf: putstatic org/bukkit/Tag.ITEMS_DIRT Lorg/bukkit/Tag;
        // 0fd2: ldc_w "items"
        // 0fd5: ldc_w "doors"
        // 0fd8: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0fdb: ldc org/bukkit/Material
        // 0fdd: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0fe0: putstatic org/bukkit/Tag.ITEMS_DOORS Lorg/bukkit/Tag;
        // 0fe3: ldc_w "items"
        // 0fe6: ldc_w "drowned_preferred_weapons"
        // 0fe9: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0fec: ldc org/bukkit/Material
        // 0fee: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 0ff1: putstatic org/bukkit/Tag.ITEMS_DROWNED_PREFERRED_WEAPONS Lorg/bukkit/Tag;
        // 0ff4: ldc_w "items"
        // 0ff7: ldc_w "duplicates_allays"
        // 0ffa: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 0ffd: ldc org/bukkit/Material
        // 0fff: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1002: putstatic org/bukkit/Tag.ITEMS_DUPLICATES_ALLAYS Lorg/bukkit/Tag;
        // 1005: ldc_w "items"
        // 1008: ldc_w "dyeable"
        // 100b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 100e: ldc org/bukkit/Material
        // 1010: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1013: putstatic org/bukkit/Tag.ITEMS_DYEABLE Lorg/bukkit/Tag;
        // 1016: ldc_w "items"
        // 1019: ldc_w "eggs"
        // 101c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 101f: ldc org/bukkit/Material
        // 1021: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1024: putstatic org/bukkit/Tag.ITEMS_EGGS Lorg/bukkit/Tag;
        // 1027: ldc_w "items"
        // 102a: ldc_w "emerald_ores"
        // 102d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1030: ldc org/bukkit/Material
        // 1032: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1035: putstatic org/bukkit/Tag.ITEMS_EMERALD_ORES Lorg/bukkit/Tag;
        // 1038: ldc_w "items"
        // 103b: ldc_w "enchantable/armor"
        // 103e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1041: ldc org/bukkit/Material
        // 1043: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1046: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_ARMOR Lorg/bukkit/Tag;
        // 1049: ldc_w "items"
        // 104c: ldc_w "enchantable/bow"
        // 104f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1052: ldc org/bukkit/Material
        // 1054: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1057: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_BOW Lorg/bukkit/Tag;
        // 105a: ldc_w "items"
        // 105d: ldc_w "enchantable/chest_armor"
        // 1060: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1063: ldc org/bukkit/Material
        // 1065: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1068: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_CHEST_ARMOR Lorg/bukkit/Tag;
        // 106b: ldc_w "items"
        // 106e: ldc_w "enchantable/crossbow"
        // 1071: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1074: ldc org/bukkit/Material
        // 1076: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1079: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_CROSSBOW Lorg/bukkit/Tag;
        // 107c: ldc_w "items"
        // 107f: ldc_w "enchantable/durability"
        // 1082: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1085: ldc org/bukkit/Material
        // 1087: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 108a: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_DURABILITY Lorg/bukkit/Tag;
        // 108d: ldc_w "items"
        // 1090: ldc_w "enchantable/equippable"
        // 1093: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1096: ldc org/bukkit/Material
        // 1098: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 109b: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_EQUIPPABLE Lorg/bukkit/Tag;
        // 109e: ldc_w "items"
        // 10a1: ldc_w "enchantable/fire_aspect"
        // 10a4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 10a7: ldc org/bukkit/Material
        // 10a9: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 10ac: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_FIRE_ASPECT Lorg/bukkit/Tag;
        // 10af: ldc_w "items"
        // 10b2: ldc_w "enchantable/fishing"
        // 10b5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 10b8: ldc org/bukkit/Material
        // 10ba: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 10bd: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_FISHING Lorg/bukkit/Tag;
        // 10c0: ldc_w "items"
        // 10c3: ldc_w "enchantable/foot_armor"
        // 10c6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 10c9: ldc org/bukkit/Material
        // 10cb: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 10ce: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_FOOT_ARMOR Lorg/bukkit/Tag;
        // 10d1: ldc_w "items"
        // 10d4: ldc_w "enchantable/head_armor"
        // 10d7: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 10da: ldc org/bukkit/Material
        // 10dc: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 10df: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_HEAD_ARMOR Lorg/bukkit/Tag;
        // 10e2: ldc_w "items"
        // 10e5: ldc_w "enchantable/leg_armor"
        // 10e8: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 10eb: ldc org/bukkit/Material
        // 10ed: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 10f0: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_LEG_ARMOR Lorg/bukkit/Tag;
        // 10f3: ldc_w "items"
        // 10f6: ldc_w "enchantable/lunge"
        // 10f9: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 10fc: ldc org/bukkit/Material
        // 10fe: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1101: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_LUNGE Lorg/bukkit/Tag;
        // 1104: ldc_w "items"
        // 1107: ldc_w "enchantable/mace"
        // 110a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 110d: ldc org/bukkit/Material
        // 110f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1112: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_MACE Lorg/bukkit/Tag;
        // 1115: ldc_w "items"
        // 1118: ldc_w "enchantable/melee_weapon"
        // 111b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 111e: ldc org/bukkit/Material
        // 1120: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1123: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_MELEE_WEAPON Lorg/bukkit/Tag;
        // 1126: ldc_w "items"
        // 1129: ldc_w "enchantable/mining"
        // 112c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 112f: ldc org/bukkit/Material
        // 1131: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1134: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_MINING Lorg/bukkit/Tag;
        // 1137: ldc_w "items"
        // 113a: ldc_w "enchantable/mining_loot"
        // 113d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1140: ldc org/bukkit/Material
        // 1142: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1145: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_MINING_LOOT Lorg/bukkit/Tag;
        // 1148: ldc_w "items"
        // 114b: ldc_w "enchantable/sharp_weapon"
        // 114e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1151: ldc org/bukkit/Material
        // 1153: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1156: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_SHARP_WEAPON Lorg/bukkit/Tag;
        // 1159: ldc_w "items"
        // 115c: ldc_w "enchantable/sweeping"
        // 115f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1162: ldc org/bukkit/Material
        // 1164: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1167: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_SWEEPING Lorg/bukkit/Tag;
        // 116a: ldc_w "items"
        // 116d: ldc_w "enchantable/trident"
        // 1170: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1173: ldc org/bukkit/Material
        // 1175: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1178: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_TRIDENT Lorg/bukkit/Tag;
        // 117b: ldc_w "items"
        // 117e: ldc_w "enchantable/vanishing"
        // 1181: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1184: ldc org/bukkit/Material
        // 1186: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1189: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_VANISHING Lorg/bukkit/Tag;
        // 118c: ldc_w "items"
        // 118f: ldc_w "enchantable/weapon"
        // 1192: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1195: ldc org/bukkit/Material
        // 1197: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 119a: putstatic org/bukkit/Tag.ITEMS_ENCHANTABLE_WEAPON Lorg/bukkit/Tag;
        // 119d: ldc_w "items"
        // 11a0: ldc_w "fence_gates"
        // 11a3: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 11a6: ldc org/bukkit/Material
        // 11a8: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 11ab: putstatic org/bukkit/Tag.ITEMS_FENCE_GATES Lorg/bukkit/Tag;
        // 11ae: ldc_w "items"
        // 11b1: ldc_w "fences"
        // 11b4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 11b7: ldc org/bukkit/Material
        // 11b9: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 11bc: putstatic org/bukkit/Tag.ITEMS_FENCES Lorg/bukkit/Tag;
        // 11bf: ldc_w "items"
        // 11c2: ldc_w "fishes"
        // 11c5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 11c8: ldc org/bukkit/Material
        // 11ca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 11cd: putstatic org/bukkit/Tag.ITEMS_FISHES Lorg/bukkit/Tag;
        // 11d0: ldc_w "items"
        // 11d3: ldc_w "flowers"
        // 11d6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 11d9: ldc org/bukkit/Material
        // 11db: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 11de: putstatic org/bukkit/Tag.ITEMS_FLOWERS Lorg/bukkit/Tag;
        // 11e1: ldc_w "items"
        // 11e4: ldc_w "foot_armor"
        // 11e7: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 11ea: ldc org/bukkit/Material
        // 11ec: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 11ef: putstatic org/bukkit/Tag.ITEMS_FOOT_ARMOR Lorg/bukkit/Tag;
        // 11f2: ldc_w "items"
        // 11f5: ldc_w "fox_food"
        // 11f8: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 11fb: ldc org/bukkit/Material
        // 11fd: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1200: putstatic org/bukkit/Tag.ITEMS_FOX_FOOD Lorg/bukkit/Tag;
        // 1203: ldc_w "items"
        // 1206: ldc_w "freeze_immune_wearables"
        // 1209: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 120c: ldc org/bukkit/Material
        // 120e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1211: putstatic org/bukkit/Tag.ITEMS_FREEZE_IMMUNE_WEARABLES Lorg/bukkit/Tag;
        // 1214: ldc_w "items"
        // 1217: ldc_w "frog_food"
        // 121a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 121d: ldc org/bukkit/Material
        // 121f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1222: putstatic org/bukkit/Tag.ITEMS_FROG_FOOD Lorg/bukkit/Tag;
        // 1225: ldc_w "items"
        // 1228: ldc_w "furnace_minecart_fuel"
        // 122b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 122e: ldc org/bukkit/Material
        // 1230: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1233: putstatic org/bukkit/Tag.ITEMS_FURNACE_MINECART_FUEL Lorg/bukkit/Tag;
        // 1236: ldc_w "items"
        // 1239: ldc_w "gaze_disguise_equipment"
        // 123c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 123f: ldc org/bukkit/Material
        // 1241: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1244: putstatic org/bukkit/Tag.ITEMS_GAZE_DISGUISE_EQUIPMENT Lorg/bukkit/Tag;
        // 1247: ldc_w "items"
        // 124a: ldc_w "goat_food"
        // 124d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1250: ldc org/bukkit/Material
        // 1252: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1255: putstatic org/bukkit/Tag.ITEMS_GOAT_FOOD Lorg/bukkit/Tag;
        // 1258: ldc_w "items"
        // 125b: ldc_w "gold_ores"
        // 125e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1261: ldc org/bukkit/Material
        // 1263: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1266: putstatic org/bukkit/Tag.ITEMS_GOLD_ORES Lorg/bukkit/Tag;
        // 1269: ldc_w "items"
        // 126c: ldc_w "gold_tool_materials"
        // 126f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1272: ldc org/bukkit/Material
        // 1274: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1277: putstatic org/bukkit/Tag.ITEMS_GOLD_TOOL_MATERIALS Lorg/bukkit/Tag;
        // 127a: ldc_w "items"
        // 127d: ldc_w "hanging_signs"
        // 1280: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1283: ldc org/bukkit/Material
        // 1285: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1288: putstatic org/bukkit/Tag.ITEMS_HANGING_SIGNS Lorg/bukkit/Tag;
        // 128b: ldc_w "items"
        // 128e: ldc_w "happy_ghast_food"
        // 1291: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1294: ldc org/bukkit/Material
        // 1296: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1299: putstatic org/bukkit/Tag.ITEMS_HAPPY_GHAST_FOOD Lorg/bukkit/Tag;
        // 129c: ldc_w "items"
        // 129f: ldc_w "happy_ghast_tempt_items"
        // 12a2: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 12a5: ldc org/bukkit/Material
        // 12a7: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 12aa: putstatic org/bukkit/Tag.ITEMS_HAPPY_GHAST_TEMPT_ITEMS Lorg/bukkit/Tag;
        // 12ad: ldc_w "items"
        // 12b0: ldc_w "harnesses"
        // 12b3: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 12b6: ldc org/bukkit/Material
        // 12b8: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 12bb: putstatic org/bukkit/Tag.ITEMS_HARNESSES Lorg/bukkit/Tag;
        // 12be: ldc_w "items"
        // 12c1: ldc_w "head_armor"
        // 12c4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 12c7: ldc org/bukkit/Material
        // 12c9: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 12cc: putstatic org/bukkit/Tag.ITEMS_HEAD_ARMOR Lorg/bukkit/Tag;
        // 12cf: ldc_w "items"
        // 12d2: ldc_w "hoes"
        // 12d5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 12d8: ldc org/bukkit/Material
        // 12da: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 12dd: putstatic org/bukkit/Tag.ITEMS_HOES Lorg/bukkit/Tag;
        // 12e0: ldc_w "items"
        // 12e3: ldc_w "hoglin_food"
        // 12e6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 12e9: ldc org/bukkit/Material
        // 12eb: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 12ee: putstatic org/bukkit/Tag.ITEMS_HOGLIN_FOOD Lorg/bukkit/Tag;
        // 12f1: ldc_w "items"
        // 12f4: ldc_w "horse_food"
        // 12f7: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 12fa: ldc org/bukkit/Material
        // 12fc: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 12ff: putstatic org/bukkit/Tag.ITEMS_HORSE_FOOD Lorg/bukkit/Tag;
        // 1302: ldc_w "items"
        // 1305: ldc_w "horse_tempt_items"
        // 1308: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 130b: ldc org/bukkit/Material
        // 130d: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1310: putstatic org/bukkit/Tag.ITEMS_HORSE_TEMPT_ITEMS Lorg/bukkit/Tag;
        // 1313: ldc_w "items"
        // 1316: ldc_w "ignored_by_piglin_babies"
        // 1319: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 131c: ldc org/bukkit/Material
        // 131e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1321: putstatic org/bukkit/Tag.ITEMS_IGNORED_BY_PIGLIN_BABIES Lorg/bukkit/Tag;
        // 1324: ldc_w "items"
        // 1327: ldc_w "iron_ores"
        // 132a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 132d: ldc org/bukkit/Material
        // 132f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1332: putstatic org/bukkit/Tag.ITEMS_IRON_ORES Lorg/bukkit/Tag;
        // 1335: ldc_w "items"
        // 1338: ldc_w "iron_tool_materials"
        // 133b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 133e: ldc org/bukkit/Material
        // 1340: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1343: putstatic org/bukkit/Tag.ITEMS_IRON_TOOL_MATERIALS Lorg/bukkit/Tag;
        // 1346: ldc_w "items"
        // 1349: ldc_w "jungle_logs"
        // 134c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 134f: ldc org/bukkit/Material
        // 1351: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1354: putstatic org/bukkit/Tag.ITEMS_JUNGLE_LOGS Lorg/bukkit/Tag;
        // 1357: ldc_w "items"
        // 135a: ldc_w "lanterns"
        // 135d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1360: ldc org/bukkit/Material
        // 1362: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1365: putstatic org/bukkit/Tag.ITEMS_LANTERNS Lorg/bukkit/Tag;
        // 1368: ldc_w "items"
        // 136b: ldc_w "lapis_ores"
        // 136e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1371: ldc org/bukkit/Material
        // 1373: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1376: putstatic org/bukkit/Tag.ITEMS_LAPIS_ORES Lorg/bukkit/Tag;
        // 1379: ldc_w "items"
        // 137c: ldc_w "leaves"
        // 137f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1382: ldc org/bukkit/Material
        // 1384: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1387: putstatic org/bukkit/Tag.ITEMS_LEAVES Lorg/bukkit/Tag;
        // 138a: ldc_w "items"
        // 138d: ldc_w "lectern_books"
        // 1390: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1393: ldc org/bukkit/Material
        // 1395: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1398: putstatic org/bukkit/Tag.ITEMS_LECTERN_BOOKS Lorg/bukkit/Tag;
        // 139b: ldc_w "items"
        // 139e: ldc_w "leg_armor"
        // 13a1: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 13a4: ldc org/bukkit/Material
        // 13a6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 13a9: putstatic org/bukkit/Tag.ITEMS_LEG_ARMOR Lorg/bukkit/Tag;
        // 13ac: ldc_w "items"
        // 13af: ldc_w "lightning_rods"
        // 13b2: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 13b5: ldc org/bukkit/Material
        // 13b7: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 13ba: putstatic org/bukkit/Tag.ITEMS_LIGHTNING_RODS Lorg/bukkit/Tag;
        // 13bd: ldc_w "items"
        // 13c0: ldc_w "llama_food"
        // 13c3: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 13c6: ldc org/bukkit/Material
        // 13c8: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 13cb: putstatic org/bukkit/Tag.ITEMS_LLAMA_FOOD Lorg/bukkit/Tag;
        // 13ce: ldc_w "items"
        // 13d1: ldc_w "llama_tempt_items"
        // 13d4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 13d7: ldc org/bukkit/Material
        // 13d9: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 13dc: putstatic org/bukkit/Tag.ITEMS_LLAMA_TEMPT_ITEMS Lorg/bukkit/Tag;
        // 13df: ldc_w "items"
        // 13e2: ldc_w "logs"
        // 13e5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 13e8: ldc org/bukkit/Material
        // 13ea: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 13ed: putstatic org/bukkit/Tag.ITEMS_LOGS Lorg/bukkit/Tag;
        // 13f0: ldc_w "items"
        // 13f3: ldc_w "logs_that_burn"
        // 13f6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 13f9: ldc org/bukkit/Material
        // 13fb: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 13fe: putstatic org/bukkit/Tag.ITEMS_LOGS_THAT_BURN Lorg/bukkit/Tag;
        // 1401: ldc_w "items"
        // 1404: ldc_w "mangrove_logs"
        // 1407: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 140a: ldc org/bukkit/Material
        // 140c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 140f: putstatic org/bukkit/Tag.ITEMS_MANGROVE_LOGS Lorg/bukkit/Tag;
        // 1412: ldc_w "items"
        // 1415: ldc_w "map_invisibility_equipment"
        // 1418: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 141b: ldc org/bukkit/Material
        // 141d: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1420: putstatic org/bukkit/Tag.ITEMS_MAP_INVISIBILITY_EQUIPMENT Lorg/bukkit/Tag;
        // 1423: ldc_w "items"
        // 1426: ldc_w "meat"
        // 1429: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 142c: ldc org/bukkit/Material
        // 142e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1431: putstatic org/bukkit/Tag.ITEMS_MEAT Lorg/bukkit/Tag;
        // 1434: ldc_w "items"
        // 1437: ldc_w "nautilus_bucket_food"
        // 143a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 143d: ldc org/bukkit/Material
        // 143f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1442: putstatic org/bukkit/Tag.ITEMS_NAUTILUS_BUCKET_FOOD Lorg/bukkit/Tag;
        // 1445: ldc_w "items"
        // 1448: ldc_w "nautilus_food"
        // 144b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 144e: ldc org/bukkit/Material
        // 1450: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1453: putstatic org/bukkit/Tag.ITEMS_NAUTILUS_FOOD Lorg/bukkit/Tag;
        // 1456: ldc_w "items"
        // 1459: ldc_w "nautilus_taming_items"
        // 145c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 145f: ldc org/bukkit/Material
        // 1461: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1464: putstatic org/bukkit/Tag.ITEMS_NAUTILUS_TAMING_ITEMS Lorg/bukkit/Tag;
        // 1467: ldc_w "items"
        // 146a: ldc_w "netherite_tool_materials"
        // 146d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1470: ldc org/bukkit/Material
        // 1472: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1475: putstatic org/bukkit/Tag.ITEMS_NETHERITE_TOOL_MATERIALS Lorg/bukkit/Tag;
        // 1478: ldc_w "items"
        // 147b: ldc_w "non_flammable_wood"
        // 147e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1481: ldc org/bukkit/Material
        // 1483: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1486: putstatic org/bukkit/Tag.ITEMS_NON_FLAMMABLE_WOOD Lorg/bukkit/Tag;
        // 1489: ldc_w "items"
        // 148c: ldc_w "noteblock_top_instruments"
        // 148f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1492: ldc org/bukkit/Material
        // 1494: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1497: putstatic org/bukkit/Tag.ITEMS_NOTEBLOCK_TOP_INSTRUMENTS Lorg/bukkit/Tag;
        // 149a: ldc_w "items"
        // 149d: ldc_w "oak_logs"
        // 14a0: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 14a3: ldc org/bukkit/Material
        // 14a5: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 14a8: putstatic org/bukkit/Tag.ITEMS_OAK_LOGS Lorg/bukkit/Tag;
        // 14ab: ldc_w "items"
        // 14ae: ldc_w "ocelot_food"
        // 14b1: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 14b4: ldc org/bukkit/Material
        // 14b6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 14b9: putstatic org/bukkit/Tag.ITEMS_OCELOT_FOOD Lorg/bukkit/Tag;
        // 14bc: ldc_w "items"
        // 14bf: ldc_w "pale_oak_logs"
        // 14c2: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 14c5: ldc org/bukkit/Material
        // 14c7: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 14ca: putstatic org/bukkit/Tag.ITEMS_PALE_OAK_LOGS Lorg/bukkit/Tag;
        // 14cd: ldc_w "items"
        // 14d0: ldc_w "panda_eats_from_ground"
        // 14d3: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 14d6: ldc org/bukkit/Material
        // 14d8: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 14db: putstatic org/bukkit/Tag.ITEMS_PANDA_EATS_FROM_GROUND Lorg/bukkit/Tag;
        // 14de: ldc_w "items"
        // 14e1: ldc_w "panda_food"
        // 14e4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 14e7: ldc org/bukkit/Material
        // 14e9: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 14ec: putstatic org/bukkit/Tag.ITEMS_PANDA_FOOD Lorg/bukkit/Tag;
        // 14ef: ldc_w "items"
        // 14f2: ldc_w "parrot_food"
        // 14f5: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 14f8: ldc org/bukkit/Material
        // 14fa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 14fd: putstatic org/bukkit/Tag.ITEMS_PARROT_FOOD Lorg/bukkit/Tag;
        // 1500: ldc_w "items"
        // 1503: ldc_w "parrot_poisonous_food"
        // 1506: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1509: ldc org/bukkit/Material
        // 150b: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 150e: putstatic org/bukkit/Tag.ITEMS_PARROT_POISONOUS_FOOD Lorg/bukkit/Tag;
        // 1511: ldc_w "items"
        // 1514: ldc_w "pickaxes"
        // 1517: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 151a: ldc org/bukkit/Material
        // 151c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 151f: putstatic org/bukkit/Tag.ITEMS_PICKAXES Lorg/bukkit/Tag;
        // 1522: ldc_w "items"
        // 1525: ldc_w "pig_food"
        // 1528: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 152b: ldc org/bukkit/Material
        // 152d: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1530: putstatic org/bukkit/Tag.ITEMS_PIG_FOOD Lorg/bukkit/Tag;
        // 1533: ldc_w "items"
        // 1536: ldc_w "piglin_food"
        // 1539: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 153c: ldc org/bukkit/Material
        // 153e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1541: putstatic org/bukkit/Tag.ITEMS_PIGLIN_FOOD Lorg/bukkit/Tag;
        // 1544: ldc_w "items"
        // 1547: ldc_w "piglin_loved"
        // 154a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 154d: ldc org/bukkit/Material
        // 154f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1552: putstatic org/bukkit/Tag.ITEMS_PIGLIN_LOVED Lorg/bukkit/Tag;
        // 1555: ldc_w "items"
        // 1558: ldc_w "piglin_preferred_weapons"
        // 155b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 155e: ldc org/bukkit/Material
        // 1560: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1563: putstatic org/bukkit/Tag.ITEMS_PIGLIN_PREFERRED_WEAPONS Lorg/bukkit/Tag;
        // 1566: ldc_w "items"
        // 1569: ldc_w "piglin_repellents"
        // 156c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 156f: ldc org/bukkit/Material
        // 1571: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1574: putstatic org/bukkit/Tag.ITEMS_PIGLIN_REPELLENTS Lorg/bukkit/Tag;
        // 1577: ldc_w "items"
        // 157a: ldc_w "piglin_safe_armor"
        // 157d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1580: ldc org/bukkit/Material
        // 1582: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1585: putstatic org/bukkit/Tag.ITEMS_PIGLIN_SAFE_ARMOR Lorg/bukkit/Tag;
        // 1588: ldc_w "items"
        // 158b: ldc_w "pillager_preferred_weapons"
        // 158e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1591: ldc org/bukkit/Material
        // 1593: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1596: putstatic org/bukkit/Tag.ITEMS_PILLAGER_PREFERRED_WEAPONS Lorg/bukkit/Tag;
        // 1599: ldc_w "items"
        // 159c: ldc_w "planks"
        // 159f: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 15a2: ldc org/bukkit/Material
        // 15a4: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 15a7: putstatic org/bukkit/Tag.ITEMS_PLANKS Lorg/bukkit/Tag;
        // 15aa: ldc_w "items"
        // 15ad: ldc_w "rabbit_food"
        // 15b0: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 15b3: ldc org/bukkit/Material
        // 15b5: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 15b8: putstatic org/bukkit/Tag.ITEMS_RABBIT_FOOD Lorg/bukkit/Tag;
        // 15bb: ldc_w "items"
        // 15be: ldc_w "rails"
        // 15c1: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 15c4: ldc org/bukkit/Material
        // 15c6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 15c9: putstatic org/bukkit/Tag.ITEMS_RAILS Lorg/bukkit/Tag;
        // 15cc: ldc_w "items"
        // 15cf: ldc_w "redstone_ores"
        // 15d2: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 15d5: ldc org/bukkit/Material
        // 15d7: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 15da: putstatic org/bukkit/Tag.ITEMS_REDSTONE_ORES Lorg/bukkit/Tag;
        // 15dd: ldc_w "items"
        // 15e0: ldc_w "repairs_chain_armor"
        // 15e3: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 15e6: ldc org/bukkit/Material
        // 15e8: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 15eb: putstatic org/bukkit/Tag.ITEMS_REPAIRS_CHAIN_ARMOR Lorg/bukkit/Tag;
        // 15ee: ldc_w "items"
        // 15f1: ldc_w "repairs_copper_armor"
        // 15f4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 15f7: ldc org/bukkit/Material
        // 15f9: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 15fc: putstatic org/bukkit/Tag.ITEMS_REPAIRS_COPPER_ARMOR Lorg/bukkit/Tag;
        // 15ff: ldc_w "items"
        // 1602: ldc_w "repairs_diamond_armor"
        // 1605: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1608: ldc org/bukkit/Material
        // 160a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 160d: putstatic org/bukkit/Tag.ITEMS_REPAIRS_DIAMOND_ARMOR Lorg/bukkit/Tag;
        // 1610: ldc_w "items"
        // 1613: ldc_w "repairs_gold_armor"
        // 1616: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1619: ldc org/bukkit/Material
        // 161b: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 161e: putstatic org/bukkit/Tag.ITEMS_REPAIRS_GOLD_ARMOR Lorg/bukkit/Tag;
        // 1621: ldc_w "items"
        // 1624: ldc_w "repairs_iron_armor"
        // 1627: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 162a: ldc org/bukkit/Material
        // 162c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 162f: putstatic org/bukkit/Tag.ITEMS_REPAIRS_IRON_ARMOR Lorg/bukkit/Tag;
        // 1632: ldc_w "items"
        // 1635: ldc_w "repairs_leather_armor"
        // 1638: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 163b: ldc org/bukkit/Material
        // 163d: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1640: putstatic org/bukkit/Tag.ITEMS_REPAIRS_LEATHER_ARMOR Lorg/bukkit/Tag;
        // 1643: ldc_w "items"
        // 1646: ldc_w "repairs_netherite_armor"
        // 1649: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 164c: ldc org/bukkit/Material
        // 164e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1651: putstatic org/bukkit/Tag.ITEMS_REPAIRS_NETHERITE_ARMOR Lorg/bukkit/Tag;
        // 1654: ldc_w "items"
        // 1657: ldc_w "repairs_turtle_helmet"
        // 165a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 165d: ldc org/bukkit/Material
        // 165f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1662: putstatic org/bukkit/Tag.ITEMS_REPAIRS_TURTLE_HELMET Lorg/bukkit/Tag;
        // 1665: ldc_w "items"
        // 1668: ldc_w "repairs_wolf_armor"
        // 166b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 166e: ldc org/bukkit/Material
        // 1670: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1673: putstatic org/bukkit/Tag.ITEMS_REPAIRS_WOLF_ARMOR Lorg/bukkit/Tag;
        // 1676: ldc_w "items"
        // 1679: ldc_w "sand"
        // 167c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 167f: ldc org/bukkit/Material
        // 1681: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1684: putstatic org/bukkit/Tag.ITEMS_SAND Lorg/bukkit/Tag;
        // 1687: ldc_w "items"
        // 168a: ldc_w "saplings"
        // 168d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1690: ldc org/bukkit/Material
        // 1692: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1695: putstatic org/bukkit/Tag.ITEMS_SAPLINGS Lorg/bukkit/Tag;
        // 1698: ldc_w "items"
        // 169b: ldc_w "shearable_from_copper_golem"
        // 169e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 16a1: ldc org/bukkit/Material
        // 16a3: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 16a6: putstatic org/bukkit/Tag.ITEMS_SHEARABLE_FROM_COPPER_GOLEM Lorg/bukkit/Tag;
        // 16a9: ldc_w "items"
        // 16ac: ldc_w "sheep_food"
        // 16af: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 16b2: ldc org/bukkit/Material
        // 16b4: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 16b7: putstatic org/bukkit/Tag.ITEMS_SHEEP_FOOD Lorg/bukkit/Tag;
        // 16ba: ldc_w "items"
        // 16bd: ldc_w "shovels"
        // 16c0: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 16c3: ldc org/bukkit/Material
        // 16c5: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 16c8: putstatic org/bukkit/Tag.ITEMS_SHOVELS Lorg/bukkit/Tag;
        // 16cb: ldc_w "items"
        // 16ce: ldc_w "shulker_boxes"
        // 16d1: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 16d4: ldc org/bukkit/Material
        // 16d6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 16d9: putstatic org/bukkit/Tag.ITEMS_SHULKER_BOXES Lorg/bukkit/Tag;
        // 16dc: ldc_w "items"
        // 16df: ldc_w "signs"
        // 16e2: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 16e5: ldc org/bukkit/Material
        // 16e7: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 16ea: putstatic org/bukkit/Tag.ITEMS_SIGNS Lorg/bukkit/Tag;
        // 16ed: ldc_w "items"
        // 16f0: ldc_w "skeleton_preferred_weapons"
        // 16f3: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 16f6: ldc org/bukkit/Material
        // 16f8: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 16fb: putstatic org/bukkit/Tag.ITEMS_SKELETON_PREFERRED_WEAPONS Lorg/bukkit/Tag;
        // 16fe: ldc_w "items"
        // 1701: ldc_w "skulls"
        // 1704: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1707: ldc org/bukkit/Material
        // 1709: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 170c: putstatic org/bukkit/Tag.ITEMS_SKULLS Lorg/bukkit/Tag;
        // 170f: ldc_w "items"
        // 1712: ldc_w "slabs"
        // 1715: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1718: ldc org/bukkit/Material
        // 171a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 171d: putstatic org/bukkit/Tag.ITEMS_SLABS Lorg/bukkit/Tag;
        // 1720: ldc_w "items"
        // 1723: ldc_w "small_flowers"
        // 1726: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1729: ldc org/bukkit/Material
        // 172b: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 172e: putstatic org/bukkit/Tag.ITEMS_SMALL_FLOWERS Lorg/bukkit/Tag;
        // 1731: ldc_w "items"
        // 1734: ldc_w "smelts_to_glass"
        // 1737: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 173a: ldc org/bukkit/Material
        // 173c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 173f: putstatic org/bukkit/Tag.ITEMS_SMELTS_TO_GLASS Lorg/bukkit/Tag;
        // 1742: ldc_w "items"
        // 1745: ldc_w "sniffer_food"
        // 1748: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 174b: ldc org/bukkit/Material
        // 174d: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1750: putstatic org/bukkit/Tag.ITEMS_SNIFFER_FOOD Lorg/bukkit/Tag;
        // 1753: ldc_w "items"
        // 1756: ldc_w "soul_fire_base_blocks"
        // 1759: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 175c: ldc org/bukkit/Material
        // 175e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1761: putstatic org/bukkit/Tag.ITEMS_SOUL_FIRE_BASE_BLOCKS Lorg/bukkit/Tag;
        // 1764: ldc_w "items"
        // 1767: ldc_w "spears"
        // 176a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 176d: ldc org/bukkit/Material
        // 176f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1772: putstatic org/bukkit/Tag.ITEMS_SPEARS Lorg/bukkit/Tag;
        // 1775: ldc_w "items"
        // 1778: ldc_w "spruce_logs"
        // 177b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 177e: ldc org/bukkit/Material
        // 1780: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1783: putstatic org/bukkit/Tag.ITEMS_SPRUCE_LOGS Lorg/bukkit/Tag;
        // 1786: ldc_w "items"
        // 1789: ldc_w "stairs"
        // 178c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 178f: ldc org/bukkit/Material
        // 1791: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1794: putstatic org/bukkit/Tag.ITEMS_STAIRS Lorg/bukkit/Tag;
        // 1797: ldc_w "items"
        // 179a: ldc_w "stone_bricks"
        // 179d: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 17a0: ldc org/bukkit/Material
        // 17a2: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 17a5: putstatic org/bukkit/Tag.ITEMS_STONE_BRICKS Lorg/bukkit/Tag;
        // 17a8: ldc_w "items"
        // 17ab: ldc_w "stone_buttons"
        // 17ae: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 17b1: ldc org/bukkit/Material
        // 17b3: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 17b6: putstatic org/bukkit/Tag.ITEMS_STONE_BUTTONS Lorg/bukkit/Tag;
        // 17b9: ldc_w "items"
        // 17bc: ldc_w "stone_crafting_materials"
        // 17bf: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 17c2: ldc org/bukkit/Material
        // 17c4: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 17c7: putstatic org/bukkit/Tag.ITEMS_STONE_CRAFTING_MATERIALS Lorg/bukkit/Tag;
        // 17ca: ldc_w "items"
        // 17cd: ldc_w "stone_tool_materials"
        // 17d0: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 17d3: ldc org/bukkit/Material
        // 17d5: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 17d8: putstatic org/bukkit/Tag.ITEMS_STONE_TOOL_MATERIALS Lorg/bukkit/Tag;
        // 17db: ldc_w "items"
        // 17de: ldc_w "strider_food"
        // 17e1: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 17e4: ldc org/bukkit/Material
        // 17e6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 17e9: putstatic org/bukkit/Tag.ITEMS_STRIDER_FOOD Lorg/bukkit/Tag;
        // 17ec: ldc_w "items"
        // 17ef: ldc_w "strider_tempt_items"
        // 17f2: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 17f5: ldc org/bukkit/Material
        // 17f7: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 17fa: putstatic org/bukkit/Tag.ITEMS_STRIDER_TEMPT_ITEMS Lorg/bukkit/Tag;
        // 17fd: ldc_w "items"
        // 1800: ldc_w "swords"
        // 1803: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1806: ldc org/bukkit/Material
        // 1808: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 180b: putstatic org/bukkit/Tag.ITEMS_SWORDS Lorg/bukkit/Tag;
        // 180e: ldc_w "items"
        // 1811: ldc_w "terracotta"
        // 1814: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1817: ldc org/bukkit/Material
        // 1819: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 181c: putstatic org/bukkit/Tag.ITEMS_TERRACOTTA Lorg/bukkit/Tag;
        // 181f: ldc_w "items"
        // 1822: ldc_w "trapdoors"
        // 1825: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1828: ldc org/bukkit/Material
        // 182a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 182d: putstatic org/bukkit/Tag.ITEMS_TRAPDOORS Lorg/bukkit/Tag;
        // 1830: ldc_w "items"
        // 1833: ldc_w "trim_materials"
        // 1836: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1839: ldc org/bukkit/Material
        // 183b: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 183e: putstatic org/bukkit/Tag.ITEMS_TRIM_MATERIALS Lorg/bukkit/Tag;
        // 1841: ldc_w "items"
        // 1844: ldc_w "trimmable_armor"
        // 1847: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 184a: ldc org/bukkit/Material
        // 184c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 184f: putstatic org/bukkit/Tag.ITEMS_TRIMMABLE_ARMOR Lorg/bukkit/Tag;
        // 1852: ldc_w "items"
        // 1855: ldc_w "turtle_food"
        // 1858: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 185b: ldc org/bukkit/Material
        // 185d: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1860: putstatic org/bukkit/Tag.ITEMS_TURTLE_FOOD Lorg/bukkit/Tag;
        // 1863: ldc_w "items"
        // 1866: ldc_w "villager_picks_up"
        // 1869: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 186c: ldc org/bukkit/Material
        // 186e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1871: putstatic org/bukkit/Tag.ITEMS_VILLAGER_PICKS_UP Lorg/bukkit/Tag;
        // 1874: ldc_w "items"
        // 1877: ldc_w "villager_plantable_seeds"
        // 187a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 187d: ldc org/bukkit/Material
        // 187f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1882: putstatic org/bukkit/Tag.ITEMS_VILLAGER_PLANTABLE_SEEDS Lorg/bukkit/Tag;
        // 1885: ldc_w "items"
        // 1888: ldc_w "walls"
        // 188b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 188e: ldc org/bukkit/Material
        // 1890: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1893: putstatic org/bukkit/Tag.ITEMS_WALLS Lorg/bukkit/Tag;
        // 1896: ldc_w "items"
        // 1899: ldc_w "warped_stems"
        // 189c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 189f: ldc org/bukkit/Material
        // 18a1: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 18a4: putstatic org/bukkit/Tag.ITEMS_WARPED_STEMS Lorg/bukkit/Tag;
        // 18a7: ldc_w "items"
        // 18aa: ldc_w "wart_blocks"
        // 18ad: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 18b0: ldc org/bukkit/Material
        // 18b2: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 18b5: putstatic org/bukkit/Tag.ITEMS_WART_BLOCKS Lorg/bukkit/Tag;
        // 18b8: ldc_w "items"
        // 18bb: ldc_w "wither_skeleton_disliked_weapons"
        // 18be: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 18c1: ldc org/bukkit/Material
        // 18c3: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 18c6: putstatic org/bukkit/Tag.ITEMS_WITHER_SKELETON_DISLIKED_WEAPONS Lorg/bukkit/Tag;
        // 18c9: ldc_w "items"
        // 18cc: ldc_w "wolf_food"
        // 18cf: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 18d2: ldc org/bukkit/Material
        // 18d4: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 18d7: putstatic org/bukkit/Tag.ITEMS_WOLF_FOOD Lorg/bukkit/Tag;
        // 18da: ldc_w "items"
        // 18dd: ldc_w "wooden_buttons"
        // 18e0: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 18e3: ldc org/bukkit/Material
        // 18e5: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 18e8: putstatic org/bukkit/Tag.ITEMS_WOODEN_BUTTONS Lorg/bukkit/Tag;
        // 18eb: ldc_w "items"
        // 18ee: ldc_w "wooden_doors"
        // 18f1: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 18f4: ldc org/bukkit/Material
        // 18f6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 18f9: putstatic org/bukkit/Tag.ITEMS_WOODEN_DOORS Lorg/bukkit/Tag;
        // 18fc: ldc_w "items"
        // 18ff: ldc_w "wooden_fences"
        // 1902: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1905: ldc org/bukkit/Material
        // 1907: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 190a: putstatic org/bukkit/Tag.ITEMS_WOODEN_FENCES Lorg/bukkit/Tag;
        // 190d: ldc_w "items"
        // 1910: ldc_w "wooden_pressure_plates"
        // 1913: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1916: ldc org/bukkit/Material
        // 1918: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 191b: putstatic org/bukkit/Tag.ITEMS_WOODEN_PRESSURE_PLATES Lorg/bukkit/Tag;
        // 191e: ldc_w "items"
        // 1921: ldc_w "wooden_shelves"
        // 1924: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1927: ldc org/bukkit/Material
        // 1929: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 192c: putstatic org/bukkit/Tag.ITEMS_WOODEN_SHELVES Lorg/bukkit/Tag;
        // 192f: ldc_w "items"
        // 1932: ldc_w "wooden_slabs"
        // 1935: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1938: ldc org/bukkit/Material
        // 193a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 193d: putstatic org/bukkit/Tag.ITEMS_WOODEN_SLABS Lorg/bukkit/Tag;
        // 1940: ldc_w "items"
        // 1943: ldc_w "wooden_stairs"
        // 1946: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1949: ldc org/bukkit/Material
        // 194b: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 194e: putstatic org/bukkit/Tag.ITEMS_WOODEN_STAIRS Lorg/bukkit/Tag;
        // 1951: ldc_w "items"
        // 1954: ldc_w "wooden_tool_materials"
        // 1957: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 195a: ldc org/bukkit/Material
        // 195c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 195f: putstatic org/bukkit/Tag.ITEMS_WOODEN_TOOL_MATERIALS Lorg/bukkit/Tag;
        // 1962: ldc_w "items"
        // 1965: ldc_w "wooden_trapdoors"
        // 1968: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 196b: ldc org/bukkit/Material
        // 196d: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1970: putstatic org/bukkit/Tag.ITEMS_WOODEN_TRAPDOORS Lorg/bukkit/Tag;
        // 1973: ldc_w "items"
        // 1976: ldc_w "wool"
        // 1979: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 197c: ldc org/bukkit/Material
        // 197e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1981: putstatic org/bukkit/Tag.ITEMS_WOOL Lorg/bukkit/Tag;
        // 1984: ldc_w "items"
        // 1987: ldc_w "wool_carpets"
        // 198a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 198d: ldc org/bukkit/Material
        // 198f: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1992: putstatic org/bukkit/Tag.ITEMS_WOOL_CARPETS Lorg/bukkit/Tag;
        // 1995: ldc_w "items"
        // 1998: ldc_w "zombie_horse_food"
        // 199b: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 199e: ldc org/bukkit/Material
        // 19a0: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 19a3: putstatic org/bukkit/Tag.ITEMS_ZOMBIE_HORSE_FOOD Lorg/bukkit/Tag;
        // 19a6: ldc_w "fluids"
        // 19a9: ldc_w "lava"
        // 19ac: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 19af: ldc_w org/bukkit/Fluid
        // 19b2: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 19b5: putstatic org/bukkit/Tag.FLUIDS_LAVA Lorg/bukkit/Tag;
        // 19b8: ldc_w "fluids"
        // 19bb: ldc_w "water"
        // 19be: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 19c1: ldc_w org/bukkit/Fluid
        // 19c4: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 19c7: putstatic org/bukkit/Tag.FLUIDS_WATER Lorg/bukkit/Tag;
        // 19ca: ldc_w "entity_types"
        // 19cd: ldc_w "accepts_iron_golem_gift"
        // 19d0: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 19d3: ldc_w org/bukkit/entity/EntityType
        // 19d6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 19d9: putstatic org/bukkit/Tag.ENTITY_TYPES_ACCEPTS_IRON_GOLEM_GIFT Lorg/bukkit/Tag;
        // 19dc: ldc_w "entity_types"
        // 19df: ldc_w "aquatic"
        // 19e2: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 19e5: ldc_w org/bukkit/entity/EntityType
        // 19e8: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 19eb: putstatic org/bukkit/Tag.ENTITY_TYPES_AQUATIC Lorg/bukkit/Tag;
        // 19ee: ldc_w "entity_types"
        // 19f1: ldc_w "arrows"
        // 19f4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 19f7: ldc_w org/bukkit/entity/EntityType
        // 19fa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 19fd: putstatic org/bukkit/Tag.ENTITY_TYPES_ARROWS Lorg/bukkit/Tag;
        // 1a00: ldc_w "entity_types"
        // 1a03: ldc_w "arthropod"
        // 1a06: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1a09: ldc_w org/bukkit/entity/EntityType
        // 1a0c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1a0f: putstatic org/bukkit/Tag.ENTITY_TYPES_ARTHROPOD Lorg/bukkit/Tag;
        // 1a12: ldc_w "entity_types"
        // 1a15: ldc_w "axolotl_always_hostiles"
        // 1a18: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1a1b: ldc_w org/bukkit/entity/EntityType
        // 1a1e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1a21: putstatic org/bukkit/Tag.ENTITY_TYPES_AXOLOTL_ALWAYS_HOSTILES Lorg/bukkit/Tag;
        // 1a24: ldc_w "entity_types"
        // 1a27: ldc_w "axolotl_hunt_targets"
        // 1a2a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1a2d: ldc_w org/bukkit/entity/EntityType
        // 1a30: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1a33: putstatic org/bukkit/Tag.ENTITY_TYPES_AXOLOTL_HUNT_TARGETS Lorg/bukkit/Tag;
        // 1a36: ldc_w "entity_types"
        // 1a39: ldc_w "beehive_inhabitors"
        // 1a3c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1a3f: ldc_w org/bukkit/entity/EntityType
        // 1a42: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1a45: putstatic org/bukkit/Tag.ENTITY_TYPES_BEEHIVE_INHABITORS Lorg/bukkit/Tag;
        // 1a48: ldc_w "entity_types"
        // 1a4b: ldc_w "boat"
        // 1a4e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1a51: ldc_w org/bukkit/entity/EntityType
        // 1a54: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1a57: putstatic org/bukkit/Tag.ENTITY_TYPES_BOAT Lorg/bukkit/Tag;
        // 1a5a: ldc_w "entity_types"
        // 1a5d: ldc_w "burn_in_daylight"
        // 1a60: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1a63: ldc_w org/bukkit/entity/EntityType
        // 1a66: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1a69: putstatic org/bukkit/Tag.ENTITY_TYPES_BURN_IN_DAYLIGHT Lorg/bukkit/Tag;
        // 1a6c: ldc_w "entity_types"
        // 1a6f: ldc_w "can_breathe_under_water"
        // 1a72: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1a75: ldc_w org/bukkit/entity/EntityType
        // 1a78: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1a7b: putstatic org/bukkit/Tag.ENTITY_TYPES_CAN_BREATHE_UNDER_WATER Lorg/bukkit/Tag;
        // 1a7e: ldc_w "entity_types"
        // 1a81: ldc_w "can_equip_harness"
        // 1a84: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1a87: ldc_w org/bukkit/entity/EntityType
        // 1a8a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1a8d: putstatic org/bukkit/Tag.ENTITY_TYPES_CAN_EQUIP_HARNESS Lorg/bukkit/Tag;
        // 1a90: ldc_w "entity_types"
        // 1a93: ldc_w "can_equip_saddle"
        // 1a96: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1a99: ldc_w org/bukkit/entity/EntityType
        // 1a9c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1a9f: putstatic org/bukkit/Tag.ENTITY_TYPES_CAN_EQUIP_SADDLE Lorg/bukkit/Tag;
        // 1aa2: ldc_w "entity_types"
        // 1aa5: ldc_w "can_float_while_ridden"
        // 1aa8: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1aab: ldc_w org/bukkit/entity/EntityType
        // 1aae: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1ab1: putstatic org/bukkit/Tag.ENTITY_TYPES_CAN_FLOAT_WHILE_RIDDEN Lorg/bukkit/Tag;
        // 1ab4: ldc_w "entity_types"
        // 1ab7: ldc_w "can_turn_in_boats"
        // 1aba: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1abd: ldc_w org/bukkit/entity/EntityType
        // 1ac0: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1ac3: putstatic org/bukkit/Tag.ENTITY_TYPES_CAN_TURN_IN_BOATS Lorg/bukkit/Tag;
        // 1ac6: ldc_w "entity_types"
        // 1ac9: ldc_w "can_wear_horse_armor"
        // 1acc: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1acf: ldc_w org/bukkit/entity/EntityType
        // 1ad2: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1ad5: putstatic org/bukkit/Tag.ENTITY_TYPES_CAN_WEAR_HORSE_ARMOR Lorg/bukkit/Tag;
        // 1ad8: ldc_w "entity_types"
        // 1adb: ldc_w "can_wear_nautilus_armor"
        // 1ade: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1ae1: ldc_w org/bukkit/entity/EntityType
        // 1ae4: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1ae7: putstatic org/bukkit/Tag.ENTITY_TYPES_CAN_WEAR_NAUTILUS_ARMOR Lorg/bukkit/Tag;
        // 1aea: ldc_w "entity_types"
        // 1aed: ldc_w "candidate_for_iron_golem_gift"
        // 1af0: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1af3: ldc_w org/bukkit/entity/EntityType
        // 1af6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1af9: putstatic org/bukkit/Tag.ENTITY_TYPES_CANDIDATE_FOR_IRON_GOLEM_GIFT Lorg/bukkit/Tag;
        // 1afc: ldc_w "entity_types"
        // 1aff: ldc_w "cannot_be_pushed_onto_boats"
        // 1b02: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1b05: ldc_w org/bukkit/entity/EntityType
        // 1b08: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1b0b: putstatic org/bukkit/Tag.ENTITY_TYPES_CANNOT_BE_PUSHED_ONTO_BOATS Lorg/bukkit/Tag;
        // 1b0e: ldc_w "entity_types"
        // 1b11: ldc_w "deflects_projectiles"
        // 1b14: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1b17: ldc_w org/bukkit/entity/EntityType
        // 1b1a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1b1d: putstatic org/bukkit/Tag.ENTITY_TYPES_DEFLECTS_PROJECTILES Lorg/bukkit/Tag;
        // 1b20: ldc_w "entity_types"
        // 1b23: ldc_w "dismounts_underwater"
        // 1b26: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1b29: ldc_w org/bukkit/entity/EntityType
        // 1b2c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1b2f: putstatic org/bukkit/Tag.ENTITY_TYPES_DISMOUNTS_UNDERWATER Lorg/bukkit/Tag;
        // 1b32: ldc_w "entity_types"
        // 1b35: ldc_w "fall_damage_immune"
        // 1b38: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1b3b: ldc_w org/bukkit/entity/EntityType
        // 1b3e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1b41: putstatic org/bukkit/Tag.ENTITY_TYPES_FALL_DAMAGE_IMMUNE Lorg/bukkit/Tag;
        // 1b44: ldc_w "entity_types"
        // 1b47: ldc_w "followable_friendly_mobs"
        // 1b4a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1b4d: ldc_w org/bukkit/entity/EntityType
        // 1b50: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1b53: putstatic org/bukkit/Tag.ENTITY_TYPES_FOLLOWABLE_FRIENDLY_MOBS Lorg/bukkit/Tag;
        // 1b56: ldc_w "entity_types"
        // 1b59: ldc_w "freeze_hurts_extra_types"
        // 1b5c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1b5f: ldc_w org/bukkit/entity/EntityType
        // 1b62: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1b65: putstatic org/bukkit/Tag.ENTITY_TYPES_FREEZE_HURTS_EXTRA_TYPES Lorg/bukkit/Tag;
        // 1b68: ldc_w "entity_types"
        // 1b6b: ldc_w "freeze_immune_entity_types"
        // 1b6e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1b71: ldc_w org/bukkit/entity/EntityType
        // 1b74: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1b77: putstatic org/bukkit/Tag.ENTITY_TYPES_FREEZE_IMMUNE_ENTITY_TYPES Lorg/bukkit/Tag;
        // 1b7a: ldc_w "entity_types"
        // 1b7d: ldc_w "frog_food"
        // 1b80: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1b83: ldc_w org/bukkit/entity/EntityType
        // 1b86: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1b89: putstatic org/bukkit/Tag.ENTITY_TYPES_FROG_FOOD Lorg/bukkit/Tag;
        // 1b8c: ldc_w "entity_types"
        // 1b8f: ldc_w "ignores_poison_and_regen"
        // 1b92: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1b95: ldc_w org/bukkit/entity/EntityType
        // 1b98: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1b9b: putstatic org/bukkit/Tag.ENTITY_TYPES_IGNORES_POISON_AND_REGEN Lorg/bukkit/Tag;
        // 1b9e: ldc_w "entity_types"
        // 1ba1: ldc_w "illager"
        // 1ba4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1ba7: ldc_w org/bukkit/entity/EntityType
        // 1baa: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1bad: putstatic org/bukkit/Tag.ENTITY_TYPES_ILLAGER Lorg/bukkit/Tag;
        // 1bb0: ldc_w "entity_types"
        // 1bb3: ldc_w "illager_friends"
        // 1bb6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1bb9: ldc_w org/bukkit/entity/EntityType
        // 1bbc: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1bbf: putstatic org/bukkit/Tag.ENTITY_TYPES_ILLAGER_FRIENDS Lorg/bukkit/Tag;
        // 1bc2: ldc_w "entity_types"
        // 1bc5: ldc_w "immune_to_infested"
        // 1bc8: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1bcb: ldc_w org/bukkit/entity/EntityType
        // 1bce: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1bd1: putstatic org/bukkit/Tag.ENTITY_TYPES_IMMUNE_TO_INFESTED Lorg/bukkit/Tag;
        // 1bd4: ldc_w "entity_types"
        // 1bd7: ldc_w "immune_to_oozing"
        // 1bda: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1bdd: ldc_w org/bukkit/entity/EntityType
        // 1be0: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1be3: putstatic org/bukkit/Tag.ENTITY_TYPES_IMMUNE_TO_OOZING Lorg/bukkit/Tag;
        // 1be6: ldc_w "entity_types"
        // 1be9: ldc_w "impact_projectiles"
        // 1bec: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1bef: ldc_w org/bukkit/entity/EntityType
        // 1bf2: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1bf5: putstatic org/bukkit/Tag.ENTITY_TYPES_IMPACT_PROJECTILES Lorg/bukkit/Tag;
        // 1bf8: ldc_w "entity_types"
        // 1bfb: ldc_w "inverted_healing_and_harm"
        // 1bfe: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1c01: ldc_w org/bukkit/entity/EntityType
        // 1c04: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1c07: putstatic org/bukkit/Tag.ENTITY_TYPES_INVERTED_HEALING_AND_HARM Lorg/bukkit/Tag;
        // 1c0a: ldc_w "entity_types"
        // 1c0d: ldc_w "nautilus_hostiles"
        // 1c10: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1c13: ldc_w org/bukkit/entity/EntityType
        // 1c16: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1c19: putstatic org/bukkit/Tag.ENTITY_TYPES_NAUTILUS_HOSTILES Lorg/bukkit/Tag;
        // 1c1c: ldc_w "entity_types"
        // 1c1f: ldc_w "no_anger_from_wind_charge"
        // 1c22: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1c25: ldc_w org/bukkit/entity/EntityType
        // 1c28: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1c2b: putstatic org/bukkit/Tag.ENTITY_TYPES_NO_ANGER_FROM_WIND_CHARGE Lorg/bukkit/Tag;
        // 1c2e: ldc_w "entity_types"
        // 1c31: ldc_w "non_controlling_rider"
        // 1c34: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1c37: ldc_w org/bukkit/entity/EntityType
        // 1c3a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1c3d: putstatic org/bukkit/Tag.ENTITY_TYPES_NON_CONTROLLING_RIDER Lorg/bukkit/Tag;
        // 1c40: ldc_w "entity_types"
        // 1c43: ldc_w "not_scary_for_pufferfish"
        // 1c46: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1c49: ldc_w org/bukkit/entity/EntityType
        // 1c4c: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1c4f: putstatic org/bukkit/Tag.ENTITY_TYPES_NOT_SCARY_FOR_PUFFERFISH Lorg/bukkit/Tag;
        // 1c52: ldc_w "entity_types"
        // 1c55: ldc_w "powder_snow_walkable_mobs"
        // 1c58: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1c5b: ldc_w org/bukkit/entity/EntityType
        // 1c5e: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1c61: putstatic org/bukkit/Tag.ENTITY_TYPES_POWDER_SNOW_WALKABLE_MOBS Lorg/bukkit/Tag;
        // 1c64: ldc_w "entity_types"
        // 1c67: ldc_w "raiders"
        // 1c6a: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1c6d: ldc_w org/bukkit/entity/EntityType
        // 1c70: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1c73: putstatic org/bukkit/Tag.ENTITY_TYPES_RAIDERS Lorg/bukkit/Tag;
        // 1c76: ldc_w "entity_types"
        // 1c79: ldc_w "redirectable_projectile"
        // 1c7c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1c7f: ldc_w org/bukkit/entity/EntityType
        // 1c82: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1c85: putstatic org/bukkit/Tag.ENTITY_TYPES_REDIRECTABLE_PROJECTILE Lorg/bukkit/Tag;
        // 1c88: ldc_w "entity_types"
        // 1c8b: ldc_w "sensitive_to_bane_of_arthropods"
        // 1c8e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1c91: ldc_w org/bukkit/entity/EntityType
        // 1c94: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1c97: putstatic org/bukkit/Tag.ENTITY_TYPES_SENSITIVE_TO_BANE_OF_ARTHROPODS Lorg/bukkit/Tag;
        // 1c9a: ldc_w "entity_types"
        // 1c9d: ldc_w "sensitive_to_impaling"
        // 1ca0: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1ca3: ldc_w org/bukkit/entity/EntityType
        // 1ca6: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1ca9: putstatic org/bukkit/Tag.ENTITY_TYPES_SENSITIVE_TO_IMPALING Lorg/bukkit/Tag;
        // 1cac: ldc_w "entity_types"
        // 1caf: ldc_w "sensitive_to_smite"
        // 1cb2: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1cb5: ldc_w org/bukkit/entity/EntityType
        // 1cb8: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1cbb: putstatic org/bukkit/Tag.ENTITY_TYPES_SENSITIVE_TO_SMITE Lorg/bukkit/Tag;
        // 1cbe: ldc_w "entity_types"
        // 1cc1: ldc_w "skeletons"
        // 1cc4: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1cc7: ldc_w org/bukkit/entity/EntityType
        // 1cca: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1ccd: putstatic org/bukkit/Tag.ENTITY_TYPES_SKELETONS Lorg/bukkit/Tag;
        // 1cd0: ldc_w "entity_types"
        // 1cd3: ldc_w "undead"
        // 1cd6: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1cd9: ldc_w org/bukkit/entity/EntityType
        // 1cdc: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1cdf: putstatic org/bukkit/Tag.ENTITY_TYPES_UNDEAD Lorg/bukkit/Tag;
        // 1ce2: ldc_w "entity_types"
        // 1ce5: ldc_w "wither_friends"
        // 1ce8: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1ceb: ldc_w org/bukkit/entity/EntityType
        // 1cee: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1cf1: putstatic org/bukkit/Tag.ENTITY_TYPES_WITHER_FRIENDS Lorg/bukkit/Tag;
        // 1cf4: ldc_w "entity_types"
        // 1cf7: ldc_w "zombies"
        // 1cfa: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1cfd: ldc_w org/bukkit/entity/EntityType
        // 1d00: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1d03: putstatic org/bukkit/Tag.ENTITY_TYPES_ZOMBIES Lorg/bukkit/Tag;
        // 1d06: ldc_w "game_events"
        // 1d09: ldc_w "allay_can_listen"
        // 1d0c: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1d0f: ldc_w org/bukkit/GameEvent
        // 1d12: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1d15: putstatic org/bukkit/Tag.GAME_EVENT_ALLAY_CAN_LISTEN Lorg/bukkit/Tag;
        // 1d18: ldc_w "game_events"
        // 1d1b: ldc_w "ignore_vibrations_sneaking"
        // 1d1e: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1d21: ldc_w org/bukkit/GameEvent
        // 1d24: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1d27: putstatic org/bukkit/Tag.GAME_EVENT_IGNORE_VIBRATIONS_SNEAKING Lorg/bukkit/Tag;
        // 1d2a: ldc_w "game_events"
        // 1d2d: ldc_w "shrieker_can_listen"
        // 1d30: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1d33: ldc_w org/bukkit/GameEvent
        // 1d36: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1d39: putstatic org/bukkit/Tag.GAME_EVENT_SHRIEKER_CAN_LISTEN Lorg/bukkit/Tag;
        // 1d3c: ldc_w "game_events"
        // 1d3f: ldc_w "vibrations"
        // 1d42: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1d45: ldc_w org/bukkit/GameEvent
        // 1d48: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1d4b: putstatic org/bukkit/Tag.GAME_EVENT_VIBRATIONS Lorg/bukkit/Tag;
        // 1d4e: ldc_w "game_events"
        // 1d51: ldc_w "warden_can_listen"
        // 1d54: invokestatic org/bukkit/NamespacedKey.minecraft (Ljava/lang/String;)Lorg/bukkit/NamespacedKey;
        // 1d57: ldc_w org/bukkit/GameEvent
        // 1d5a: invokestatic org/bukkit/Bukkit.getTag (Ljava/lang/String;Lorg/bukkit/NamespacedKey;Ljava/lang/Class;)Lorg/bukkit/Tag;
        // 1d5d: putstatic org/bukkit/Tag.GAME_EVENT_WARDEN_CAN_LISTEN Lorg/bukkit/Tag;
        // 1d60: getstatic org/bukkit/Tag.WOOL_CARPETS Lorg/bukkit/Tag;
        // 1d63: putstatic org/bukkit/Tag.CARPETS Lorg/bukkit/Tag;
        // 1d66: getstatic org/bukkit/Tag.DRY_VEGETATION_MAY_PLACE_ON Lorg/bukkit/Tag;
        // 1d69: putstatic org/bukkit/Tag.DEAD_BUSH_MAY_PLACE_ON Lorg/bukkit/Tag;
        // 1d6c: getstatic org/bukkit/Tag.TRIGGERS_AMBIENT_DESERT_DRY_VEGETATION_BLOCK_SOUNDS Lorg/bukkit/Tag;
        // 1d6f: putstatic org/bukkit/Tag.PLAYS_AMBIENT_DESERT_BLOCK_SOUNDS Lorg/bukkit/Tag;
        // 1d72: getstatic org/bukkit/Tag.DRIPSTONE_REPLACEABLE_BLOCKS Lorg/bukkit/Tag;
        // 1d75: putstatic org/bukkit/Tag.DRIPSTONE_REPLACEABLE Lorg/bukkit/Tag;
        // 1d78: getstatic org/bukkit/Tag.ITEMS_PIGLIN_FOOD Lorg/bukkit/Tag;
        // 1d7b: putstatic org/bukkit/Tag.PIGLIN_FOOD Lorg/bukkit/Tag;
        // 1d7e: getstatic org/bukkit/Tag.ITEMS_FOX_FOOD Lorg/bukkit/Tag;
        // 1d81: putstatic org/bukkit/Tag.FOX_FOOD Lorg/bukkit/Tag;
        // 1d84: getstatic org/bukkit/Tag.ITEMS_STONE_CRAFTING_MATERIALS Lorg/bukkit/Tag;
        // 1d87: putstatic org/bukkit/Tag.ITEMS_FURNACE_MATERIALS Lorg/bukkit/Tag;
        // 1d8a: getstatic org/bukkit/Tag.ITEMS_NOTEBLOCK_TOP_INSTRUMENTS Lorg/bukkit/Tag;
        // 1d8d: putstatic org/bukkit/Tag.ITEMS_NOTE_BLOCK_TOP_INSTRUMENTS Lorg/bukkit/Tag;
        // 1d90: getstatic org/bukkit/Tag.ITEMS_BREAKS_DECORATED_POTS Lorg/bukkit/Tag;
        // 1d93: putstatic org/bukkit/Tag.ITEMS_TOOLS Lorg/bukkit/Tag;
        // 1d96: getstatic org/bukkit/Tag.ITEMS_AXOLOTL_FOOD Lorg/bukkit/Tag;
        // 1d99: putstatic org/bukkit/Tag.AXOLOTL_TEMPT_ITEMS Lorg/bukkit/Tag;
        // 1d9c: getstatic org/bukkit/Tag.ENTITY_TYPES_DEFLECTS_PROJECTILES Lorg/bukkit/Tag;
        // 1d9f: putstatic org/bukkit/Tag.ENTITY_TYPES_DEFLECTS_ARROWS Lorg/bukkit/Tag;
        // 1da2: return
    }
}
