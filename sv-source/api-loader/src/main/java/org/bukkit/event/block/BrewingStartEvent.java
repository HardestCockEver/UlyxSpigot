package org.bukkit.event.block;

import com.google.common.base.Preconditions;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;

@Experimental
public class BrewingStartEvent extends InventoryBlockStartEvent {
    private int brewingTime;
    private int recipeBrewTime = 400;

    @Internal
    public BrewingStartEvent(@NotNull Block brewingStand, @NotNull ItemStack source, int brewingTime) {
        super(brewingStand, source);
        this.brewingTime = brewingTime;
    }

    @Deprecated(since = "1.21", forRemoval = true)
    public int getTotalBrewTime() {
        return this.brewingTime;
    }

    @Deprecated(since = "1.21", forRemoval = true)
    public void setTotalBrewTime(int brewTime) {
        this.setBrewingTime(brewTime);
    }

    @Experimental
    public @Range(from = 1L, to = 2147483647L) int getRecipeBrewTime() {
        return this.recipeBrewTime;
    }

    @Experimental
    public void setRecipeBrewTime(@Range(from = 1L, to = 2147483647L) int recipeBrewTime) {
        Preconditions.checkArgument(recipeBrewTime > 0, "recipeBrewTime must be positive");
        this.recipeBrewTime = recipeBrewTime;
    }

    public @Range(from = 0L, to = 2147483647L) int getBrewingTime() {
        return this.brewingTime;
    }

    public void setBrewingTime(@Range(from = 0L, to = 2147483647L) int brewTime) {
        Preconditions.checkArgument(brewTime >= 0, "brewTime must be non-negative");
        this.brewingTime = brewTime;
    }
}
