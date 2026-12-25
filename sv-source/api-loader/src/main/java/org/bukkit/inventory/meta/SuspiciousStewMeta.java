package org.bukkit.inventory.meta;

import io.papermc.paper.potion.SuspiciousEffectEntry;
import java.util.List;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;

public interface SuspiciousStewMeta extends ItemMeta {
    boolean hasCustomEffects();

    @NotNull
    List<PotionEffect> getCustomEffects();

    @Deprecated
    boolean addCustomEffect(@NotNull PotionEffect var1, boolean var2);

    boolean addCustomEffect(@NotNull SuspiciousEffectEntry var1, boolean var2);

    boolean removeCustomEffect(@NotNull PotionEffectType var1);

    boolean hasCustomEffect(@NotNull PotionEffectType var1);

    boolean clearCustomEffects();

    SuspiciousStewMeta clone();
}
