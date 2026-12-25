package org.bukkit.block.data.type;

import org.bukkit.block.data.Waterlogged;

public interface Leaves extends Waterlogged {
    boolean isPersistent();

    void setPersistent(boolean var1);

    int getDistance();

    void setDistance(int var1);

    int getMaximumDistance();

    int getMinimumDistance();
}
