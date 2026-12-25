package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface Crafter extends BlockData {
    boolean isCrafting();

    void setCrafting(boolean var1);

    boolean isTriggered();

    void setTriggered(boolean var1);

    @NotNull
    Orientation getOrientation();

    void setOrientation(@NotNull Orientation var1);

    @Deprecated
    public static enum Orientation {
        DOWN_EAST,
        DOWN_NORTH,
        DOWN_SOUTH,
        DOWN_WEST,
        UP_EAST,
        UP_NORTH,
        UP_SOUTH,
        UP_WEST,
        WEST_UP,
        EAST_UP,
        NORTH_UP,
        SOUTH_UP;
    }
}
