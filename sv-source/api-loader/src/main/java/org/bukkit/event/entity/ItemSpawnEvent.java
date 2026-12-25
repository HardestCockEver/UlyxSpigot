package org.bukkit.event.entity;

import org.bukkit.Location;
import org.bukkit.entity.Item;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class ItemSpawnEvent extends EntitySpawnEvent {
    @Deprecated(since = "1.13.2", forRemoval = true)
    @Internal
    public ItemSpawnEvent(@NotNull Item spawnee, Location loc) {
        this(spawnee);
    }

    @Internal
    public ItemSpawnEvent(@NotNull Item spawnee) {
        super(spawnee);
    }

    @NotNull
    public Item getEntity() {
        return (Item)this.entity;
    }
}
