package org.bukkit.spawner;

import java.util.Collection;
import java.util.List;
import org.bukkit.block.spawner.SpawnRule;
import org.bukkit.block.spawner.SpawnerEntry;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface BaseSpawner {
    @Nullable EntityType getSpawnedType();

    void setSpawnedType(@Nullable EntityType var1);

    int getDelay();

    void setDelay(int var1);

    int getRequiredPlayerRange();

    void setRequiredPlayerRange(int var1);

    int getSpawnRange();

    void setSpawnRange(int var1);

    @Nullable EntitySnapshot getSpawnedEntity();

    void setSpawnedEntity(@Nullable EntitySnapshot var1);

    void setSpawnedEntity(SpawnerEntry var1);

    void addPotentialSpawn(EntitySnapshot var1, int var2, @Nullable SpawnRule var3);

    void addPotentialSpawn(SpawnerEntry var1);

    void setPotentialSpawns(Collection<SpawnerEntry> var1);

    List<SpawnerEntry> getPotentialSpawns();
}
