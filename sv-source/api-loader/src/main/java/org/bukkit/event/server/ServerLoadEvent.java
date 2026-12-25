package org.bukkit.event.server;

import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class ServerLoadEvent extends ServerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final ServerLoadEvent.LoadType type;

    @Internal
    public ServerLoadEvent(@NotNull ServerLoadEvent.LoadType type) {
        this.type = type;
    }

    @NotNull
    public ServerLoadEvent.LoadType getType() {
        return this.type;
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

    public static enum LoadType {
        STARTUP,
        RELOAD;
    }
}
