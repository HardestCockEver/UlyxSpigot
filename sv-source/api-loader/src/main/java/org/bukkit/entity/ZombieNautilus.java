package org.bukkit.entity;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.Keyed;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ZombieNautilus extends AbstractNautilus {
    ZombieNautilus.Variant getVariant();

    void setVariant(ZombieNautilus.Variant var1);

    public interface Variant extends Keyed {
        ZombieNautilus.Variant TEMPERATE = getVariant("temperate");
        ZombieNautilus.Variant WARM = getVariant("warm");

        private static ZombieNautilus.Variant getVariant(@Value String key) {
            return RegistryAccess.registryAccess().getRegistry(RegistryKey.ZOMBIE_NAUTILUS_VARIANT).getOrThrow(Key.key("minecraft", key));
        }
    }
}
