package org.bukkit.event.entity;

import org.bukkit.entity.Creeper;
import org.bukkit.entity.LightningStrike;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class CreeperPowerEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final CreeperPowerEvent.PowerCause cause;
    private LightningStrike bolt;
    private boolean cancelled;

    @Internal
    public CreeperPowerEvent(@NotNull Creeper creeper, @NotNull LightningStrike bolt, @NotNull CreeperPowerEvent.PowerCause cause) {
        this(creeper, cause);
        this.bolt = bolt;
    }

    @Internal
    public CreeperPowerEvent(@NotNull Creeper creeper, @NotNull CreeperPowerEvent.PowerCause cause) {
        super(creeper);
        this.cause = cause;
    }

    @NotNull
    public Creeper getEntity() {
        return (Creeper)this.entity;
    }

    @Nullable
    public LightningStrike getLightning() {
        return this.bolt;
    }

    @NotNull
    public CreeperPowerEvent.PowerCause getCause() {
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

    public static enum PowerCause {
        LIGHTNING,
        SET_ON,
        SET_OFF;
    }
}
