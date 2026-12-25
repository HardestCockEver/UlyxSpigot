package io.papermc.paper.connection;

import org.bukkit.NamespacedKey;

public interface WritablePlayerCookieConnection extends PlayerConnection {
    void storeCookie(NamespacedKey var1, byte[] var2);
}
