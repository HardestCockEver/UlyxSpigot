package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

public interface Dolphin extends Ageable, WaterMob {
    int getMoistness();

    void setMoistness(int var1);

    void setHasFish(boolean var1);

    boolean hasFish();

    @Nullable
    Location getTreasureLocation();

    void setTreasureLocation(@Nullable Location var1);
}
