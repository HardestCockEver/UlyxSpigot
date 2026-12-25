package org.bukkit.inventory;

import org.jetbrains.annotations.Nullable;

public interface EnchantingInventory extends Inventory {
    void setItem(@Nullable ItemStack var1);

    @Nullable
    ItemStack getItem();

    void setSecondary(@Nullable ItemStack var1);

    @Nullable
    ItemStack getSecondary();
}
