package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface Sapling extends BlockData {
    int getStage();

    void setStage(int var1);

    int getMaximumStage();
}
