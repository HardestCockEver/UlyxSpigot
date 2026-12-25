package org.bukkit.entity;

import java.util.UUID;
import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

public interface Phantom extends Flying, Enemy {
    int getSize();

    void setSize(int var1);

    @Nullable
    UUID getSpawningEntity();

    boolean shouldBurnInDay();

    void setShouldBurnInDay(boolean var1);

    @Nullable
    Location getAnchorLocation();

    void setAnchorLocation(@Nullable Location var1);
}
