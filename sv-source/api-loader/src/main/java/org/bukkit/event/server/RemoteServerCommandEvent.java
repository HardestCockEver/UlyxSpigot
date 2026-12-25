package org.bukkit.event.server;

import org.bukkit.command.CommandSender;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class RemoteServerCommandEvent extends ServerCommandEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();

    @Internal
    public RemoteServerCommandEvent(@NotNull CommandSender sender, @NotNull String command) {
        super(sender, command);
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
