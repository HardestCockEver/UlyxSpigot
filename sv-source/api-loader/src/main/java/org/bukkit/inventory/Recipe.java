package org.bukkit.inventory;

import org.jetbrains.annotations.NotNull;

public interface Recipe {
    @NotNull
    ItemStack getResult();
}
