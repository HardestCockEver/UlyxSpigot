package org.bukkit.event.block;

import org.bukkit.block.Block;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public abstract class BlockEvent extends Event {
    protected Block block;

    protected BlockEvent(@NotNull Block block) {
        this.block = block;
    }

    @NotNull
    public final Block getBlock() {
        return this.block;
    }
}
