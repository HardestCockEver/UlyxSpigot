package com.destroystokyo.paper.event.server;

import com.destroystokyo.paper.network.StatusClient;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.google.common.base.Preconditions;
import io.papermc.paper.util.TransformingRandomAccessList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.server.ServerListPingEvent;
import org.bukkit.profile.PlayerTextures;
import org.bukkit.util.CachedServerIcon;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PaperServerListPingEvent extends ServerListPingEvent implements Cancellable {
    @NotNull
    private final StatusClient client;
    private int numPlayers;
    private boolean hidePlayers;
    @NotNull
    private final List<PaperServerListPingEvent.ListedPlayerInfo> listedPlayers = new ArrayList<>();
    @NotNull
    private final TransformingRandomAccessList<PaperServerListPingEvent.ListedPlayerInfo, PlayerProfile> playerSample = new TransformingRandomAccessList<>(
        this.listedPlayers,
        info -> new PaperServerListPingEvent.UncheckedPlayerProfile(info.name(), info.id()),
        profile -> new PaperServerListPingEvent.ListedPlayerInfo(profile.getName(), profile.getId())
    );
    @NotNull
    private String version;
    private int protocolVersion;
    @Nullable
    private CachedServerIcon favicon;
    private boolean cancelled;
    private boolean originalPlayerCount = true;
    private Object[] players;

    @Internal
    public PaperServerListPingEvent(
        @NotNull StatusClient client,
        @NotNull Component motd,
        int numPlayers,
        int maxPlayers,
        @NotNull String version,
        int protocolVersion,
        @Nullable CachedServerIcon favicon
    ) {
        super("", client.getAddress().getAddress(), motd, numPlayers, maxPlayers);
        this.client = client;
        this.numPlayers = numPlayers;
        this.version = version;
        this.protocolVersion = protocolVersion;
        this.setServerIcon(favicon);
    }

    @NotNull
    public StatusClient getClient() {
        return this.client;
    }

    @Override
    public int getNumPlayers() {
        return this.hidePlayers ? -1 : this.numPlayers;
    }

    public void setNumPlayers(int numPlayers) {
        if (this.numPlayers != numPlayers) {
            this.numPlayers = numPlayers;
            this.originalPlayerCount = false;
        }
    }

    @Override
    public int getMaxPlayers() {
        return this.hidePlayers ? -1 : super.getMaxPlayers();
    }

    public boolean shouldHidePlayers() {
        return this.hidePlayers;
    }

    public void setHidePlayers(boolean hidePlayers) {
        this.hidePlayers = hidePlayers;
    }

    @NotNull
    public List<PaperServerListPingEvent.ListedPlayerInfo> getListedPlayers() {
        return this.listedPlayers;
    }

    @Deprecated(forRemoval = true, since = "1.20.6")
    @NotNull
    public List<PlayerProfile> getPlayerSample() {
        return this.playerSample;
    }

    @NotNull
    public String getVersion() {
        return this.version;
    }

    public void setVersion(@NotNull String version) {
        this.version = Objects.requireNonNull(version, "version");
    }

    public int getProtocolVersion() {
        return this.protocolVersion;
    }

    public void setProtocolVersion(int protocolVersion) {
        this.protocolVersion = protocolVersion;
    }

    @Nullable
    public CachedServerIcon getServerIcon() {
        return this.favicon;
    }

    @Override
    public void setServerIcon(@Nullable CachedServerIcon icon) {
        if (icon != null && icon.isEmpty()) {
            icon = null;
        }

        this.favicon = icon;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Deprecated(forRemoval = true, since = "1.20.6")
    @NotNull
    @Override
    public Iterator<Player> iterator() {
        if (this.players == null) {
            this.players = this.getOnlinePlayers();
        }

        return new PaperServerListPingEvent.PlayerIterator();
    }

    @NotNull
    protected Object[] getOnlinePlayers() {
        return Bukkit.getOnlinePlayers().toArray();
    }

    @NotNull
    protected Player getBukkitPlayer(@NotNull Object player) {
        return (Player)player;
    }

    public record ListedPlayerInfo(@NotNull String name, @NotNull UUID id) {
    }

    @Internal
    private final class PlayerIterator implements Iterator<Player> {
        private int next;
        private int current;
        @Nullable
        private Player player;

        @Override
        public boolean hasNext() {
            while (this.next < PaperServerListPingEvent.this.players.length) {
                if (PaperServerListPingEvent.this.players[this.next] != null) {
                    return true;
                }

                this.next++;
            }

            return false;
        }

        @NotNull
        public Player next() {
            if (!this.hasNext()) {
                this.player = null;
                throw new NoSuchElementException();
            } else {
                this.current = this.next++;
                return this.player = PaperServerListPingEvent.this.getBukkitPlayer(PaperServerListPingEvent.this.players[this.current]);
            }
        }

        @Override
        public void remove() {
            if (this.player == null) {
                throw new IllegalStateException();
            } else {
                UUID uniqueId = this.player.getUniqueId();
                this.player = null;
                PaperServerListPingEvent.this.players[this.current] = null;
                PaperServerListPingEvent.this.getPlayerSample().removeIf(p -> uniqueId.equals(p.getId()));
                if (PaperServerListPingEvent.this.originalPlayerCount) {
                    PaperServerListPingEvent.this.numPlayers--;
                }
            }
        }
    }

    @Internal
    private static final class UncheckedPlayerProfile implements PlayerProfile {
        private String name;
        private UUID uuid;

        public UncheckedPlayerProfile(@NotNull String name, @NotNull UUID uuid) {
            Preconditions.checkNotNull(name, "name cannot be null");
            Preconditions.checkNotNull(uuid, "uuid cannot be null");
            this.name = name;
            this.uuid = uuid;
        }

        @Nullable
        @Override
        public UUID getUniqueId() {
            return this.uuid;
        }

        @Nullable
        @Override
        public String getName() {
            return this.name;
        }

        @NotNull
        @Override
        public String setName(@Nullable String name) {
            Preconditions.checkNotNull(name, "name cannot be null");
            return this.name = name;
        }

        @Nullable
        @Override
        public UUID getId() {
            return this.uuid;
        }

        @Nullable
        @Override
        public UUID setId(@Nullable UUID uuid) {
            Preconditions.checkNotNull(uuid, "uuid cannot be null");
            return this.uuid = uuid;
        }

        @NotNull
        @Override
        public PlayerTextures getTextures() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setTextures(@Nullable PlayerTextures textures) {
            throw new UnsupportedOperationException();
        }

        @NotNull
        @Override
        public Set<ProfileProperty> getProperties() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean hasProperty(@Nullable String property) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setProperty(@NotNull ProfileProperty property) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setProperties(@NotNull Collection<ProfileProperty> properties) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean removeProperty(@Nullable String property) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void clearProperties() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isComplete() {
            return false;
        }

        @Override
        public boolean completeFromCache() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean completeFromCache(boolean onlineMode) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean completeFromCache(boolean lookupUUID, boolean onlineMode) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean complete(boolean textures) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean complete(boolean textures, boolean onlineMode) {
            throw new UnsupportedOperationException();
        }

        @NotNull
        @Override
        public CompletableFuture<PlayerProfile> update() {
            throw new UnsupportedOperationException();
        }

        @NotNull
        @Override
        public PlayerProfile clone() {
            throw new UnsupportedOperationException();
        }

        @NotNull
        @Override
        public Map<String, Object> serialize() {
            throw new UnsupportedOperationException();
        }
    }
}
