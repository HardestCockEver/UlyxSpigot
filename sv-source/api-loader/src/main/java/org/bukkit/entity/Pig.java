package org.bukkit.entity;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.Keyed;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Pig extends Steerable, Vehicle {
    Pig.Variant getVariant();

    void setVariant(Pig.Variant var1);

    public interface Variant extends Keyed {
        Pig.Variant COLD = getVariant("cold");
        Pig.Variant TEMPERATE = getVariant("temperate");
        Pig.Variant WARM = getVariant("warm");

        private static Pig.Variant getVariant(@Value String key) {
            return RegistryAccess.registryAccess().getRegistry(RegistryKey.PIG_VARIANT).getOrThrow(Key.key("minecraft", key));
        }
    }
}
