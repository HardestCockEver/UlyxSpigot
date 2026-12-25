package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Waterlogged;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface CopperGolemStatue extends BlockData, Directional, Waterlogged {
    CopperGolemStatue.Pose getCopperGolemPose();

    void setCopperGolemPose(CopperGolemStatue.Pose var1);

    public static enum Pose {
        STANDING,
        SITTING,
        RUNNING,
        STAR;
    }
}
