package org.bukkit.inventory;

import org.jetbrains.annotations.Nullable;

public interface BeaconInventory extends Inventory {
    void setItem(@Nullable ItemStack var1);

    @Nullable
    ItemStack getItem();
}
