package org.bukkit.event.player;

import com.google.common.base.Preconditions;
import java.util.Collection;
import org.bukkit.Warning;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

@Deprecated(since = "1.13")
@Warning(reason = "This event is no longer fired due to client changes")
public class PlayerChatTabCompleteEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final String message;
    private final String lastToken;
    private final Collection<String> completions;

    @Internal
    public PlayerChatTabCompleteEvent(@NotNull Player player, @NotNull String message, @NotNull Collection<String> completions) {
        super(player);
        Preconditions.checkArgument(message != null, "Message cannot be null");
        Preconditions.checkArgument(completions != null, "Completions cannot be null");
        this.message = message;
        int i = message.lastIndexOf(32);
        if (i < 0) {
            this.lastToken = message;
        } else {
            this.lastToken = message.substring(i + 1);
        }

        this.completions = completions;
    }

    @NotNull
    public String getChatMessage() {
        return this.message;
    }

    @NotNull
    public String getLastToken() {
        return this.lastToken;
    }

    @NotNull
    public Collection<String> getTabCompletions() {
        return this.completions;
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
