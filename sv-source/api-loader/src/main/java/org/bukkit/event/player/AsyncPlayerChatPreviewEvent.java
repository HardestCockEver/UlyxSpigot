package org.bukkit.event.player;

import java.util.Set;
import org.bukkit.Warning;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

@Deprecated(since = "1.19.1")
@Warning
public class AsyncPlayerChatPreviewEvent extends AsyncPlayerChatEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();

    @Internal
    public AsyncPlayerChatPreviewEvent(boolean async, @NotNull Player player, @NotNull String message, @NotNull Set<Player> players) {
        super(async, player, message, players);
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
