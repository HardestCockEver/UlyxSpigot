package io.papermc.paper.event.block;

import org.bukkit.block.Block;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class BlockFailedDispenseEvent extends BlockEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private boolean shouldPlayEffect = true;

    @Internal
    public BlockFailedDispenseEvent(Block block) {
        super(block);
    }

    public boolean shouldPlayEffect() {
        return this.shouldPlayEffect;
    }

    public void shouldPlayEffect(boolean playEffect) {
        this.shouldPlayEffect = playEffect;
    }

    @Override
    public boolean callEvent() {
        super.callEvent();
        return this.shouldPlayEffect();
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
