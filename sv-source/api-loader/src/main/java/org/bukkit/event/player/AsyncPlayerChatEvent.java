package org.bukkit.event.player;

import com.google.common.base.Preconditions;
import java.util.IllegalFormatException;
import java.util.Set;
import org.bukkit.Warning;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

@Deprecated
@Warning(reason = "Don't nag on old event yet")
public class AsyncPlayerChatEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private String message;
    private String format = "<%1$s> %2$s";
    private final Set<Player> recipients;
    private boolean cancelled;

    @Internal
    public AsyncPlayerChatEvent(boolean async, @NotNull Player player, @NotNull String message, @NotNull Set<Player> players) {
        super(player, async);
        this.message = message;
        this.recipients = players;
    }

    @NotNull
    public String getMessage() {
        return this.message;
    }

    public void setMessage(@NotNull String message) {
        this.message = message;
    }

    @NotNull
    public String getFormat() {
        return this.format;
    }

    public void setFormat(@NotNull String format) throws IllegalFormatException, NullPointerException {
        Preconditions.checkArgument(format != null, "format cannot be null");

        try {
            String.format(format, this.player, this.message);
        } catch (RuntimeException var3) {
            var3.fillInStackTrace();
            throw var3;
        }

        this.format = format;
    }

    @NotNull
    public Set<Player> getRecipients() {
        return this.recipients;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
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
