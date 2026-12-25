package org.bukkit.event.player;

import java.net.InetAddress;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Warning;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

@Warning(reason = "Listening to this event causes the player to be created early.")
@Deprecated(since = "1.21.6")
public class PlayerLoginEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final String hostname;
    private final InetAddress address;
    private final InetAddress realAddress;
    private PlayerLoginEvent.Result result = PlayerLoginEvent.Result.ALLOWED;
    private Component message = Component.empty();

    @Internal
    public PlayerLoginEvent(@NotNull Player player, @NotNull String hostname, @NotNull InetAddress address, @NotNull InetAddress realAddress) {
        super(player);
        this.hostname = hostname;
        this.address = address;
        this.realAddress = realAddress;
    }

    @Internal
    public PlayerLoginEvent(@NotNull Player player, @NotNull String hostname, @NotNull InetAddress address) {
        this(player, hostname, address, address);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public PlayerLoginEvent(
        @NotNull Player player,
        @NotNull String hostname,
        @NotNull InetAddress address,
        @NotNull PlayerLoginEvent.Result result,
        @NotNull String message,
        @NotNull InetAddress realAddress
    ) {
        this(player, hostname, address, realAddress);
        this.result = result;
        this.message = LegacyComponentSerializer.legacySection().deserialize(message);
    }

    @Internal
    public PlayerLoginEvent(
        @NotNull Player player,
        @NotNull String hostname,
        @NotNull InetAddress address,
        @NotNull PlayerLoginEvent.Result result,
        @NotNull Component message,
        @NotNull InetAddress realAddress
    ) {
        this(player, hostname, address, realAddress);
        this.result = result;
        this.message = message;
    }

    @NotNull
    public String getHostname() {
        return this.hostname;
    }

    @NotNull
    public InetAddress getAddress() {
        return this.address;
    }

    @NotNull
    public InetAddress getRealAddress() {
        return this.realAddress;
    }

    @NotNull
    public PlayerLoginEvent.Result getResult() {
        return this.result;
    }

    public void setResult(@NotNull PlayerLoginEvent.Result result) {
        this.result = result;
    }

    @NotNull
    public Component kickMessage() {
        return this.message;
    }

    public void kickMessage(@NotNull Component message) {
        this.message = message;
    }

    @Deprecated
    @NotNull
    public String getKickMessage() {
        return LegacyComponentSerializer.legacySection().serialize(this.message);
    }

    @Deprecated
    public void setKickMessage(@NotNull String message) {
        this.message = LegacyComponentSerializer.legacySection().deserialize(message);
    }

    public void allow() {
        this.result = PlayerLoginEvent.Result.ALLOWED;
        this.message = Component.empty();
    }

    @Deprecated
    public void disallow(@NotNull PlayerLoginEvent.Result result, @NotNull String message) {
        this.result = result;
        this.message = LegacyComponentSerializer.legacySection().deserialize(message);
    }

    public void disallow(@NotNull PlayerLoginEvent.Result result, @NotNull Component message) {
        this.result = result;
        this.message = message;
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

    public static enum Result {
        ALLOWED,
        KICK_FULL,
        KICK_BANNED,
        KICK_WHITELIST,
        KICK_OTHER;
    }
}
