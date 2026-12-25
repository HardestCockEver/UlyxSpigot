package org.bukkit.event.inventory;

import java.util.List;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class InventoryEvent extends Event {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    protected InventoryView transaction;

    @Internal
    public InventoryEvent(@NotNull InventoryView transaction) {
        this.transaction = transaction;
    }

    @NotNull
    public Inventory getInventory() {
        return this.transaction.getTopInventory();
    }

    @NotNull
    public List<HumanEntity> getViewers() {
        return this.transaction.getTopInventory().getViewers();
    }

    @NotNull
    public InventoryView getView() {
        return this.transaction;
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
