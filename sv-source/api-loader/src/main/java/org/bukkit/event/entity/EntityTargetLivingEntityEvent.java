package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityTargetLivingEntityEvent extends EntityTargetEvent {
    @Internal
    public EntityTargetLivingEntityEvent(@NotNull Entity entity, @Nullable LivingEntity target, @NotNull EntityTargetEvent.TargetReason reason) {
        super(entity, target, reason);
    }

    @Nullable
    public LivingEntity getTarget() {
        return (LivingEntity)super.getTarget();
    }

    @Override
    public void setTarget(@Nullable Entity target) {
        if (target == null || target instanceof LivingEntity) {
            super.setTarget(target);
        }
    }
}
