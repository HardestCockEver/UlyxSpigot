package io.papermc.paper.block;

import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface MovingPiston extends TileState {
    BlockData getMovingBlock();

    BlockFace getDirection();

    boolean isExtending();

    boolean isPistonHead();
}
