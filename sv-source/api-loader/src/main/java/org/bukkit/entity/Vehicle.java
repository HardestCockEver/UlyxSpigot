package org.bukkit.entity;

import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

public interface Vehicle extends Entity {
    @NotNull
    @Override
    Vector getVelocity();

    @Override
    void setVelocity(@NotNull Vector var1);
}
