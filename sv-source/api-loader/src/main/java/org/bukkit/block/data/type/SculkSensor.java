package org.bukkit.block.data.type;

import org.bukkit.block.data.AnaloguePowerable;
import org.bukkit.block.data.Waterlogged;
import org.jetbrains.annotations.NotNull;

public interface SculkSensor extends AnaloguePowerable, Waterlogged {
    @Deprecated
    @NotNull
    default SculkSensor.Phase getPhase() {
        return this.getSculkSensorPhase();
    }

    @Deprecated
    default void setPhase(@NotNull SculkSensor.Phase phase) {
        this.setSculkSensorPhase(phase);
    }

    @NotNull
    SculkSensor.Phase getSculkSensorPhase();

    void setSculkSensorPhase(@NotNull SculkSensor.Phase var1);

    public static enum Phase {
        INACTIVE,
        ACTIVE,
        COOLDOWN;
    }
}
