package org.bukkit.block;

import com.destroystokyo.paper.loottable.LootableBlockInventory;

public interface Dropper extends Container, LootableBlockInventory {
    void drop();
}
