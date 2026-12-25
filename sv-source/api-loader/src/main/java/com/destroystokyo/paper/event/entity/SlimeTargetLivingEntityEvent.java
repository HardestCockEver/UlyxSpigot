package com.destroystokyo.paper.event.entity;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Slime;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class SlimeTargetLivingEntityEvent extends SlimePathfindEvent {
    private final LivingEntity target;

    @Internal
    public SlimeTargetLivingEntityEvent(Slime slime, LivingEntity target) {
        super(slime);
        this.target = target;
    }

    public LivingEntity getTarget() {
        return this.target;
    }
}
