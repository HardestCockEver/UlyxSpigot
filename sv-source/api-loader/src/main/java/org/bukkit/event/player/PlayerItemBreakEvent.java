package org.bukkit.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerItemBreakEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final ItemStack brokenItem;

    @Internal
    public PlayerItemBreakEvent(@NotNull Player player, @NotNull ItemStack brokenItem) {
        super(player);
        this.brokenItem = brokenItem;
    }

    @NotNull
    public ItemStack getBrokenItem() {
        return this.brokenItem;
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
