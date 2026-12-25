package org.bukkit.event.entity;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class LingeringPotionSplashEvent extends ProjectileHitEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final AreaEffectCloud effectCloud;
    private boolean allowEmptyAreaEffectCreation;
    private boolean cancelled;

    @Deprecated(since = "1.20.2", forRemoval = true)
    @Internal
    public LingeringPotionSplashEvent(@NotNull ThrownPotion potion, @NotNull AreaEffectCloud effectCloud) {
        this(potion, null, null, null, effectCloud);
    }

    @Internal
    public LingeringPotionSplashEvent(
        @NotNull ThrownPotion potion, @Nullable Entity hitEntity, @Nullable Block hitBlock, @Nullable BlockFace hitFace, @NotNull AreaEffectCloud effectCloud
    ) {
        super(potion, hitEntity, hitBlock, hitFace);
        this.effectCloud = effectCloud;
    }

    @NotNull
    public ThrownPotion getEntity() {
        return (ThrownPotion)this.entity;
    }

    @NotNull
    public AreaEffectCloud getAreaEffectCloud() {
        return this.effectCloud;
    }

    public void allowsEmptyCreation(boolean allowEmptyAreaEffectCreation) {
        this.allowEmptyAreaEffectCreation = allowEmptyAreaEffectCreation;
    }

    public boolean allowsEmptyCreation() {
        return this.allowEmptyAreaEffectCreation;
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
}
