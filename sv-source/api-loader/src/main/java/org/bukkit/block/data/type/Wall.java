package org.bukkit.block.data.type;

import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Waterlogged;
import org.jetbrains.annotations.NotNull;

public interface Wall extends Waterlogged {
    boolean isUp();

    void setUp(boolean var1);

    @NotNull
    Wall.Height getHeight(@NotNull BlockFace var1);

    void setHeight(@NotNull BlockFace var1, @NotNull Wall.Height var2);

    public static enum Height {
        NONE,
        LOW,
        TALL;
    }
}
