package com.destroystokyo.paper.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface VersionFetcher {
    long getCacheTime();

    Component getVersionMessage();

    @Deprecated
    default Component getVersionMessage(String serverVersion) {
        return this.getVersionMessage();
    }

    @Internal
    public static class DummyVersionFetcher implements VersionFetcher {
        @Override
        public long getCacheTime() {
            return -1L;
        }

        @Override
        public Component getVersionMessage() {
            Bukkit.getLogger().warning("Version provider has not been set, cannot check for updates!");
            Bukkit.getLogger().info("Override the default implementation of org.bukkit.UnsafeValues#getVersionFetcher()");
            new Throwable().printStackTrace();
            return Component.text("Unable to check for updates. No version provider set.", NamedTextColor.RED);
        }
    }
}
