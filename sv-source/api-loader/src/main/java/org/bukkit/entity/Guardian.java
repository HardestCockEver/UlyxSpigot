package org.bukkit.entity;

public interface Guardian extends Monster {
    boolean setLaser(boolean var1);

    boolean hasLaser();

    int getLaserDuration();

    void setLaserTicks(int var1);

    int getLaserTicks();

    @Deprecated(since = "1.10.2")
    boolean isElder();

    @Deprecated(since = "1.10.2")
    void setElder(boolean var1);

    boolean isMoving();
}
