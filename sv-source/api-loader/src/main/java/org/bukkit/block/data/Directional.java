package org.bukkit.block.data;

import java.util.Set;
import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.NotNull;

public interface Directional extends BlockData {
    @NotNull
    BlockFace getFacing();

    void setFacing(@NotNull BlockFace var1);

    @NotNull
    Set<BlockFace> getFaces();
}
