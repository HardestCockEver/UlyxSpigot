package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface FlowerBed extends Directional {
    int getFlowerAmount();

    void setFlowerAmount(int var1);

    int getMinimumFlowerAmount();

    int getMaximumFlowerAmount();
}
