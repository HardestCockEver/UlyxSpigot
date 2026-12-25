package org.bukkit.event.block;

import com.google.common.base.Preconditions;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class CauldronLevelChangeEvent extends BlockEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Entity entity;
    private final CauldronLevelChangeEvent.ChangeReason reason;
    private final BlockState newState;
    private boolean cancelled;

    @Internal
    public CauldronLevelChangeEvent(
        @NotNull Block block, @Nullable Entity entity, @NotNull CauldronLevelChangeEvent.ChangeReason reason, @NotNull BlockState newBlock
    ) {
        super(block);
        this.entity = entity;
        this.reason = reason;
        this.newState = newBlock;
    }

    @Nullable
    public Entity getEntity() {
        return this.entity;
    }

    @NotNull
    public CauldronLevelChangeEvent.ChangeReason getReason() {
        return this.reason;
    }

    @NotNull
    public BlockState getNewState() {
        return this.newState;
    }

    @Deprecated(since = "1.17")
    public int getOldLevel() {
        BlockData oldBlock = this.getBlock().getBlockData();
        return oldBlock instanceof Levelled ? ((Levelled)oldBlock).getLevel() : (oldBlock.getMaterial() == Material.CAULDRON ? 0 : 3);
    }

    @Deprecated(since = "1.17")
    public int getNewLevel() {
        BlockData newBlock = this.newState.getBlockData();
        return newBlock instanceof Levelled ? ((Levelled)newBlock).getLevel() : (newBlock.getMaterial() == Material.CAULDRON ? 0 : 3);
    }

    @Deprecated(since = "1.17")
    public void setNewLevel(int newLevel) {
        Preconditions.checkArgument(0 <= newLevel && newLevel <= 3, "Cauldron level out of bounds 0 <= %s <= 3", newLevel);
        if (newLevel == 0) {
            this.newState.setType(Material.CAULDRON);
        } else if (this.newState.getBlockData() instanceof Levelled) {
            ((Levelled)this.newState.getBlockData()).setLevel(newLevel);
        }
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

    public static enum ChangeReason {
        BUCKET_FILL,
        BUCKET_EMPTY,
        BOTTLE_FILL,
        BOTTLE_EMPTY,
        BANNER_WASH,
        ARMOR_WASH,
        SHULKER_WASH,
        EXTINGUISH,
        EVAPORATE,
        NATURAL_FILL,
        UNKNOWN;
    }
}
