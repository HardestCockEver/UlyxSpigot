package org.bukkit.inventory;

import org.bukkit.block.BrewingStand;
import org.jetbrains.annotations.Nullable;

public interface BrewerInventory extends Inventory {
    @Nullable
    ItemStack getIngredient();

    void setIngredient(@Nullable ItemStack var1);

    @Nullable
    ItemStack getFuel();

    void setFuel(@Nullable ItemStack var1);

    @Nullable
    BrewingStand getHolder();
}
