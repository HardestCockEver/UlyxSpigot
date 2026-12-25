package io.papermc.paper.event.block;

import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class BlockBreakProgressUpdateEvent extends BlockEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final float progress;
    private final Entity entity;

    @Internal
    public BlockBreakProgressUpdateEvent(Block block, float progress, Entity entity) {
        super(block);
        this.progress = progress;
        this.entity = entity;
    }

    public float getProgress() {
        return this.progress;
    }

    public Entity getEntity() {
        return this.entity;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
