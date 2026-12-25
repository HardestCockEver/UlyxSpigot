package com.destroystokyo.paper.event.entity;

import org.bukkit.entity.Enderman;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class EndermanEscapeEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final EndermanEscapeEvent.Reason reason;
    private boolean cancelled;

    @Internal
    public EndermanEscapeEvent(Enderman entity, EndermanEscapeEvent.Reason reason) {
        super(entity);
        this.reason = reason;
    }

    public Enderman getEntity() {
        return (Enderman)super.getEntity();
    }

    public EndermanEscapeEvent.Reason getReason() {
        return this.reason;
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

    public static enum Reason {
        RUNAWAY,
        INDIRECT,
        CRITICAL_HIT,
        STARE,
        DROWN;
    }
}
