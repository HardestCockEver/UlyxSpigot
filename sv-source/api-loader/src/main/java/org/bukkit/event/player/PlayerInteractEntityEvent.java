package org.bukkit.event.player;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerInteractEntityEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    protected Entity clickedEntity;
    private final EquipmentSlot hand;
    private boolean cancelled;

    @Internal
    public PlayerInteractEntityEvent(@NotNull Player player, @NotNull Entity clickedEntity) {
        this(player, clickedEntity, EquipmentSlot.HAND);
    }

    @Internal
    public PlayerInteractEntityEvent(@NotNull Player player, @NotNull Entity clickedEntity, @NotNull EquipmentSlot hand) {
        super(player);
        this.clickedEntity = clickedEntity;
        this.hand = hand;
    }

    @NotNull
    public Entity getRightClicked() {
        return this.clickedEntity;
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
