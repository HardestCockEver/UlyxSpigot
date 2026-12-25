package org.bukkit.event.inventory;

import org.bukkit.entity.HumanEntity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public abstract class InventoryInteractEvent extends InventoryEvent implements Cancellable {
    private Event.Result result = Event.Result.DEFAULT;

    @Internal
    public InventoryInteractEvent(@NotNull InventoryView transaction) {
        super(transaction);
    }

    @NotNull
    public HumanEntity getWhoClicked() {
        return this.getView().getPlayer();
    }

    public void setResult(@NotNull Event.Result newResult) {
        this.result = newResult;
    }

    @NotNull
    public Event.Result getResult() {
        return this.result;
    }

    @Override
    public boolean isCancelled() {
        return this.getResult() == Event.Result.DENY;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.setResult(cancel ? Event.Result.DENY : Event.Result.ALLOW);
    }
}
