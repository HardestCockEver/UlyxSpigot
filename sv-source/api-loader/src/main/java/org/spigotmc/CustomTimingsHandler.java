package org.spigotmc;

import co.aikar.timings.Timing;
import co.aikar.timings.Timings;
import co.aikar.timings.TimingsManager;
import java.lang.reflect.Method;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.plugin.AuthorNagException;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public final class CustomTimingsHandler {
    private final Timing handler;

    public CustomTimingsHandler(@NotNull String name) {
        new AuthorNagException("Deprecated use of CustomTimingsHandler. Timings has been removed.").printStackTrace();

        Timing timing;
        try {
            Method ofSafe = TimingsManager.class.getDeclaredMethod("getHandler", String.class, String.class, Timing.class);
            ofSafe.setAccessible(true);
            timing = (Timing)ofSafe.invoke(null, "Minecraft", "(Deprecated API) " + name, null);
        } catch (Exception var4) {
            var4.printStackTrace();
            Bukkit.getLogger().log(Level.SEVERE, "This handler could not be registered");
            timing = Timings.NULL_HANDLER;
        }

        this.handler = timing;
    }

    public void startTiming() {
        this.handler.startTiming();
    }

    public void stopTiming() {
        this.handler.stopTiming();
    }
}
