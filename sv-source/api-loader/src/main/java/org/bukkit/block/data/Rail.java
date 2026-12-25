package org.bukkit.block.data;

import java.util.Set;
import org.jetbrains.annotations.NotNull;

public interface Rail extends Waterlogged {
    @NotNull
    Rail.Shape getShape();

    void setShape(@NotNull Rail.Shape var1);

    @NotNull
    Set<Rail.Shape> getShapes();

    public static enum Shape {
        NORTH_SOUTH,
        EAST_WEST,
        ASCENDING_EAST,
        ASCENDING_WEST,
        ASCENDING_NORTH,
        ASCENDING_SOUTH,
        SOUTH_EAST,
        SOUTH_WEST,
        NORTH_WEST,
        NORTH_EAST;
    }
}
