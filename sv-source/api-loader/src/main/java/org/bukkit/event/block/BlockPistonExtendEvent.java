package org.bukkit.event.block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class BlockPistonExtendEvent extends BlockPistonEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final int length;
    private List<Block> blocks;

    @Deprecated(since = "1.8", forRemoval = true)
    @Internal
    public BlockPistonExtendEvent(@NotNull Block block, int length, @NotNull BlockFace direction) {
        super(block, direction);
        this.length = length;
    }

    @Internal
    public BlockPistonExtendEvent(@NotNull Block block, @NotNull List<Block> blocks, @NotNull BlockFace direction) {
        super(block, direction);
        this.length = blocks.size();
        this.blocks = blocks;
    }

    @Deprecated(since = "1.8")
    public int getLength() {
        return this.length;
    }

    @NotNull
    public @Unmodifiable List<Block> getBlocks() {
        if (this.blocks == null) {
            List<Block> tmp = new ArrayList<>();

            for (int i = 0; i < this.length; i++) {
                tmp.add(this.block.getRelative(this.getDirection(), i + 1));
            }

            this.blocks = Collections.unmodifiableList(tmp);
        }

        return this.blocks;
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
