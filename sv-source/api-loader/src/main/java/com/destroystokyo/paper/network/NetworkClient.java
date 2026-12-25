package com.destroystokyo.paper.network;

import java.net.InetSocketAddress;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface NetworkClient {
    InetSocketAddress getAddress();

    int getProtocolVersion();

    @Nullable InetSocketAddress getVirtualHost();
}
