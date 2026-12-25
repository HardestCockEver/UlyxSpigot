package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityRemoveEvent extends EntityEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final EntityRemoveEvent.Cause cause;

    @Internal
    public EntityRemoveEvent(@NotNull Entity entity, @NotNull EntityRemoveEvent.Cause cause) {
        super(entity);
        this.cause = cause;
    }

    @NotNull
    public EntityRemoveEvent.Cause getCause() {
        return this.cause;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    public static enum Cause {
        DEATH,
        DESPAWN,
        DROP,
        ENTER_BLOCK,
        EXPLODE,
        HIT,
        MERGE,
        OUT_OF_WORLD,
        PICKUP,
        PLAYER_QUIT,
        PLUGIN,
        TRANSFORMATION,
        UNLOAD,
        DISCARD;
    }
}
