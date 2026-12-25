package org.bukkit.inventory.view;

import java.util.List;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.StonecutterInventory;
import org.bukkit.inventory.StonecuttingRecipe;
import org.jetbrains.annotations.NotNull;

public interface StonecutterView extends InventoryView {
    @NotNull
    StonecutterInventory getTopInventory();

    int getSelectedRecipeIndex();

    @NotNull
    List<StonecuttingRecipe> getRecipes();

    int getRecipeAmount();
}
