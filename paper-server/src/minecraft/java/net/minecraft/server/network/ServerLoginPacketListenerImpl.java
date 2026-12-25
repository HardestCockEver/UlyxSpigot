package net.minecraft.server.network;

import com.destroystokyo.paper.profile.CraftPlayerProfile;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.proxy.VelocityProxy;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.ImmutableMultimap.Builder;
import com.google.common.primitives.Ints;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.exceptions.AuthenticationUnavailableException;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import io.papermc.paper.adventure.PaperAdventure;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.connection.PaperPlayerLoginConnection;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.security.PrivateKey;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import javax.crypto.SecretKey;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.DefaultUncaughtExceptionHandler;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.TickablePacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.cookie.ServerboundCookieResponsePacket;
import net.minecraft.network.protocol.login.ClientboundCustomQueryPacket;
import net.minecraft.network.protocol.login.ClientboundHelloPacket;
import net.minecraft.network.protocol.login.ClientboundLoginCompressionPacket;
import net.minecraft.network.protocol.login.ClientboundLoginDisconnectPacket;
import net.minecraft.network.protocol.login.ClientboundLoginFinishedPacket;
import net.minecraft.network.protocol.login.ServerLoginPacketListener;
import net.minecraft.network.protocol.login.ServerboundCustomQueryAnswerPacket;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundKeyPacket;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.network.protocol.login.ClientboundCustomQueryPacket.PlayerInfoChannelPayload;
import net.minecraft.network.protocol.login.ServerboundCustomQueryAnswerPacket.QueryAnswerPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.notifications.ServerActivityMonitor;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.Crypt;
import net.minecraft.util.CryptException;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringUtil;
import org.apache.commons.lang3.Validate;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.util.Waitable;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerPreLoginEvent;
import org.bukkit.event.player.PlayerPreLoginEvent.Result;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.virtual.UlyxVirtualThreadDispatcher;

public class ServerLoginPacketListenerImpl implements ServerLoginPacketListener, TickablePacketListener {
    private static final AtomicInteger UNIQUE_THREAD_ID = new AtomicInteger(0);
    static final Logger LOGGER = LogUtils.getLogger();
    private static final ExecutorService authenticatorPool = Executors.newCachedThreadPool(
        new ThreadFactoryBuilder().setNameFormat("User Authenticator #%d").setUncaughtExceptionHandler(new DefaultUncaughtExceptionHandler(LOGGER)).build()
    );
    private static final int MAX_TICKS_BEFORE_LOGIN = 600;
    private final byte[] challenge;
    final MinecraftServer server;
    public final Connection connection;
    final ServerActivityMonitor serverActivityMonitor;
    public volatile ServerLoginPacketListenerImpl.State state = ServerLoginPacketListenerImpl.State.HELLO;
    private int tick;
    public @Nullable String requestedUsername;
    public @Nullable GameProfile authenticatedProfile;
    private final String serverId = "";
    public final boolean transferred;
    public boolean iKnowThisMayNotBeTheBestIdeaButPleaseDisableUsernameValidation = false;
    private int velocityLoginMessageId = -1;
    public @Nullable UUID requestedUuid;
    private final PaperPlayerLoginConnection paperLoginConnection;
    private volatile boolean disconnecting = false;

    public ServerLoginPacketListenerImpl(MinecraftServer server, Connection connection, boolean transferred) {
        this.server = server;
        this.connection = connection;
        this.serverActivityMonitor = this.server.getServerActivityMonitor();
        this.challenge = Ints.toByteArray(RandomSource.create().nextInt());
        this.transferred = transferred;
        this.paperLoginConnection = new PaperPlayerLoginConnection(this);
    }

    public void tick() {
        if (!this.disconnecting) {
            if (this.paperLoginConnection.isAwaitingCookies()) {
                this.tickTimeout();
            } else {
                if (this.state == ServerLoginPacketListenerImpl.State.VERIFYING) {
                    this.verifyLoginAndFinishConnectionSetup(Objects.requireNonNull(this.authenticatedProfile));
                }

                if (this.state == ServerLoginPacketListenerImpl.State.WAITING_FOR_DUPE_DISCONNECT
                    && !this.isPlayerAlreadyInWorld(Objects.requireNonNull(this.authenticatedProfile))) {
                    this.finishLoginAndWaitForClient(this.authenticatedProfile);
                }

                this.tickTimeout();
            }
        }
    }

