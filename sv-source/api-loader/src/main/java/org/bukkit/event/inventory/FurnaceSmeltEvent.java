package org.bukkit.event.inventory;

import org.bukkit.block.Block;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class FurnaceSmeltEvent extends BlockCookEvent {
    @Deprecated(forRemoval = true)
    @Internal
    public FurnaceSmeltEvent(@NotNull Block furnace, @NotNull ItemStack source, @NotNull ItemStack result) {
        super(furnace, source, result);
    }

    @Internal
    public FurnaceSmeltEvent(@NotNull Block furnace, @NotNull ItemStack source, @NotNull ItemStack result, @Nullable CookingRecipe<?> recipe) {
        super(furnace, source, result, recipe);
    }
}
