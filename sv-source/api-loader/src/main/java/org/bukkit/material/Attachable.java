package org.bukkit.material;

import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.NotNull;

public interface Attachable extends Directional {
    @NotNull
    BlockFace getAttachedFace();
}
