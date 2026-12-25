package org.bukkit.block;

import org.bukkit.entity.Entity;
import org.jetbrains.annotations.Nullable;

public interface Bell extends TileState {
    boolean ring(@Nullable Entity var1, @Nullable BlockFace var2);

    default boolean ring(@Nullable Entity entity) {
        return this.ring(entity, null);
    }

    default boolean ring(@Nullable BlockFace direction) {
        return this.ring(null, direction);
    }

    default boolean ring() {
        return this.ring(null, null);
    }

    boolean isShaking();

    int getShakingTicks();

    boolean isResonating();

    int getResonatingTicks();
}
