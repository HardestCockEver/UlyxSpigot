package org.bukkit.event.entity;

import org.bukkit.Location;
import org.bukkit.PortalType;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityPortalEnterEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Location location;
    private final PortalType portalType;
    private boolean cancelled;

    @Deprecated(since = "1.21")
    @Internal
    public EntityPortalEnterEvent(@NotNull Entity entity, @NotNull Location location) {
        this(entity, location, PortalType.CUSTOM);
    }

    @Internal
    public EntityPortalEnterEvent(@NotNull Entity entity, @NotNull Location location, @NotNull PortalType portalType) {
        super(entity);
        this.location = location;
        this.portalType = portalType;
    }

    @NotNull
    public Location getLocation() {
        return this.location.clone();
    }

    public @NotNull PortalType getPortalType() {
        return this.portalType;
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
