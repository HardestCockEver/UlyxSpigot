package org.bukkit.event.entity;

import org.bukkit.block.TrialSpawner;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;

@Experimental
public class TrialSpawnerSpawnEvent extends EntitySpawnEvent {
    private final TrialSpawner spawner;

    @Internal
    public TrialSpawnerSpawnEvent(@NotNull Entity spawnee, @NotNull TrialSpawner spawner) {
        super(spawnee);
        this.spawner = spawner;
    }

    @NotNull
    public TrialSpawner getTrialSpawner() {
        return this.spawner;
    }
}
