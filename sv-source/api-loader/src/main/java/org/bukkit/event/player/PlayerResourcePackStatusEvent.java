package org.bukkit.event.player;

import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerResourcePackStatusEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final UUID id;
    private final PlayerResourcePackStatusEvent.Status status;

    @Internal
    public PlayerResourcePackStatusEvent(@NotNull Player player, @NotNull UUID id, @NotNull PlayerResourcePackStatusEvent.Status resourcePackStatus) {
        super(player);
        this.id = id;
        this.status = resourcePackStatus;
    }

    @NotNull
    public UUID getID() {
        return this.id;
    }

    @NotNull
    public PlayerResourcePackStatusEvent.Status getStatus() {
        return this.status;
    }

    @Deprecated(forRemoval = true)
    @Contract("-> null")
    public String getHash() {
        return null;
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

    public static enum Status {
        SUCCESSFULLY_LOADED,
        DECLINED,
        FAILED_DOWNLOAD,
        ACCEPTED,
        DOWNLOADED,
        INVALID_URL,
        FAILED_RELOAD,
        DISCARDED;
    }
}
