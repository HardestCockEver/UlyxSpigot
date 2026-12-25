package org.bukkit.entity;

import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

public interface Fireball extends Projectile, Explosive {
    void setDirection(@NotNull Vector var1);

    @Deprecated(since = "1.20.6")
    @NotNull
    Vector getDirection();

    void setAcceleration(@NotNull Vector var1);

    @NotNull
    Vector getAcceleration();

    @Deprecated
    void setPower(@NotNull Vector var1);

    @Deprecated
    @NotNull
    Vector getPower();
}
