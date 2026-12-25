package org.spigotmc;

import ca.spottedleaf.moonrise.common.util.TickThread;
import net.minecraft.server.MinecraftServer;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class AsyncCatcher {
    public static void catchOp(String reason) {
        if (!UlyxConfig.isDeveloperDisableAsyncCatcher()) {
            if (!TickThread.isTickThread()) {
                MinecraftServer.LOGGER.error("Thread {} failed main thread check: {}", new Object[]{Thread.currentThread().getName(), reason, new Throwable()});
                throw new IllegalStateException("Asynchronous " + reason + "!");
            }
        }
    }
}
