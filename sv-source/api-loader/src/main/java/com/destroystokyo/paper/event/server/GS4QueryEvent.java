package com.destroystokyo.paper.event.server;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class GS4QueryEvent extends Event {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final GS4QueryEvent.QueryType queryType;
    private final InetAddress querierAddress;
    private GS4QueryEvent.QueryResponse response;

    @Internal
    public GS4QueryEvent(GS4QueryEvent.QueryType queryType, InetAddress querierAddress, GS4QueryEvent.QueryResponse response) {
        super(true);
        this.queryType = queryType;
        this.querierAddress = querierAddress;
        this.response = response;
    }

    public GS4QueryEvent.QueryType getQueryType() {
        return this.queryType;
    }

    public InetAddress getQuerierAddress() {
        return this.querierAddress;
    }

    public GS4QueryEvent.QueryResponse getResponse() {
        return this.response;
    }

    public void setResponse(GS4QueryEvent.QueryResponse response) {
        this.response = (GS4QueryEvent.QueryResponse)Preconditions.checkNotNull(response, "response");
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    public static final class QueryResponse {
        private final String motd;
        private final String gameVersion;
        private final String map;
        private final int currentPlayers;
        private final int maxPlayers;
        private final String hostname;
        private final int port;
        private final Collection<String> players;
        private final String serverVersion;
        private final Collection<GS4QueryEvent.QueryResponse.PluginInformation> plugins;

        private QueryResponse(
            String motd,
            String gameVersion,
            String map,
            int currentPlayers,
            int maxPlayers,
            String hostname,
            int port,
            Collection<String> players,
            String serverVersion,
            Collection<GS4QueryEvent.QueryResponse.PluginInformation> plugins
        ) {
            this.motd = motd;
            this.gameVersion = gameVersion;
            this.map = map;
            this.currentPlayers = currentPlayers;
            this.maxPlayers = maxPlayers;
            this.hostname = hostname;
            this.port = port;
            this.players = players;
            this.serverVersion = serverVersion;
            this.plugins = plugins;
        }

        public String getMotd() {
            return this.motd;
        }

        public String getGameVersion() {
            return this.gameVersion;
        }

        public String getMap() {
            return this.map;
        }

        public int getCurrentPlayers() {
            return this.currentPlayers;
        }

        public int getMaxPlayers() {
            return this.maxPlayers;
        }

        public String getHostname() {
            return this.hostname;
        }

        public int getPort() {
            return this.port;
        }

        public Collection<String> getPlayers() {
            return this.players;
        }

        public String getServerVersion() {
            return this.serverVersion;
        }

        public Collection<GS4QueryEvent.QueryResponse.PluginInformation> getPlugins() {
            return this.plugins;
        }

        public GS4QueryEvent.QueryResponse.Builder toBuilder() {
            return builder()
                .motd(this.getMotd())
                .gameVersion(this.getGameVersion())
                .map(this.getMap())
                .currentPlayers(this.getCurrentPlayers())
                .maxPlayers(this.getMaxPlayers())
                .hostname(this.getHostname())
                .port(this.getPort())
                .players(this.getPlayers())
                .serverVersion(this.getServerVersion())
                .plugins(this.getPlugins());
        }

        public static GS4QueryEvent.QueryResponse.Builder builder() {
            return new GS4QueryEvent.QueryResponse.Builder();
        }

        public static final class Builder {
            private @MonotonicNonNull String motd;
            private @MonotonicNonNull String gameVersion;
            private @MonotonicNonNull String map;
            private @MonotonicNonNull String hostname;
            private @MonotonicNonNull String serverVersion;
            private int currentPlayers;
            private int maxPlayers;
            private int port;
            private final List<String> players = new ArrayList<>();
            private final List<GS4QueryEvent.QueryResponse.PluginInformation> plugins = new ArrayList<>();

            private Builder() {
            }

            public GS4QueryEvent.QueryResponse.Builder motd(String motd) {
                this.motd = (String)Preconditions.checkNotNull(motd, "motd");
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder gameVersion(String gameVersion) {
                this.gameVersion = (String)Preconditions.checkNotNull(gameVersion, "gameVersion");
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder map(String map) {
                this.map = (String)Preconditions.checkNotNull(map, "map");
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder currentPlayers(int currentPlayers) {
                Preconditions.checkArgument(currentPlayers >= 0, "currentPlayers cannot be negative");
                this.currentPlayers = currentPlayers;
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder maxPlayers(int maxPlayers) {
                Preconditions.checkArgument(maxPlayers >= 0, "maxPlayers cannot be negative");
                this.maxPlayers = maxPlayers;
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder hostname(String hostname) {
                this.hostname = (String)Preconditions.checkNotNull(hostname, "hostname");
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder port(int port) {
                Preconditions.checkArgument(port >= 1 && port <= 65535, "port must be between 1-65535");
                this.port = port;
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder players(Collection<String> players) {
                this.players.addAll((Collection<? extends String>)Preconditions.checkNotNull(players, "players"));
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder players(String... players) {
                this.players.addAll(Arrays.asList((String[])Preconditions.checkNotNull(players, "players")));
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder clearPlayers() {
                this.players.clear();
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder serverVersion(String serverVersion) {
                this.serverVersion = (String)Preconditions.checkNotNull(serverVersion, "serverVersion");
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder plugins(Collection<GS4QueryEvent.QueryResponse.PluginInformation> plugins) {
                this.plugins.addAll((Collection<? extends GS4QueryEvent.QueryResponse.PluginInformation>)Preconditions.checkNotNull(plugins, "plugins"));
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder plugins(GS4QueryEvent.QueryResponse.PluginInformation... plugins) {
                this.plugins.addAll(Arrays.asList((GS4QueryEvent.QueryResponse.PluginInformation[])Preconditions.checkNotNull(plugins, "plugins")));
                return this;
            }

            public GS4QueryEvent.QueryResponse.Builder clearPlugins() {
                this.plugins.clear();
                return this;
            }

            public GS4QueryEvent.QueryResponse build() {
                return new GS4QueryEvent.QueryResponse(
                    (String)Preconditions.checkNotNull(this.motd, "motd"),
                    (String)Preconditions.checkNotNull(this.gameVersion, "gameVersion"),
                    (String)Preconditions.checkNotNull(this.map, "map"),
                    this.currentPlayers,
                    this.maxPlayers,
                    (String)Preconditions.checkNotNull(this.hostname, "hostname"),
                    this.port,
                    ImmutableList.copyOf(this.players),
                    (String)Preconditions.checkNotNull(this.serverVersion, "serverVersion"),
                    ImmutableList.copyOf(this.plugins)
                );
            }
        }

        public static class PluginInformation {
            private String name;
            private String version;

            public PluginInformation(String name, String version) {
                this.name = (String)Preconditions.checkNotNull(name, "name");
                this.version = (String)Preconditions.checkNotNull(version, "version");
            }

            public String getName() {
                return this.name;
            }

            public void setName(String name) {
                this.name = name;
            }

            public void setVersion(String version) {
                this.version = version;
            }

            public String getVersion() {
                return this.version;
            }

            public static GS4QueryEvent.QueryResponse.PluginInformation of(String name, String version) {
                return new GS4QueryEvent.QueryResponse.PluginInformation(name, version);
            }
        }
    }

    public static enum QueryType {
        BASIC,
        FULL;
    }
}
