package org.bukkit.event.weather;

import org.bukkit.World;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public abstract class WeatherEvent extends Event {
    protected World world;

    protected WeatherEvent(@NotNull World where) {
        this.world = where;
    }

    @NotNull
    public final World getWorld() {
        return this.world;
    }
}
