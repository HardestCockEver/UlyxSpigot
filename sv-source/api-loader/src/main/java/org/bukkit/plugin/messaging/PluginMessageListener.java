package org.bukkit.plugin.messaging;

import io.papermc.paper.connection.PlayerConnection;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Experimental;

@FunctionalInterface
public interface PluginMessageListener {
    void onPluginMessageReceived(@NotNull String var1, @NotNull Player var2, byte @NotNull [] var3);

    @Experimental
    default void onPluginMessageReceived(@NotNull String channel, @NotNull PlayerConnection connection, byte @NotNull [] message) {
    }
}
