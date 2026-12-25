package org.bukkit.entity;

import org.bukkit.block.BlockFace;
import org.bukkit.material.Colorable;
import org.jetbrains.annotations.NotNull;

public interface Shulker extends Golem, Colorable, Enemy {
    float getPeek();

    void setPeek(float var1);

    @NotNull
    BlockFace getAttachedFace();

    void setAttachedFace(@NotNull BlockFace var1);
}
