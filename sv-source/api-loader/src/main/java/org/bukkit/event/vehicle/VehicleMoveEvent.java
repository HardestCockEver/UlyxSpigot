package org.bukkit.event.vehicle;

import org.bukkit.Location;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class VehicleMoveEvent extends VehicleEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Location from;
    private final Location to;

    @Internal
    public VehicleMoveEvent(@NotNull Vehicle vehicle, @NotNull Location from, @NotNull Location to) {
        super(vehicle);
        this.from = from;
        this.to = to;
    }

    @NotNull
    public Location getFrom() {
        return this.from.clone();
    }

    @NotNull
    public Location getTo() {
        return this.to.clone();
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
