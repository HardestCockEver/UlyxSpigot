package org.bukkit.block;

import io.papermc.paper.block.TileStateInventoryHolder;
import org.bukkit.inventory.ChiseledBookshelfInventory;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

public interface ChiseledBookshelf extends TileStateInventoryHolder {
    int getLastInteractedSlot();

    void setLastInteractedSlot(int var1);

    @NotNull
    ChiseledBookshelfInventory getInventory();

    @NotNull
    ChiseledBookshelfInventory getSnapshotInventory();

    int getSlot(@NotNull Vector var1);
}
