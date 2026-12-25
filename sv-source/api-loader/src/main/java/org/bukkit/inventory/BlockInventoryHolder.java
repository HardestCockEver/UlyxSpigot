package org.bukkit.inventory;

import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;

public interface BlockInventoryHolder extends InventoryHolder {
    @NotNull
    Block getBlock();
}
