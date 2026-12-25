package org.bukkit.entity;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.Keyed;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Cow extends AbstractCow {
    Cow.Variant getVariant();

    void setVariant(Cow.Variant var1);

    public interface Variant extends Keyed {
        Cow.Variant COLD = getVariant("cold");
        Cow.Variant TEMPERATE = getVariant("temperate");
        Cow.Variant WARM = getVariant("warm");

        private static Cow.Variant getVariant(@Value String key) {
            return RegistryAccess.registryAccess().getRegistry(RegistryKey.COW_VARIANT).getOrThrow(Key.key("minecraft", key));
        }
    }
}
