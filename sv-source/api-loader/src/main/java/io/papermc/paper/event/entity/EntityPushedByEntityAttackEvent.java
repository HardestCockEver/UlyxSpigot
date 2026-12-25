package io.papermc.paper.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class EntityPushedByEntityAttackEvent extends EntityKnockbackEvent {
    private final Entity pushedBy;

    @Internal
    public EntityPushedByEntityAttackEvent(Entity entity, EntityKnockbackEvent.Cause cause, Entity pushedBy, Vector knockback) {
        super(entity, cause, knockback);
        this.pushedBy = pushedBy;
    }

    public Entity getPushedBy() {
        return this.pushedBy;
    }

    @Deprecated(since = "1.20.6", forRemoval = true)
    public Vector getAcceleration() {
        return this.knockback;
    }

    @Deprecated(since = "1.20.6", forRemoval = true)
    public void setAcceleration(Vector acceleration) {
        super.setKnockback(acceleration);
    }
}
