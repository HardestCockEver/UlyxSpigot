package io.papermc.paper.event.block;

import org.bukkit.Material;
import org.bukkit.block.Beacon;
import org.bukkit.block.Block;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class BeaconDeactivatedEvent extends BlockEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();

    @Internal
    public BeaconDeactivatedEvent(Block beacon) {
        super(beacon);
    }

    public @Nullable Beacon getBeacon() {
        return this.block.getType() == Material.BEACON ? (Beacon)this.block.getState() : null;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
