package org.bukkit.persistence;

import io.papermc.paper.persistence.PersistentDataViewHolder;
import org.jetbrains.annotations.NotNull;

public interface PersistentDataHolder extends PersistentDataViewHolder {
    @NotNull
    PersistentDataContainer getPersistentDataContainer();
}
