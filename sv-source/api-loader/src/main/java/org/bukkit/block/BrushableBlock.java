package org.bukkit.block;

import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.Lootable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface BrushableBlock extends Lootable, TileState {
    @NotNull
    ItemStack getItem();

    void setItem(@Nullable ItemStack var1);
}
