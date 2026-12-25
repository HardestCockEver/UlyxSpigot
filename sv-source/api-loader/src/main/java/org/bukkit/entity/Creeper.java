package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Creeper extends Monster {
    boolean isPowered();

    void setPowered(boolean var1);

    void setMaxFuseTicks(int var1);

    int getMaxFuseTicks();

    void setFuseTicks(int var1);

    int getFuseTicks();

    void setExplosionRadius(int var1);

    int getExplosionRadius();

    void explode();

    void ignite(@NotNull Entity var1);

    void ignite();

    @Nullable
    Entity getIgniter();

    void setIgnited(boolean var1);

    boolean isIgnited();
}
