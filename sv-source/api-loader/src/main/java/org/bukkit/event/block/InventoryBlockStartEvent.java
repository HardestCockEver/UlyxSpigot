package org.bukkit.event.block;

import org.bukkit.block.Block;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class InventoryBlockStartEvent extends BlockEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    protected ItemStack source;

    @Internal
    public InventoryBlockStartEvent(@NotNull Block block, @NotNull ItemStack source) {
        super(block);
        this.source = source;
    }

    @NotNull
    public ItemStack getSource() {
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
