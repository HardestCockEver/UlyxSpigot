package org.bukkit.plugin.messaging;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSet.Builder;
import io.papermc.paper.connection.PlayerConnection;
import io.papermc.paper.connection.PlayerGameConnection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import org.apache.commons.lang3.StringUtils;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public class StandardMessenger implements Messenger {
    private final Map<String, Set<PluginMessageListenerRegistration>> incomingByChannel = new HashMap<>();
    private final Map<Plugin, Set<PluginMessageListenerRegistration>> incomingByPlugin = new HashMap<>();
    private final Map<String, Set<Plugin>> outgoingByChannel = new HashMap<>();
    private final Map<Plugin, Set<String>> outgoingByPlugin = new HashMap<>();
    private final Object incomingLock = new Object();
    private final Object outgoingLock = new Object();

    private void addToOutgoing(@NotNull Plugin plugin, @NotNull String channel) {
        synchronized (this.outgoingLock) {
            Set<Plugin> plugins = this.outgoingByChannel.get(channel);
            Set<String> channels = this.outgoingByPlugin.get(plugin);
            if (plugins == null) {
                plugins = new HashSet<>();
                this.outgoingByChannel.put(channel, plugins);
            }

            if (channels == null) {
                channels = new HashSet<>();
                this.outgoingByPlugin.put(plugin, channels);
            }

            plugins.add(plugin);
            channels.add(channel);
        }
    }

    private void removeFromOutgoing(@NotNull Plugin plugin, @NotNull String channel) {
        synchronized (this.outgoingLock) {
            Set<Plugin> plugins = this.outgoingByChannel.get(channel);
            Set<String> channels = this.outgoingByPlugin.get(plugin);
            if (plugins != null) {
                plugins.remove(plugin);
                if (plugins.isEmpty()) {
                    this.outgoingByChannel.remove(channel);
                }
            }

            if (channels != null) {
                channels.remove(channel);
                if (channels.isEmpty()) {
                    this.outgoingByChannel.remove(channel);
                }
            }
        }
    }

    private void removeFromOutgoing(@NotNull Plugin plugin) {
        synchronized (this.outgoingLock) {
            Set<String> channels = this.outgoingByPlugin.get(plugin);
            if (channels != null) {
                String[] toRemove = channels.toArray(new String[channels.size()]);
                this.outgoingByPlugin.remove(plugin);

                for (String channel : toRemove) {
                    this.removeFromOutgoing(plugin, channel);
                }
            }
        }
    }

    private void addToIncoming(@NotNull PluginMessageListenerRegistration registration) {
        synchronized (this.incomingLock) {
            Set<PluginMessageListenerRegistration> registrations = this.incomingByChannel.get(registration.getChannel());
            if (registrations == null) {
                registrations = new HashSet<>();
                this.incomingByChannel.put(registration.getChannel(), registrations);
            } else if (registrations.contains(registration)) {
                throw new IllegalArgumentException("This registration already exists");
            }

            registrations.add(registration);
            registrations = this.incomingByPlugin.get(registration.getPlugin());
            if (registrations == null) {
                registrations = new HashSet<>();
                this.incomingByPlugin.put(registration.getPlugin(), registrations);
            } else if (registrations.contains(registration)) {
                throw new IllegalArgumentException("This registration already exists");
            }

            registrations.add(registration);
        }
    }

    private void removeFromIncoming(@NotNull PluginMessageListenerRegistration registration) {
        synchronized (this.incomingLock) {
            Set<PluginMessageListenerRegistration> registrations = this.incomingByChannel.get(registration.getChannel());
            if (registrations != null) {
                registrations.remove(registration);
                if (registrations.isEmpty()) {
                    this.incomingByChannel.remove(registration.getChannel());
                }
            }

            registrations = this.incomingByPlugin.get(registration.getPlugin());
            if (registrations != null) {
                registrations.remove(registration);
                if (registrations.isEmpty()) {
                    this.incomingByPlugin.remove(registration.getPlugin());
                }
            }
        }
    }

    private void removeFromIncoming(@NotNull Plugin plugin, @NotNull String channel) {
        synchronized (this.incomingLock) {
            Set<PluginMessageListenerRegistration> registrations = this.incomingByPlugin.get(plugin);
            if (registrations != null) {
                PluginMessageListenerRegistration[] toRemove = registrations.toArray(new PluginMessageListenerRegistration[registrations.size()]);

                for (PluginMessageListenerRegistration registration : toRemove) {
                    if (registration.getChannel().equals(channel)) {
                        this.removeFromIncoming(registration);
                    }
                }
            }
        }
    }

    private void removeFromIncoming(@NotNull Plugin plugin) {
        synchronized (this.incomingLock) {
            Set<PluginMessageListenerRegistration> registrations = this.incomingByPlugin.get(plugin);
            if (registrations != null) {
                PluginMessageListenerRegistration[] toRemove = registrations.toArray(new PluginMessageListenerRegistration[registrations.size()]);
                this.incomingByPlugin.remove(plugin);

                for (PluginMessageListenerRegistration registration : toRemove) {
                    this.removeFromIncoming(registration);
                }
            }
        }
    }

    @Override
    public boolean isReservedChannel(@NotNull String channel) {
        channel = validateAndCorrectChannel(channel);
        return channel.equals("minecraft:register") || channel.equals("minecraft:unregister");
    }

    @Override
    public void registerOutgoingPluginChannel(@NotNull Plugin plugin, @NotNull String channel) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            channel = validateAndCorrectChannel(channel);
            if (this.isReservedChannel(channel)) {
                throw new ReservedChannelException(channel);
            } else {
                this.addToOutgoing(plugin, channel);
            }
        }
    }

    @Override
    public void unregisterOutgoingPluginChannel(@NotNull Plugin plugin, @NotNull String channel) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            channel = validateAndCorrectChannel(channel);
            this.removeFromOutgoing(plugin, channel);
        }
    }

    @Override
    public void unregisterOutgoingPluginChannel(@NotNull Plugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            this.removeFromOutgoing(plugin);
        }
    }

    @NotNull
    @Override
    public PluginMessageListenerRegistration registerIncomingPluginChannel(
        @NotNull Plugin plugin, @NotNull String channel, @NotNull PluginMessageListener listener
    ) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            channel = validateAndCorrectChannel(channel);
            if (this.isReservedChannel(channel)) {
                throw new ReservedChannelException(channel);
            } else if (listener == null) {
                throw new IllegalArgumentException("Listener cannot be null");
            } else {
                PluginMessageListenerRegistration result = new PluginMessageListenerRegistration(this, plugin, channel, listener);
                this.addToIncoming(result);
                return result;
            }
        }
    }

    @Override
    public void unregisterIncomingPluginChannel(@NotNull Plugin plugin, @NotNull String channel, @NotNull PluginMessageListener listener) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else if (listener == null) {
            throw new IllegalArgumentException("Listener cannot be null");
        } else {
            channel = validateAndCorrectChannel(channel);
            this.removeFromIncoming(new PluginMessageListenerRegistration(this, plugin, channel, listener));
        }
    }

    @Override
    public void unregisterIncomingPluginChannel(@NotNull Plugin plugin, @NotNull String channel) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            channel = validateAndCorrectChannel(channel);
            this.removeFromIncoming(plugin, channel);
        }
    }

    @Override
    public void unregisterIncomingPluginChannel(@NotNull Plugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            this.removeFromIncoming(plugin);
        }
    }

    @NotNull
    @Override
    public Set<String> getOutgoingChannels() {
        synchronized (this.outgoingLock) {
            Set<String> keys = this.outgoingByChannel.keySet();
            return ImmutableSet.copyOf(keys);
        }
    }

    @NotNull
    @Override
    public Set<String> getOutgoingChannels(@NotNull Plugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            synchronized (this.outgoingLock) {
                Set<String> channels = this.outgoingByPlugin.get(plugin);
                return channels != null ? ImmutableSet.copyOf(channels) : ImmutableSet.of();
            }
        }
    }

    @NotNull
    @Override
    public Set<String> getIncomingChannels() {
        synchronized (this.incomingLock) {
            Set<String> keys = this.incomingByChannel.keySet();
            return ImmutableSet.copyOf(keys);
        }
    }

    @NotNull
    @Override
    public Set<String> getIncomingChannels(@NotNull Plugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            synchronized (this.incomingLock) {
                Set<PluginMessageListenerRegistration> registrations = this.incomingByPlugin.get(plugin);
                if (registrations == null) {
                    return ImmutableSet.of();
                } else {
                    Builder<String> builder = ImmutableSet.builder();

                    for (PluginMessageListenerRegistration registration : registrations) {
                        builder.add(registration.getChannel());
                    }

                    return builder.build();
                }
            }
        }
    }

    @NotNull
    @Override
    public Set<PluginMessageListenerRegistration> getIncomingChannelRegistrations(@NotNull Plugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            synchronized (this.incomingLock) {
                Set<PluginMessageListenerRegistration> registrations = this.incomingByPlugin.get(plugin);
                return registrations != null ? ImmutableSet.copyOf(registrations) : ImmutableSet.of();
            }
        }
    }

    @NotNull
    @Override
    public Set<PluginMessageListenerRegistration> getIncomingChannelRegistrations(@NotNull String channel) {
        channel = validateAndCorrectChannel(channel);
        synchronized (this.incomingLock) {
            Set<PluginMessageListenerRegistration> registrations = this.incomingByChannel.get(channel);
            return registrations != null ? ImmutableSet.copyOf(registrations) : ImmutableSet.of();
        }
    }

    @NotNull
    @Override
    public Set<PluginMessageListenerRegistration> getIncomingChannelRegistrations(@NotNull Plugin plugin, @NotNull String channel) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            channel = validateAndCorrectChannel(channel);
            synchronized (this.incomingLock) {
                Set<PluginMessageListenerRegistration> registrations = this.incomingByPlugin.get(plugin);
                if (registrations != null) {
                    Builder<PluginMessageListenerRegistration> builder = ImmutableSet.builder();

                    for (PluginMessageListenerRegistration registration : registrations) {
                        if (registration.getChannel().equals(channel)) {
                            builder.add(registration);
                        }
                    }

                    return builder.build();
                } else {
                    return ImmutableSet.of();
                }
            }
        }
    }

    @Override
    public boolean isRegistrationValid(@NotNull PluginMessageListenerRegistration registration) {
        if (registration == null) {
            throw new IllegalArgumentException("Registration cannot be null");
        } else {
            synchronized (this.incomingLock) {
                Set<PluginMessageListenerRegistration> registrations = this.incomingByPlugin.get(registration.getPlugin());
                return registrations != null ? registrations.contains(registration) : false;
            }
        }
    }

    @Override
    public boolean isIncomingChannelRegistered(@NotNull Plugin plugin, @NotNull String channel) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            channel = validateAndCorrectChannel(channel);
            synchronized (this.incomingLock) {
                Set<PluginMessageListenerRegistration> registrations = this.incomingByPlugin.get(plugin);
                if (registrations != null) {
                    for (PluginMessageListenerRegistration registration : registrations) {
                        if (registration.getChannel().equals(channel)) {
                            return true;
                        }
                    }
                }

                return false;
            }
        }
    }

    @Override
    public boolean isOutgoingChannelRegistered(@NotNull Plugin plugin, @NotNull String channel) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null");
        } else {
            channel = validateAndCorrectChannel(channel);
            synchronized (this.outgoingLock) {
                Set<String> channels = this.outgoingByPlugin.get(plugin);
                return channels != null ? channels.contains(channel) : false;
            }
        }
    }

    @Deprecated
    @Override
    public void dispatchIncomingMessage(@NotNull Player source, @NotNull String channel, byte @NotNull [] message) {
        if (source == null) {
            throw new IllegalArgumentException("Player source cannot be null");
        } else if (message == null) {
            throw new IllegalArgumentException("Message cannot be null");
        } else {
            channel = validateAndCorrectChannel(channel);

            for (PluginMessageListenerRegistration registration : this.getIncomingChannelRegistrations(channel)) {
                try {
                    registration.getListener().onPluginMessageReceived(channel, source, message);
                } catch (Throwable var8) {
                    registration.getPlugin()
                        .getLogger()
                        .log(
                            Level.WARNING,
                            String.format(
                                "Plugin %s generated an exception whilst handling plugin message", registration.getPlugin().getDescription().getFullName()
                            ),
                            var8
                        );
                }
            }
        }
    }

    @Override
    public void dispatchIncomingMessage(@NotNull PlayerConnection source, @NotNull String channel, byte @NotNull [] message) {
        if (source == null) {
            throw new IllegalArgumentException("Player source cannot be null");
        } else if (message == null) {
            throw new IllegalArgumentException("Message cannot be null");
        } else {
            channel = validateAndCorrectChannel(channel);

            for (PluginMessageListenerRegistration registration : this.getIncomingChannelRegistrations(channel)) {
                try {
                    registration.getListener().onPluginMessageReceived(channel, source, message);
                    if (source instanceof PlayerGameConnection gameConnection) {
                        registration.getListener().onPluginMessageReceived(channel, gameConnection.getPlayer(), message);
                    }
                } catch (Throwable var8) {
                    registration.getPlugin()
                        .getLogger()
                        .log(
                            Level.WARNING,
                            String.format(
                                "Plugin %s generated an exception whilst handling plugin message", registration.getPlugin().getDescription().getFullName()
                            ),
                            var8
                        );
                }
            }
        }
    }

    @Deprecated(since = "1.13")
    public static void validateChannel(@NotNull String channel) {
        validateAndCorrectChannel(channel);
    }

    @Deprecated(since = "1.13")
    @NotNull
    public static String validateAndCorrectChannel(@NotNull String channel) {
        if (channel == null) {
            throw new IllegalArgumentException("Channel cannot be null");
        } else if (channel.equals("BungeeCord")) {
            return "bungeecord:main";
        } else if (channel.equals("bungeecord:main")) {
            return "BungeeCord";
        } else if (channel.length() > Messenger.MAX_CHANNEL_SIZE) {
            throw new ChannelNameTooLongException(channel.length(), shortened(channel));
        } else if (channel.indexOf(58) == -1) {
            throw new IllegalArgumentException("Channel must contain : separator (attempted to use " + shortened(channel) + ")");
        } else if (!channel.toLowerCase(Locale.ROOT).equals(channel)) {
            throw new IllegalArgumentException("Channel must be entirely lowercase (attempted to use " + shortened(channel) + ")");
        } else {
            return channel;
        }
    }

    private static String shortened(String channel) {
        channel = StringUtils.normalizeSpace(channel);
        return channel.length() > 32 ? channel.substring(0, 32) + "..." : channel;
    }

    public static void validatePluginMessage(@NotNull Messenger messenger, @NotNull Plugin source, @NotNull String channel, byte @NotNull [] message) {
        if (messenger == null) {
            throw new IllegalArgumentException("Messenger cannot be null");
        } else if (source == null) {
            throw new IllegalArgumentException("Plugin source cannot be null");
        } else if (!source.isEnabled()) {
            throw new IllegalArgumentException("Plugin must be enabled to send messages");
        } else if (message == null) {
            throw new IllegalArgumentException("Message cannot be null");
        } else if (!messenger.isOutgoingChannelRegistered(source, channel)) {
            throw new ChannelNotRegisteredException(channel);
        } else if (message.length > 1048576) {
            throw new MessageTooLargeException(message);
        } else {
            validateChannel(channel);
        }
    }
}
