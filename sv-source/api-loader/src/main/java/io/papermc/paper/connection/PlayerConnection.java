package io.papermc.paper.connection;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import net.kyori.adventure.text.Component;
import org.jspecify.annotations.Nullable;

public interface PlayerConnection {
    void disconnect(Component var1);

    boolean isConnected();

    boolean isTransferred();

    SocketAddress getAddress();

    InetSocketAddress getClientAddress();

    @Nullable InetSocketAddress getVirtualHost();

    @Nullable InetSocketAddress getHAProxyAddress();
}
