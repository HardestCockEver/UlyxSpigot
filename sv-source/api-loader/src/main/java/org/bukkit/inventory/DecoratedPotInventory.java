package org.bukkit.inventory;

import org.bukkit.block.DecoratedPot;
import org.jetbrains.annotations.Nullable;

public interface DecoratedPotInventory extends Inventory {
    void setItem(@Nullable ItemStack var1);

    @Nullable
    ItemStack getItem();

    @Nullable
    DecoratedPot getHolder();
}