    public void tickTimeout() {
        if (this.tick++ == 600) {
            this.disconnect(Component.translatable("multiplayer.disconnect.slow_login"));
        }
    }

    @Deprecated
    public void disconnect(String reason) {
        this.disconnect(PaperAdventure.asVanilla(LegacyComponentSerializer.legacySection().deserialize(reason)));
    }

    public boolean isAcceptingMessages() {
        return this.connection.isConnected();
    }

    public void disconnect(Component reason) {
        try {
            LOGGER.info("Disconnecting {}: {}", this.getUserName(), reason.getString());
            this.connection.send(new ClientboundLoginDisconnectPacket(reason));
            this.connection.disconnect(reason);
            this.disconnecting = true;
        } catch (Exception var3) {
            LOGGER.error("Error whilst disconnecting player", var3);
        }
    }

    private boolean isPlayerAlreadyInWorld(GameProfile profile) {
        return this.server.getPlayerList().getPlayer(profile.id()) != null;
    }

    public void onDisconnect(DisconnectionDetails details) {
        LOGGER.info("{} lost connection: {}", this.getUserName(), details.reason().getString());
    }

    public String getUserName() {
        String loggableAddress = this.connection.getLoggableAddress(this.server.logIPs());
        return this.requestedUsername != null ? this.requestedUsername + " (" + loggableAddress + ")" : loggableAddress;
    }

    public void handleHello(ServerboundHelloPacket packet) {
        Validate.validState(this.state == ServerLoginPacketListenerImpl.State.HELLO, "Unexpected hello packet", new Object[0]);
        if (GlobalConfiguration.get().proxies.isProxyOnlineMode()
            && GlobalConfiguration.get().unsupportedSettings.performUsernameValidation
            && !this.iKnowThisMayNotBeTheBestIdeaButPleaseDisableUsernameValidation) {
            Validate.validState(StringUtil.isReasonablePlayerName(packet.name()), "Invalid characters in username", new Object[0]);
        }

        this.requestedUuid = packet.profileId();
        this.requestedUsername = packet.name();
        GameProfile singleplayerProfile = this.server.getSingleplayerProfile();
        if (singleplayerProfile != null && this.requestedUsername.equalsIgnoreCase(singleplayerProfile.name())) {
            this.startClientVerification(singleplayerProfile);
        } else if (this.server.usesAuthentication() && !this.connection.isMemoryConnection()) {
            this.state = ServerLoginPacketListenerImpl.State.KEY;
            this.connection.send(new ClientboundHelloPacket("", this.server.getKeyPair().getPublic().getEncoded(), this.challenge, true));
        } else {
            if (GlobalConfiguration.get().proxies.velocity.enabled) {
                this.velocityLoginMessageId = ThreadLocalRandom.current().nextInt();
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                buf.writeByte(4);
                ClientboundCustomQueryPacket packet1 = new ClientboundCustomQueryPacket(
                    this.velocityLoginMessageId, new PlayerInfoChannelPayload(VelocityProxy.PLAYER_INFO_CHANNEL, buf)
                );
                this.connection.send(packet1);
                return;
            }

            Runnable authTask = () -> {
                try {
                    GameProfile gameprofile = this.createOfflineProfile(this.requestedUsername);
                    gameprofile = this.callPlayerPreLoginEvents(gameprofile);
                    LOGGER.info("UUID of player {} is {}", gameprofile.name(), gameprofile.id());
                    this.startClientVerification(gameprofile);
                } catch (Exception var2x) {
                    this.disconnect("Failed to verify username!");
                    this.server.server.getLogger().log(Level.WARNING, "Exception verifying " + this.requestedUsername, (Throwable)var2x);
                }
            };
            if (UlyxConfig.isPerformanceVirtualThreadsEnabled() && UlyxConfig.isPerformanceVirtualThreadsAuthenticatorScheduler()) {
                UlyxVirtualThreadDispatcher.executeAuthenticator(authTask);
            } else {
                authenticatorPool.execute(authTask);
            }
        }
    }

    void startClientVerification(GameProfile authenticatedProfile) {
        this.authenticatedProfile = authenticatedProfile;
        this.state = ServerLoginPacketListenerImpl.State.VERIFYING;
    }

