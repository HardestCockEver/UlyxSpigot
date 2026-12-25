package org.bukkit.inventory;

import org.jetbrains.annotations.Nullable;

public interface AbstractHorseInventory extends SaddledMountInventory {
    @Nullable
    @Override
    ItemStack getSaddle();

    @Override
    void setSaddle(@Nullable ItemStack var1);
}
