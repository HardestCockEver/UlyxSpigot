package org.bukkit.event.player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerQuitEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PlayerQuitEvent.QuitReason reason;
    private Component quitMessage;

    @Deprecated(forRemoval = true)
    @Internal
    public PlayerQuitEvent(@NotNull Player player, @Nullable String quitMessage) {
        this(player, quitMessage, null);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public PlayerQuitEvent(@NotNull Player player, @Nullable String quitMessage, @Nullable PlayerQuitEvent.QuitReason quitReason) {
        super(player);
        this.quitMessage = quitMessage != null ? LegacyComponentSerializer.legacySection().deserialize(quitMessage) : null;
        this.reason = quitReason == null ? PlayerQuitEvent.QuitReason.DISCONNECTED : quitReason;
    }

    @Deprecated(forRemoval = true)
    @Internal
    public PlayerQuitEvent(@NotNull Player player, @Nullable Component quitMessage) {
        this(player, quitMessage, null);
    }

    @Internal
    public PlayerQuitEvent(@NotNull Player player, @Nullable Component quitMessage, @Nullable PlayerQuitEvent.QuitReason quitReason) {
        super(player);
        this.quitMessage = quitMessage;
        this.reason = quitReason == null ? PlayerQuitEvent.QuitReason.DISCONNECTED : quitReason;
    }

    @Nullable
    public Component quitMessage() {
        return this.quitMessage;
    }

    public void quitMessage(@Nullable Component quitMessage) {
        this.quitMessage = quitMessage;
    }

    @Deprecated
    @Nullable
    public String getQuitMessage() {
        return this.quitMessage == null ? null : LegacyComponentSerializer.legacySection().serialize(this.quitMessage);
    }

    @Deprecated
    public void setQuitMessage(@Nullable String quitMessage) {
        this.quitMessage = quitMessage != null ? LegacyComponentSerializer.legacySection().deserialize(quitMessage) : null;
    }

    @NotNull
    public PlayerQuitEvent.QuitReason getReason() {
        return this.reason;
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

    public static enum QuitReason {
        DISCONNECTED,
        KICKED,
        TIMED_OUT,
        ERRONEOUS_STATE;
    }
}
