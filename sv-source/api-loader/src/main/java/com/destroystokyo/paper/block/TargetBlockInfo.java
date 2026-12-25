package com.destroystokyo.paper.block;

import org.bukkit.FluidCollisionMode;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true, since = "1.19.3")
public class TargetBlockInfo {
    private final Block block;
    private final BlockFace blockFace;

    public TargetBlockInfo(@NotNull Block block, @NotNull BlockFace blockFace) {
        this.block = block;
        this.blockFace = blockFace;
    }

    @NotNull
    public Block getBlock() {
        return this.block;
    }

    @NotNull
    public BlockFace getBlockFace() {
        return this.blockFace;
    }

    @NotNull
    public Block getRelativeBlock() {
        return this.block.getRelative(this.blockFace);
    }

    @Deprecated(forRemoval = true, since = "1.19.3")
    public static enum FluidMode {
        NEVER(FluidCollisionMode.NEVER),
        SOURCE_ONLY(FluidCollisionMode.SOURCE_ONLY),
        ALWAYS(FluidCollisionMode.ALWAYS);

        public final FluidCollisionMode bukkit;

        private FluidMode(FluidCollisionMode bukkit) {
            this.bukkit = bukkit;
        }
    }
}
