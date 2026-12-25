package org.bukkit.event.player;

import java.net.InetAddress;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Warning;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

@Deprecated(since = "1.3.2")
@Warning(reason = "This event causes a login thread to synchronize with the main thread")
public class PlayerPreLoginEvent extends Event {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final String name;
    private final InetAddress ipAddress;
    private final UUID uniqueId;
    private PlayerPreLoginEvent.Result result = PlayerPreLoginEvent.Result.ALLOWED;
    private Component message = Component.empty();

    @Deprecated(since = "1.7.5", forRemoval = true)
    @Internal
    public PlayerPreLoginEvent(@NotNull String name, @NotNull InetAddress ipAddress) {
        this(name, ipAddress, null);
    }

    @Internal
    public PlayerPreLoginEvent(@NotNull String name, @NotNull InetAddress ipAddress, @NotNull UUID uniqueId) {
        this.name = name;
        this.ipAddress = ipAddress;
        this.uniqueId = uniqueId;
    }

    @NotNull
    public PlayerPreLoginEvent.Result getResult() {
        return this.result;
    }

    public void setResult(@NotNull PlayerPreLoginEvent.Result result) {
        this.result = result;
    }

    @NotNull
    public Component kickMessage() {
        return this.message;
    }

    public void kickMessage(@NotNull Component message) {
        this.message = message;
    }

    public void disallow(@NotNull PlayerPreLoginEvent.Result result, @NotNull Component message) {
        this.result = result;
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
        this.result = PlayerPreLoginEvent.Result.ALLOWED;
        this.message = Component.empty();
    }

    @Deprecated
    public void disallow(@NotNull PlayerPreLoginEvent.Result result, @NotNull String message) {
        this.result = result;
        this.message = LegacyComponentSerializer.legacySection().deserialize(message);
    }

    @NotNull
    public String getName() {
        return this.name;
    }

    @NotNull
    public InetAddress getAddress() {
        return this.ipAddress;
    }

    @NotNull
    public UUID getUniqueId() {
        return this.uniqueId;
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
