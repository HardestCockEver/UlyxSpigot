package org.bukkit.inventory.meta;

import java.util.List;
import org.bukkit.Color;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

public interface PotionMeta extends ItemMeta {
    @Deprecated(since = "1.20.6", forRemoval = true)
    void setBasePotionData(@Nullable PotionData var1);

    @Deprecated(since = "1.20.6", forRemoval = true)
    @Nullable
    PotionData getBasePotionData();

    void setBasePotionType(@Nullable PotionType var1);

    @Nullable
    PotionType getBasePotionType();

    boolean hasBasePotionType();

    boolean hasCustomEffects();

    @NotNull
    List<PotionEffect> getCustomEffects();

    @NotNull
    @Unmodifiable List<PotionEffect> getAllEffects();

    boolean addCustomEffect(@NotNull PotionEffect var1, boolean var2);

    boolean removeCustomEffect(@NotNull PotionEffectType var1);

    boolean hasCustomEffect(@NotNull PotionEffectType var1);

    @Deprecated(since = "1.9")
    boolean setMainEffect(@NotNull PotionEffectType var1);

    boolean clearCustomEffects();

    boolean hasColor();

    @Nullable
    Color getColor();

    void setColor(@Nullable Color var1);

    @NotNull
    Color computeEffectiveColor();

    @Deprecated(forRemoval = true, since = "1.21.4")
    @Override
    default boolean hasCustomName() {
        return this.hasCustomPotionName();
    }

    @Deprecated(forRemoval = true, since = "1.21.4")
    @Nullable
    default String getCustomName() {
        return this.getCustomPotionName();
    }

    @Deprecated(forRemoval = true, since = "1.21.4")
    default void setCustomName(@Nullable String name) {
        this.setCustomPotionName(name);
    }

    boolean hasCustomPotionName();

    @Nullable
    String getCustomPotionName();

    void setCustomPotionName(@Nullable String var1);

    PotionMeta clone();
}
