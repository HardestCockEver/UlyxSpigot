package io.papermc.paper.event.connection;

import io.papermc.paper.connection.PlayerConnection;
import net.kyori.adventure.text.Component;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.Nullable;

public class PlayerConnectionValidateLoginEvent extends Event {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PlayerConnection connection;
    private @Nullable Component kickMessage;

    @Internal
    public PlayerConnectionValidateLoginEvent(PlayerConnection connection, @Nullable Component kickMessage) {
        super(false);
        this.connection = connection;
        this.kickMessage = kickMessage;
    }

    public PlayerConnection getConnection() {
        return this.connection;
    }

    public void allow() {
        this.kickMessage = null;
    }

    public void kickMessage(Component message) {
        this.kickMessage = message;
    }

    public @Nullable Component getKickMessage() {
        return this.kickMessage;
    }

    public boolean isAllowed() {
        return this.kickMessage == null;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
