package org.bukkit.inventory.meta;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

public interface CompassMeta extends ItemMeta {
    boolean hasLodestone();

    @Nullable
    Location getLodestone();

    void setLodestone(@Nullable Location var1);

    boolean isLodestoneTracked();

    void setLodestoneTracked(boolean var1);

    boolean isLodestoneCompass();

    void clearLodestone();

    CompassMeta clone();
}
