package org.bukkit.event.player;

import io.papermc.paper.entity.TeleportFlag;
import java.util.Collections;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerTeleportEvent extends PlayerMoveEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Set<TeleportFlag.Relative> teleportFlags;
    private PlayerTeleportEvent.TeleportCause cause = PlayerTeleportEvent.TeleportCause.UNKNOWN;

    @Internal
    public PlayerTeleportEvent(@NotNull Player player, @NotNull Location from, @Nullable Location to) {
        super(player, from, to);
        this.teleportFlags = Collections.emptySet();
    }

    @Internal
    public PlayerTeleportEvent(@NotNull Player player, @NotNull Location from, @Nullable Location to, @NotNull PlayerTeleportEvent.TeleportCause cause) {
        this(player, from, to);
        this.cause = cause;
    }

    @Internal
    public PlayerTeleportEvent(
        @NotNull Player player,
        @NotNull Location from,
        @Nullable Location to,
        @NotNull PlayerTeleportEvent.TeleportCause cause,
        @NotNull Set<TeleportFlag.Relative> teleportFlags
    ) {
        super(player, from, to);
        this.cause = cause;
        this.teleportFlags = teleportFlags;
    }

    @NotNull
    public PlayerTeleportEvent.TeleportCause getCause() {
        return this.cause;
    }

    @NotNull
    public @Unmodifiable Set<TeleportFlag.Relative> getRelativeTeleportationFlags() {
        return this.teleportFlags;
    }

    @Deprecated(forRemoval = true)
    @Contract("-> true")
    public boolean willDismountPlayer() {
        return true;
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

    public static enum TeleportCause {
        ENDER_PEARL,
        COMMAND,
        PLUGIN,
        NETHER_PORTAL,
        END_PORTAL,
        SPECTATE,
        END_GATEWAY,
        CONSUMABLE_EFFECT,
        DISMOUNT,
        EXIT_BED,
        UNKNOWN;

        @Deprecated(since = "1.21.5", forRemoval = true)
        public static final PlayerTeleportEvent.TeleportCause CHORUS_FRUIT = CONSUMABLE_EFFECT;
    }
}
