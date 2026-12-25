package io.papermc.paper.persistence;

import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@NonExtendable
public interface PersistentDataViewHolder {
    PersistentDataContainerView getPersistentDataContainer();
}
