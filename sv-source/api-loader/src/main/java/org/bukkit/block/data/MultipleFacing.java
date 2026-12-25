package org.bukkit.block.data;

import java.util.Set;
import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.NotNull;

public interface MultipleFacing extends BlockData {
    boolean hasFace(@NotNull BlockFace var1);

    void setFace(@NotNull BlockFace var1, boolean var2);

    @NotNull
    Set<BlockFace> getFaces();

    @NotNull
    Set<BlockFace> getAllowedFaces();
}
