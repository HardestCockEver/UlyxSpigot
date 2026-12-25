package org.bukkit.block;

import com.destroystokyo.paper.loottable.LootableBlockInventory;
import org.jetbrains.annotations.Range;

public interface Hopper extends Container, LootableBlockInventory {
    void setTransferCooldown(@Range(from = 0L, to = 2147483647L) int var1);

    int getTransferCooldown();
}
