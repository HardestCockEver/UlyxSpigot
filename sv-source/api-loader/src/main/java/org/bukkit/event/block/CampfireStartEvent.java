package org.bukkit.event.block;

import org.bukkit.block.Block;
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;

@Experimental
public class CampfireStartEvent extends InventoryBlockStartEvent {
    private final CampfireRecipe campfireRecipe;
    private int cookingTime;

    @Internal
    public CampfireStartEvent(@NotNull Block campfire, @NotNull ItemStack source, @NotNull CampfireRecipe recipe) {
        super(campfire, source);
        this.cookingTime = recipe.getCookingTime();
        this.campfireRecipe = recipe;
    }

    @NotNull
    public CampfireRecipe getRecipe() {
        return this.campfireRecipe;
    }

    public int getTotalCookTime() {
        return this.cookingTime;
    }

    public void setTotalCookTime(int cookTime) {
        this.cookingTime = cookTime;
    }
}