    private void verifyLoginAndFinishConnectionSetup(GameProfile profile) {
        PlayerList playerList = this.server.getPlayerList();
        Component component = CraftEventFactory.handleLoginResult(
            playerList.canPlayerLogin(this.connection.getRemoteAddress(), new NameAndId(profile)),
            this.paperLoginConnection,
            this.connection,
            profile,
            this.server,
            true
        );
        if (component != null) {
            this.disconnect(component);
        } else {
            if (this.server.getCompressionThreshold() >= 0 && !this.connection.isMemoryConnection()) {
                this.connection
                    .send(
                        new ClientboundLoginCompressionPacket(this.server.getCompressionThreshold()),
                        PacketSendListener.thenRun(() -> this.connection.setupCompression(this.server.getCompressionThreshold(), true))
                    );
            }

            boolean flag = playerList.disconnectAllPlayersWithProfile(profile);
            if (flag) {
                this.state = ServerLoginPacketListenerImpl.State.WAITING_FOR_DUPE_DISCONNECT;
            } else {
                this.finishLoginAndWaitForClient(profile);
            }
        }
    }

    private void finishLoginAndWaitForClient(GameProfile profile) {
        this.state = ServerLoginPacketListenerImpl.State.PROTOCOL_SWITCHING;
        this.connection.send(new ClientboundLoginFinishedPacket(profile));
        this.server.services().paper().filledProfileCache().add(profile);
    }

    public void handleKey(ServerboundKeyPacket packet) {
        Validate.validState(this.state == ServerLoginPacketListenerImpl.State.KEY, "Unexpected key packet", new Object[0]);

        final String string;
        try {
            PrivateKey _private = this.server.getKeyPair().getPrivate();
            if (!packet.isChallengeValid(this.challenge, _private)) {
                throw new IllegalStateException("Protocol error");
            }

            SecretKey secretKey = packet.getSecretKey(_private);
            string = new BigInteger(Crypt.digestData("", this.server.getKeyPair().getPublic(), secretKey)).toString(16);
            this.state = ServerLoginPacketListenerImpl.State.AUTHENTICATING;
            this.connection.setEncryptionKey(secretKey);
        } catch (CryptException var5) {
            throw new IllegalStateException("Protocol error", var5);
        }

        Runnable authTask = new Runnable() {
            @Override
            public void run() {
                String string1 = Objects.requireNonNull(ServerLoginPacketListenerImpl.this.requestedUsername, "Player name not initialized");

                try {
                    ProfileResult profileResult = ServerLoginPacketListenerImpl.this.server
                        .services()
                        .sessionService()
                        .hasJoinedServer(string1, string, this.getAddress());
                    if (profileResult != null) {
                        GameProfile gameProfile = profileResult.profile();
                        if (!ServerLoginPacketListenerImpl.this.connection.isConnected()) {
                            return;
                        }

                        gameProfile = ServerLoginPacketListenerImpl.this.callPlayerPreLoginEvents(gameProfile);
                        ServerLoginPacketListenerImpl.LOGGER.info("UUID of player {} is {}", gameProfile.name(), gameProfile.id());
                        ServerLoginPacketListenerImpl.this.serverActivityMonitor.reportLoginActivity();
                        ServerLoginPacketListenerImpl.this.startClientVerification(gameProfile);
                    } else if (ServerLoginPacketListenerImpl.this.server.isSingleplayer()) {
                        ServerLoginPacketListenerImpl.LOGGER.warn("Failed to verify username but will let them in anyway!");
                        ServerLoginPacketListenerImpl.this.startClientVerification(ServerLoginPacketListenerImpl.this.createOfflineProfile(string1));
                    } else {
                        ServerLoginPacketListenerImpl.this.disconnect(Component.translatable("multiplayer.disconnect.unverified_username"));
                        ServerLoginPacketListenerImpl.LOGGER.error("Username '{}' tried to join with an invalid session", string1);
                    }
                } catch (AuthenticationUnavailableException var4) {
                    if (ServerLoginPacketListenerImpl.this.server.isSingleplayer()) {
                        ServerLoginPacketListenerImpl.LOGGER.warn("Authentication servers are down but will let them in anyway!");
                        ServerLoginPacketListenerImpl.this.startClientVerification(ServerLoginPacketListenerImpl.this.createOfflineProfile(string1));
                    } else {
                        ServerLoginPacketListenerImpl.this.disconnect(
                            PaperAdventure.asVanilla(GlobalConfiguration.get().messages.kick.authenticationServersDown)
                        );
                        ServerLoginPacketListenerImpl.LOGGER.error("Couldn't verify username because servers are unavailable");
                    }
                } catch (Exception var5) {
                    ServerLoginPacketListenerImpl.this.disconnect("Failed to verify username!");
                    ServerLoginPacketListenerImpl.LOGGER.warn("Exception verifying {}", string1, var5);
                }
            }

            private @Nullable InetAddress getAddress() {
                SocketAddress remoteAddress = ServerLoginPacketListenerImpl.this.connection.getRemoteAddress();
                return ServerLoginPacketListenerImpl.this.server.getPreventProxyConnections() && remoteAddress instanceof InetSocketAddress
                    ? ((InetSocketAddress)remoteAddress).getAddress()
                    : null;
            }
        };
        if (UlyxConfig.isPerformanceVirtualThreadsEnabled() && UlyxConfig.isPerformanceVirtualThreadsAuthenticatorScheduler()) {
            UlyxVirtualThreadDispatcher.executeAuthenticator(authTask);
        } else {
            authenticatorPool.execute(authTask);
        }
    }

