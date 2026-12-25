package org.bukkit;

import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface BlockChangeDelegate {
    boolean setBlockData(int var1, int var2, int var3, @NotNull BlockData var4);

    @NotNull
    BlockData getBlockData(int var1, int var2, int var3);

    int getHeight();

    boolean isEmpty(int var1, int var2, int var3);
}
