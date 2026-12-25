package org.bukkit.entity;

public interface Ghast extends Flying, Enemy {
    boolean isCharging();

    void setCharging(boolean var1);

    int getExplosionPower();

    void setExplosionPower(int var1);
}
