package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Waterlogged;
import org.jetbrains.annotations.NotNull;

public interface Chest extends Directional, Waterlogged {
    @NotNull
    Chest.Type getType();

    void setType(@NotNull Chest.Type var1);

    public static enum Type {
        SINGLE,
        LEFT,
        RIGHT;
    }
}
