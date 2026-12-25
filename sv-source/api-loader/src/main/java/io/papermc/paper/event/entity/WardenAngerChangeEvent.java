package io.papermc.paper.event.entity;

import com.google.common.base.Preconditions;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Warden;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class WardenAngerChangeEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Entity target;
    private final int oldAnger;
    private int newAnger;
    private boolean cancelled;

    @Internal
    public WardenAngerChangeEvent(Warden warden, Entity target, int oldAnger, int newAnger) {
        super(warden);
        this.target = target;
        this.oldAnger = oldAnger;
        this.newAnger = newAnger;
    }

    public Entity getTarget() {
        return this.target;
    }

    public @Range(from = 0L, to = 150L) int getOldAnger() {
        return this.oldAnger;
    }

    public @Range(from = 0L, to = 150L) int getNewAnger() {
        return this.newAnger;
    }

    public void setNewAnger(@Range(from = 0L, to = 150L) int newAnger) {
        Preconditions.checkArgument(newAnger <= 150, "newAnger must not be greater than 150");
        this.newAnger = newAnger;
    }

    public Warden getEntity() {
        return (Warden)super.getEntity();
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
