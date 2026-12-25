package io.papermc.paper.registry.keys;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.ZombieNautilus;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class ZombieNautilusVariantKeys {
    public static final TypedKey<ZombieNautilus.Variant> TEMPERATE = create(Key.key("temperate"));
    public static final TypedKey<ZombieNautilus.Variant> WARM = create(Key.key("warm"));

    private ZombieNautilusVariantKeys() {
    }

    public static TypedKey<ZombieNautilus.Variant> create(Key key) {
        return TypedKey.create(RegistryKey.ZOMBIE_NAUTILUS_VARIANT, key);
    }
}
