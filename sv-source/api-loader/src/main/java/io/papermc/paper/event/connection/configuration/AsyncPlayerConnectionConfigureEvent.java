package io.papermc.paper.event.connection.configuration;

import io.papermc.paper.connection.PlayerConfigurationConnection;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.ApiStatus.Internal;

public class AsyncPlayerConnectionConfigureEvent extends Event {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PlayerConfigurationConnection connection;

    @Internal
    public AsyncPlayerConnectionConfigureEvent(PlayerConfigurationConnection connection) {
        super(true);
        this.connection = connection;
    }

    public PlayerConfigurationConnection getConnection() {
        return this.connection;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
