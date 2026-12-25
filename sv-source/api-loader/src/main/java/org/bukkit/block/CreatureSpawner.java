package org.bukkit.block;

import org.bukkit.spawner.Spawner;
import org.jetbrains.annotations.Nullable;

public interface CreatureSpawner extends TileState, Spawner {
    @Deprecated(since = "1.11.2")
    void setCreatureTypeByName(@Nullable String var1);

    @Deprecated(since = "1.11.2")
    @Nullable
    String getCreatureTypeName();
}
