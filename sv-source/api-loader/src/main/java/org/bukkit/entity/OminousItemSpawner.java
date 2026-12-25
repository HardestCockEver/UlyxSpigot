package org.bukkit.entity;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface OminousItemSpawner extends Entity {
    @NotNull
    ItemStack getItem();

    void setItem(@Nullable ItemStack var1);

    long getSpawnItemAfterTicks();

    void setSpawnItemAfterTicks(long var1);
}
