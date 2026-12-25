package org.bukkit.block;

import com.destroystokyo.paper.loottable.LootableBlockInventory;
import org.bukkit.DyeColor;
import org.jetbrains.annotations.Nullable;

public interface ShulkerBox extends Container, LootableBlockInventory, Lidded {
    @Nullable
    DyeColor getColor();
}
