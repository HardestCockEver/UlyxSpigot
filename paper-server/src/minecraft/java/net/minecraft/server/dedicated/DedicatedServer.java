package net.minecraft.server.dedicated;

import com.destroystokyo.paper.VersionHistoryManager;
import com.destroystokyo.paper.Metrics.PaperMetrics;
import com.destroystokyo.paper.console.PaperConsole;
import com.destroystokyo.paper.event.server.WhitelistToggleEvent;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableMap.Builder;
import com.google.common.net.HostAndPort;
import com.mojang.datafixers.DataFixer;
import com.mojang.logging.LogUtils;
import io.netty.channel.epoll.Epoll;
import io.netty.channel.unix.DomainSocketAddress;
import io.netty.handler.ssl.SslContext;
import io.papermc.paper.command.PaperCommands;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.util.ObfHelper;
import io.papermc.paper.util.ServerEnvironment;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.SocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;
import java.util.logging.Handler;
import java.util.stream.Stream;
import joptsimple.OptionSet;
import net.minecraft.DefaultUncaughtExceptionHandler;
import net.minecraft.SharedConstants;
import net.minecraft.SystemReport;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.ConsoleInput;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerInterface;
import net.minecraft.server.ServerLinks;
import net.minecraft.server.Services;
import net.minecraft.server.WorldStem;
import net.minecraft.server.ServerLinks.KnownLinkType;
import net.minecraft.server.WorldLoader.DataLoadContext;
import net.minecraft.server.gui.MinecraftServerGui;
import net.minecraft.server.jsonrpc.JsonRpcNotificationService;
import net.minecraft.server.jsonrpc.ManagementServer;
import net.minecraft.server.jsonrpc.internalapi.MinecraftApi;
import net.minecraft.server.jsonrpc.security.AuthenticationHandler;
import net.minecraft.server.jsonrpc.security.JsonRpcSslContextProvider;
import net.minecraft.server.jsonrpc.security.SecurityConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.progress.LoggingLevelLoadListener;
import net.minecraft.server.network.ServerTextFilter;
import net.minecraft.server.network.TextFilter;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.OldUsersConverter;
import net.minecraft.server.rcon.RconConsoleSource;
import net.minecraft.server.rcon.thread.QueryThreadGs4;
import net.minecraft.server.rcon.thread.RconThread;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.minecraft.util.TimeUtil;
import net.minecraft.util.Util;
import net.minecraft.util.debug.DebugSubscriptions;
import net.minecraft.util.debugchart.RemoteDebugSampleType;
import net.minecraft.util.debugchart.RemoteSampleLogger;
import net.minecraft.util.debugchart.SampleLogger;
import net.minecraft.util.debugchart.TpsDebugDimensions;
import net.minecraft.util.monitoring.jmx.MinecraftServerStatistics;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.io.IoBuilder;
import org.bukkit.command.CommandSender;
import org.bukkit.craftbukkit.Main;
import org.bukkit.craftbukkit.util.ForwardLogHandler;
import org.bukkit.event.server.RemoteServerCommandEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginLoadOrder;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spigotmc.SpigotConfig;
import org.spigotmc.WatchdogThread;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class DedicatedServer extends MinecraftServer implements ServerInterface {
    static final Logger LOGGER = LogUtils.getLogger();
    private static final int CONVERSION_RETRY_DELAY_MS = 5000;
    private static final int CONVERSION_RETRIES = 2;
    private final Queue<ConsoleInput> serverCommandQueue = new ConcurrentLinkedQueue<>();
    private @Nullable QueryThreadGs4 queryThreadGs4;
    private @Nullable RconThread rconThread;
    public DedicatedServerSettings settings;
    private @Nullable MinecraftServerGui gui;
    private final @Nullable ServerTextFilter serverTextFilter;
    private @Nullable RemoteSampleLogger tickTimeLogger;
    private boolean isTickTimeLoggingEnabled;
    public ServerLinks serverLinks;
    private final Map<String, String> codeOfConductTexts;
    private @Nullable ManagementServer jsonRpcServer;
    private long lastHeartbeat;

    public DedicatedServer(
        OptionSet options,
        DataLoadContext worldLoader,
        Thread serverThread,
        LevelStorageSource.LevelStorageAccess storageSource,
        PackRepository packRepository,
        WorldStem worldStem,
        DedicatedServerSettings settings,
        DataFixer fixerUpper,
        Services services
    ) {
        super(
            options,
            worldLoader,
            serverThread,
            storageSource,
            packRepository,
            worldStem,
            Proxy.NO_PROXY,
            fixerUpper,
            services,
            LoggingLevelLoadListener.forDedicatedServer()
        );
        this.settings = settings;
        this.setMotd((String)settings.getProperties().motd.get());
        this.serverTextFilter = ServerTextFilter.createFromConfig(settings.getProperties());
        this.serverLinks = createServerLinks(settings);
        if (settings.getProperties().codeOfConduct) {
            this.codeOfConductTexts = readCodeOfConducts();
        } else {
            this.codeOfConductTexts = Map.of();
        }
    }

    private static Map<String, String> readCodeOfConducts() {
        Path path = Path.of("codeofconduct");
        if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalArgumentException("Code of Conduct folder does not exist: " + path);
        } else {
            try {
                Builder<String, String> builder = ImmutableMap.builder();

                try (Stream<Path> stream = Files.list(path)) {
                    for (Path path1 : stream.toList()) {
                        String string = path1.getFileName().toString();
                        if (string.endsWith(".txt")) {
                            String string1 = string.substring(0, string.length() - 4).toLowerCase(Locale.ROOT);
                            if (!path1.toRealPath().getParent().equals(path.toAbsolutePath())) {
                                throw new IllegalArgumentException(
                                    "Failed to read Code of Conduct file \"" + string + "\" because it links to a file outside the allowed directory"
                                );
                            }

                            try {
                                String string2 = String.join("\n", Files.readAllLines(path1, StandardCharsets.UTF_8));
                                builder.put(string1, StringUtil.stripColor(string2));
                            } catch (IOException var91) {
                                throw new IllegalArgumentException("Failed to read Code of Conduct file " + string, var91);
                            }
                        }
                    }
                }

                return builder.build();
            } catch (IOException var111) {
                throw new IllegalArgumentException("Failed to read Code of Conduct folder", var111);
            }
        }
    }

    private SslContext createSslContext() {
        try {
            return JsonRpcSslContextProvider.createFrom(
                this.getProperties().managementServerTlsKeystore, this.getProperties().managementServerTlsKeystorePassword
            );
        } catch (Exception var2) {
            JsonRpcSslContextProvider.printInstructions();
            throw new IllegalStateException("Failed to configure TLS for the server management protocol", var2);
        }
    }

    @Override
    public boolean initServer() throws IOException {
        int i = this.getProperties().managementServerPort;
        if (this.getProperties().managementServerEnabled) {
            String string = this.settings.getProperties().managementServerSecret;
            if (!SecurityConfig.isValid(string)) {
                throw new IllegalStateException("Invalid management server secret, must be 40 alphanumeric characters");
            }

            String string1 = this.getProperties().managementServerHost;
            HostAndPort hostAndPort = HostAndPort.fromParts(string1, i);
            SecurityConfig securityConfig = new SecurityConfig(string);
            String string2 = this.getProperties().managementServerAllowedOrigins;
            AuthenticationHandler authenticationHandler = new AuthenticationHandler(securityConfig, string2);
            LOGGER.info("Starting json RPC server on {}", hostAndPort);
            this.jsonRpcServer = new ManagementServer(hostAndPort, authenticationHandler);
            MinecraftApi minecraftApi = MinecraftApi.of(this);
            minecraftApi.notificationManager().registerService(new JsonRpcNotificationService(minecraftApi, this.jsonRpcServer));
            if (this.getProperties().managementServerTlsEnabled) {
                SslContext sslContext = this.createSslContext();
                this.jsonRpcServer.startWithTls(minecraftApi, sslContext);
            } else {
                this.jsonRpcServer.startWithoutTls(minecraftApi);
            }
        }

        Thread thread = new Thread("Server console handler") {
            @Override
            public void run() {
                if (Main.useConsole) {
                    new PaperConsole(DedicatedServer.this).start();
                }
            }
        };
        java.util.logging.Logger global = java.util.logging.Logger.getLogger("");
        global.setUseParentHandlers(false);

        for (Handler handler : global.getHandlers()) {
            global.removeHandler(handler);
        }

        global.addHandler(new ForwardLogHandler());
        org.apache.logging.log4j.Logger logger = LogManager.getRootLogger();
        System.setOut(IoBuilder.forLogger(logger).setLevel(Level.INFO).buildPrintStream());
        System.setErr(IoBuilder.forLogger(logger).setLevel(Level.WARN).buildPrintStream());
        thread.setDaemon(true);
        thread.setUncaughtExceptionHandler(new DefaultUncaughtExceptionHandler(LOGGER));
        LOGGER.info("Starting minecraft server version {}", SharedConstants.getCurrentVersion().name());
        if (Runtime.getRuntime().maxMemory() / 1024L / 1024L < 512L) {
            LOGGER.warn("To start the server with more ram, launch it as \"java -Xmx1024M -Xms1024M -jar minecraft_server.jar\"");
        }

        if (ServerEnvironment.userIsRootOrAdmin()) {
            LOGGER.warn("****************************");
            LOGGER.warn("YOU ARE RUNNING THIS SERVER AS AN ADMINISTRATIVE OR ROOT USER. THIS IS NOT ADVISED.");
            LOGGER.warn("YOU ARE OPENING YOURSELF UP TO POTENTIAL RISKS WHEN DOING THIS.");
            LOGGER.warn("FOR MORE INFORMATION, SEE https://madelinemiller.dev/blog/root-minecraft-server/");
            LOGGER.warn("****************************");
        }

        LOGGER.info("Loading properties");
        DedicatedServerProperties properties = this.settings.getProperties();
        if (this.isSingleplayer()) {
            this.setLocalIp("127.0.0.1");
        } else {
            this.setUsesAuthentication(properties.onlineMode);
            this.setPreventProxyConnections(properties.preventProxyConnections);
            this.setLocalIp(properties.serverIp);
        }

        this.setPlayerList(new DedicatedPlayerList(this, this.registries(), super.playerDataStorage));
        SpigotConfig.init((File)super.options.valueOf("spigot-settings"));
        SpigotConfig.registerCommands();
        ObfHelper.INSTANCE.getClass();
        super.paperConfigurations.initializeGlobalConfiguration(this.registryAccess());
        super.paperConfigurations.initializeWorldDefaultsConfiguration(this.registryAccess());
        super.server.spark.enableEarlyIfRequested();
        if (this.convertOldUsers()) {
            this.services().nameToIdCache().save(false);
        }

        this.getPlayerList().loadAndSaveFiles();
        WatchdogThread.doStart(SpigotConfig.timeoutTime, SpigotConfig.restartOnCrash);
        thread.start();
        PaperCommands.registerCommands(this);
        super.server.spark.registerCommandBeforePlugins(super.server);
        PaperMetrics.startMetrics();
        VersionHistoryManager.INSTANCE.getClass();
        LOGGER.info("Default game type: {}", properties.gameMode.get());
        SocketAddress bindAddress;
        if (this.getLocalIp().startsWith("unix:")) {
            if (!Epoll.isAvailable()) {
                LOGGER.error("**** INVALID CONFIGURATION!");
                LOGGER.error("You are trying to use a Unix domain socket but you're not on a supported OS.");
                return false;
            }

            if (!GlobalConfiguration.get().proxies.velocity.enabled && !SpigotConfig.bungee) {
                LOGGER.error("**** INVALID CONFIGURATION!");
                LOGGER.error("Unix domain sockets require IPs to be forwarded from a proxy.");
                return false;
            }

            bindAddress = new DomainSocketAddress(this.getLocalIp().substring("unix:".length()));
        } else {
            InetAddress inetAddress = null;
            if (!this.getLocalIp().isEmpty()) {
                inetAddress = InetAddress.getByName(this.getLocalIp());
            }

            if (this.getPort() < 0) {
                this.setPort(properties.serverPort);
            }

            bindAddress = new InetSocketAddress(inetAddress, this.getPort());
        }

        this.initializeKeyPair();
        LOGGER.info("Starting Minecraft server on {}:{}", this.getLocalIp().isEmpty() ? "*" : this.getLocalIp(), this.getPort());

        try {
            this.getConnection().startTcpServerListener(bindAddress);
        } catch (IOException var15) {
            LOGGER.warn("**** FAILED TO BIND TO PORT!");
            LOGGER.warn("The exception was: {}", var15.toString());
            LOGGER.warn("Perhaps a server is already running on that port?");
            throw new IllegalStateException("Failed to bind to port", var15);
        }

        super.server.loadPlugins();
        super.server.enablePlugins(PluginLoadOrder.STARTUP);
        boolean usingProxy = SpigotConfig.bungee || GlobalConfiguration.get().proxies.velocity.enabled;
        String proxyFlavor = GlobalConfiguration.get().proxies.velocity.enabled ? "Velocity" : "BungeeCord";
        String proxyLink = GlobalConfiguration.get().proxies.velocity.enabled
            ? "https://docs.papermc.io/velocity/security"
            : "http://www.spigotmc.org/wiki/firewall-guide/";
        if (!this.usesAuthentication()) {
            LOGGER.warn("**** SERVER IS RUNNING IN OFFLINE/INSECURE MODE!");
            LOGGER.warn("The server will make no attempt to authenticate usernames. Beware.");
            if (usingProxy) {
                LOGGER.warn(
                    "Whilst this makes it possible to use {}, unless access to your server is properly restricted, it also opens up the ability for hackers to connect with any username they choose.",
                    proxyFlavor
                );
                LOGGER.warn("Please see {} for further information.", proxyLink);
            } else {
                LOGGER.warn(
                    "While this makes the game possible to play without internet access, it also opens up the ability for hackers to connect with any username they choose."
                );
            }

            LOGGER.warn("To change this, set \"online-mode\" to \"true\" in the server.properties file.");
        }

        if (!OldUsersConverter.serverReadyAfterUserconversion(this)) {
            return false;
        } else {
            this.tickTimeLogger = new RemoteSampleLogger(TpsDebugDimensions.values().length, this.debugSubscribers(), RemoteDebugSampleType.TICK_TIME);
            long nanos = Util.getNanos();
            super.services.nameToIdCache().resolveOfflineUsers(!this.usesAuthentication());
            LOGGER.info("Preparing level \"{}\"", this.getLevelIdName());
            this.loadLevel(super.storageSource.getLevelId());
            long l = Util.getNanos() - nanos;
            String string3 = String.format(Locale.ROOT, "%.3fs", l / 1.0E9);
            LOGGER.info("Done preparing level \"{}\" ({})", this.getLevelIdName(), string3);
            this.initPostWorld();
            if (properties.announcePlayerAchievements != null) {
                super.worldData.getGameRules().set(GameRules.SHOW_ADVANCEMENT_MESSAGES, properties.announcePlayerAchievements, this.overworld());
            }

            if (properties.enableQuery) {
                LOGGER.info("Starting GS4 status listener");
                this.queryThreadGs4 = QueryThreadGs4.create(this);
            }

            if (properties.enableRcon) {
                LOGGER.info("Starting remote control listener");
                this.rconThread = RconThread.create(this);
            }

            if (properties.enableJmxMonitoring) {
                MinecraftServerStatistics.registerJmxMonitoring(this);
                LOGGER.info("JMX monitoring enabled");
            }

            this.notificationManager().serverStarted();
            return true;
        }
    }

    public File getPluginsFolder() {
        return (File)super.options.valueOf("plugins");
    }

    @Override
    public boolean isEnforceWhitelist() {
        return (Boolean)this.settings.getProperties().enforceWhitelist.get();
    }

    @Override
    public void setEnforceWhitelist(boolean enforceWhitelist) {
        this.settings
            .update(
                dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.enforceWhitelist
                    .update(this.registryAccess(), enforceWhitelist)
            );
    }

    @Override
    public boolean isUsingWhitelist() {
        return (Boolean)this.settings.getProperties().whiteList.get();
    }

    @Override
    public void setUsingWhitelist(boolean usingWhitelist) {
        new WhitelistToggleEvent(usingWhitelist).callEvent();
        this.settings
            .update(dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.whiteList.update(this.registryAccess(), usingWhitelist));
    }

    @Override
    public void tickServer(BooleanSupplier hasTimeLeft) {
        super.tickServer(hasTimeLeft);
        if (this.jsonRpcServer != null) {
            this.jsonRpcServer.tick();
        }

        long millis = Util.getMillis();
        int i = this.statusHeartbeatInterval();
        if (i > 0) {
            long l = i * TimeUtil.MILLISECONDS_PER_SECOND;
            if (millis - this.lastHeartbeat >= l) {
                this.lastHeartbeat = millis;
                this.notificationManager().statusHeartbeat();
            }
        }
    }

    @Override
    public boolean saveAllChunks(boolean suppressLogs, boolean flush, boolean force) {
        this.notificationManager().serverSaveStarted();
        boolean flag = super.saveAllChunks(suppressLogs, flush, force);
        this.notificationManager().serverSaveCompleted();
        return flag;
    }

    @Override
    public boolean allowFlight() {
        return (Boolean)this.settings.getProperties().allowFlight.get();
    }

    public void setAllowFlight(boolean allowFlight) {
        this.settings
            .update(dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.allowFlight.update(this.registryAccess(), allowFlight));
    }

    public DedicatedServerProperties getProperties() {
        return this.settings.getProperties();
    }

    public void setDifficulty(Difficulty difficulty) {
        this.settings
            .update(dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.difficulty.update(this.registryAccess(), difficulty));
        this.forceDifficulty();
    }

    @Override
    public void forceDifficulty() {
    }

    public int viewDistance() {
        return (Integer)this.settings.getProperties().viewDistance.get();
    }

    public void setViewDistance(int viewDistance) {
        this.settings
            .update(dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.viewDistance.update(this.registryAccess(), viewDistance));
        this.getPlayerList().setViewDistance(viewDistance);
    }

    public int simulationDistance() {
        return (Integer)this.settings.getProperties().simulationDistance.get();
    }

    public void setSimulationDistance(int simulationDistance) {
        this.settings
            .update(
                dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.simulationDistance
                    .update(this.registryAccess(), simulationDistance)
            );
        this.getPlayerList().setSimulationDistance(simulationDistance);
    }

    @Override
    public SystemReport fillServerSystemReport(SystemReport report) {
        report.setDetail("Is Modded", () -> this.getModdedStatus().fullDescription());
        report.setDetail("Type", () -> "Dedicated Server (map_server.txt)");
        return report;
    }

    @Override
    public void dumpServerProperties(Path path) throws IOException {
        DedicatedServerProperties properties = this.getProperties();

        try (Writer bufferedWriter = Files.newBufferedWriter(path)) {
            bufferedWriter.write(String.format(Locale.ROOT, "sync-chunk-writes=%s%n", properties.syncChunkWrites));
            bufferedWriter.write(String.format(Locale.ROOT, "gamemode=%s%n", properties.gameMode.get()));
            bufferedWriter.write(String.format(Locale.ROOT, "entity-broadcast-range-percentage=%d%n", properties.entityBroadcastRangePercentage.get()));
            bufferedWriter.write(String.format(Locale.ROOT, "max-world-size=%d%n", properties.maxWorldSize));
            bufferedWriter.write(String.format(Locale.ROOT, "view-distance=%d%n", properties.viewDistance.get()));
            bufferedWriter.write(String.format(Locale.ROOT, "simulation-distance=%d%n", properties.simulationDistance.get()));
            bufferedWriter.write(String.format(Locale.ROOT, "generate-structures=%s%n", properties.worldOptions.generateStructures()));
            bufferedWriter.write(String.format(Locale.ROOT, "use-native=%s%n", properties.useNativeTransport));
            bufferedWriter.write(String.format(Locale.ROOT, "rate-limit=%d%n", properties.rateLimitPacketsPerSecond));
        }
    }

    @Override
    public void onServerExit() {
        if (this.serverTextFilter != null) {
            this.serverTextFilter.close();
        }

        if (this.gui != null) {
            this.gui.close();
        }

        if (this.rconThread != null) {
            this.rconThread.stopNonBlocking();
        }

        if (this.queryThreadGs4 != null) {
        }

        if (this.jsonRpcServer != null) {
            try {
                this.jsonRpcServer.stop(true);
            } catch (InterruptedException var2) {
                LOGGER.error("Interrupted while stopping the management server", var2);
            }
        }

        super.hasFullyShutdown = true;
        System.exit(super.abnormalExit ? 70 : 0);
    }

    @Override
    public void tickConnection() {
        super.tickConnection();
        this.handleConsoleInputs();
    }

    public void handleConsoleInput(String msg, CommandSourceStack source) {
        this.serverCommandQueue.add(new ConsoleInput(msg, source));
    }

    public void handleConsoleInputs() {
        ConsoleInput consoleInput;
        while ((consoleInput = this.serverCommandQueue.poll()) != null) {
            ServerCommandEvent event = new ServerCommandEvent(super.console, consoleInput.msg);
            super.server.getPluginManager().callEvent(event);
            if (!event.isCancelled()) {
                consoleInput = new ConsoleInput(event.getCommand(), consoleInput.source);
                String ulyxNormalizedConsoleCommand = consoleInput.msg;
                if (ulyxNormalizedConsoleCommand.startsWith("/")) {
                    ulyxNormalizedConsoleCommand = ulyxNormalizedConsoleCommand.substring(1);
                }

                String ulyxLowerConsoleCommand = ulyxNormalizedConsoleCommand.toLowerCase(Locale.ROOT);
                if (!UlyxConfig.isFixesLockOpSystem()
                    || !ulyxLowerConsoleCommand.equals("op")
                        && !ulyxLowerConsoleCommand.startsWith("op ")
                        && !ulyxLowerConsoleCommand.equals("minecraft:op")
                        && !ulyxLowerConsoleCommand.startsWith("minecraft:op ")) {
                    this.getCommands().performPrefixedCommand(consoleInput.source, consoleInput.msg);
                } else {
                    LOGGER.warn("[UlyxSpigot] Blocked command '{}' from console because fixes.lockOpSystem is enabled", consoleInput.msg);
                }
            }
        }
    }

    @Override
    public boolean isDedicatedServer() {
        return true;
    }

    @Override
    public int getRateLimitPacketsPerSecond() {
        return this.getProperties().rateLimitPacketsPerSecond;
    }

    @Override
    public boolean useNativeTransport() {
        return this.getProperties().useNativeTransport;
    }

    public DedicatedPlayerList getPlayerList() {
        return (DedicatedPlayerList)super.getPlayerList();
    }

    public int getMaxPlayers() {
        return (Integer)this.settings.getProperties().maxPlayers.get();
    }

    public void setMaxPlayers(int maxPlayers) {
        this.settings
            .update(dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.maxPlayers.update(this.registryAccess(), maxPlayers));
    }

    @Override
    public boolean isPublished() {
        return true;
    }

    public String getServerIp() {
        return this.getLocalIp();
    }

    public int getServerPort() {
        return this.getPort();
    }

    public String getServerName() {
        return this.getMotd();
    }

    public void showGui() {
        if (this.gui == null) {
            this.gui = MinecraftServerGui.showFrameFor(this);
        }
    }

    public int spawnProtectionRadius() {
        return (Integer)this.getProperties().spawnProtection.get();
    }

    public void setSpawnProtectionRadius(int radius) {
        this.settings
            .update(dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.spawnProtection.update(this.registryAccess(), radius));
    }

    @Override
    public boolean isUnderSpawnProtection(ServerLevel level, BlockPos pos, Player player) {
        RespawnData respawnData = level.getRespawnData();
        if (level.dimension() != respawnData.dimension()) {
            return false;
        } else if (this.getPlayerList().getOps().isEmpty()) {
            return false;
        } else if (this.getPlayerList().isOp(player.nameAndId())) {
            return false;
        } else if (this.spawnProtectionRadius() <= 0) {
            return false;
        } else {
            BlockPos blockPos = respawnData.pos();
            int abs = Mth.abs(pos.getX() - blockPos.getX());
            int abs1 = Mth.abs(pos.getZ() - blockPos.getZ());
            int max = Math.max(abs, abs1);
            return max <= this.spawnProtectionRadius();
        }
    }

    @Override
    public boolean repliesToStatus() {
        return (Boolean)this.getProperties().enableStatus.get();
    }

    public void setRepliesToStatus(boolean repliesToStatus) {
        this.settings
            .update(
                dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.enableStatus.update(this.registryAccess(), repliesToStatus)
            );
    }

    @Override
    public boolean hidesOnlinePlayers() {
        return (Boolean)this.getProperties().hideOnlinePlayers.get();
    }

    public void setHidesOnlinePlayers(boolean hidesOnlinePlayers) {
        this.settings
            .update(
                dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.hideOnlinePlayers
                    .update(this.registryAccess(), hidesOnlinePlayers)
            );
    }

    @Override
    public LevelBasedPermissionSet operatorUserPermissions() {
        return (LevelBasedPermissionSet)this.getProperties().opPermissions.get();
    }

    public void setOperatorUserPermissions(LevelBasedPermissionSet permissions) {
        this.settings
            .update(dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.opPermissions.update(this.registryAccess(), permissions));
    }

    @Override
    public PermissionSet getFunctionCompilationPermissions() {
        return this.getProperties().functionPermissions;
    }

    @Override
    public int playerIdleTimeout() {
        return (Integer)this.settings.getProperties().playerIdleTimeout.get();
    }

    @Override
    public void setPlayerIdleTimeout(int idleTimeout) {
        this.settings
            .update(
                dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.playerIdleTimeout.update(this.registryAccess(), idleTimeout)
            );
    }

    public int statusHeartbeatInterval() {
        return (Integer)this.settings.getProperties().statusHeartbeatInterval.get();
    }

    public void setStatusHeartbeatInterval(int heartbeatInterval) {
        this.settings
            .update(
                dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.statusHeartbeatInterval
                    .update(this.registryAccess(), heartbeatInterval)
            );
    }

    @Override
    public String getMotd() {
        return super.getMotd();
    }

    @Override
    public void setMotd(String motd) {
        super.setMotd(motd);
        this.settings
            .update(dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.motd.update(this.registryAccess(), this.getMotd()));
    }

    @Override
    public boolean shouldRconBroadcast() {
        return this.getProperties().broadcastRconToOps;
    }

    @Override
    public boolean shouldInformAdmins() {
        return this.getProperties().broadcastConsoleToOps;
    }

    @Override
    public int getAbsoluteMaxWorldSize() {
        return this.getProperties().maxWorldSize;
    }

    @Override
    public int getCompressionThreshold() {
        return this.getProperties().networkCompressionThreshold;
    }

    @Override
    public boolean enforceSecureProfile() {
        DedicatedServerProperties properties = this.getProperties();
        return !UlyxConfig.isBehaviorDisableChatReporting()
            && properties.enforceSecureProfile
            && GlobalConfiguration.get().proxies.isProxyOnlineMode()
            && super.services.canValidateProfileKeys();
    }

    @Override
    public boolean logIPs() {
        return this.getProperties().logIPs;
    }

    protected boolean convertOldUsers() {
        boolean flag = false;

        for (int i = 0; !flag && i <= 2; i++) {
            if (i > 0) {
                LOGGER.warn("Encountered a problem while converting the user banlist, retrying in a few seconds");
                this.waitForRetry();
            }

            flag = OldUsersConverter.convertUserBanlist(this);
        }

        boolean flag1 = false;

        for (int var7 = 0; !flag1 && var7 <= 2; var7++) {
            if (var7 > 0) {
                LOGGER.warn("Encountered a problem while converting the ip banlist, retrying in a few seconds");
                this.waitForRetry();
            }

            flag1 = OldUsersConverter.convertIpBanlist(this);
        }

        boolean flag2 = false;

        for (int var8 = 0; !flag2 && var8 <= 2; var8++) {
            if (var8 > 0) {
                LOGGER.warn("Encountered a problem while converting the op list, retrying in a few seconds");
                this.waitForRetry();
            }

            flag2 = OldUsersConverter.convertOpsList(this);
        }

        boolean flag3 = false;

        for (int var9 = 0; !flag3 && var9 <= 2; var9++) {
            if (var9 > 0) {
                LOGGER.warn("Encountered a problem while converting the whitelist, retrying in a few seconds");
                this.waitForRetry();
            }

            flag3 = OldUsersConverter.convertWhiteList(this);
        }

        boolean flag4 = false;

        for (int var10 = 0; !flag4 && var10 <= 2; var10++) {
            if (var10 > 0) {
                LOGGER.warn("Encountered a problem while converting the player save files, retrying in a few seconds");
                this.waitForRetry();
            }

            flag4 = OldUsersConverter.convertPlayers(this);
        }

        return flag || flag1 || flag2 || flag3 || flag4;
    }

    private void waitForRetry() {
        try {
            Thread.sleep(5000L);
        } catch (InterruptedException var2) {
        }
    }

    public long getMaxTickLength() {
        return this.getProperties().maxTickTime;
    }

    @Override
    public int getMaxChainedNeighborUpdates() {
        return this.getProperties().maxChainedNeighborUpdates;
    }

    public String getPluginNames() {
        StringBuilder result = new StringBuilder();
        Plugin[] plugins = super.server.getPluginManager().getPlugins();
        result.append(super.server.getName());
        result.append(" on Bukkit ");
        result.append(super.server.getBukkitVersion());
        if (plugins.length > 0 && super.server.getQueryPlugins()) {
            result.append(": ");

            for (int i = 0; i < plugins.length; i++) {
                if (i > 0) {
                    result.append("; ");
                }

                result.append(plugins[i].getDescription().getName());
                result.append(" ");
                result.append(plugins[i].getDescription().getVersion().replaceAll(";", ","));
            }
        }

        return result.toString();
    }

    public String runCommand(String command) {
        throw new UnsupportedOperationException("Not supported - remote source required.");
    }

    public String runCommand(RconConsoleSource rconConsoleSource, String s) {
        if (s.isBlank()) {
            return "";
        } else {
            rconConsoleSource.prepareForCommand();
            this.executeBlocking(
                () -> {
                    CommandSourceStack wrapper = rconConsoleSource.createCommandSourceStack();
                    RemoteServerCommandEvent event = new RemoteServerCommandEvent(rconConsoleSource.getBukkitSender(wrapper), s);
                    super.server.getPluginManager().callEvent(event);
                    if (!event.isCancelled()) {
                        String ulyxNormalizedRemoteCommand = event.getCommand();
                        if (ulyxNormalizedRemoteCommand.startsWith("/")) {
                            ulyxNormalizedRemoteCommand = ulyxNormalizedRemoteCommand.substring(1);
                        }

                        String ulyxLowerRemoteCommand = ulyxNormalizedRemoteCommand.toLowerCase(Locale.ROOT);
                        if (!UlyxConfig.isFixesLockOpSystem()
                            || !ulyxLowerRemoteCommand.equals("op")
                                && !ulyxLowerRemoteCommand.startsWith("op ")
                                && !ulyxLowerRemoteCommand.equals("minecraft:op")
                                && !ulyxLowerRemoteCommand.startsWith("minecraft:op ")) {
                            this.getCommands().performPrefixedCommand(wrapper, event.getCommand());
                        } else {
                            LOGGER.warn("[UlyxSpigot] Blocked command '{}' from remote source because fixes.lockOpSystem is enabled", event.getCommand());
                        }
                    }
                }
            );
            return rconConsoleSource.getCommandResponse();
        }
    }

    @Override
    public void stopServer() {
        this.notificationManager().serverShuttingDown();
        super.stopServer();
    }

    @Override
    public boolean isSingleplayerOwner(NameAndId nameAndId) {
        return false;
    }

    @Override
    public int getScaledTrackingDistance(int trackingDistance) {
        return this.entityBroadcastRangePercentage() * trackingDistance / 100;
    }

    public int entityBroadcastRangePercentage() {
        return (Integer)this.getProperties().entityBroadcastRangePercentage.get();
    }

    public void setEntityBroadcastRangePercentage(int entityBroadcastRangePercentage) {
        this.settings
            .update(
                dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.entityBroadcastRangePercentage
                    .update(this.registryAccess(), entityBroadcastRangePercentage)
            );
    }

    public String getLevelIdName() {
        return super.storageSource.getLevelId();
    }

    @Override
    public boolean forceSynchronousWrites() {
        return this.settings.getProperties().syncChunkWrites;
    }

    @Override
    public TextFilter createTextFilterForPlayer(ServerPlayer player) {
        return this.serverTextFilter != null ? this.serverTextFilter.createContext(player.getGameProfile()) : TextFilter.DUMMY;
    }

    @Override
    public @Nullable GameType getForcedGameType() {
        return this.forceGameMode() ? super.worldData.getGameType() : null;
    }

    public boolean forceGameMode() {
        return (Boolean)this.settings.getProperties().forceGameMode.get();
    }

    public void setForceGameMode(boolean forceGameMode) {
        this.settings
            .update(
                dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.forceGameMode.update(this.registryAccess(), forceGameMode)
            );
        this.enforceGameTypeForPlayers(this.getForcedGameType());
    }

    public GameType gameMode() {
        return (GameType)this.getProperties().gameMode.get();
    }

    public void setGameMode(GameType gameMode) {
        this.settings
            .update(dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.gameMode.update(this.registryAccess(), gameMode));
        super.worldData.setGameType(this.gameMode());
        this.enforceGameTypeForPlayers(this.getForcedGameType());
    }

    @Override
    public Optional<MinecraftServer.ServerResourcePackInfo> getServerResourcePack() {
        return this.settings.getProperties().serverResourcePackInfo;
    }

    @Override
    public void endMetricsRecordingTick() {
        super.endMetricsRecordingTick();
        this.isTickTimeLoggingEnabled = this.debugSubscribers().hasAnySubscriberFor(DebugSubscriptions.DEDICATED_SERVER_TICK_TIME);
    }

    @Override
    public SampleLogger getTickTimeLogger() {
        return this.tickTimeLogger;
    }

    @Override
    public boolean isTickTimeLoggingEnabled() {
        return this.isTickTimeLoggingEnabled;
    }

    @Override
    public boolean acceptsTransfers() {
        return (Boolean)this.settings.getProperties().acceptsTransfers.get();
    }

    public void setAcceptsTransfers(boolean acceptsTransfers) {
        this.settings
            .update(
                dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.acceptsTransfers
                    .update(this.registryAccess(), acceptsTransfers)
            );
    }

    @Override
    public ServerLinks serverLinks() {
        return this.serverLinks;
    }

    @Override
    public int pauseWhenEmptySeconds() {
        return (Integer)this.settings.getProperties().pauseWhenEmptySeconds.get();
    }

    public void setPauseWhenEmptySeconds(int pauseWhenEmptySeconds) {
        this.settings
            .update(
                dedicatedServerProperties -> (DedicatedServerProperties)dedicatedServerProperties.pauseWhenEmptySeconds
                    .update(this.registryAccess(), pauseWhenEmptySeconds)
            );
    }

    private static ServerLinks createServerLinks(DedicatedServerSettings settings) {
        Optional<URI> optional = parseBugReportLink(settings.getProperties());
        return optional.<ServerLinks>map(uri -> new ServerLinks(List.of(KnownLinkType.BUG_REPORT.create(uri)))).orElse(ServerLinks.EMPTY);
    }

    private static Optional<URI> parseBugReportLink(DedicatedServerProperties properties) {
        String string = properties.bugReportLink;
        if (string.isEmpty()) {
            return Optional.empty();
        } else {
            try {
                return Optional.of(Util.parseAndValidateUntrustedUri(string));
            } catch (Exception var3) {
                LOGGER.warn("Failed to parse bug link {}", string, var3);
                return Optional.empty();
            }
        }
    }

    @Override
    public Map<String, String> getCodeOfConducts() {
        return this.codeOfConductTexts;
    }

    @Override
    public boolean isDebugging() {
        return this.getProperties().debug;
    }

    public CommandSender getBukkitSender(CommandSourceStack wrapper) {
        return super.console;
    }
}
