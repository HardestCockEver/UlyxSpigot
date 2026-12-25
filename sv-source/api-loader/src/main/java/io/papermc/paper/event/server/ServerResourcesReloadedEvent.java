package io.papermc.paper.event.server;

import org.bukkit.event.HandlerList;
import org.bukkit.event.server.ServerEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class ServerResourcesReloadedEvent extends ServerEvent {
    public static final HandlerList HANDLER_LIST = new HandlerList();
    private final ServerResourcesReloadedEvent.Cause cause;

    @Internal
    public ServerResourcesReloadedEvent(ServerResourcesReloadedEvent.Cause cause) {
        this.cause = cause;
    }

    public ServerResourcesReloadedEvent.Cause getCause() {
        return this.cause;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static enum Cause {
        COMMAND,
        PLUGIN;
    }
}
