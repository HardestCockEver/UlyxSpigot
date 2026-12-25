package org.bukkit.inventory.meta;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface BlockDataMeta extends ItemMeta {
    boolean hasBlockData();

    @NotNull
    BlockData getBlockData(@NotNull Material var1);

    void setBlockData(@NotNull BlockData var1);
}
