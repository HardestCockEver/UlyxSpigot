package org.bukkit.event.world;

import org.bukkit.World;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public abstract class WorldEvent extends Event {
    protected final World world;

    protected WorldEvent(@NotNull World world) {
        this(world, false);
    }

    protected WorldEvent(@NotNull World world, boolean isAsync) {
        super(isAsync);
        this.world = world;
    }

    @NotNull
    public World getWorld() {
        return this.world;
    }
}
