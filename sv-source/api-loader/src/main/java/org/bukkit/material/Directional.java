package org.bukkit.material;

import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.NotNull;

public interface Directional {
    void setFacingDirection(@NotNull BlockFace var1);

    @NotNull
    BlockFace getFacing();
}
