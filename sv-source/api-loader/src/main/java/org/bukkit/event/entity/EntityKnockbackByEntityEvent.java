package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

@Deprecated(forRemoval = true)
public class EntityKnockbackByEntityEvent extends EntityKnockbackEvent {
    private final Entity source;

    @Internal
    public EntityKnockbackByEntityEvent(
        @NotNull LivingEntity entity,
        @NotNull Entity source,
        @NotNull EntityKnockbackEvent.KnockbackCause cause,
        double force,
        @NotNull Vector rawKnockback,
        @NotNull Vector knockback
    ) {
        super(entity, cause, force, rawKnockback, knockback);
        this.source = source;
    }

    @NotNull
    public Entity getSourceEntity() {
        return this.source;
    }
}
