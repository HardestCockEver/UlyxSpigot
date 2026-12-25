package org.bukkit.entity;

import org.bukkit.block.BlockFace;
import org.bukkit.material.Attachable;
import org.jetbrains.annotations.NotNull;

public interface Hanging extends Entity, Attachable {
    boolean setFacingDirection(@NotNull BlockFace var1, boolean var2);
}
