package org.bukkit.block;

import com.destroystokyo.paper.loottable.LootableBlockInventory;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;

public interface Chest extends Container, LootableBlockInventory, Lidded {
    @NotNull
    Inventory getBlockInventory();

    boolean isBlocked();
}
