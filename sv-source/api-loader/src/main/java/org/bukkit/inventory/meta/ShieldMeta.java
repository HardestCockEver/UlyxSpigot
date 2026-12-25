package org.bukkit.inventory.meta;

import org.bukkit.DyeColor;
import org.jetbrains.annotations.Nullable;

public interface ShieldMeta extends BannerMeta {
    @Nullable
    DyeColor getBaseColor();

    void setBaseColor(@Nullable DyeColor var1);
}
