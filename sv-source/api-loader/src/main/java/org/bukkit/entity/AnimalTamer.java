package org.bukkit.entity;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface AnimalTamer {
    @Nullable
    String getName();

    @NotNull
    UUID getUniqueId();
}
