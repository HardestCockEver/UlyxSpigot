package org.bukkit.inventory;

import org.jetbrains.annotations.NotNull;

public interface InventoryHolder {
    @NotNull
    Inventory getInventory();
}
