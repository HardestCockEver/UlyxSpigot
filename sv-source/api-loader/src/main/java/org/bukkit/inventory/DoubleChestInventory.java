package org.bukkit.inventory;

import org.bukkit.block.DoubleChest;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface DoubleChestInventory extends Inventory {
    @NotNull
    Inventory getLeftSide();

    @NotNull
    Inventory getRightSide();

    @Nullable
    DoubleChest getHolder();
}
