package io.papermc.paper.event.inventory;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class ItemCraftedEvent extends Event {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Player player;
    private final ItemStack craftedItem;

    @Internal
    public ItemCraftedEvent(Player player, ItemStack craftedItem) {
        this.player = player;
        this.craftedItem = craftedItem;
    }

    public Player getPlayer() {
        return this.player;
    }

    public ItemStack getCraftedItem() {
        return this.craftedItem.clone();
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
