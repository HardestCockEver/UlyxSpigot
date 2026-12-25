package org.bukkit.event.block;

import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class BlockSpreadEvent extends BlockFormEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Block source;

    @Internal
    public BlockSpreadEvent(@NotNull Block block, @NotNull Block source, @NotNull BlockState newState) {
        super(block, newState);
        this.source = source;
    }

    @NotNull
    public Block getSource() {
        return this.source;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
