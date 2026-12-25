package org.bukkit.entity;

import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface BlockDisplay extends Display {
    @NotNull
    BlockData getBlock();

    void setBlock(@NotNull BlockData var1);
}
