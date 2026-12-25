package io.papermc.paper.registry;

import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern;
import net.kyori.adventure.key.Keyed;
import org.bukkit.Art;
import org.bukkit.Fluid;
import org.bukkit.GameEvent;
import org.bukkit.GameRule;
import org.bukkit.JukeboxSong;
import org.bukkit.MusicInstrument;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Biome;
import org.bukkit.block.BlockType;
import org.bukkit.block.banner.PatternType;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Cat;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Cow;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Frog;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.ZombieNautilus;
import org.bukkit.entity.memory.MemoryKey;
import org.bukkit.generator.structure.Structure;
import org.bukkit.generator.structure.StructureType;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.MenuType;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.map.MapCursor;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.jspecify.annotations.NullMarked;

@NullMarked
public sealed interface RegistryKey<T> extends Keyed permits RegistryKeyImpl {
    RegistryKey<GameEvent> GAME_EVENT = RegistryKeyImpl.create("game_event");
    RegistryKey<StructureType> STRUCTURE_TYPE = RegistryKeyImpl.create("worldgen/structure_type");
    RegistryKey<PotionEffectType> MOB_EFFECT = RegistryKeyImpl.create("mob_effect");
    RegistryKey<BlockType> BLOCK = RegistryKeyImpl.create("block");
    RegistryKey<ItemType> ITEM = RegistryKeyImpl.create("item");
    RegistryKey<Villager.Profession> VILLAGER_PROFESSION = RegistryKeyImpl.create("villager_profession");
    RegistryKey<Villager.Type> VILLAGER_TYPE = RegistryKeyImpl.create("villager_type");
    RegistryKey<MapCursor.Type> MAP_DECORATION_TYPE = RegistryKeyImpl.create("map_decoration_type");
    RegistryKey<MenuType> MENU = RegistryKeyImpl.create("menu");
    RegistryKey<Attribute> ATTRIBUTE = RegistryKeyImpl.create("attribute");
    RegistryKey<Fluid> FLUID = RegistryKeyImpl.create("fluid");
    RegistryKey<Sound> SOUND_EVENT = RegistryKeyImpl.create("sound_event");
    RegistryKey<DataComponentType> DATA_COMPONENT_TYPE = RegistryKeyImpl.create("data_component_type");
    RegistryKey<GameRule<?>> GAME_RULE = RegistryKeyImpl.create("game_rule");
    RegistryKey<Biome> BIOME = RegistryKeyImpl.create("worldgen/biome");
    RegistryKey<Structure> STRUCTURE = RegistryKeyImpl.create("worldgen/structure");
    RegistryKey<TrimMaterial> TRIM_MATERIAL = RegistryKeyImpl.create("trim_material");
    RegistryKey<TrimPattern> TRIM_PATTERN = RegistryKeyImpl.create("trim_pattern");
    RegistryKey<DamageType> DAMAGE_TYPE = RegistryKeyImpl.create("damage_type");
    RegistryKey<Wolf.Variant> WOLF_VARIANT = RegistryKeyImpl.create("wolf_variant");
    RegistryKey<Wolf.SoundVariant> WOLF_SOUND_VARIANT = RegistryKeyImpl.create("wolf_sound_variant");
    RegistryKey<Enchantment> ENCHANTMENT = RegistryKeyImpl.create("enchantment");
    RegistryKey<JukeboxSong> JUKEBOX_SONG = RegistryKeyImpl.create("jukebox_song");
    RegistryKey<PatternType> BANNER_PATTERN = RegistryKeyImpl.create("banner_pattern");
    RegistryKey<Art> PAINTING_VARIANT = RegistryKeyImpl.create("painting_variant");
    RegistryKey<MusicInstrument> INSTRUMENT = RegistryKeyImpl.create("instrument");
    RegistryKey<Cat.Type> CAT_VARIANT = RegistryKeyImpl.create("cat_variant");
    RegistryKey<Frog.Variant> FROG_VARIANT = RegistryKeyImpl.create("frog_variant");
    RegistryKey<Chicken.Variant> CHICKEN_VARIANT = RegistryKeyImpl.create("chicken_variant");
    RegistryKey<Cow.Variant> COW_VARIANT = RegistryKeyImpl.create("cow_variant");
    RegistryKey<Pig.Variant> PIG_VARIANT = RegistryKeyImpl.create("pig_variant");
    RegistryKey<ZombieNautilus.Variant> ZOMBIE_NAUTILUS_VARIANT = RegistryKeyImpl.create("zombie_nautilus_variant");
    RegistryKey<Dialog> DIALOG = RegistryKeyImpl.create("dialog");
    RegistryKey<EntityType> ENTITY_TYPE = RegistryKeyImpl.create("entity_type");
    RegistryKey<Particle> PARTICLE_TYPE = RegistryKeyImpl.create("particle_type");
    RegistryKey<PotionType> POTION = RegistryKeyImpl.create("potion");
    RegistryKey<MemoryKey<?>> MEMORY_MODULE_TYPE = RegistryKeyImpl.create("memory_module_type");

    default TypedKey<T> typedKey(Key key) {
        return TypedKey.create(this, key);
    }

    default TypedKey<T> typedKey(@KeyPattern String key) {
        return TypedKey.create(this, key);
    }

    default TagKey<T> tagKey(Key key) {
        return TagKey.create(this, key);
    }

    default TagKey<T> tagKey(@KeyPattern String key) {
        return TagKey.create(this, key);
    }
}
