package com.destroystokyo.paper.event.player;

import java.net.InetAddress;
import java.util.UUID;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerConnectionCloseEvent extends Event {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final UUID playerUniqueId;
    private final String playerName;
    private final InetAddress ipAddress;

    @Internal
    public PlayerConnectionCloseEvent(UUID playerUniqueId, String playerName, InetAddress ipAddress, boolean async) {
        super(async);
        this.playerUniqueId = playerUniqueId;
        this.playerName = playerName;
        this.ipAddress = ipAddress;
    }

    public UUID getPlayerUniqueId() {
        return this.playerUniqueId;
    }

    public String getPlayerName() {
        return this.playerName;
    }

    public InetAddress getIpAddress() {
        return this.ipAddress;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
