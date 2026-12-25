package org.bukkit.block;

import org.bukkit.inventory.BrewerInventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.Experimental;

public interface BrewingStand extends Container {
    int getBrewingTime();

    void setBrewingTime(int var1);

    @Experimental
    void setRecipeBrewTime(@Range(from = 1L, to = 2147483647L) int var1);

    @Experimental
    @Range(from = 1L, to = 2147483647L) int getRecipeBrewTime();

    int getFuelLevel();

    void setFuelLevel(int var1);

    @NotNull
    BrewerInventory getInventory();

    @NotNull
    BrewerInventory getSnapshotInventory();
}
