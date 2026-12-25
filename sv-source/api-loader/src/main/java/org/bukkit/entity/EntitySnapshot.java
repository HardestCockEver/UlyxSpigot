package org.bukkit.entity;

import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Experimental;

public interface EntitySnapshot {
    @NotNull
    Entity createEntity(@NotNull World var1);

    @NotNull
    Entity createEntity(@NotNull Location var1);

    @NotNull
    EntityType getEntityType();

    @NotNull
    @Experimental
    String getAsString();
}
