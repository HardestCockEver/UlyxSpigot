package org.bukkit.potion;

import io.papermc.paper.potion.PotionMix;
import java.util.ArrayList;
import java.util.Collection;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

public interface PotionBrewer {
    void addPotionMix(@NotNull PotionMix var1);

    void removePotionMix(@NotNull NamespacedKey var1);

    void resetPotionMixes();

    @Deprecated(forRemoval = true, since = "1.20.5")
    @NotNull
    default PotionEffect createEffect(@NotNull PotionEffectType potion, int duration, int amplifier) {
        return potion.createEffect(duration, amplifier);
    }

    @Deprecated(since = "1.6.2", forRemoval = true)
    @NotNull
    default Collection<PotionEffect> getEffectsFromDamage(int damage) {
        return new ArrayList<>();
    }

    @Deprecated(since = "1.20.2", forRemoval = true)
    @NotNull
    Collection<PotionEffect> getEffects(@NotNull PotionType var1, boolean var2, boolean var3);
}
