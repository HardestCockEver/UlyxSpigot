package org.bukkit.spawner;

import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Spawner extends BaseSpawner {
    @Override
    void setDelay(int var1);

    int getMinSpawnDelay();

    void setMinSpawnDelay(int var1);

    int getMaxSpawnDelay();

    void setMaxSpawnDelay(int var1);

    int getSpawnCount();

    void setSpawnCount(int var1);

    int getMaxNearbyEntities();

    void setMaxNearbyEntities(int var1);

    boolean isActivated();

    void resetTimer();

    void setSpawnedItem(ItemStack var1);
}
