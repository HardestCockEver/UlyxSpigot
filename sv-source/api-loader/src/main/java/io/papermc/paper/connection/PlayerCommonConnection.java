package io.papermc.paper.connection;

import com.destroystokyo.paper.ClientOption;
import java.util.Map;
import org.bukkit.ServerLinks;
import org.bukkit.plugin.messaging.PluginMessageRecipient;

public interface PlayerCommonConnection extends WritablePlayerCookieConnection, ReadablePlayerCookieConnection, PluginMessageRecipient {
    void sendReportDetails(Map<String, String> var1);

    void sendLinks(ServerLinks var1);

    void transfer(String var1, int var2);

    <T> T getClientOption(ClientOption<T> var1);
}
