package org.bukkit.entity;

public interface Slime extends Mob, Enemy {
    int getSize();

    void setSize(int var1);

    boolean canWander();

    void setWander(boolean var1);
}
