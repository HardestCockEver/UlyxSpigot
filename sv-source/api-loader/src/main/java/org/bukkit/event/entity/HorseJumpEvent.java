package org.bukkit.event.entity;

import org.bukkit.entity.AbstractHorse;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class HorseJumpEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private float power;
    private boolean cancelled;

    @Internal
    public HorseJumpEvent(@NotNull AbstractHorse horse, float power) {
        super(horse);
        this.power = power;
    }

    @NotNull
    public AbstractHorse getEntity() {
        return (AbstractHorse)this.entity;
    }

    public float getPower() {
        return this.power;
    }

    @Deprecated(since = "1.9")
    public void setPower(float power) {
        this.power = power;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Deprecated(since = "1.9")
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
}
