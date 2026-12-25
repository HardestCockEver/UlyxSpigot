package org.bukkit.plugin.messaging;

import io.papermc.paper.connection.PlayerConnection;
import java.util.Set;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Experimental;

public interface Messenger {
    int MAX_MESSAGE_SIZE = 1048576;
    int MAX_CHANNEL_SIZE = Integer.getInteger("paper.maxCustomChannelName", 32767);

    boolean isReservedChannel(@NotNull String var1);

    void registerOutgoingPluginChannel(@NotNull Plugin var1, @NotNull String var2);

    void unregisterOutgoingPluginChannel(@NotNull Plugin var1, @NotNull String var2);

    void unregisterOutgoingPluginChannel(@NotNull Plugin var1);

    @NotNull
    PluginMessageListenerRegistration registerIncomingPluginChannel(@NotNull Plugin var1, @NotNull String var2, @NotNull PluginMessageListener var3);

    void unregisterIncomingPluginChannel(@NotNull Plugin var1, @NotNull String var2, @NotNull PluginMessageListener var3);

    void unregisterIncomingPluginChannel(@NotNull Plugin var1, @NotNull String var2);

    void unregisterIncomingPluginChannel(@NotNull Plugin var1);

    @NotNull
    Set<String> getOutgoingChannels();

    @NotNull
    Set<String> getOutgoingChannels(@NotNull Plugin var1);

    @NotNull
    Set<String> getIncomingChannels();

    @NotNull
    Set<String> getIncomingChannels(@NotNull Plugin var1);

    @NotNull
    Set<PluginMessageListenerRegistration> getIncomingChannelRegistrations(@NotNull Plugin var1);

    @NotNull
    Set<PluginMessageListenerRegistration> getIncomingChannelRegistrations(@NotNull String var1);

    @NotNull
    Set<PluginMessageListenerRegistration> getIncomingChannelRegistrations(@NotNull Plugin var1, @NotNull String var2);

    boolean isRegistrationValid(@NotNull PluginMessageListenerRegistration var1);

    boolean isIncomingChannelRegistered(@NotNull Plugin var1, @NotNull String var2);

    boolean isOutgoingChannelRegistered(@NotNull Plugin var1, @NotNull String var2);

    @Deprecated
    void dispatchIncomingMessage(@NotNull Player var1, @NotNull String var2, byte @NotNull [] var3);

    @Experimental
    void dispatchIncomingMessage(@NotNull PlayerConnection var1, @NotNull String var2, byte @NotNull [] var3);
}
