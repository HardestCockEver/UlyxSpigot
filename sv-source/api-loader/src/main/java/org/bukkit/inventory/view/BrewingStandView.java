package org.bukkit.inventory.view;

import org.bukkit.inventory.BrewerInventory;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.Experimental;

public interface BrewingStandView extends InventoryView {
    @NotNull
    BrewerInventory getTopInventory();

    int getFuelLevel();

    int getBrewingTicks();

    void setFuelLevel(int var1) throws IllegalArgumentException;

    void setBrewingTicks(int var1) throws IllegalArgumentException;

    @Experimental
    void setRecipeBrewTime(@Range(from = 1L, to = 2147483647L) int var1);

    @Experimental
    @Range(from = 1L, to = 2147483647L) int getRecipeBrewTime();
}
