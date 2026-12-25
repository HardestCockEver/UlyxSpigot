package org.bukkit.inventory;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface CraftingInventory extends Inventory {
    @Nullable
    ItemStack getResult();

    @Nullable
    ItemStack @NotNull [] getMatrix();

    void setResult(@Nullable ItemStack var1);

    void setMatrix(@Nullable ItemStack @NotNull [] var1);

    @Nullable
    Recipe getRecipe();
}
