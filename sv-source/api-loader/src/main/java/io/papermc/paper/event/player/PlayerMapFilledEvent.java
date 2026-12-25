package io.papermc.paper.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerMapFilledEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final ItemStack originalItem;
    private ItemStack createdMap;

    @Internal
    public PlayerMapFilledEvent(Player player, ItemStack originalItem, ItemStack createdMap) {
        super(player);
        this.originalItem = originalItem;
        this.createdMap = createdMap;
    }

    public ItemStack getOriginalItem() {
        return this.originalItem.clone();
    }

    public ItemStack getCreatedMap() {
        return this.createdMap.clone();
    }

    public void setCreatedMap(ItemStack createdMap) {
        this.createdMap = createdMap.clone();
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
