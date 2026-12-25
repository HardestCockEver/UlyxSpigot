package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public abstract class EntityEvent extends Event {
    protected Entity entity;

    protected EntityEvent(@NotNull Entity entity) {
        this.entity = entity;
    }

    @NotNull
    public Entity getEntity() {
        return this.entity;
    }

    @NotNull
    public EntityType getEntityType() {
        return this.entity.getType();
    }
}
