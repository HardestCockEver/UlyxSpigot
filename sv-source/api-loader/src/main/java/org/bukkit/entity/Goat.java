package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface Goat extends Animals {
    boolean hasLeftHorn();

    void setLeftHorn(boolean var1);

    boolean hasRightHorn();

    void setRightHorn(boolean var1);

    boolean isScreaming();

    void setScreaming(boolean var1);

    void ram(@NotNull LivingEntity var1);
}
