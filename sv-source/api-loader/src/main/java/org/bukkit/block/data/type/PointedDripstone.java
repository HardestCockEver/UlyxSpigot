package org.bukkit.block.data.type;

import java.util.Set;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Waterlogged;
import org.jetbrains.annotations.NotNull;

public interface PointedDripstone extends Waterlogged {
    @NotNull
    BlockFace getVerticalDirection();

    void setVerticalDirection(@NotNull BlockFace var1);

    @NotNull
    Set<BlockFace> getVerticalDirections();

    @NotNull
    PointedDripstone.Thickness getThickness();

    void setThickness(@NotNull PointedDripstone.Thickness var1);

    public static enum Thickness {
        TIP_MERGE,
        TIP,
        FRUSTUM,
        MIDDLE,
        BASE;
    }
}
