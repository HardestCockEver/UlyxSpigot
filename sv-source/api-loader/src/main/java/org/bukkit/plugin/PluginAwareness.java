package org.bukkit.plugin;

public interface PluginAwareness {
    public static enum Flags implements PluginAwareness {
        @Deprecated(since = "1.9", forRemoval = true)
        UTF8;
    }
}
