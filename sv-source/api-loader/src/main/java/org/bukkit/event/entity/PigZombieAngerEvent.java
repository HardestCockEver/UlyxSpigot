package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.entity.PigZombie;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PigZombieAngerEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Entity target;
    private int newAnger;
    private boolean cancelled;

    @Internal
    public PigZombieAngerEvent(@NotNull PigZombie zombifiedPiglin, @Nullable Entity target, int newAnger) {
        super(zombifiedPiglin);
        this.target = target;
        this.newAnger = newAnger;
    }

    @Nullable
    public Entity getTarget() {
        return this.target;
    }

    public int getNewAnger() {
        return this.newAnger;
    }

    public void setNewAnger(int newAnger) {
        this.newAnger = newAnger;
    }

    @NotNull
    public PigZombie getEntity() {
        return (PigZombie)this.entity;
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
}
