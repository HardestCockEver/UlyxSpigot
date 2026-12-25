package org.bukkit.entity;

import org.jetbrains.annotations.Nullable;

public interface EvokerFangs extends Entity {
    @Nullable
    LivingEntity getOwner();

    void setOwner(@Nullable LivingEntity var1);

    int getAttackDelay();

    void setAttackDelay(int var1);
}
