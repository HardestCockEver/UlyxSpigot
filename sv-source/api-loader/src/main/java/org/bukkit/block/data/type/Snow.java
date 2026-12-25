package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface Snow extends BlockData {
    int getLayers();

    void setLayers(int var1);

    int getMinimumLayers();

    int getMaximumLayers();
}
