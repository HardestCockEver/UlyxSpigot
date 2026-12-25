package org.bukkit.block;

import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataHolder;
import org.jetbrains.annotations.NotNull;

public interface TileState extends BlockState, PersistentDataHolder {
    @NotNull
    @Override
    PersistentDataContainer getPersistentDataContainer();

    boolean isSnapshot();
}
