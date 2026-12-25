package io.papermc.paper.block;

import org.bukkit.block.TileState;
import org.bukkit.inventory.BlockInventoryHolder;
import org.bukkit.inventory.Inventory;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface TileStateInventoryHolder extends TileState, BlockInventoryHolder {
    @Override
    Inventory getInventory();

    Inventory getSnapshotInventory();
}
