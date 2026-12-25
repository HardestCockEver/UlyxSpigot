package com.destroystokyo.paper.event.entity;

import org.bukkit.Location;
import org.bukkit.entity.Turtle;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class TurtleLayEggEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Location location;
    private int eggCount;
    private boolean cancelled;

    @Internal
    public TurtleLayEggEvent(Turtle turtle, Location location, int eggCount) {
        super(turtle);
        this.location = location;
        this.eggCount = eggCount;
    }

    public Turtle getEntity() {
        return (Turtle)super.getEntity();
    }

    public Location getLocation() {
        return this.location.clone();
    }

    public int getEggCount() {
        return this.eggCount;
    }

    public void setEggCount(int eggCount) {
        if (eggCount < 1) {
            this.cancelled = true;
        } else {
            this.eggCount = Math.min(eggCount, 4);
        }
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
