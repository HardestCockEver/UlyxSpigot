package org.bukkit.inventory;

import org.jetbrains.annotations.Nullable;

public interface LlamaInventory extends SaddledHorseInventory {
    @Nullable
    ItemStack getDecor();

    void setDecor(@Nullable ItemStack var1);
}
