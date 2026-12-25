package org.bukkit.inventory;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface SaddledMountInventory extends MountInventory {
    @Nullable ItemStack getSaddle();

    void setSaddle(@Nullable ItemStack var1);
}
