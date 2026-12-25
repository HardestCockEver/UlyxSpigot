package io.papermc.paper.event.player;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerPickBlockEvent extends PlayerPickItemEvent {
    private final Block block;

    @Internal
    public PlayerPickBlockEvent(Player player, Block block, boolean includeData, int targetSlot, int sourceSlot) {
        super(player, includeData, targetSlot, sourceSlot);
        this.block = block;
    }

    public Block getBlock() {
        return this.block;
    }
}
