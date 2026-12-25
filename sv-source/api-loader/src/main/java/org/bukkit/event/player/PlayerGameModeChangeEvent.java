package org.bukkit.event.player;

import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerGameModeChangeEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final GameMode newGameMode;
    private final PlayerGameModeChangeEvent.Cause cause;
    private Component cancelMessage;
    private boolean cancelled;

    @Deprecated(forRemoval = true)
    @Internal
    public PlayerGameModeChangeEvent(@NotNull Player player, @NotNull GameMode newGameMode) {
        this(player, newGameMode, PlayerGameModeChangeEvent.Cause.UNKNOWN, null);
    }

    @Internal
    public PlayerGameModeChangeEvent(
        @NotNull Player player, @NotNull GameMode newGameMode, @NotNull PlayerGameModeChangeEvent.Cause cause, @Nullable Component cancelMessage
    ) {
        super(player);
        this.newGameMode = newGameMode;
        this.cause = cause;
        this.cancelMessage = cancelMessage;
    }

    @NotNull
    public GameMode getNewGameMode() {
        return this.newGameMode;
    }

    @NotNull
    public PlayerGameModeChangeEvent.Cause getCause() {
        return this.cause;
    }

    @Nullable
    public Component cancelMessage() {
        return this.cancelMessage;
    }

    public void cancelMessage(@Nullable Component message) {
        this.cancelMessage = message;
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

    public static enum Cause {
        PLUGIN,
        COMMAND,
        DEFAULT_GAMEMODE,
        HARDCORE_DEATH,
        GAMEMODE_SWITCHER,
        UNKNOWN;
    }
}
