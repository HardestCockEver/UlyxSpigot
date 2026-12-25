package org.bukkit.event.inventory;

import org.bukkit.block.Block;
import org.bukkit.event.block.InventoryBlockStartEvent;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class FurnaceStartSmeltEvent extends InventoryBlockStartEvent {
    private final CookingRecipe<?> recipe;
    private int totalCookTime;

    @Deprecated(forRemoval = true)
    @Internal
    public FurnaceStartSmeltEvent(@NotNull Block furnace, @NotNull ItemStack source, @NotNull CookingRecipe<?> recipe) {
        this(furnace, source, recipe, recipe.getCookingTime());
    }

    @Internal
    public FurnaceStartSmeltEvent(@NotNull Block furnace, @NotNull ItemStack source, @NotNull CookingRecipe<?> recipe, int cookingTime) {
        super(furnace, source);
        this.recipe = recipe;
        this.totalCookTime = cookingTime;
    }

    @NotNull
    public CookingRecipe<?> getRecipe() {
        return this.recipe;
    }

    public int getTotalCookTime() {
        return this.totalCookTime;
    }

    public void setTotalCookTime(int cookTime) {
        this.totalCookTime = cookTime;
    }
}
