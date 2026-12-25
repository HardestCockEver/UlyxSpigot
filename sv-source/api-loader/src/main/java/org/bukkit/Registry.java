package org.bukkit;

import com.google.common.base.Preconditions;
import com.google.common.base.Predicates;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Iterables;
import com.google.common.collect.ImmutableMap.Builder;
import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.tag.TagKey;
import java.util.Collection;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import net.kyori.adventure.key.Key;
import org.bukkit.advancement.Advancement;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Biome;
import org.bukkit.block.BlockType;
import org.bukkit.block.banner.PatternType;
import org.bukkit.boss.KeyedBossBar;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Cat;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Frog;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.memory.MemoryKey;
import org.bukkit.generator.structure.Structure;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.MenuType;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.bukkit.loot.LootTables;
import org.bukkit.map.MapCursor;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.Obsolete;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface Registry<T extends Keyed> extends Iterable<T> {
    @Deprecated(since = "1.21.4", forRemoval = true)
    Registry<Advancement> ADVANCEMENT = new Registry.NotARegistry<Advancement>() {
        public @Nullable Advancement get(NamespacedKey key) {
            return Bukkit.getAdvancement(key);
        }

        @Override
        public Iterator<Advancement> iterator() {
            return Bukkit.advancementIterator();
        }
    };
    @Deprecated(since = "1.21.3")
    Registry<Art> ART = legacyRegistryFor(Art.class);
    Registry<Attribute> ATTRIBUTE = registryFor(RegistryKey.ATTRIBUTE);
    @Deprecated(since = "1.21")
    Registry<PatternType> BANNER_PATTERN = legacyRegistryFor(PatternType.class);
    @Deprecated(since = "1.21.3")
    Registry<Biome> BIOME = legacyRegistryFor(Biome.class);
    Registry<BlockType> BLOCK = registryFor(RegistryKey.BLOCK);
    @Deprecated(since = "1.21.4", forRemoval = true)
    Registry<KeyedBossBar> BOSS_BARS = new Registry.NotARegistry<KeyedBossBar>() {
        public @Nullable KeyedBossBar get(NamespacedKey key) {
            return Bukkit.getBossBar(key);
        }

        @Override
        public Iterator<KeyedBossBar> iterator() {
            return Bukkit.getBossBars();
        }
    };
    @Deprecated(since = "1.21.5")
    Registry<Cat.Type> CAT_VARIANT = legacyRegistryFor(Cat.Type.class);
    @Deprecated(since = "1.21")
    Registry<Enchantment> ENCHANTMENT = legacyRegistryFor(Enchantment.class);
    Registry<EntityType> ENTITY_TYPE = registryFor(RegistryKey.ENTITY_TYPE);
    @Deprecated(since = "1.21.2")
    Registry<MusicInstrument> INSTRUMENT = legacyRegistryFor(MusicInstrument.class);
    Registry<ItemType> ITEM = registryFor(RegistryKey.ITEM);
    Registry<LootTables> LOOT_TABLES = new Registry.SimpleRegistry<>(LootTables.class);
    Registry<Material> MATERIAL = new Registry.SimpleRegistry<>(Material.class, mat -> !mat.isLegacy());
    @Experimental
    Registry<MenuType> MENU = registryFor(RegistryKey.MENU);
    Registry<PotionEffectType> MOB_EFFECT = registryFor(RegistryKey.MOB_EFFECT);
    Registry<Particle> PARTICLE_TYPE = registryFor(RegistryKey.PARTICLE_TYPE);
    Registry<PotionType> POTION = registryFor(RegistryKey.POTION);
    Registry<Statistic> STATISTIC = new Registry.SimpleRegistry<>(Statistic.class);
    @Deprecated(since = "1.20.6")
    Registry<Structure> STRUCTURE = legacyRegistryFor(Structure.class);
    Registry<org.bukkit.generator.structure.StructureType> STRUCTURE_TYPE = registryFor(RegistryKey.STRUCTURE_TYPE);
    Registry<Sound> SOUND_EVENT = registryFor(RegistryKey.SOUND_EVENT);
    @Deprecated(since = "1.20.6")
    Registry<TrimMaterial> TRIM_MATERIAL = legacyRegistryFor(TrimMaterial.class);
    @Deprecated(since = "1.20.6")
    Registry<TrimPattern> TRIM_PATTERN = legacyRegistryFor(TrimPattern.class);
    @Deprecated(since = "1.20.6")
    Registry<DamageType> DAMAGE_TYPE = legacyRegistryFor(DamageType.class);
    @Deprecated(since = "1.21")
    Registry<JukeboxSong> JUKEBOX_SONG = legacyRegistryFor(JukeboxSong.class);
    Registry<Villager.Profession> VILLAGER_PROFESSION = registryFor(RegistryKey.VILLAGER_PROFESSION);
    Registry<Villager.Type> VILLAGER_TYPE = registryFor(RegistryKey.VILLAGER_TYPE);
    Registry<MemoryKey<?>> MEMORY_MODULE_TYPE = new Registry.NotARegistry<MemoryKey<?>>() {
        @Override
        public Iterator<MemoryKey<?>> iterator() {
            return MemoryKey.values().iterator();
        }

        @Override
        public int size() {
            return MemoryKey.values().size();
        }

        public @Nullable MemoryKey<?> get(NamespacedKey key) {
            return MemoryKey.getByKey(key);
        }
    };
    Registry<Fluid> FLUID = registryFor(RegistryKey.FLUID);
    @Deprecated(since = "1.21.5")
    Registry<Frog.Variant> FROG_VARIANT = legacyRegistryFor(Frog.Variant.class);
    @Deprecated(since = "1.20.6")
    Registry<Wolf.Variant> WOLF_VARIANT = legacyRegistryFor(Wolf.Variant.class);
    Registry<MapCursor.Type> MAP_DECORATION_TYPE = registryFor(RegistryKey.MAP_DECORATION_TYPE);
    Registry<GameEvent> GAME_EVENT = registryFor(RegistryKey.GAME_EVENT);
    Registry<DataComponentType> DATA_COMPONENT_TYPE = registryFor(RegistryKey.DATA_COMPONENT_TYPE);
    Registry<GameRule<?>> GAME_RULE = registryFor(RegistryKey.GAME_RULE);
    @Obsolete(since = "1.21.4")
    Registry<PotionEffectType> EFFECT = MOB_EFFECT;
    @Obsolete(since = "1.21.4")
    Registry<PotionEffectType> POTION_EFFECT_TYPE = EFFECT;
    @Obsolete(since = "1.21.4")
    Registry<Sound> SOUNDS = registryFor(RegistryKey.SOUND_EVENT);

    private static <A extends Keyed> Registry<A> registryFor(RegistryKey<A> registryKey) {
        return RegistryAccess.registryAccess().getRegistry(registryKey);
    }

    @Deprecated(forRemoval = true, since = "1.21.4")
    private static <A extends Keyed> Registry<A> legacyRegistryFor(Class<A> clazz) {
        return Objects.requireNonNull(
            RegistryAccess.registryAccess().getRegistry(clazz), () -> "No registry present for " + clazz.getSimpleName() + ". This is a bug."
        );
    }

    @Nullable T get(NamespacedKey var1);

    default @Nullable T get(Key key) {
        return key instanceof NamespacedKey nsKey ? this.get(nsKey) : this.get(new NamespacedKey(key.namespace(), key.value()));
    }

    default @Nullable T get(TypedKey<T> typedKey) {
        Preconditions.checkArgument(typedKey != null, "typedKey cannot be null");
        return this.get(typedKey.key());
    }

    default T getOrThrow(Key key) {
        Preconditions.checkArgument(key != null, "key cannot be null");
        T value = this.get(key);
        if (value == null) {
            throw new NoSuchElementException("No value for " + key + " in " + this);
        } else {
            return value;
        }
    }

    default T getOrThrow(TypedKey<T> key) {
        T value = this.get(key);
        if (value == null) {
            throw new NoSuchElementException("No value for " + key + " in " + this);
        } else {
            return value;
        }
    }

    default NamespacedKey getKeyOrThrow(T value) {
        NamespacedKey key = this.getKey(value);
        if (key == null) {
            throw new NoSuchElementException(value + " has no key in " + this);
        } else {
            return key;
        }
    }

    @Nullable NamespacedKey getKey(T var1);

    boolean hasTag(TagKey<T> var1);

    @Experimental
    io.papermc.paper.registry.tag.Tag<T> getTag(TagKey<T> var1);

    @Experimental
    default Collection<T> getTagValues(TagKey<T> key) {
        io.papermc.paper.registry.tag.Tag<T> tag = this.getTag(key);
        return tag.resolve(this);
    }

    @Experimental
    Collection<io.papermc.paper.registry.tag.Tag<T>> getTags();

    default T getOrThrow(NamespacedKey key) {
        return this.getOrThrow((Key)key);
    }

    Stream<T> stream();

    Stream<NamespacedKey> keyStream();

    @Deprecated(forRemoval = true)
    default @Nullable T match(String input) {
        Preconditions.checkArgument(input != null, "input must not be null");
        String filtered = input.toLowerCase(Locale.ROOT).replaceAll("\\s+", "_");
        NamespacedKey namespacedKey = NamespacedKey.fromString(filtered);
        return namespacedKey != null ? this.get(namespacedKey) : null;
    }

    int size();

    @Internal
    public abstract static class NotARegistry<A extends Keyed> implements Registry<A> {
        @Override
        public Stream<A> stream() {
            return StreamSupport.stream(this.spliterator(), false);
        }

        @Override
        public Stream<NamespacedKey> keyStream() {
            return this.stream().map(this::getKey);
        }

        @Override
        public int size() {
            return Iterables.size(this);
        }

        @Override
        public NamespacedKey getKey(A value) {
            return value.getKey();
        }

        @Override
        public boolean hasTag(TagKey<A> key) {
            throw new UnsupportedOperationException("This is not a real registry and therefore cannot support tags");
        }

        @Override
        public io.papermc.paper.registry.tag.Tag<A> getTag(TagKey<A> key) {
            throw new UnsupportedOperationException("This is not a real registry and therefore cannot support tags");
        }

        @Override
        public Collection<io.papermc.paper.registry.tag.Tag<A>> getTags() {
            throw new UnsupportedOperationException("This is not a real registry and therefore cannot support tags");
        }
    }

    @Internal
    public static class SimpleRegistry<T extends Enum<T> & Keyed> extends Registry.NotARegistry<T> {
        private final Class<T> type;
        private final Map<NamespacedKey, T> map;

        protected SimpleRegistry(Class<T> type) {
            this(type, Predicates.alwaysTrue());
        }

        protected SimpleRegistry(Class<T> type, Predicate<T> predicate) {
            Builder<NamespacedKey, T> builder = ImmutableMap.builder();

            for (T entry : (Enum[])type.getEnumConstants()) {
                if (predicate.test(entry)) {
                    builder.put(entry.getKey(), entry);
                }
            }

            this.map = builder.build();
            this.type = type;
        }

        public @Nullable T get(NamespacedKey key) {
            return (T)((Enum)this.map.get(key));
        }

        @Override
        public int size() {
            return this.map.size();
        }

        @Override
        public Iterator<T> iterator() {
            return this.map.values().iterator();
        }

        @Override
        public Stream<NamespacedKey> keyStream() {
            return this.map.keySet().stream();
        }

        @Deprecated(since = "1.20.6", forRemoval = true)
        @Internal
        public Class<T> getType() {
            return this.type;
        }
    }
}
