package org.bukkit.block;

import java.util.List;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

public interface EntityBlockStorage<T extends Entity> extends TileState {
    boolean isFull();

    int getEntityCount();

    int getMaxEntities();

    void setMaxEntities(int var1);

    @NotNull
    List<T> releaseEntities();

    void addEntity(@NotNull T var1);

    void clearEntities();
}
