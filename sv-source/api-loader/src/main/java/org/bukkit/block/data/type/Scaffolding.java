package org.bukkit.block.data.type;

import org.bukkit.block.data.Waterlogged;

public interface Scaffolding extends Waterlogged {
    boolean isBottom();

    void setBottom(boolean var1);

    int getDistance();

    void setDistance(int var1);

    int getMaximumDistance();
}
