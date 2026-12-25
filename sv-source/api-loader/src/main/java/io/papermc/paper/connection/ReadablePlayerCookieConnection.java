package io.papermc.paper.connection;

import java.util.concurrent.CompletableFuture;
import org.bukkit.NamespacedKey;

public interface ReadablePlayerCookieConnection extends PlayerConnection {
    CompletableFuture<byte[]> retrieveCookie(NamespacedKey var1);
}
