package org.bukkit.event.hanging;

import org.bukkit.entity.Hanging;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class HangingBreakEvent extends HangingEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final HangingBreakEvent.RemoveCause cause;
    private boolean cancelled;

    @Internal
    public HangingBreakEvent(@NotNull Hanging hanging, @NotNull HangingBreakEvent.RemoveCause cause) {
        super(hanging);
        this.cause = cause;
    }

    @NotNull
    public HangingBreakEvent.RemoveCause getCause() {
        return this.cause;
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

    public static enum RemoveCause {
        ENTITY,
        EXPLOSION,
        OBSTRUCTION,
        PHYSICS,
        DEFAULT;
    }
}
