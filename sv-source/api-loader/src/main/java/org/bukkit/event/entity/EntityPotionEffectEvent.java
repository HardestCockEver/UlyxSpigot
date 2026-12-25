package org.bukkit.event.entity;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityPotionEffectEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PotionEffect oldEffect;
    private final PotionEffect newEffect;
    private final EntityPotionEffectEvent.Cause cause;
    private final EntityPotionEffectEvent.Action action;
    private boolean override;
    private boolean cancelled;

    @Internal
    public EntityPotionEffectEvent(
        @NotNull LivingEntity livingEntity,
        @Nullable PotionEffect oldEffect,
        @Nullable PotionEffect newEffect,
        @NotNull EntityPotionEffectEvent.Cause cause,
        @NotNull EntityPotionEffectEvent.Action action,
        boolean override
    ) {
        super(livingEntity);
        this.oldEffect = oldEffect;
        this.newEffect = newEffect;
        this.cause = cause;
        this.action = action;
        this.override = override;
    }

    @Nullable
    public PotionEffect getOldEffect() {
        return this.oldEffect;
    }

    @Nullable
    public PotionEffect getNewEffect() {
        return this.newEffect;
    }

    @NotNull
    public EntityPotionEffectEvent.Cause getCause() {
        return this.cause;
    }

    @NotNull
    public EntityPotionEffectEvent.Action getAction() {
        return this.action;
    }

    @NotNull
    public PotionEffectType getModifiedType() {
        return this.oldEffect == null ? (this.newEffect == null ? null : this.newEffect.getType()) : this.oldEffect.getType();
    }

    public boolean isOverride() {
        return this.override;
    }

    public void setOverride(boolean override) {
        this.override = override;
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

    public static enum Action {
        ADDED,
        CHANGED,
        CLEARED,
        REMOVED;
    }

    public static enum Cause {
        AREA_EFFECT_CLOUD,
        ARROW,
        ATTACK,
        AXOLOTL,
        BEACON,
        COMMAND,
        CONDUIT,
        CONVERSION,
        DEATH,
        DOLPHIN,
        EXPIRATION,
        FOOD,
        ILLUSION,
        MILK,
        NAUTILUS,
        @Deprecated(since = "1.21", forRemoval = true)
        PATROL_CAPTAIN,
        PLUGIN,
        POTION_DRINK,
        POTION_SPLASH,
        SPIDER_SPAWN,
        TOTEM,
        TURTLE_HELMET,
        UNKNOWN,
        VILLAGER_TRADE,
        WARDEN,
        WITHER_ROSE;
    }
}
