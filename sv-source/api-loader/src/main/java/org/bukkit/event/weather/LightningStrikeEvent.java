package org.bukkit.event.weather;

import org.bukkit.World;
import org.bukkit.entity.LightningStrike;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class LightningStrikeEvent extends WeatherEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final LightningStrike bolt;
    private final LightningStrikeEvent.Cause cause;
    private boolean cancelled;

    @Deprecated(since = "1.13.1", forRemoval = true)
    @Internal
    public LightningStrikeEvent(@NotNull World world, @NotNull LightningStrike bolt) {
        this(world, bolt, LightningStrikeEvent.Cause.UNKNOWN);
    }

    @Internal
    public LightningStrikeEvent(@NotNull World world, @NotNull LightningStrike bolt, @NotNull LightningStrikeEvent.Cause cause) {
        super(world);
        this.bolt = bolt;
        this.cause = cause;
    }

    @NotNull
    public LightningStrike getLightning() {
        return this.bolt;
    }

    @NotNull
    public LightningStrikeEvent.Cause getCause() {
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
        CUSTOM,
        SPAWNER,
        TRIDENT,
        TRAP,
        WEATHER,
        ENCHANTMENT,
        UNKNOWN;
    }
}
