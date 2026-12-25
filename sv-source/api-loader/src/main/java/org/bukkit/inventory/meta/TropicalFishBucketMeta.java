package org.bukkit.inventory.meta;

import org.bukkit.DyeColor;
import org.bukkit.entity.TropicalFish;
import org.jetbrains.annotations.NotNull;

public interface TropicalFishBucketMeta extends ItemMeta {
    @NotNull
    DyeColor getPatternColor();

    void setPatternColor(@NotNull DyeColor var1);

    @NotNull
    DyeColor getBodyColor();

    void setBodyColor(@NotNull DyeColor var1);

    @NotNull
    TropicalFish.Pattern getPattern();

    void setPattern(@NotNull TropicalFish.Pattern var1);

    boolean hasVariant();

    @NotNull
    TropicalFishBucketMeta clone();
}
