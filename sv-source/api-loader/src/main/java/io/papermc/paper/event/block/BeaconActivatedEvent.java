package io.papermc.paper.event.block;

import org.bukkit.block.Beacon;
import org.bukkit.block.Block;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class BeaconActivatedEvent extends BlockEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();

    @Internal
    public BeaconActivatedEvent(Block beacon) {
        super(beacon);
    }

    public Beacon getBeacon() {
        return (Beacon)this.block.getState();
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
