package org.bukkit.util;

import org.jetbrains.annotations.Nullable;

public interface CachedServerIcon {
    @Nullable
    String getData();

    default boolean isEmpty() {
        return this.getData() == null;
    }
}
