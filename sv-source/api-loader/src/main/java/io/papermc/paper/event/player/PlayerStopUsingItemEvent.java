package io.papermc.paper.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerStopUsingItemEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final ItemStack item;
    private final int ticksHeldFor;

    public PlayerStopUsingItemEvent(Player player, ItemStack item, int ticksHeldFor) {
        super(player);
        this.item = item;
        this.ticksHeldFor = ticksHeldFor;
    }

    public ItemStack getItem() {
        return this.item;
    }

    public int getTicksHeldFor() {
        return this.ticksHeldFor;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
