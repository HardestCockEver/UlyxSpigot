package org.bukkit.persistence;

import org.jetbrains.annotations.NotNull;

public interface PersistentDataAdapterContext {
    @NotNull
    PersistentDataContainer newPersistentDataContainer();
}
