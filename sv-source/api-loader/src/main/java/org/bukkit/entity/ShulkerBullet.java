package org.bukkit.entity;

import org.bukkit.block.BlockFace;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ShulkerBullet extends Projectile {
    @Nullable
    Entity getTarget();

    void setTarget(@Nullable Entity var1);

    @NotNull
    Vector getTargetDelta();

    void setTargetDelta(@NotNull Vector var1);

    @Nullable
    BlockFace getCurrentMovementDirection();

    void setCurrentMovementDirection(@Nullable BlockFace var1);

    int getFlightSteps();

    void setFlightSteps(int var1);
}
