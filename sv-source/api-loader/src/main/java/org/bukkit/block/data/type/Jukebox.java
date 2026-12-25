package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface Jukebox extends BlockData {
    boolean hasRecord();

    void setHasRecord(boolean var1);
}
