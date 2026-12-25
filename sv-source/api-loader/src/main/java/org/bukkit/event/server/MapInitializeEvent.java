package org.bukkit.event.server;

import org.bukkit.event.HandlerList;
import org.bukkit.map.MapView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class MapInitializeEvent extends ServerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final MapView mapView;

    @Internal
    public MapInitializeEvent(@NotNull MapView mapView) {
        this.mapView = mapView;
    }

    @NotNull
    public MapView getMap() {
        return this.mapView;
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
