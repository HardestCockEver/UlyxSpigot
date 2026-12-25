package org.bukkit.inventory.meta;

import org.bukkit.block.BlockState;
import org.jetbrains.annotations.NotNull;

public interface BlockStateMeta extends ItemMeta {
    boolean hasBlockState();

    void clearBlockState();

    @NotNull
    BlockState getBlockState();

    void setBlockState(@NotNull BlockState var1);
}
