package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

public interface Bat extends Ambient {
    boolean isAwake();

    void setAwake(boolean var1);

    @Nullable
    Location getTargetLocation();

    void setTargetLocation(@Nullable Location var1);
}
