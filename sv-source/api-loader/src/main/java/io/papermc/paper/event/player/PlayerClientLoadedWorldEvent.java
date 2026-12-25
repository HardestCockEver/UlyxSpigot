package io.papermc.paper.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerClientLoadedWorldEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final boolean timeout;

    @Internal
    public PlayerClientLoadedWorldEvent(Player player, boolean timeout) {
        super(player);
        this.timeout = timeout;
    }

    public boolean isTimeout() {
        return this.timeout;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
