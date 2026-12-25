package com.destroystokyo.paper;

import java.util.Objects;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;

public class MaterialTags {
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag ARROWS = replacedBy(Tag.ITEMS_ARROWS);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag BEDS = replacedBy(Tag.BEDS);
    public static final MaterialSetTag BUCKETS = new MaterialSetTag(keyFor("buckets")).endsWith("BUCKET").ensureSize("BUCKETS", 11).lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag COALS = replacedBy(Tag.ITEMS_COALS);
    public static final MaterialSetTag COBBLESTONE_WALLS = new MaterialSetTag(keyFor("cobblestone_walls"))
        .endsWith("COBBLESTONE_WALL")
        .ensureSize("COBBLESTONE_WALLS", 2)
        .lock();
    public static final MaterialSetTag COBBLESTONES = new MaterialSetTag(keyFor("cobblestones")).add(Material.COBBLESTONE, Material.MOSSY_COBBLESTONE).lock();
    public static final MaterialSetTag CONCRETES = new MaterialSetTag(keyFor("concretes")).endsWith("_CONCRETE").ensureSize("CONCRETES", 16).lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag CONCRETE_POWDER = replacedBy(Tag.CONCRETE_POWDER);
    public static final MaterialSetTag COOKED_FISH = new MaterialSetTag(keyFor("cooked_fish")).add(Material.COOKED_COD, Material.COOKED_SALMON).lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag DOORS = replacedBy(Tag.DOORS);
    public static final MaterialSetTag DYES = new MaterialSetTag(keyFor("dyes")).endsWith("_DYE").ensureSize("DYES", 16).lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag FENCE_GATES = replacedBy(Tag.FENCE_GATES);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag FENCES = replacedBy(Tag.FENCES);
    public static final MaterialSetTag FISH_BUCKETS = new MaterialSetTag(keyFor("fish_buckets"))
        .add(Material.COD_BUCKET, Material.PUFFERFISH_BUCKET, Material.SALMON_BUCKET, Material.TROPICAL_FISH_BUCKET)
        .lock();
    public static final MaterialSetTag GLASS = new MaterialSetTag(keyFor("glass")).endsWith("_GLASS").add(Material.GLASS).ensureSize("GLASS", 18).lock();
    public static final MaterialSetTag GLASS_PANES = new MaterialSetTag(keyFor("glass_panes")).endsWith("GLASS_PANE").ensureSize("GLASS_PANES", 17).lock();
    public static final MaterialSetTag GLAZED_TERRACOTTA = new MaterialSetTag(keyFor("glazed_terracotta"))
        .endsWith("GLAZED_TERRACOTTA")
        .ensureSize("GLAZED_TERRACOTTA", 16)
        .lock();
    public static final MaterialSetTag STAINED_TERRACOTTA = new MaterialSetTag(keyFor("stained_terracotta"))
        .endsWith("TERRACOTTA")
        .not(Material.TERRACOTTA)
        .notEndsWith("GLAZED_TERRACOTTA")
        .ensureSize("STAINED_TERRACOTTA", 16)
        .lock();
    public static final MaterialSetTag TERRACOTTA = new MaterialSetTag(keyFor("terracotta")).endsWith("TERRACOTTA").ensureSize("TERRACOTTA", 33).lock();
    public static final MaterialSetTag GOLDEN_APPLES = new MaterialSetTag(keyFor("golden_apples"))
        .endsWith("GOLDEN_APPLE")
        .ensureSize("GOLDEN_APPLES", 2)
        .lock();
    public static final MaterialSetTag HORSE_ARMORS = new MaterialSetTag(keyFor("horse_armors")).endsWith("_HORSE_ARMOR").ensureSize("HORSE_ARMORS", 6).lock();
    public static final MaterialSetTag INFESTED_BLOCKS = new MaterialSetTag(keyFor("infested_blocks"))
        .startsWith("INFESTED_")
        .ensureSize("INFESTED_BLOCKS", 7)
        .lock();
    public static final MaterialSetTag MUSHROOM_BLOCKS = new MaterialSetTag(keyFor("mushroom_blocks"))
        .endsWith("MUSHROOM_BLOCK")
        .add(Material.MUSHROOM_STEM)
        .ensureSize("MUSHROOM_BLOCKS", 3)
        .lock();
    public static final MaterialSetTag MUSHROOMS = new MaterialSetTag(keyFor("mushrooms")).add(Material.BROWN_MUSHROOM, Material.RED_MUSHROOM).lock();
    public static final MaterialSetTag MUSIC_DISCS = new MaterialSetTag(keyFor("music_discs")).startsWith("MUSIC_DISC_").lock();
    public static final MaterialSetTag ORES = new MaterialSetTag(keyFor("ores"))
        .add(Tag.COAL_ORES, Tag.COPPER_ORES, Tag.IRON_ORES, Tag.GOLD_ORES, Tag.LAPIS_ORES, Tag.REDSTONE_ORES, Tag.DIAMOND_ORES, Tag.EMERALD_ORES)
        .add(Material.ANCIENT_DEBRIS, Material.NETHER_QUARTZ_ORE)
        .lock();
    public static final MaterialSetTag PISTONS = new MaterialSetTag(keyFor("pistons")).contains("PISTON").ensureSize("PISTONS", 4).lock();
    public static final MaterialSetTag POTATOES = new MaterialSetTag(keyFor("potatoes")).endsWith("POTATO").ensureSize("POTATOES", 3).lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag PRESSURE_PLATES = replacedBy(Tag.PRESSURE_PLATES);
    public static final MaterialSetTag PRISMARINE = new MaterialSetTag(keyFor("prismarine"))
        .add(Material.PRISMARINE, Material.PRISMARINE_BRICKS, Material.DARK_PRISMARINE)
        .lock();
    public static final MaterialSetTag PRISMARINE_SLABS = new MaterialSetTag(keyFor("prismarine_slabs"))
        .add(Material.PRISMARINE_SLAB, Material.PRISMARINE_BRICK_SLAB, Material.DARK_PRISMARINE_SLAB)
        .lock();
    public static final MaterialSetTag PRISMARINE_STAIRS = new MaterialSetTag(keyFor("prismarine_stairs"))
        .add(Material.PRISMARINE_STAIRS, Material.PRISMARINE_BRICK_STAIRS, Material.DARK_PRISMARINE_STAIRS)
        .lock();
    public static final MaterialSetTag PUMPKINS = new MaterialSetTag(keyFor("pumpkins"))
        .add(Material.CARVED_PUMPKIN, Material.JACK_O_LANTERN, Material.PUMPKIN)
        .lock();
    public static final MaterialSetTag QUARTZ_BLOCKS = new MaterialSetTag(keyFor("quartz_blocks"))
        .add(Material.QUARTZ_BLOCK, Material.QUARTZ_PILLAR, Material.CHISELED_QUARTZ_BLOCK, Material.SMOOTH_QUARTZ)
        .lock();
    public static final MaterialSetTag RAW_FISH = new MaterialSetTag(keyFor("raw_fish"))
        .add(Material.COD, Material.PUFFERFISH, Material.SALMON, Material.TROPICAL_FISH)
        .lock();
    public static final MaterialSetTag RED_SANDSTONES = new MaterialSetTag(keyFor("red_sandstones"))
        .endsWith("RED_SANDSTONE")
        .ensureSize("RED_SANDSTONES", 4)
        .lock();
    public static final MaterialSetTag SANDSTONES = new MaterialSetTag(keyFor("sandstones"))
        .add(Material.SANDSTONE, Material.CHISELED_SANDSTONE, Material.CUT_SANDSTONE, Material.SMOOTH_SANDSTONE)
        .lock();
    public static final MaterialSetTag SPONGES = new MaterialSetTag(keyFor("sponges")).endsWith("SPONGE").ensureSize("SPONGES", 2).lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag SHULKER_BOXES = replacedBy(Tag.SHULKER_BOXES);
    public static final MaterialSetTag SKULLS = new MaterialSetTag(keyFor("skulls"))
        .endsWith("_HEAD")
        .endsWith("_SKULL")
        .not(Material.PISTON_HEAD)
        .ensureSize("SKULLS", 14)
        .lock();
    public static final MaterialSetTag SPAWN_EGGS = new MaterialSetTag(keyFor("spawn_eggs")).endsWith("_SPAWN_EGG").ensureSize("SPAWN_EGGS", 87).lock();
    public static final MaterialSetTag STAINED_GLASS = new MaterialSetTag(keyFor("stained_glass"))
        .endsWith("_STAINED_GLASS")
        .ensureSize("STAINED_GLASS", 16)
        .lock();
    public static final MaterialSetTag STAINED_GLASS_PANES = new MaterialSetTag(keyFor("stained_glass_panes"))
        .endsWith("STAINED_GLASS_PANE")
        .ensureSize("STAINED_GLASS_PANES", 16)
        .lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag TRAPDOORS = replacedBy(Tag.TRAPDOORS);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag WOODEN_DOORS = replacedBy(Tag.WOODEN_DOORS);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag WOODEN_FENCES = replacedBy(Tag.WOODEN_FENCES);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag WOODEN_TRAPDOORS = replacedBy(Tag.WOODEN_TRAPDOORS);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag WOODEN_GATES = replacedBy(Tag.FENCE_GATES, "wooden_gates");
    public static final MaterialSetTag PURPUR = new MaterialSetTag(keyFor("purpur")).startsWith("PURPUR_").ensureSize("PURPUR", 4).lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag SIGNS = replacedBy(Tag.ALL_SIGNS, "signs");
    public static final MaterialSetTag TORCH = new MaterialSetTag(keyFor("torch")).add(Material.TORCH, Material.WALL_TORCH).ensureSize("TORCH", 2).lock();
    public static final MaterialSetTag REDSTONE_TORCH = new MaterialSetTag(keyFor("redstone_torch"))
        .add(Material.REDSTONE_TORCH, Material.REDSTONE_WALL_TORCH)
        .ensureSize("REDSTONE_TORCH", 2)
        .lock();
    public static final MaterialSetTag SOUL_TORCH = new MaterialSetTag(keyFor("soul_torch"))
        .add(Material.SOUL_TORCH, Material.SOUL_WALL_TORCH)
        .ensureSize("SOUL_TORCH", 2)
        .lock();
    public static final MaterialSetTag COPPER_TORCH = new MaterialSetTag(keyFor("copper_torch"))
        .add(Material.COPPER_TORCH, Material.COPPER_WALL_TORCH)
        .ensureSize("COPPER_TORCH", 2)
        .lock();
    public static final MaterialSetTag TORCHES = new MaterialSetTag(keyFor("torches"))
        .add(TORCH, REDSTONE_TORCH, SOUL_TORCH, COPPER_TORCH)
        .ensureSize("TORCHES", 8)
        .lock();
    @Deprecated(since = "1.21.9")
    public static final MaterialSetTag LANTERNS = replacedBy(Tag.LANTERNS);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag RAILS = replacedBy(Tag.RAILS);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag SWORDS = replacedBy(Tag.ITEMS_SWORDS);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag SHOVELS = replacedBy(Tag.ITEMS_SHOVELS);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag PICKAXES = replacedBy(Tag.ITEMS_PICKAXES);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag AXES = replacedBy(Tag.ITEMS_AXES);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag HOES = replacedBy(Tag.ITEMS_HOES);
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag HELMETS = replacedBy(Tag.ITEMS_HEAD_ARMOR, "helmets");
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag HEAD_EQUIPPABLE = new MaterialSetTag(keyFor("head_equippable"))
        .add(Tag.ITEMS_HEAD_ARMOR, Tag.ITEMS_SKULLS)
        .add(Material.CARVED_PUMPKIN)
        .lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag CHESTPLATES = replacedBy(Tag.ITEMS_CHEST_ARMOR, "chestplates");
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag CHEST_EQUIPPABLE = new MaterialSetTag(keyFor("chest_equippable")).add(Tag.ITEMS_CHEST_ARMOR).add(Material.ELYTRA).lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag LEGGINGS = replacedBy(Tag.ITEMS_LEG_ARMOR, "leggings");
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag BOOTS = replacedBy(Tag.ITEMS_FOOT_ARMOR, "boots");
    public static final MaterialSetTag ARMOR = new MaterialSetTag(keyFor("armor"))
        .add(Tag.ITEMS_HEAD_ARMOR, Tag.ITEMS_CHEST_ARMOR, Tag.ITEMS_LEG_ARMOR, Tag.ITEMS_FOOT_ARMOR)
        .lock();
    public static final MaterialSetTag BOWS = new MaterialSetTag(keyFor("bows")).add(Material.BOW).add(Material.CROSSBOW).lock();
    public static final MaterialSetTag THROWABLE_PROJECTILES = new MaterialSetTag(keyFor("throwable_projectiles"))
        .add(Tag.ITEMS_EGGS)
        .add(
            Material.SNOWBALL,
            Material.SPLASH_POTION,
            Material.LINGERING_POTION,
            Material.TRIDENT,
            Material.ENDER_PEARL,
            Material.EXPERIENCE_BOTTLE,
            Material.FIREWORK_ROCKET,
            Material.WIND_CHARGE
        )
        .lock();
    public static final MaterialSetTag COLORABLE = new MaterialSetTag(keyFor("colorable"))
        .add(Tag.WOOL, Tag.WOOL_CARPETS, Tag.SHULKER_BOXES, Tag.BEDS)
        .add(STAINED_GLASS, STAINED_GLASS_PANES, CONCRETES)
        .lock();
    public static final MaterialSetTag CORAL = new MaterialSetTag(keyFor("coral")).endsWith("_CORAL").ensureSize("CORAL", 10).lock();
    public static final MaterialSetTag CORAL_FANS = new MaterialSetTag(keyFor("coral_fans"))
        .endsWith("_CORAL_FAN")
        .endsWith("_CORAL_WALL_FAN")
        .ensureSize("CORAL_FANS", 20)
        .lock();
    public static final MaterialSetTag CORAL_BLOCKS = new MaterialSetTag(keyFor("coral_blocks")).endsWith("_CORAL_BLOCK").ensureSize("CORAL_BLOCKS", 10).lock();
    @Deprecated(since = "1.21.8")
    public static final MaterialSetTag ENCHANTABLE = replacedBy(Tag.ITEMS_ENCHANTABLE_VANISHING, "enchantable");
    public static final MaterialSetTag RAW_ORES = new MaterialSetTag(keyFor("raw_ores")).add(Material.RAW_COPPER, Material.RAW_GOLD, Material.RAW_IRON).lock();
    public static final MaterialSetTag COMMAND_BLOCKS = new MaterialSetTag(keyFor("command_blocks"))
        .endsWith("COMMAND_BLOCK")
        .ensureSize("COMMAND_BLOCKS", 3)
        .lock();
    public static final MaterialSetTag DEEPSLATE_ORES = new MaterialSetTag(keyFor("deepslate_ores"))
        .add(material -> material.name().startsWith("DEEPSLATE_") && material.name().endsWith("_ORE"))
        .ensureSize("DEEPSLATE_ORES", 8)
        .lock();
    public static final MaterialSetTag RAW_ORE_BLOCKS = new MaterialSetTag(keyFor("raw_ore_blocks"))
        .add(Material.RAW_COPPER_BLOCK, Material.RAW_GOLD_BLOCK, Material.RAW_IRON_BLOCK)
        .lock();
    public static final MaterialSetTag OXIDIZED_COPPER_BLOCKS = new MaterialSetTag(keyFor("oxidized_copper_blocks"))
        .startsWith("OXIDIZED_")
        .startsWith("WAXED_OXIDIZED_")
        .ensureSize("OXIDIZED_COPPER_BLOCKS", 30)
        .lock();
    public static final MaterialSetTag WEATHERED_COPPER_BLOCKS = new MaterialSetTag(keyFor("weathered_copper_blocks"))
        .startsWith("WEATHERED_")
        .startsWith("WAXED_WEATHERED_")
        .ensureSize("WEATHERED_COPPER_BLOCKS", 30)
        .lock();
    public static final MaterialSetTag EXPOSED_COPPER_BLOCKS = new MaterialSetTag(keyFor("exposed_copper_blocks"))
        .startsWith("EXPOSED_")
        .startsWith("WAXED_EXPOSED_")
        .ensureSize("EXPOSED_COPPER_BLOCKS", 30)
        .lock();
    public static final MaterialSetTag UNAFFECTED_COPPER_BLOCKS = new MaterialSetTag(keyFor("unaffected_copper_blocks"))
        .startsWith("CUT_COPPER")
        .startsWith("WAXED_CUT_COPPER")
        .startsWith("WAXED_COPPER_")
        .startsWith("COPPER_")
        .add(Material.CHISELED_COPPER, Material.WAXED_CHISELED_COPPER)
        .not(Material.COPPER_INGOT, Material.COPPER_ORE, Material.COPPER_NUGGET)
        .not(Material.COPPER_HORSE_ARMOR, Material.COPPER_GOLEM_SPAWN_EGG)
        .not(Material.COPPER_HELMET, Material.COPPER_CHESTPLATE, Material.COPPER_LEGGINGS, Material.COPPER_BOOTS)
        .not(Material.COPPER_AXE, Material.COPPER_HOE, Material.COPPER_PICKAXE, Material.COPPER_SHOVEL, Material.COPPER_SWORD)
        .not(Material.COPPER_NAUTILUS_ARMOR, Material.COPPER_SPEAR)
        .ensureSize("UNAFFECTED_COPPER_BLOCKS", 30)
        .lock();
    public static final MaterialSetTag WAXED_COPPER_BLOCKS = new MaterialSetTag(keyFor("waxed_copper_blocks"))
        .add(m -> m.name().startsWith("WAXED_") && m.name().contains("COPPER"))
        .ensureSize("WAXED_COPPER_BLOCKS", 56)
        .lock();
    public static final MaterialSetTag UNWAXED_COPPER_BLOCKS = new MaterialSetTag(keyFor("unwaxed_copper_blocks"))
        .startsWith("EXPOSED_")
        .startsWith("WEATHERED_")
        .startsWith("OXIDIZED_")
        .startsWith("CUT_COPPER")
        .add(Material.COPPER_BLOCK, Material.CHISELED_COPPER, Material.COPPER_DOOR, Material.COPPER_TRAPDOOR, Material.COPPER_GRATE, Material.COPPER_BULB)
        .add(
            Material.COPPER_BARS,
            Material.COPPER_TORCH,
            Material.COPPER_CHEST,
            Material.COPPER_CHAIN,
            Material.COPPER_WALL_TORCH,
            Material.COPPER_LANTERN,
            Material.COPPER_GOLEM_STATUE
        )
        .ensureSize("UNWAXED_COPPER_BLOCKS", 61)
        .lock();
    public static final MaterialSetTag COPPER_BLOCKS = new MaterialSetTag(keyFor("copper_blocks"))
        .add(WAXED_COPPER_BLOCKS)
        .add(UNWAXED_COPPER_BLOCKS)
        .ensureSize("COPPER_BLOCKS", 117)
        .lock();
    public static final MaterialSetTag FULL_COPPER_BLOCKS = new MaterialSetTag(keyFor("full_copper_blocks"))
        .endsWith("OXIDIZED_COPPER")
        .endsWith("WEATHERED_COPPER")
        .endsWith("EXPOSED_COPPER")
        .endsWith("COPPER_BLOCK")
        .not(Material.RAW_COPPER_BLOCK)
        .ensureSize("FULL_COPPER_BLOCKS", 8)
        .lock();
    public static final MaterialSetTag CUT_COPPER_BLOCKS = new MaterialSetTag(keyFor("cut_copper_blocks"))
        .endsWith("CUT_COPPER")
        .ensureSize("CUT_COPPER_BLOCKS", 8)
        .lock();
    public static final MaterialSetTag CUT_COPPER_STAIRS = new MaterialSetTag(keyFor("cut_copper_stairs"))
        .endsWith("CUT_COPPER_STAIRS")
        .ensureSize("CUT_COPPER_STAIRS", 8)
        .lock();
    public static final MaterialSetTag CUT_COPPER_SLABS = new MaterialSetTag(keyFor("cut_copper_slabs"))
        .endsWith("CUT_COPPER_SLAB")
        .ensureSize("CUT_COPPER_SLABS", 8)
        .lock();
    public static final MaterialSetTag WOODEN_TOOLS = new MaterialSetTag(keyFor("wooden_tools"))
        .add(Material.WOODEN_AXE, Material.WOODEN_HOE, Material.WOODEN_PICKAXE, Material.WOODEN_SHOVEL, Material.WOODEN_SWORD, Material.WOODEN_SPEAR)
        .lock();
    public static final MaterialSetTag STONE_TOOLS = new MaterialSetTag(keyFor("stone_tools"))
        .add(Material.STONE_AXE, Material.STONE_HOE, Material.STONE_PICKAXE, Material.STONE_SHOVEL, Material.STONE_SWORD, Material.STONE_SPEAR)
        .lock();
    public static final MaterialSetTag COPPER_TOOLS = new MaterialSetTag(keyFor("copper_tools"))
        .add(Material.COPPER_AXE, Material.COPPER_HOE, Material.COPPER_PICKAXE, Material.COPPER_SHOVEL, Material.COPPER_SWORD, Material.COPPER_SPEAR)
        .lock();
    public static final MaterialSetTag IRON_TOOLS = new MaterialSetTag(keyFor("iron_tools"))
        .add(Material.IRON_AXE, Material.IRON_HOE, Material.IRON_PICKAXE, Material.IRON_SHOVEL, Material.IRON_SWORD, Material.IRON_SPEAR)
        .lock();
    public static final MaterialSetTag GOLDEN_TOOLS = new MaterialSetTag(keyFor("golden_tools"))
        .add(Material.GOLDEN_AXE, Material.GOLDEN_HOE, Material.GOLDEN_PICKAXE, Material.GOLDEN_SHOVEL, Material.GOLDEN_SWORD, Material.GOLDEN_SPEAR)
        .lock();
    public static final MaterialSetTag DIAMOND_TOOLS = new MaterialSetTag(keyFor("diamond_tools"))
        .add(Material.DIAMOND_AXE, Material.DIAMOND_HOE, Material.DIAMOND_PICKAXE, Material.DIAMOND_SHOVEL, Material.DIAMOND_SWORD, Material.DIAMOND_SPEAR)
        .lock();
    public static final MaterialSetTag NETHERITE_TOOLS = new MaterialSetTag(keyFor("netherite_tools"))
        .add(
            Material.NETHERITE_AXE,
            Material.NETHERITE_HOE,
            Material.NETHERITE_PICKAXE,
            Material.NETHERITE_SHOVEL,
            Material.NETHERITE_SWORD,
            Material.NETHERITE_SPEAR
        )
        .lock();

    private static NamespacedKey keyFor(String key) {
        return new NamespacedKey("paper", key + "_settag");
    }

    private static MaterialSetTag replacedBy(Tag<Material> vanillaTag) {
        return replacedBy(vanillaTag, Objects.requireNonNull(vanillaTag).key().value());
    }

    private static MaterialSetTag replacedBy(Tag<Material> vanillaTag, String legacyKey) {
        Objects.requireNonNull(vanillaTag);
        return new MaterialSetTag(keyFor(legacyKey)).add(vanillaTag).lock();
    }
}
