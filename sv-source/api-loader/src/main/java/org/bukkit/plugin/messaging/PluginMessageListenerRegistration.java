package org.bukkit.plugin.messaging;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public final class PluginMessageListenerRegistration {
    private final Messenger messenger;
    private final Plugin plugin;
    private final String channel;
    private final PluginMessageListener listener;

    public PluginMessageListenerRegistration(
        @NotNull Messenger messenger, @NotNull Plugin plugin, @NotNull String channel, @NotNull PluginMessageListener listener
    ) {
        if (messenger == null) {
            throw new IllegalArgumentException("Messenger cannot be null!");
        } else if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null!");
        } else if (channel == null) {
            throw new IllegalArgumentException("Channel cannot be null!");
        } else if (listener == null) {
            throw new IllegalArgumentException("Listener cannot be null!");
        } else {
            this.messenger = messenger;
            this.plugin = plugin;
            this.channel = channel;
            this.listener = listener;
        }
    }

    @NotNull
    public String getChannel() {
        return this.channel;
    }

    @NotNull
    public PluginMessageListener getListener() {
        return this.listener;
    }

    @NotNull
    public Plugin getPlugin() {
        return this.plugin;
    }

    public boolean isValid() {
        return this.messenger.isRegistrationValid(this);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        } else if (this.getClass() != obj.getClass()) {
            return false;
        } else {
            PluginMessageListenerRegistration other = (PluginMessageListenerRegistration)obj;
            if (this.messenger != other.messenger && !this.messenger.equals(other.messenger)) {
                return false;
            } else if (this.plugin != other.plugin && !this.plugin.equals(other.plugin)) {
                return false;
            } else {
                return !this.channel.equals(other.channel) ? false : this.listener == other.listener || this.listener.equals(other.listener);
            }
        }
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 53 * hash + this.messenger.hashCode();
        hash = 53 * hash + this.plugin.hashCode();
        hash = 53 * hash + this.channel.hashCode();
        return 53 * hash + this.listener.hashCode();
    }
}
