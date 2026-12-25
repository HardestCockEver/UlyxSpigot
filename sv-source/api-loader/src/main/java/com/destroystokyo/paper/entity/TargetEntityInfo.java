package com.destroystokyo.paper.entity;

import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true, since = "1.19.3")
public class TargetEntityInfo {
    private final Entity entity;
    private final Vector hitVec;

    public TargetEntityInfo(@NotNull Entity entity, @NotNull Vector hitVec) {
        this.entity = entity;
        this.hitVec = hitVec;
    }

    @NotNull
    public Entity getEntity() {
        return this.entity;
    }

    @NotNull
    public Vector getHitVector() {
        return this.hitVec;
    }
}
