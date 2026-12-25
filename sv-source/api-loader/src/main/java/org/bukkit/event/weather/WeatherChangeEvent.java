package org.bukkit.event.weather;

import org.bukkit.World;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class WeatherChangeEvent extends WeatherEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final boolean newWeatherState;
    private final WeatherChangeEvent.Cause cause;
    private boolean cancelled;

    @Internal
    public WeatherChangeEvent(@NotNull World world, boolean newWeatherState, @NotNull WeatherChangeEvent.Cause cause) {
        super(world);
        this.newWeatherState = newWeatherState;
        this.cause = cause;
    }

    @Deprecated(forRemoval = true)
    @Internal
    public WeatherChangeEvent(@NotNull World world, boolean newWeatherState) {
        this(world, newWeatherState, WeatherChangeEvent.Cause.UNKNOWN);
    }

    public boolean toWeatherState() {
        return this.newWeatherState;
    }

    @NotNull
    public WeatherChangeEvent.Cause getCause() {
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
