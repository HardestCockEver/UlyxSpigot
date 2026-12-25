package org.bukkit.inventory.meta;

import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface SpawnEggMeta extends ItemMeta {
    @Deprecated(since = "1.13", forRemoval = true)
    @Contract("-> fail")
    EntityType getSpawnedType();

    @Deprecated(since = "1.13", forRemoval = true)
    @Contract("_ -> fail")
    void setSpawnedType(EntityType var1);

    @Nullable
    EntitySnapshot getSpawnedEntity();

    void setSpawnedEntity(@NotNull EntitySnapshot var1);

    @Nullable
    EntityType getCustomSpawnedType();

    void setCustomSpawnedType(@Nullable EntityType var1);

    @NotNull
    SpawnEggMeta clone();
}
