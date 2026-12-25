package org.bukkit.event.player;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerChangedWorldEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final World from;

    @Internal
    public PlayerChangedWorldEvent(@NotNull Player player, @NotNull World from) {
        super(player);
        this.from = from;
    }

    @NotNull
    public World getFrom() {
        return this.from;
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
