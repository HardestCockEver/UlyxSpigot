package org.bukkit.block.data.type;

import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Powerable;
import org.jetbrains.annotations.NotNull;

public interface Door extends Bisected, Directional, Openable, Powerable {
    @NotNull
    Door.Hinge getHinge();

    void setHinge(@NotNull Door.Hinge var1);

    public static enum Hinge {
        LEFT,
        RIGHT;
    }
}
