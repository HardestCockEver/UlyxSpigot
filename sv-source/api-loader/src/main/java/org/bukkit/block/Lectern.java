package org.bukkit.block;

import io.papermc.paper.block.TileStateInventoryHolder;

public interface Lectern extends TileStateInventoryHolder {
    int getPage();

    void setPage(int var1);
}
