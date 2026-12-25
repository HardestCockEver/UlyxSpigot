package org.bukkit.entity;

public interface Endermite extends Monster {
    @Deprecated(since = "1.17", forRemoval = true)
    boolean isPlayerSpawned();

    @Deprecated(since = "1.17", forRemoval = true)
    void setPlayerSpawned(boolean var1);

    void setLifetimeTicks(int var1);

    int getLifetimeTicks();
}
