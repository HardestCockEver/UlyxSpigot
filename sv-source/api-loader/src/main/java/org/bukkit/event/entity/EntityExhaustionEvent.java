package org.bukkit.event.entity;

import org.bukkit.entity.HumanEntity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityExhaustionEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final EntityExhaustionEvent.ExhaustionReason exhaustionReason;
    private float exhaustion;
    private boolean cancelled;

    @Internal
    public EntityExhaustionEvent(@NotNull HumanEntity human, @NotNull EntityExhaustionEvent.ExhaustionReason exhaustionReason, float exhaustion) {
        super(human);
        this.exhaustionReason = exhaustionReason;
        this.exhaustion = exhaustion;
    }

    @NotNull
    public HumanEntity getEntity() {
        return (HumanEntity)super.entity;
    }

    @NotNull
    public EntityExhaustionEvent.ExhaustionReason getExhaustionReason() {
        return this.exhaustionReason;
    }

    public float getExhaustion() {
        return this.exhaustion;
    }

    public void setExhaustion(float exhaustion) {
        this.exhaustion = exhaustion;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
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

    public static enum ExhaustionReason {
        BLOCK_MINED,
        HUNGER_EFFECT,
        DAMAGED,
        ATTACK,
        JUMP_SPRINT,
        JUMP,
        SWIM,
        WALK_UNDERWATER,
        WALK_ON_WATER,
        SPRINT,
        CROUCH,
        WALK,
        REGEN,
        ENCHANTMENT_EFFECT,
        UNKNOWN;
    }
}
