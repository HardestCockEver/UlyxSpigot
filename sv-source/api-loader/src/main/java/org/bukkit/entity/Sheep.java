package org.bukkit.entity;

import org.bukkit.material.Colorable;

public interface Sheep extends Animals, Colorable, Shearable, io.papermc.paper.entity.Shearable {
    @Override
    boolean isSheared();

    @Override
    void setSheared(boolean var1);
}
