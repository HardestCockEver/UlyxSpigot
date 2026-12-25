package io.papermc.paper.event.block;

import java.util.List;
import org.bukkit.block.Block;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockExpEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class BlockBreakBlockEvent extends BlockExpEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Block source;
    private final List<ItemStack> drops;

    @Internal
    public BlockBreakBlockEvent(Block block, Block source, List<ItemStack> drops) {
        super(block, 0);
        this.source = source;
        this.drops = drops;
    }

    public List<ItemStack> getDrops() {
        return this.drops;
    }

    public Block getSource() {
        return this.source;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
