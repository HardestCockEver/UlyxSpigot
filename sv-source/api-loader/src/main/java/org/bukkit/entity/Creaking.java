package org.bukkit.entity;

import org.bukkit.Location;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface Creaking extends Monster {
    @Nullable Location getHome();

    void activate(Player var1);

    void deactivate();

    boolean isActive();
}
