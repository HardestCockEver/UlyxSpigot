package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Waterlogged;

public interface DriedGhast extends Directional, Waterlogged {
    int getHydration();

    void setHydration(int var1);

    int getMaximumHydration();
}
