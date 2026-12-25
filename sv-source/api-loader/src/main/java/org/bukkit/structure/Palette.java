package org.bukkit.structure;

import java.util.List;
import org.bukkit.block.BlockState;
import org.jetbrains.annotations.NotNull;

public interface Palette {
    @NotNull
    List<BlockState> getBlocks();

    int getBlockCount();
}
