package org.bukkit.entity.minecart;

import org.bukkit.entity.Explosive;
import org.bukkit.entity.Minecart;

public interface ExplosiveMinecart extends Minecart, Explosive {
    void setFuseTicks(int var1);

    int getFuseTicks();

    float getExplosionSpeedFactor();

    void setExplosionSpeedFactor(float var1);

    void ignite();

    boolean isIgnited();

    void explode();

    void explode(double var1);
}
