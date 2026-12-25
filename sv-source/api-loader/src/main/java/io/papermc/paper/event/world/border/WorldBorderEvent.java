package io.papermc.paper.event.world.border;

import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.event.world.WorldEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public abstract class WorldBorderEvent extends WorldEvent {
    protected final WorldBorder worldBorder;

    @Internal
    protected WorldBorderEvent(World world, WorldBorder worldBorder) {
        super(world);
        this.worldBorder = worldBorder;
    }

    public WorldBorder getWorldBorder() {
        return this.worldBorder;
    }
}
