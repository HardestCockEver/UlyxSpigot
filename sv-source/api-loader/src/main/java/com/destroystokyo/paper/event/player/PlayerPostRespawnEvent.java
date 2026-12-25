package com.destroystokyo.paper.event.player;

import io.papermc.paper.event.player.AbstractRespawnEvent;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.Obsolete;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerPostRespawnEvent extends AbstractRespawnEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();

    @Internal
    public PlayerPostRespawnEvent(
        Player respawnPlayer,
        Location respawnLocation,
        boolean isBedSpawn,
        boolean isAnchorSpawn,
        boolean missingRespawnBlock,
        PlayerRespawnEvent.RespawnReason respawnReason
    ) {
        super(respawnPlayer, respawnLocation, isBedSpawn, isAnchorSpawn, missingRespawnBlock, respawnReason);
    }

    @Obsolete
    public Location getRespawnedLocation() {
        return super.getRespawnLocation();
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
