package com.destroystokyo.paper.event.block;

import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockExpEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class BlockDestroyEvent extends BlockExpEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final BlockData newState;
    private boolean willDrop;
    private boolean playEffect = true;
    private BlockData effectBlock;
    private boolean cancelled;

    @Internal
    public BlockDestroyEvent(Block block, BlockData newState, BlockData effectBlock, int xp, boolean willDrop) {
        super(block, xp);
        this.newState = newState;
        this.effectBlock = effectBlock;
        this.willDrop = willDrop;
    }

    public BlockData getEffectBlock() {
        return this.effectBlock;
    }

    public void setEffectBlock(BlockData effectBlock) {
        this.effectBlock = effectBlock.clone();
    }

    public BlockData getNewState() {
        return this.newState.clone();
    }

    public boolean willDrop() {
        return this.willDrop;
    }

    public void setWillDrop(boolean willDrop) {
        this.willDrop = willDrop;
    }

    public boolean playEffect() {
        return this.playEffect;
    }

    public void setPlayEffect(boolean playEffect) {
        this.playEffect = playEffect;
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
