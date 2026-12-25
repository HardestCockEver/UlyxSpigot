package org.bukkit.entity;

import org.bukkit.Art;
import org.jetbrains.annotations.NotNull;

public interface Painting extends Hanging {
    @NotNull
    Art getArt();

    boolean setArt(@NotNull Art var1);

    boolean setArt(@NotNull Art var1, boolean var2);
}
