package com.destroystokyo.paper.event.entity;

import java.util.Collections;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LightningStrike;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityTransformEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class EntityZapEvent extends EntityTransformEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final LightningStrike bolt;
    private boolean cancelled;

    @Internal
    public EntityZapEvent(Entity entity, LightningStrike bolt, Entity replacementEntity) {
        super(entity, Collections.singletonList(replacementEntity), EntityTransformEvent.TransformReason.LIGHTNING);
        this.bolt = bolt;
    }

    public LightningStrike getBolt() {
        return this.bolt;
    }

    public Entity getReplacementEntity() {
        return super.getTransformedEntity();
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
