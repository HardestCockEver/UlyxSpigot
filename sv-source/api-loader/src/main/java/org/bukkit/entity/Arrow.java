package org.bukkit.entity;

import java.util.List;
import org.bukkit.Color;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Arrow extends AbstractArrow {
    @Deprecated(since = "1.20.6", forRemoval = true)
    void setBasePotionData(@Nullable PotionData var1);

    @Deprecated(since = "1.20.6", forRemoval = true)
    @Nullable
    PotionData getBasePotionData();

    void setBasePotionType(@Nullable PotionType var1);

    @Nullable
    PotionType getBasePotionType();

    @Nullable
    Color getColor();

    void setColor(@Nullable Color var1);

    boolean hasCustomEffects();

    @NotNull
    List<PotionEffect> getCustomEffects();

    boolean addCustomEffect(@NotNull PotionEffect var1, boolean var2);

    boolean removeCustomEffect(@NotNull PotionEffectType var1);

    boolean hasCustomEffect(@Nullable PotionEffectType var1);

    void clearCustomEffects();
}
