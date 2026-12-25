package org.bukkit.event.entity;

import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class SpawnerSpawnEvent extends EntitySpawnEvent {
    private final CreatureSpawner spawner;

    @Internal
    public SpawnerSpawnEvent(@NotNull Entity spawnee, @Nullable CreatureSpawner spawner) {
        super(spawnee);
        this.spawner = spawner;
    }

    @Nullable
    public CreatureSpawner getSpawner() {
        return this.spawner;
    }
}
