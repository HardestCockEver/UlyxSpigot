package org.bukkit.event.block;

import org.bukkit.block.Block;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class BlockExpEvent extends BlockEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private int exp;

    @Internal
    public BlockExpEvent(@NotNull Block block, int exp) {
        super(block);
        this.exp = exp;
    }

    public int getExpToDrop() {
        return this.exp;
    }

    public void setExpToDrop(int exp) {
        this.exp = exp;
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
