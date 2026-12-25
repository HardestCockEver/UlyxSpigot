package org.bukkit.event.entity;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class ProjectileHitEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Entity hitEntity;
    private final Block hitBlock;
    private final BlockFace hitFace;
    private boolean cancelled;

    @Deprecated(forRemoval = true)
    @Internal
    public ProjectileHitEvent(@NotNull Projectile projectile) {
        this(projectile, null, null, null);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public ProjectileHitEvent(@NotNull Projectile projectile, @Nullable Entity hitEntity) {
        this(projectile, hitEntity, null, null);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public ProjectileHitEvent(@NotNull Projectile projectile, @Nullable Block hitBlock) {
        this(projectile, null, hitBlock, null);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public ProjectileHitEvent(@NotNull Projectile projectile, @Nullable Entity hitEntity, @Nullable Block hitBlock) {
        this(projectile, hitEntity, hitBlock, null);
    }

    @Internal
    public ProjectileHitEvent(@NotNull Projectile projectile, @Nullable Entity hitEntity, @Nullable Block hitBlock, @Nullable BlockFace hitFace) {
        super(projectile);
        this.hitEntity = hitEntity;
        this.hitBlock = hitBlock;
        this.hitFace = hitFace;
    }

    @NotNull
    public Projectile getEntity() {
        return (Projectile)this.entity;
    }

    @Nullable
    public Entity getHitEntity() {
        return this.hitEntity;
    }

    @Nullable
    public Block getHitBlock() {
        return this.hitBlock;
    }

    @Nullable
    public BlockFace getHitBlockFace() {
        return this.hitFace;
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
