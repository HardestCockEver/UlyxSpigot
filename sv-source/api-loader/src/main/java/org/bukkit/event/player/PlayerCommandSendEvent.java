package org.bukkit.event.player;

import java.util.Collection;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerCommandSendEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Collection<String> commands;

    @Internal
    public PlayerCommandSendEvent(@NotNull Player player, @NotNull Collection<String> commands) {
        super(player);
        this.commands = commands;
    }

    @NotNull
    public Collection<String> getCommands() {
        return this.commands;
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
