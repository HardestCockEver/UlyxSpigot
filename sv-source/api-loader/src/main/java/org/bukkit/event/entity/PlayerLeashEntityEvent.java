package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerLeashEntityEvent extends Event implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Entity leashHolder;
    private final Entity entity;
    private final Player player;
    private final EquipmentSlot hand;
    private boolean cancelled;

    @Internal
    public PlayerLeashEntityEvent(@NotNull Entity entity, @NotNull Entity leashHolder, @NotNull Player leasher, @NotNull EquipmentSlot hand) {
        this.leashHolder = leashHolder;
        this.entity = entity;
        this.player = leasher;
        this.hand = hand;
    }

    @Deprecated(since = "1.19.2", forRemoval = true)
    @Internal
    public PlayerLeashEntityEvent(@NotNull Entity entity, @NotNull Entity leashHolder, @NotNull Player leasher) {
        this(entity, leashHolder, leasher, EquipmentSlot.HAND);
    }

    @NotNull
    public Entity getLeashHolder() {
        return this.leashHolder;
    }

    @NotNull
    public Entity getEntity() {
        return this.entity;
    }

    @NotNull
    public final Player getPlayer() {
        return this.player;
    }

    @NotNull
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
