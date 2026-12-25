package org.bukkit.event.inventory;

import org.bukkit.entity.HumanEntity;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class InventoryCloseEvent extends InventoryEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final InventoryCloseEvent.Reason reason;

    @Internal
    public InventoryCloseEvent(@NotNull InventoryView transaction) {
        this(transaction, InventoryCloseEvent.Reason.UNKNOWN);
    }

    @Internal
    public InventoryCloseEvent(@NotNull InventoryView transaction, @NotNull InventoryCloseEvent.Reason reason) {
        super(transaction);
        this.reason = reason;
    }

    @NotNull
    public final HumanEntity getPlayer() {
        return this.transaction.getPlayer();
    }

    @NotNull
    public InventoryCloseEvent.Reason getReason() {
        return this.reason;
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

    public static enum Reason {
        UNKNOWN,
        @Deprecated(since = "1.21.10")
        TELEPORT,
        CANT_USE,
        UNLOADED,
        OPEN_NEW,
        PLAYER,
        DISCONNECT,
        DEATH,
        PLUGIN;
    }
}
