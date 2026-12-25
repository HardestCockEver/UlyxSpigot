package com.destroystokyo.paper.event.block;

import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

@Deprecated(forRemoval = true, since = "1.19.4")
public class TNTPrimeEvent extends BlockEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    @NotNull
    private final TNTPrimeEvent.PrimeReason reason;
    @Nullable
    private final Entity primerEntity;
    private boolean cancelled;

    @Internal
    public TNTPrimeEvent(@NotNull Block block, @NotNull TNTPrimeEvent.PrimeReason reason, @Nullable Entity primerEntity) {
        super(block);
        this.reason = reason;
        this.primerEntity = primerEntity;
    }

    @NotNull
    public TNTPrimeEvent.PrimeReason getReason() {
        return this.reason;
    }

    @Nullable
    public Entity getPrimerEntity() {
        return this.primerEntity;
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

    public static enum PrimeReason {
        EXPLOSION,
        FIRE,
        ITEM,
        PROJECTILE,
        REDSTONE;
    }
}
