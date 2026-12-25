package org.bukkit.event.weather;

import org.bukkit.World;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class ThunderChangeEvent extends WeatherEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final boolean newThunderState;
    private final ThunderChangeEvent.Cause cause;
    private boolean cancelled;

    @Internal
    public ThunderChangeEvent(@NotNull World world, boolean newThunderState, @NotNull ThunderChangeEvent.Cause cause) {
        super(world);
        this.newThunderState = newThunderState;
        this.cause = cause;
    }

    @Deprecated(forRemoval = true)
    @Internal
    public ThunderChangeEvent(@NotNull World world, boolean newThunderState) {
        this(world, newThunderState, ThunderChangeEvent.Cause.UNKNOWN);
    }

    public boolean toThunderState() {
        return this.newThunderState;
    }

    @NotNull
    public ThunderChangeEvent.Cause getCause() {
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

    public static enum Cause {
        COMMAND,
        NATURAL,
        SLEEP,
        PLUGIN,
        UNKNOWN;
    }
}
