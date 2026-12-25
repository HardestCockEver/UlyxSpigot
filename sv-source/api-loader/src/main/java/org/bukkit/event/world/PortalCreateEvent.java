package org.bukkit.event.world;

import java.util.List;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PortalCreateEvent extends WorldEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final List<BlockState> blocks;
    private final Entity entity;
    private final PortalCreateEvent.CreateReason reason;
    private boolean cancelled;

    @Deprecated(since = "1.14.1", forRemoval = true)
    @Internal
    public PortalCreateEvent(@NotNull List<BlockState> blocks, @NotNull World world, @NotNull PortalCreateEvent.CreateReason reason) {
        this(blocks, world, null, reason);
    }

    @Internal
    public PortalCreateEvent(@NotNull List<BlockState> blocks, @NotNull World world, @Nullable Entity entity, @NotNull PortalCreateEvent.CreateReason reason) {
        super(world);
        this.blocks = blocks;
        this.entity = entity;
        this.reason = reason;
    }

    @NotNull
    public List<BlockState> getBlocks() {
        return this.blocks;
    }

    @Nullable
    public Entity getEntity() {
        return this.entity;
    }

    @NotNull
    public PortalCreateEvent.CreateReason getReason() {
        return this.reason;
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

    public static enum CreateReason {
        FIRE,
        NETHER_PAIR,
        END_PLATFORM;
    }
}
