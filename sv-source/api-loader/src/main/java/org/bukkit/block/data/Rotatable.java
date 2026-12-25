package org.bukkit.block.data;

import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.NotNull;

public interface Rotatable extends BlockData {
    @NotNull
    BlockFace getRotation();

    void setRotation(@NotNull BlockFace var1);
}
