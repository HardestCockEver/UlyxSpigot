package org.bukkit;

import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

public interface ServerTickManager {
    boolean isRunningNormally();

    boolean isStepping();

    boolean isSprinting();

    boolean isFrozen();

    float getTickRate();

    void setTickRate(float var1);

    void setFrozen(boolean var1);

    boolean stepGameIfFrozen(int var1);

    boolean stopStepping();

    boolean requestGameToSprint(int var1);

    boolean stopSprinting();

    boolean isFrozen(@NotNull Entity var1);

    int getFrozenTicksToRun();
}
