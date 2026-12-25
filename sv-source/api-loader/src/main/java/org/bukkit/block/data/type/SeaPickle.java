package org.bukkit.block.data.type;

import org.bukkit.block.data.Waterlogged;

public interface SeaPickle extends Waterlogged {
    int getPickles();

    void setPickles(int var1);

    int getMinimumPickles();

    int getMaximumPickles();
}
