package org.bukkit.block.data.type;

import org.bukkit.block.data.Waterlogged;
import org.jetbrains.annotations.NotNull;

public interface Slab extends Waterlogged {
    @NotNull
    Slab.Type getType();

    void setType(@NotNull Slab.Type var1);

    public static enum Type {
        TOP,
        BOTTOM,
        DOUBLE;
    }
}
