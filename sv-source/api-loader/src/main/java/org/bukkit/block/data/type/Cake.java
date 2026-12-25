package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface Cake extends BlockData {
    int getBites();

    void setBites(int var1);

    int getMaximumBites();
}
