package org.bukkit.inventory;

import org.bukkit.block.ChiseledBookshelf;
import org.jetbrains.annotations.Nullable;

public interface ChiseledBookshelfInventory extends Inventory {
    @Nullable
    ChiseledBookshelf getHolder();
}