    private GameProfile callPlayerPreLoginEvents(GameProfile gameprofile) throws Exception {
        if (this.velocityLoginMessageId == -1 && GlobalConfiguration.get().proxies.velocity.enabled) {
            this.disconnect("This server requires you to connect with Velocity.");
            return gameprofile;
        } else {
            String playerName = gameprofile.name();
            InetAddress address = ((InetSocketAddress)this.connection.getRemoteAddress()).getAddress();
            UUID uniqueId = gameprofile.id();
            final CraftServer server = this.server.server;
            InetAddress rawAddress = ((InetSocketAddress)this.connection.channel.remoteAddress()).getAddress();
            PlayerProfile profile = CraftPlayerProfile.asBukkitCopy(gameprofile);
            AsyncPlayerPreLoginEvent asyncEvent = new AsyncPlayerPreLoginEvent(
                playerName, address, rawAddress, uniqueId, this.transferred, profile, this.connection.hostname, this.paperLoginConnection
            );
            server.getPluginManager().callEvent(asyncEvent);
            profile = asyncEvent.getPlayerProfile();
            profile.complete(true);
            gameprofile = CraftPlayerProfile.asAuthlibCopy(profile);
            playerName = gameprofile.name();
            uniqueId = gameprofile.id();
            if (PlayerPreLoginEvent.getHandlerList().getRegisteredListeners().length != 0) {
                final PlayerPreLoginEvent event = new PlayerPreLoginEvent(playerName, address, uniqueId);
                if (asyncEvent.getResult() != Result.ALLOWED) {
                    event.disallow(asyncEvent.getResult(), asyncEvent.kickMessage());
                }

                Waitable<Result> waitable = new Waitable<Result>() {
                    protected Result evaluate() {
                        server.getPluginManager().callEvent(event);
                        return event.getResult();
                    }
                };
                this.server.processQueue.add(waitable);
                if (waitable.get() != Result.ALLOWED) {
                    this.disconnect(PaperAdventure.asVanilla(event.kickMessage()));
                }
            } else if (asyncEvent.getLoginResult() != org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result.ALLOWED) {
                this.disconnect(PaperAdventure.asVanilla(asyncEvent.kickMessage()));
            }

            return gameprofile;
        }
    }

    public void handleCustomQueryPacket(ServerboundCustomQueryAnswerPacket packet) {
        try {
            this.handleCustomQueryPacket0(packet);
        } finally {
            QueryAnswerPayload payload = (QueryAnswerPayload)packet.payload();
            if (payload != null) {
                payload.buffer.release();
            }
        }
    }

