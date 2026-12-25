package org.bukkit.block.data.type;

import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface MossyCarpet extends BlockData {
    boolean isBottom();

    void setBottom(boolean var1);

    @NotNull
    Wall.Height getHeight(@NotNull BlockFace var1);

    void setHeight(@NotNull BlockFace var1, @NotNull Wall.Height var2);

    @Deprecated
    public static enum Height {
        NONE,
        LOW,
        TALL;
    }
}
