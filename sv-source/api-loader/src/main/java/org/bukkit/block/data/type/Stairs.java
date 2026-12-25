package org.bukkit.block.data.type;

import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Waterlogged;
import org.jetbrains.annotations.NotNull;

public interface Stairs extends Bisected, Directional, Waterlogged {
    @NotNull
    Stairs.Shape getShape();

    void setShape(@NotNull Stairs.Shape var1);

    public static enum Shape {
        STRAIGHT,
        INNER_LEFT,
        INNER_RIGHT,
        OUTER_LEFT,
        OUTER_RIGHT;
    }
}
