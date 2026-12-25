package io.papermc.paper.registry.keys;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Villager;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class VillagerTypeKeys {
    public static final TypedKey<Villager.Type> DESERT = create(Key.key("desert"));
    public static final TypedKey<Villager.Type> JUNGLE = create(Key.key("jungle"));
    public static final TypedKey<Villager.Type> PLAINS = create(Key.key("plains"));
    public static final TypedKey<Villager.Type> SAVANNA = create(Key.key("savanna"));
    public static final TypedKey<Villager.Type> SNOW = create(Key.key("snow"));
    public static final TypedKey<Villager.Type> SWAMP = create(Key.key("swamp"));
    public static final TypedKey<Villager.Type> TAIGA = create(Key.key("taiga"));

    private VillagerTypeKeys() {
    }

    private static TypedKey<Villager.Type> create(Key key) {
        return TypedKey.create(RegistryKey.VILLAGER_TYPE, key);
    }
}
