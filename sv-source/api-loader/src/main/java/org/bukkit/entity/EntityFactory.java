package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Experimental;

@Experimental
public interface EntityFactory {
    @NotNull
    EntitySnapshot createEntitySnapshot(@NotNull String var1) throws IllegalArgumentException;
}
