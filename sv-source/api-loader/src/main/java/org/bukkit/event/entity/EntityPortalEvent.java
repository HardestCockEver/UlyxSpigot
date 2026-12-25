package org.bukkit.event.entity;

import org.bukkit.Location;
import org.bukkit.PortalType;
import org.bukkit.entity.Entity;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityPortalEvent extends EntityTeleportEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PortalType type;
    private int searchRadius = 128;
    private boolean canCreatePortal = true;
    private int creationRadius = 16;

    @Internal
    public EntityPortalEvent(@NotNull Entity entity, @NotNull Location from, @Nullable Location to) {
        this(entity, from, to, 128);
    }

    @Internal
    public EntityPortalEvent(@NotNull Entity entity, @NotNull Location from, @Nullable Location to, int searchRadius) {
        super(entity, from, to);
        this.searchRadius = searchRadius;
        this.type = PortalType.CUSTOM;
    }

    @Internal
    public EntityPortalEvent(
        @NotNull Entity entity, @NotNull Location from, @Nullable Location to, int searchRadius, boolean canCreatePortal, int creationRadius
    ) {
        this(entity, from, to, searchRadius, canCreatePortal, creationRadius, PortalType.CUSTOM);
    }

    @Internal
    public EntityPortalEvent(
        @NotNull Entity entity,
        @NotNull Location from,
        @Nullable Location to,
        int searchRadius,
        boolean canCreatePortal,
        int creationRadius,
        @NotNull PortalType portalType
    ) {
        super(entity, from, to);
        this.type = portalType;
        this.searchRadius = searchRadius;
        this.canCreatePortal = canCreatePortal;
        this.creationRadius = creationRadius;
    }

    @Nullable
    @Override
    public Location getTo() {
        return super.getTo();
    }

    @Override
    public void setTo(@Nullable Location to) {
        super.setTo(to);
    }

    @NotNull
    public PortalType getPortalType() {
        return this.type;
    }

    public void setSearchRadius(int searchRadius) {
        this.searchRadius = searchRadius;
    }

    public int getSearchRadius() {
        return this.searchRadius;
    }

    public boolean getCanCreatePortal() {
        return this.canCreatePortal;
    }

    public void setCanCreatePortal(boolean canCreatePortal) {
        this.canCreatePortal = canCreatePortal;
    }

    public void setCreationRadius(int creationRadius) {
        this.creationRadius = creationRadius;
    }

    public int getCreationRadius() {
        return this.creationRadius;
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
