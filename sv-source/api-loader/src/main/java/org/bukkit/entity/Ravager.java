package org.bukkit.entity;

public interface Ravager extends Raider {
    int getAttackTicks();

    void setAttackTicks(int var1);

    int getStunnedTicks();

    void setStunnedTicks(int var1);

    int getRoarTicks();

    void setRoarTicks(int var1);
}
