package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

public interface Turtle extends Animals {
    boolean hasEgg();

    boolean isLayingEgg();

    @NotNull
    Location getHome();

    void setHome(@NotNull Location var1);

    boolean isGoingHome();

    @Deprecated(since = "1.21.4")
    default boolean isDigging() {
        return this.isLayingEgg();
    }

    void setHasEgg(boolean var1);
}
