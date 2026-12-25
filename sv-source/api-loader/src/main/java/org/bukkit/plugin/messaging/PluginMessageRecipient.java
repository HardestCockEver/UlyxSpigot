package org.bukkit.plugin.messaging;

import java.util.Set;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public interface PluginMessageRecipient {
    void sendPluginMessage(@NotNull Plugin var1, @NotNull String var2, byte @NotNull [] var3);

    @NotNull
    Set<String> getListeningPluginChannels();
}
