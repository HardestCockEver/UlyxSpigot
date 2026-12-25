package org.bukkit.event.world;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class SpawnChangeEvent extends WorldEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Location previousLocation;

    @Internal
    public SpawnChangeEvent(@NotNull World world, @NotNull Location previousLocation) {
        super(world);
        this.previousLocation = previousLocation;
    }

    @NotNull
    public Location getPreviousLocation() {
        return this.previousLocation.clone();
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
