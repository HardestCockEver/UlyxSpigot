package org.bukkit.entity;

import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

public interface Steerable extends Animals {
    boolean hasSaddle();

    void setSaddle(boolean var1);

    int getBoostTicks();

    void setBoostTicks(int var1);

    int getCurrentBoostTicks();

    void setCurrentBoostTicks(int var1);

    @NotNull
    Material getSteerMaterial();
}
