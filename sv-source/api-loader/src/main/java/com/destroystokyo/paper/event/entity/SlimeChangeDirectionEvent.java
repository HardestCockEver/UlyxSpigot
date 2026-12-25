package com.destroystokyo.paper.event.entity;

import org.bukkit.entity.Slime;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class SlimeChangeDirectionEvent extends SlimePathfindEvent {
    private float yaw;

    @Internal
    public SlimeChangeDirectionEvent(Slime slime, float yaw) {
        super(slime);
        this.yaw = yaw;
    }

    public float getNewYaw() {
        return this.yaw;
    }

    public void setNewYaw(float yaw) {
        this.yaw = yaw;
    }
}
