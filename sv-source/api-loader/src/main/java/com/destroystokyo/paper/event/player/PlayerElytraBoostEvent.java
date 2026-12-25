package com.destroystokyo.paper.event.player;

import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerElytraBoostEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final ItemStack itemStack;
    private final Firework firework;
    private boolean consume = true;
    private final EquipmentSlot hand;
    private boolean cancelled;

    @Internal
    public PlayerElytraBoostEvent(Player player, ItemStack itemStack, Firework firework, EquipmentSlot hand) {
        super(player);
        this.itemStack = itemStack;
        this.firework = firework;
        this.hand = hand;
    }

    public ItemStack getItemStack() {
        return this.itemStack;
    }

    public Firework getFirework() {
        return this.firework;
    }

    public boolean shouldConsume() {
        return this.consume;
    }

    public void setShouldConsume(boolean consume) {
        this.consume = consume;
    }

    public EquipmentSlot getHand() {
        return this.hand;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
