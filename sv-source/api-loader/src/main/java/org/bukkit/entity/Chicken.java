package org.bukkit.entity;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.Keyed;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Chicken extends Animals {
    Chicken.Variant getVariant();

    void setVariant(Chicken.Variant var1);

    boolean isChickenJockey();

    void setIsChickenJockey(boolean var1);

    int getEggLayTime();

    void setEggLayTime(int var1);

    public interface Variant extends Keyed {
        Chicken.Variant COLD = getVariant("cold");
        Chicken.Variant TEMPERATE = getVariant("temperate");
        Chicken.Variant WARM = getVariant("warm");

        private static Chicken.Variant getVariant(@Value String key) {
            return RegistryAccess.registryAccess().getRegistry(RegistryKey.CHICKEN_VARIANT).getOrThrow(Key.key("minecraft", key));
        }
    }
}
