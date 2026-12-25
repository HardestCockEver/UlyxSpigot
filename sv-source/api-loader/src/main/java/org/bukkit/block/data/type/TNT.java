package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface TNT extends BlockData {
    boolean isUnstable();

    void setUnstable(boolean var1);
}
