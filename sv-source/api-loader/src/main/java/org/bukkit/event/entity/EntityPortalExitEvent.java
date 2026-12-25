package org.bukkit.event.entity;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.event.HandlerList;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityPortalExitEvent extends EntityTeleportEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Vector before;
    private Vector after;

    @Internal
    public EntityPortalExitEvent(@NotNull Entity entity, @NotNull Location from, @NotNull Location to, @NotNull Vector before, @NotNull Vector after) {
        super(entity, from, to);
        this.before = before;
        this.after = after;
    }

    @NotNull
    public Vector getBefore() {
        return this.before.clone();
    }

    @NotNull
    public Vector getAfter() {
        return this.after.clone();
    }

    public void setAfter(@NotNull Vector after) {
        this.after = after.clone();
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
