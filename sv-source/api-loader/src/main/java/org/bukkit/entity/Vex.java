package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

public interface Vex extends Monster {
    boolean isCharging();

    void setCharging(boolean var1);

    @Nullable
    Location getBound();

    void setBound(@Nullable Location var1);

    @Deprecated
    int getLifeTicks();

    @Deprecated
    void setLifeTicks(int var1);

    @Deprecated
    boolean hasLimitedLife();

    @Nullable
    Mob getSummoner();

    void setSummoner(@Nullable Mob var1);

    boolean hasLimitedLifetime();

    void setLimitedLifetime(boolean var1);

    int getLimitedLifetimeTicks();

    void setLimitedLifetimeTicks(int var1);
}
