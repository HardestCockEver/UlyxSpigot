package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface HangingMoss extends BlockData {
    boolean isTip();

    void setTip(boolean var1);
}
