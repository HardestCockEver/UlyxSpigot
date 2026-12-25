package org.bukkit.event.block;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.Cancellable;
import org.jetbrains.annotations.NotNull;

public abstract class BlockPistonEvent extends BlockEvent implements Cancellable {
    private final BlockFace direction;
    private boolean cancelled;

    protected BlockPistonEvent(@NotNull Block block, @NotNull BlockFace direction) {
        super(block);
        this.direction = direction;
    }

    public boolean isSticky() {
        return this.block.getType() == Material.STICKY_PISTON || this.block.getType() == Material.MOVING_PISTON;
    }

    @NotNull
    public BlockFace getDirection() {
        return this.direction;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }
}