    private void handleCustomQueryPacket0(ServerboundCustomQueryAnswerPacket packet) {
        if (GlobalConfiguration.get().proxies.velocity.enabled && packet.transactionId() == this.velocityLoginMessageId) {
            QueryAnswerPayload payload = (QueryAnswerPayload)packet.payload();
            if (payload == null) {
                this.disconnect("This server requires you to connect with Velocity.");
            } else {
                FriendlyByteBuf buf = payload.buffer;
                if (!VelocityProxy.checkIntegrity(buf)) {
                    this.disconnect("Unable to verify player details");
                } else {
                    int version = buf.readVarInt();
                    if (version > 4) {
                        throw new IllegalStateException("Unsupported forwarding version " + version + ", wanted upto 4");
                    } else {
                        SocketAddress listening = this.connection.getRemoteAddress();
                        int port = 0;
                        if (listening instanceof InetSocketAddress) {
                            port = ((InetSocketAddress)listening).getPort();
                        }

                        this.connection.address = new InetSocketAddress(VelocityProxy.readAddress(buf), port);
                        this.authenticatedProfile = VelocityProxy.createProfile(buf);
                        Runnable authTask = () -> {
                            try {
                                GameProfile gameprofile = this.callPlayerPreLoginEvents(this.authenticatedProfile);
                                LOGGER.info("UUID of player {} is {}", gameprofile.name(), gameprofile.id());
                                this.startClientVerification(gameprofile);
                            } catch (Exception var2x) {
                                this.disconnect("Failed to verify username!");
                                this.server.server.getLogger().log(Level.WARNING, "Exception verifying " + this.authenticatedProfile.name(), (Throwable)var2x);
                            }
                        };
                        if (UlyxConfig.isPerformanceVirtualThreadsEnabled() && UlyxConfig.isPerformanceVirtualThreadsAuthenticatorScheduler()) {
                            UlyxVirtualThreadDispatcher.executeAuthenticator(authTask);
                        } else {
                            authenticatorPool.execute(authTask);
                        }
                    }
                }
            }
        } else {
            this.disconnect(ServerCommonPacketListenerImpl.DISCONNECT_UNEXPECTED_QUERY);
        }
    }

    public void handleLoginAcknowledgement(ServerboundLoginAcknowledgedPacket packet) {
        PacketUtils.ensureRunningOnSameThread(packet, this, this.server.packetProcessor());
        Validate.validState(this.state == ServerLoginPacketListenerImpl.State.PROTOCOL_SWITCHING, "Unexpected login acknowledgement packet", new Object[0]);
        this.connection.setupOutboundProtocol(ConfigurationProtocols.CLIENTBOUND);
        CommonListenerCookie commonListenerCookie = CommonListenerCookie.createInitial(Objects.requireNonNull(this.authenticatedProfile), this.transferred);
        ServerConfigurationPacketListenerImpl serverConfigurationPacketListenerImpl = new ServerConfigurationPacketListenerImpl(
            this.server, this.connection, commonListenerCookie
        );
        this.connection.setupInboundProtocol(ConfigurationProtocols.SERVERBOUND, serverConfigurationPacketListenerImpl);
        serverConfigurationPacketListenerImpl.startConfiguration();
        this.state = ServerLoginPacketListenerImpl.State.ACCEPTED;
    }

    public void fillListenerSpecificCrashDetails(CrashReport crashReport, CrashReportCategory category) {
        category.setDetail("Login phase", () -> this.state.toString());
    }

    public void handleCookieResponse(ServerboundCookieResponsePacket packet) {
        if (!this.paperLoginConnection.handleCookieResponse(packet)) {
            this.disconnect(ServerCommonPacketListenerImpl.DISCONNECT_UNEXPECTED_QUERY);
        }
    }

    protected GameProfile createOfflineProfile(String s) {
        UUID uuid;
        if (this.connection.spoofedUUID != null) {
            uuid = this.connection.spoofedUUID;
        } else {
            uuid = UUIDUtil.createOfflinePlayerUUID(s);
        }

        Builder<String, Property> props = ImmutableMultimap.builder();
        if (this.connection.spoofedProfile != null) {
            for (Property property : this.connection.spoofedProfile) {
                if (ServerHandshakePacketListenerImpl.PROP_PATTERN.matcher(property.name()).matches()) {
                    props.put(property.name(), property);
                }
            }
        }

        return new GameProfile(uuid, s, new PropertyMap(props.build()));
    }

    public static enum State {
        HELLO,
        KEY,
        AUTHENTICATING,
        NEGOTIATING,
        VERIFYING,
        WAITING_FOR_DUPE_DISCONNECT,
        PROTOCOL_SWITCHING,
        ACCEPTED;
    }
}
