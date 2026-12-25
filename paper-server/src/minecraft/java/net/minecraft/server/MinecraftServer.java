package net.minecraft.server;

import ca.spottedleaf.dataconverter.minecraft.datatypes.MCTypeRegistry;
import ca.spottedleaf.moonrise.common.time.Schedule;
import ca.spottedleaf.moonrise.common.time.TickData;
import ca.spottedleaf.moonrise.common.time.TickTime;
import ca.spottedleaf.moonrise.common.time.TickData.MSPTData;
import ca.spottedleaf.moonrise.common.util.MoonriseCommon;
import ca.spottedleaf.moonrise.common.util.TickThread;
import ca.spottedleaf.moonrise.common.util.WorldUtil;
import ca.spottedleaf.moonrise.patches.chunk_system.io.MoonriseRegionFileIO;
import ca.spottedleaf.moonrise.patches.chunk_system.server.ChunkSystemMinecraftServer;
import com.destroystokyo.paper.PaperVersionFetcher;
import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import com.destroystokyo.paper.event.server.ServerTickStartEvent;
import com.google.common.base.Splitter;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.DataFixer;
import com.mojang.jtracy.DiscontinuousFrame;
import com.mojang.jtracy.TracyClient;
import com.mojang.logging.LogUtils;
import gg.pufferfish.pufferfish.PufferfishConfig;
import io.papermc.paper.adventure.ImprovedChatDecorator;
import io.papermc.paper.adventure.PaperAdventure;
import io.papermc.paper.adventure.providers.ClickCallbackProviderImpl;
import io.papermc.paper.annotation.DoNotUse;
import io.papermc.paper.command.brigadier.PaperBrigadier;
import io.papermc.paper.command.brigadier.PaperCommands;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.configuration.PaperConfigurations;
import io.papermc.paper.event.entity.EntityMoveEvent;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import io.papermc.paper.event.world.WorldDifficultyChangeEvent;
import io.papermc.paper.log.LogManagerShutdownThread;
import io.papermc.paper.plugin.PluginInitializerManager;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventRunner;
import io.papermc.paper.plugin.lifecycle.event.registrar.ReloadableRegistrarEvent.Cause;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.plugin.manager.PaperPluginManagerImpl;
import io.papermc.paper.threadedregions.EntityScheduler;
import io.papermc.paper.threadedregions.RegionizedServerInitEvent;
import io.papermc.paper.threadedregions.EntityScheduler.EntitySchedulerTickList;
import io.papermc.paper.threadedregions.scheduler.FoliaGlobalRegionScheduler;
import io.papermc.paper.util.MCUtil;
import io.papermc.paper.util.ServerStopRejectedExecutionException;
import io.papermc.paper.util.TraceUtil;
import io.papermc.paper.world.PaperWorldLoader;
import io.papermc.paper.world.PaperWorldLoader.WorldLoadingInfo;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArraySet;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.net.Proxy;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import joptsimple.OptionSet;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.DefaultUncaughtExceptionHandlerWithName;
import net.minecraft.ReportType;
import net.minecraft.ReportedException;
import net.minecraft.SharedConstants;
import net.minecraft.SystemReport;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.Commands.CommandSelection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.Registry.PendingTags;
import net.minecraft.core.RegistryAccess.Frozen;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.MiscOverworldFeatures;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.nbt.Tag;
import net.minecraft.network.PacketProcessor;
import net.minecraft.network.chat.ChatDecorator;
import net.minecraft.network.chat.ChatType.Bound;
import net.minecraft.network.protocol.PacketType;
import net.minecraft.network.protocol.game.ClientboundChangeDifficultyPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetDefaultSpawnPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket.Type;
import net.minecraft.network.protocol.status.ServerStatus;
import net.minecraft.network.protocol.status.ServerStatus.Favicon;
import net.minecraft.network.protocol.status.ServerStatus.Players;
import net.minecraft.network.protocol.status.ServerStatus.Version;
import net.minecraft.obfuscate.DontObfuscate;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ReloadableServerRegistries.Holder;
import net.minecraft.server.WorldLoader.DataLoadContext;
import net.minecraft.server.bossevents.CustomBossEvents;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ChunkLoadCounter;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.DemoMode;
import net.minecraft.server.level.PlayerSpawnFinder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.server.level.progress.ChunkLoadStatusView;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.server.level.progress.LevelLoadListener.Stage;
import net.minecraft.server.network.ServerConnectionListener;
import net.minecraft.server.network.TextFilter;
import net.minecraft.server.notifications.NotificationManager;
import net.minecraft.server.notifications.ServerActivityMonitor;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.server.players.UserWhiteList;
import net.minecraft.server.waypoints.ServerWaypointManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.Crypt;
import net.minecraft.util.CryptException;
import net.minecraft.util.FileUtil;
import net.minecraft.util.ModCheck;
import net.minecraft.util.Mth;
import net.minecraft.util.NativeModuleLister;
import net.minecraft.util.PngInfo;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TimeUtil;
import net.minecraft.util.Util;
import net.minecraft.util.NativeModuleLister.NativeModuleInfo;
import net.minecraft.util.debug.ServerDebugSubscribers;
import net.minecraft.util.debugchart.SampleLogger;
import net.minecraft.util.debugchart.TpsDebugDimensions;
import net.minecraft.util.profiling.EmptyProfileResults;
import net.minecraft.util.profiling.ProfileResults;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.ResultField;
import net.minecraft.util.profiling.SingleTickProfiler;
import net.minecraft.util.profiling.Profiler.Scope;
import net.minecraft.util.profiling.jfr.Environment;
import net.minecraft.util.profiling.jfr.JvmProfiler;
import net.minecraft.util.profiling.jfr.callback.ProfiledDuration;
import net.minecraft.util.profiling.metrics.profiling.ActiveMetricsRecorder;
import net.minecraft.util.profiling.metrics.profiling.InactiveMetricsRecorder;
import net.minecraft.util.profiling.metrics.profiling.MetricsRecorder;
import net.minecraft.util.profiling.metrics.profiling.ServerMetricsSamplersProvider;
import net.minecraft.util.profiling.metrics.storage.MetricsPersister;
import net.minecraft.util.thread.ReentrantBlockableEventLoop;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Stopwatches;
import net.minecraft.world.entity.ai.village.VillageSiege;
import net.minecraft.world.entity.npc.CatSpawner;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTraderSpawner;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.TicketStorage;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.FuelValues;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.border.WorldBorder.Settings;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.ChunkIOErrorReporter;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.CommandStorage;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WorldData;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreboardSaveData;
import org.apache.commons.lang3.StringUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.Main;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.craftbukkit.generator.CraftWorldInfo;
import org.bukkit.craftbukkit.help.SimpleHelpMap;
import org.bukkit.craftbukkit.scoreboard.CraftScoreboardManager;
import org.bukkit.craftbukkit.util.CraftDifficulty;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.craftbukkit.util.ServerShutdownThread;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.event.server.ServerLoadEvent.LoadType;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginLoadOrder;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spigotmc.SpigotConfig;
import org.spigotmc.WatchdogThread;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncWorldTicking;

public abstract class MinecraftServer
    extends ReentrantBlockableEventLoop<TickTask>
    implements ServerInfo,
    CommandSource,
    ChunkIOErrorReporter,
    ChunkSystemMinecraftServer {
    private static MinecraftServer SERVER;
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final ComponentLogger COMPONENT_LOGGER = ComponentLogger.logger(LOGGER.getName());
    public static final String VANILLA_BRAND = "vanilla";
    private static final float AVERAGE_TICK_TIME_SMOOTHING = 0.8F;
    private static final int TICK_STATS_SPAN = 100;
    private static final long OVERLOADED_THRESHOLD_NANOS = 30L * TimeUtil.NANOSECONDS_PER_SECOND / 20L;
    private static final int OVERLOADED_TICKS_THRESHOLD = 20;
    private static final long OVERLOADED_WARNING_INTERVAL_NANOS = 10L * TimeUtil.NANOSECONDS_PER_SECOND;
    private static final int OVERLOADED_TICKS_WARNING_INTERVAL = 100;
    private static final long STATUS_EXPIRE_TIME_NANOS = 5L * TimeUtil.NANOSECONDS_PER_SECOND;
    private static final long PREPARE_LEVELS_DEFAULT_DELAY_NANOS = 10L * TimeUtil.NANOSECONDS_PER_MILLISECOND;
    private static final int MAX_STATUS_PLAYER_SAMPLE = 12;
    public static final int SPAWN_POSITION_SEARCH_RADIUS = 5;
    private static final int SERVER_ACTIVITY_MONITOR_SECONDS_BETWEEN_NOTIFICATIONS = 30;
    private static final int AUTOSAVE_INTERVAL = 6000;
    private static final int MIMINUM_AUTOSAVE_TICKS = 100;
    private static final int MAX_TICK_LATENCY = 3;
    public static final int ABSOLUTE_MAX_WORLD_SIZE = 29999984;
    public static final LevelSettings DEMO_SETTINGS = new LevelSettings(
        "Demo World", GameType.SURVIVAL, false, Difficulty.NORMAL, false, new GameRules(FeatureFlags.DEFAULT_FLAGS), WorldDataConfiguration.DEFAULT
    );
    public static final NameAndId ANONYMOUS_PLAYER_PROFILE = new NameAndId(Util.NIL_UUID, "Anonymous Player");
    public LevelStorageSource.LevelStorageAccess storageSource;
    public final PlayerDataStorage playerDataStorage;
    private final List<Runnable> tickables = Lists.newArrayList();
    private MetricsRecorder metricsRecorder = InactiveMetricsRecorder.INSTANCE;
    private Consumer<ProfileResults> onMetricsRecordingStopped = results -> this.stopRecordingMetrics();
    private Consumer<Path> onMetricsRecordingFinished = path -> {};
    private boolean willStartRecordingMetrics;
    private MinecraftServer.@Nullable TimeProfiler debugCommandProfiler;
    private boolean debugCommandProfilerDelayStart;
    private ServerConnectionListener connection;
    private @Nullable ServerStatus status;
    private @Nullable Favicon statusIcon;
    private final RandomSource random = RandomSource.create();
    public final DataFixer fixerUpper;
    private String localIp;
    private int port = -1;
    private final LayeredRegistryAccess<RegistryLayer> registries;
    private Map<ResourceKey<Level>, ServerLevel> levels = Maps.newLinkedHashMap();
    private PlayerList playerList;
    private volatile boolean running = true;
    private volatile boolean isRestarting = false;
    private boolean stopped;
    private int tickCount;
    private int ticksUntilAutosave = 6000;
    protected final Proxy proxy;
    private boolean onlineMode;
    private boolean preventProxyConnections;
    private Component motd;
    private int playerIdleTimeout;
    private final long[] tickTimesNanos = new long[100];
    private long aggregatedTickTimesNanos = 0L;
    private @Nullable KeyPair keyPair;
    private @Nullable GameProfile singleplayerProfile;
    private boolean isDemo;
    private volatile boolean isReady;
    private long lastOverloadWarningNanos;
    protected final Services services;
    private final NotificationManager notificationManager;
    private final ServerActivityMonitor serverActivityMonitor;
    private long lastServerStatus;
    public final Thread serverThread;
    private long lastTickNanos = Util.getNanos();
    private long taskExecutionStartNanos = Util.getNanos();
    private long idleTimeNanos;
    private long nextTickTimeNanos = Util.getNanos();
    private boolean waitingForNextTick = false;
    private long delayedTasksMaxNextTickTimeNanos;
    private boolean mayHaveDelayedTasks;
    private final PackRepository packRepository;
    private final ServerScoreboard scoreboard = new ServerScoreboard(this);
    private @Nullable Stopwatches stopwatches;
    private @Nullable CommandStorage commandStorage;
    private final CustomBossEvents customBossEvents = new CustomBossEvents();
    private final ServerFunctionManager functionManager;
    private boolean enforceWhitelist;
    private boolean usingWhitelist;
    private float smoothedTickTimeMillis;
    public final Executor executor;
    private @Nullable String serverId;
    public MinecraftServer.ReloadableResources resources;
    private final StructureTemplateManager structureTemplateManager;
    private final ServerTickRateManager tickRateManager;
    private final ServerDebugSubscribers debugSubscribers = new ServerDebugSubscribers(this);
    protected WorldData worldData;
    private RespawnData effectiveRespawnData = RespawnData.DEFAULT;
    public PotionBrewing potionBrewing;
    private FuelValues fuelValues;
    private int emptyTicks;
    private volatile boolean isSaving;
    private static final AtomicReference<@Nullable RuntimeException> fatalException = new AtomicReference<>();
    private final SuppressedExceptionCollector suppressedExceptions = new SuppressedExceptionCollector();
    private final DiscontinuousFrame tickFrame;
    private final PacketProcessor packetProcessor;
    public final DataLoadContext worldLoaderContext;
    public CraftServer server;
    public OptionSet options;
    public ConsoleCommandSender console;
    public static int currentTick;
    public Queue<Runnable> processQueue = new ConcurrentLinkedQueue<>();
    public int autosavePeriod;
    public boolean forceTicks;
    public static final int TPS = 20;
    public static final int TICK_TIME = 50000000;
    public volatile boolean hasFullyShutdown;
    public volatile boolean abnormalExit;
    public volatile Thread shutdownThread;
    public final PaperConfigurations paperConfigurations;
    public boolean isIteratingOverLevels = false;
    private final Set<String> pluginsBlockingSleep = new HashSet<>();
    public static final long SERVER_INIT = System.nanoTime();
    public final TickData tickTimes1s = new TickData(TimeUnit.SECONDS.toNanos(1L));
    public final TickData tickTimes5s = new TickData(TimeUnit.SECONDS.toNanos(5L));
    public final TickData tickTimes10s = new TickData(TimeUnit.SECONDS.toNanos(10L));
    public final TickData tickTimes15s = new TickData(TimeUnit.SECONDS.toNanos(15L));
    public final TickData tickTimes1m = new TickData(TimeUnit.MINUTES.toNanos(1L));
    public final TickData tickTimes5m = new TickData(TimeUnit.MINUTES.toNanos(5L));
    public final TickData tickTimes15m = new TickData(TimeUnit.MINUTES.toNanos(15L));
    private final Schedule tickSchedule = new Schedule(0L);
    private long lastTickStart;
    private long currentTickStart;
    private long scheduledTickStart;
    private long taskExecutionTime;
    private final Object statsLock = new Object();
    private @Nullable double[] tps;
    private @Nullable MSPTData msptData5s;
    private volatile Throwable chunkSystemCrash;
    private static final long CHUNK_TASK_QUEUE_BACKOFF_MIN_TIME = 25000L;
    private static final long MAX_CHUNK_EXEC_TIME = 1000L;
    private static final long TASK_EXECUTION_FAILURE_BACKOFF = 5000L;
    private long lastMidTickExecute;
    private long lastMidTickExecuteFailure;
    private boolean hasStopped = false;
    private boolean hasLoggedStop = false;
    private final Object stopLock = new Object();
    public final EntitySchedulerTickList entitySchedulerTickList = new EntitySchedulerTickList();
    // Paper configures core/max sizes by casting this executor to ThreadPoolExecutor.
    public final ExecutorService chatExecutor = Executors.newCachedThreadPool(
        UlyxConfig.isPerformanceVirtualThreadsEnabled() && UlyxConfig.isVirtualChatScheduler()
            ? Thread.ofVirtual().name("Async Chat Thread - #", 0L)
                .uncaughtExceptionHandler(new DefaultUncaughtExceptionHandlerWithName(LOGGER)).factory()
            : new ThreadFactoryBuilder()
                .setDaemon(true)
                .setNameFormat("Async Chat Thread - #%d")
                .setUncaughtExceptionHandler(new DefaultUncaughtExceptionHandlerWithName(LOGGER))
                .build()
    );
    public final ChatDecorator improvedChatDecorator = new ImprovedChatDecorator(this);

    private void addTickTime(TickTime time) {
        synchronized (this.statsLock) {
            this.tickTimes1s.addDataFrom(time);
            this.tickTimes5s.addDataFrom(time);
            this.tickTimes10s.addDataFrom(time);
            this.tickTimes15s.addDataFrom(time);
            this.tickTimes1m.addDataFrom(time);
            this.tickTimes5m.addDataFrom(time);
            this.tickTimes15m.addDataFrom(time);
            this.clearTickTimeStatistics();
        }
    }

    private void clearTickTimeStatistics() {
        this.msptData5s = null;
        this.tps = null;
    }

    private static double getTPS(TickData tickData, long tickInterval) {
        Double avg = tickData.getTPSAverage(null, tickInterval);
        return avg == null ? 1.0E9 / tickInterval : avg;
    }

    public double[] getTPS() {
        synchronized (this.statsLock) {
            double[] tps = this.tps;
            if (tps == null) {
                tps = this.computeTPS();
                this.tps = tps;
            }

            return (double[])tps.clone();
        }
    }

    public @Nullable MSPTData getMSPTData5s() {
        synchronized (this.statsLock) {
            if (this.msptData5s == null) {
                this.msptData5s = this.tickTimes5s.getMSPTData(null, this.tickRateManager().nanosecondsPerTick());
            }

            return this.msptData5s;
        }
    }

    public double[] computeTPS() {
        long interval = this.tickRateManager().nanosecondsPerTick();
        return new double[]{getTPS(this.tickTimes1m, interval), getTPS(this.tickTimes5m, interval), getTPS(this.tickTimes15m, interval)};
    }

    public static <S extends MinecraftServer> S spin(Function<Thread, S> threadFunction) {
        MCTypeRegistry.init();
        AtomicReference<S> atomicReference = new AtomicReference<>();
        Thread thread = new TickThread(() -> atomicReference.get().runServer(), "Server thread");
        thread.setUncaughtExceptionHandler((thread1, exception) -> LOGGER.error("Uncaught exception in server thread", exception));
        thread.setPriority(7);
        if (Runtime.getRuntime().availableProcessors() > 4) {
            thread.setPriority(8);
        }

        S minecraftServer = (S)threadFunction.apply(thread);
        atomicReference.set(minecraftServer);
        thread.start();
        return minecraftServer;
    }

    public final void moonrise$setChunkSystemCrash(Throwable throwable) {
        this.chunkSystemCrash = throwable;
    }

    private boolean tickMidTickTasks() {
        boolean executed = false;

        for (ServerLevel world : this.getAllLevels()) {
            long currTime = System.nanoTime();
            if (currTime - world.moonrise$getLastMidTickFailure() > 5000L) {
                if (!world.getChunkSource().pollTask()) {
                    world.moonrise$setLastMidTickFailure(currTime);
                } else {
                    executed = true;
                }
            }
        }

        return executed;
    }

    public final void moonrise$executeMidTickTasks() {
        long startTime = System.nanoTime();
        if (startTime - this.lastMidTickExecute > 25000L && startTime - this.lastMidTickExecuteFailure > 5000L) {
            boolean moreTasks;
            long currTime;
            long diff;
            do {
                moreTasks = this.tickMidTickTasks();
                currTime = System.nanoTime();
                diff = currTime - startTime;
            } while (moreTasks && diff < 1000L);

            if (!moreTasks) {
                this.lastMidTickExecuteFailure = currTime;
            }

            long overuse = diff - 1000L;
            if (overuse >= 10000000L) {
                overuse = 10000000L;
            }

            double overuseCount = overuse / 1000.0;
            long extraSleep = Math.round(overuseCount * 25000.0);
            this.lastMidTickExecute = currTime + extraSleep;
        }
    }

    public final void moonrise$issueEmergencySave() {
        LOGGER.warn("Performing emergency save...");
        LOGGER.info("Saving all players...");
        this.getPlayerList().saveAll();
        LOGGER.info("Saved all players");
        LOGGER.info("Saving all worlds...");

        for (ServerLevel world : this.getAllLevels()) {
            LOGGER.info("Saving chunks in world '" + WorldUtil.getWorldName(world) + "'...");
            world.moonrise$issueEmergencySave();
            LOGGER.info("Saved chunks in world '" + WorldUtil.getWorldName(world) + "'...");
        }

        LOGGER.info("Saved all worlds");
        LOGGER.warn("Performed emergency save");
    }

    public MinecraftServer(
        OptionSet options,
        DataLoadContext worldLoaderContext,
        Thread serverThread,
        LevelStorageSource.LevelStorageAccess storageSource,
        PackRepository packRepository,
        WorldStem worldStem,
        Proxy proxy,
        DataFixer fixerUpper,
        Services services,
        LevelLoadListener levelLoadListener
    ) {
        super("Server");
        SERVER = this;
        this.registries = worldStem.registries();
        this.worldData = worldStem.worldData();
        this.proxy = proxy;
        this.packRepository = packRepository;
        this.resources = new MinecraftServer.ReloadableResources(worldStem.resourceManager(), worldStem.dataPackResources());
        this.services = services;
        this.tickRateManager = new ServerTickRateManager(this);
        this.storageSource = storageSource;
        this.playerDataStorage = storageSource.createPlayerStorage();
        this.fixerUpper = fixerUpper;
        this.functionManager = new ServerFunctionManager(this, this.resources.managers.getFunctionLibrary());
        HolderGetter<Block> holderGetter = this.registries.compositeAccess().lookupOrThrow(Registries.BLOCK).filterFeatures(this.worldData.enabledFeatures());
        this.structureTemplateManager = new StructureTemplateManager(worldStem.resourceManager(), storageSource, fixerUpper, holderGetter);
        this.serverThread = serverThread;
        this.executor = Util.backgroundExecutor();
        this.potionBrewing = PotionBrewing.bootstrap(this.worldData.enabledFeatures());
        this.resources.managers.getRecipeManager().finalizeRecipeLoading(this.worldData.enabledFeatures());
        this.fuelValues = FuelValues.vanillaBurnTimes(this.registries.compositeAccess(), this.worldData.enabledFeatures());
        this.tickFrame = TracyClient.createDiscontinuousFrame("Server Tick");
        this.notificationManager = new NotificationManager();
        this.serverActivityMonitor = new ServerActivityMonitor(this.notificationManager, 30);
        this.packetProcessor = new PacketProcessor(serverThread);
        this.options = options;
        this.worldLoaderContext = worldLoaderContext;
        LogManagerShutdownThread.unhook();
        Runtime.getRuntime().addShutdownHook(new ServerShutdownThread(this));
        this.paperConfigurations = services.paper().configurations();
    }

    protected abstract boolean initServer() throws IOException;

    public ChunkLoadStatusView createChunkLoadStatusView(final int radius) {
        return new ChunkLoadStatusView() {
            private @Nullable ChunkMap chunkMap;
            private int centerChunkX;
            private int centerChunkZ;

            public void moveTo(ResourceKey<Level> dimension, ChunkPos chunkPos) {
                ServerLevel level = MinecraftServer.this.getLevel(dimension);
                this.chunkMap = level != null ? level.getChunkSource().chunkMap : null;
                this.centerChunkX = chunkPos.x;
                this.centerChunkZ = chunkPos.z;
            }

            public @Nullable ChunkStatus get(int x, int z) {
                return this.chunkMap == null
                    ? null
                    : this.chunkMap.getLatestStatus(ChunkPos.asLong(x + this.centerChunkX - radius, z + this.centerChunkZ - radius));
            }

            public int radius() {
                return radius;
            }
        };
    }

    protected void loadLevel(String levelId) {
        boolean flag = !JvmProfiler.INSTANCE.isRunning()
            && SharedConstants.DEBUG_JFR_PROFILING_ENABLE_LEVEL_LOADING
            && JvmProfiler.INSTANCE.start(Environment.from(this));
        ProfiledDuration profiledDuration = JvmProfiler.INSTANCE.onWorldLoadedStarted();
        PaperWorldLoader loader = PaperWorldLoader.create(this, levelId);
        loader.loadInitialWorlds();
        if (profiledDuration != null) {
            profiledDuration.finish(true);
        }

        if (flag) {
            try {
                JvmProfiler.INSTANCE.stop();
            } catch (Throwable var6) {
                LOGGER.warn("Failed to stop JFR profiling", var6);
            }
        }
    }

    protected void initPostWorld() {
        ServerScoreboard scoreboard = this.getScoreboard();

        for (String teamName : scoreboard.getPlayerTeams()
            .stream()
            .filter(team -> team.getName().startsWith("collideRule_"))
            .map(PlayerTeam::getName)
            .collect(Collectors.toList())) {
            scoreboard.removePlayerTeam(scoreboard.getPlayerTeam(teamName));
        }

        if (!GlobalConfiguration.get().collisions.enablePlayerCollisions) {
            this.getPlayerList().collideRuleTeamName = StringUtils.left("collideRule_" + ThreadLocalRandom.current().nextInt(), 16);
            PlayerTeam collideTeam = scoreboard.addPlayerTeam(this.getPlayerList().collideRuleTeamName);
            collideTeam.setSeeFriendlyInvisibles(false);
        }

        this.server.enablePlugins(PluginLoadOrder.POSTWORLD);
        this.server.spark.registerCommandBeforePlugins(this.server);
        this.server.spark.enableAfterPlugins(this.server);
        if (PluginInitializerManager.instance().pluginRemapper != null) {
            PluginInitializerManager.instance().pluginRemapper.pluginsEnabled();
        }

        PaperCommands.INSTANCE.setValid();
        LifecycleEventRunner.INSTANCE.callReloadableRegistrarEvent(LifecycleEvents.COMMANDS, PaperCommands.INSTANCE, Plugin.class, Cause.INITIAL);
        this.server.getCommandMap().registerServerAliases();
        ((SimpleHelpMap)this.server.getHelpMap()).initializeCommands();
        this.server.getPluginManager().callEvent(new ServerLoadEvent(LoadType.STARTUP));
        this.connection.acceptConnections();
    }

    protected void forceDifficulty() {
    }

    public void createLevel(
        LevelStem levelStem, WorldLoadingInfo loadingInfo, LevelStorageSource.LevelStorageAccess levelStorageAccess, PrimaryLevelData serverLevelData
    ) {
        WorldOptions worldOptions = serverLevelData.worldGenOptions();
        long seed = worldOptions.seed();
        long l = BiomeManager.obfuscateSeed(seed);
        List<CustomSpawner> list = ImmutableList.of(
            new PhantomSpawner(), new PatrolSpawner(), new CatSpawner(), new VillageSiege(), new WanderingTraderSpawner(serverLevelData)
        );
        ChunkGenerator chunkGenerator = this.server.getGenerator(loadingInfo.name());
        BiomeProvider biomeProvider = this.server.getBiomeProvider(loadingInfo.name());
        WorldInfo worldInfo = new CraftWorldInfo(
            serverLevelData,
            levelStorageAccess,
            org.bukkit.World.Environment.getEnvironment(loadingInfo.dimension()),
            (DimensionType)levelStem.type().value(),
            levelStem.generator(),
            this.registryAccess()
        );
        if (biomeProvider == null && chunkGenerator != null) {
            biomeProvider = chunkGenerator.getDefaultBiomeProvider(worldInfo);
        }

        ResourceKey<Level> dimensionKey = ResourceKey.create(Registries.DIMENSION, loadingInfo.stemKey().identifier());
        ServerLevel serverLevel;
        if (loadingInfo.stemKey() == LevelStem.OVERWORLD) {
            serverLevel = new ServerLevel(
                this,
                this.executor,
                levelStorageAccess,
                serverLevelData,
                dimensionKey,
                levelStem,
                serverLevelData.isDebugWorld(),
                l,
                list,
                true,
                null,
                org.bukkit.World.Environment.getEnvironment(loadingInfo.dimension()),
                chunkGenerator,
                biomeProvider
            );
            this.worldData = serverLevelData;
            this.worldData.setGameType((GameType)((DedicatedServer)this).getProperties().gameMode.get());
            DimensionDataStorage dataStorage = serverLevel.getDataStorage();
            this.scoreboard.load(((ScoreboardSaveData)dataStorage.computeIfAbsent(ScoreboardSaveData.TYPE)).getData());
            this.commandStorage = new CommandStorage(dataStorage);
            this.stopwatches = (Stopwatches)dataStorage.computeIfAbsent(Stopwatches.TYPE);
            this.server.scoreboardManager = new CraftScoreboardManager(this, serverLevel.getScoreboard());
        } else {
            List<CustomSpawner> spawners;
            if (GlobalConfiguration.get().misc.useDimensionTypeForCustomSpawners && levelStem.type().is(BuiltinDimensionTypes.OVERWORLD)) {
                spawners = list;
            } else {
                spawners = Collections.emptyList();
            }

            serverLevel = new ServerLevel(
                this,
                this.executor,
                levelStorageAccess,
                serverLevelData,
                dimensionKey,
                levelStem,
                this.worldData.isDebugWorld(),
                l,
                spawners,
                true,
                this.overworld().getRandomSequences(),
                org.bukkit.World.Environment.getEnvironment(loadingInfo.dimension()),
                chunkGenerator,
                biomeProvider
            );
        }

        this.addLevel(serverLevel);
        this.initWorld(serverLevel, serverLevelData, worldOptions);
    }

    public void initWorld(ServerLevel serverLevel, PrimaryLevelData serverLevelData, WorldOptions worldOptions) {
        boolean isDebugWorld = this.worldData.isDebugWorld();
        if (serverLevel.generator != null) {
            serverLevel.getWorld().getPopulators().addAll(serverLevel.generator.getDefaultPopulators(serverLevel.getWorld()));
        }

        this.initWorldBorder(serverLevelData, serverLevel);
        this.server.getPluginManager().callEvent(new WorldInitEvent(serverLevel.getWorld()));
        if (!serverLevelData.isInitialized()) {
            try {
                if (!UlyxConfig.isBehaviorDisableInitialWorldSpawn()) {
                    setInitialSpawn(serverLevel, serverLevelData, worldOptions.generateBonusChest(), isDebugWorld, serverLevel.levelLoadListener);
                }

                serverLevelData.setInitialized(true);
                if (isDebugWorld) {
                    this.setupDebugLevel(this.worldData);
                }
            } catch (Throwable var9) {
                CrashReport crashReport = CrashReport.forThrowable(var9, "Exception initializing level");

                try {
                    serverLevel.fillReportDetails(crashReport);
                } catch (Throwable var8) {
                }

                throw new ReportedException(crashReport);
            }

            serverLevelData.setInitialized(true);
        }

        GlobalPos globalPos = this.selectLevelLoadFocusPos();
        serverLevel.levelLoadListener.updateFocus(globalPos.dimension(), new ChunkPos(globalPos.pos()));
        if (serverLevelData.getCustomBossEvents() != null) {
            this.getCustomBossEvents().load(serverLevelData.getCustomBossEvents(), this.registryAccess());
        }
    }

    private void initWorldBorder(PrimaryLevelData serverLevelData, ServerLevel serverLevel) {
        Optional<Settings> legacyWorldBorderSettings = serverLevelData.getLegacyWorldBorderSettings();
        if (legacyWorldBorderSettings.isPresent()) {
            Settings settings = legacyWorldBorderSettings.get();
            DimensionDataStorage dataStorage1 = serverLevel.getDataStorage();
            if (dataStorage1.get(WorldBorder.TYPE) == null) {
                double coordinateScale = serverLevel.dimensionType().coordinateScale();
                Settings settings1 = new Settings(
                    settings.centerX() / coordinateScale,
                    settings.centerZ() / coordinateScale,
                    settings.damagePerBlock(),
                    settings.safeZone(),
                    settings.warningBlocks(),
                    settings.warningTime(),
                    settings.size(),
                    settings.lerpTime(),
                    settings.lerpTarget()
                );
                WorldBorder worldBorder = new WorldBorder(settings1);
                worldBorder.applyInitialSettings(serverLevel.getGameTime());
                dataStorage1.set(WorldBorder.TYPE, worldBorder);
            }

            serverLevelData.setLegacyWorldBorderSettings(Optional.empty());
        }

        serverLevel.getWorldBorder().world = serverLevel;
        serverLevel.getWorldBorder().setAbsoluteMaxSize(this.getAbsoluteMaxWorldSize());
        this.getPlayerList().addWorldborderListener(serverLevel);
    }

    private static void setInitialSpawn(
        ServerLevel level, ServerLevelData levelData, boolean generateBonusChest, boolean debug, LevelLoadListener levelLoadListener
    ) {
        if (SharedConstants.DEBUG_ONLY_GENERATE_HALF_THE_WORLD && SharedConstants.DEBUG_WORLD_RECREATE) {
            levelData.setSpawn(RespawnData.of(level.dimension(), new BlockPos(0, 64, -100), 0.0F, 0.0F));
        } else if (debug) {
            levelData.setSpawn(RespawnData.of(level.dimension(), BlockPos.ZERO.above(80), 0.0F, 0.0F));
        } else {
            ServerChunkCache chunkSource = level.getChunkSource();
            if (level.generator != null) {
                Random rand = new Random(level.getSeed());
                Location spawn = level.generator.getFixedSpawnLocation(level.getWorld(), rand);
                if (spawn != null) {
                    if (spawn.getWorld() != level.getWorld()) {
                        throw new IllegalStateException(
                            "Cannot set spawn point for " + levelData.getLevelName() + " to be in another world (" + spawn.getWorld().getName() + ")"
                        );
                    }

                    levelData.setSpawn(RespawnData.of(level.dimension(), CraftLocation.toBlockPosition(spawn), spawn.getYaw(), spawn.getPitch()));
                    return;
                }
            }

            ChunkPos chunkPos = new ChunkPos(chunkSource.randomState().sampler().findSpawnPosition());
            levelLoadListener.start(Stage.PREPARE_GLOBAL_SPAWN, 0);
            levelLoadListener.updateFocus(level.dimension(), chunkPos);
            int spawnHeight = chunkSource.getGenerator().getSpawnHeight(level);
            if (spawnHeight < level.getMinY()) {
                BlockPos worldPosition = chunkPos.getWorldPosition();
                spawnHeight = level.getHeight(Types.WORLD_SURFACE, worldPosition.getX() + 8, worldPosition.getZ() + 8);
            }

            levelData.setSpawn(RespawnData.of(level.dimension(), chunkPos.getWorldPosition().offset(8, spawnHeight, 8), 0.0F, 0.0F));
            int i = 0;
            int i1 = 0;
            int i2 = 0;
            int i3 = -1;

            for (int i4 = 0; i4 < Mth.square(11); i4++) {
                if (i >= -5 && i <= 5 && i1 >= -5 && i1 <= 5) {
                    BlockPos spawnPosInChunk = PlayerSpawnFinder.getSpawnPosInChunk(level, new ChunkPos(chunkPos.x + i, chunkPos.z + i1));
                    if (spawnPosInChunk != null) {
                        levelData.setSpawn(RespawnData.of(level.dimension(), spawnPosInChunk, 0.0F, 0.0F));
                        break;
                    }
                }

                if (i == i1 || i < 0 && i == -i1 || i > 0 && i == 1 - i1) {
                    int i5 = i2;
                    i2 = -i3;
                    i3 = i5;
                }

                i += i2;
                i1 += i3;
            }

            if (generateBonusChest) {
                level.registryAccess()
                    .lookup(Registries.CONFIGURED_FEATURE)
                    .flatMap(registry -> registry.get(MiscOverworldFeatures.BONUS_CHEST))
                    .ifPresent(
                        holder -> ((ConfiguredFeature)holder.value()).place(level, chunkSource.getGenerator(), level.random, levelData.getRespawnData().pos())
                    );
            }

            levelLoadListener.finish(Stage.PREPARE_GLOBAL_SPAWN);
        }
    }

    private void setupDebugLevel(WorldData worldData) {
        worldData.setDifficulty(Difficulty.PEACEFUL);
        worldData.setDifficultyLocked(true);
        ServerLevelData serverLevelData = worldData.overworldData();
        serverLevelData.setRaining(false);
        serverLevelData.setThundering(false);
        serverLevelData.setClearWeatherTime(1000000000);
        serverLevelData.setDayTime(6000L);
        serverLevelData.setGameType(GameType.SPECTATOR);
    }

    public void prepareLevel(ServerLevel serverLevel) {
        this.forceTicks = true;
        ChunkLoadCounter chunkLoadCounter = new ChunkLoadCounter();
        chunkLoadCounter.track(serverLevel, () -> {
            TicketStorage ticketStorage = (TicketStorage)serverLevel.getDataStorage().get(TicketStorage.TYPE);
            if (ticketStorage != null) {
                ticketStorage.activateAllDeactivatedTickets();
            }
        });
        serverLevel.levelLoadListener.start(Stage.LOAD_INITIAL_CHUNKS, chunkLoadCounter.totalChunks());

        do {
            serverLevel.levelLoadListener.update(Stage.LOAD_INITIAL_CHUNKS, chunkLoadCounter.readyChunks(), chunkLoadCounter.totalChunks());
            this.executeModerately();
        } while (chunkLoadCounter.pendingChunks() > 0);

        serverLevel.levelLoadListener.finish(Stage.LOAD_INITIAL_CHUNKS);
        serverLevel.setSpawnSettings(serverLevel.isSpawningMonsters());
        this.updateEffectiveRespawnData();
        this.forceTicks = false;
        new WorldLoadEvent(serverLevel.getWorld()).callEvent();
    }

    protected GlobalPos selectLevelLoadFocusPos() {
        return this.worldData.overworldData().getRespawnData().globalPos();
    }

    public GameType getDefaultGameType() {
        return this.worldData.getGameType();
    }

    public boolean isHardcore() {
        return this.worldData.isHardcore();
    }

    public abstract LevelBasedPermissionSet operatorUserPermissions();

    public abstract PermissionSet getFunctionCompilationPermissions();

    public abstract boolean shouldRconBroadcast();

    public boolean saveAllChunks(boolean suppressLogs, boolean flush, boolean force) {
        return this.saveAllChunks(suppressLogs, flush, force, false);
    }

    public boolean saveAllChunks(boolean suppressLogs, boolean flush, boolean force, boolean close) {
        if (this.overworld() != null) {
            this.scoreboard.storeToSaveDataIfDirty((ScoreboardSaveData)this.overworld().getDataStorage().computeIfAbsent(ScoreboardSaveData.TYPE));
        }

        boolean flag = false;

        for (ServerLevel serverLevel : this.getAllLevels()) {
            if (!suppressLogs) {
                LOGGER.info("Saving chunks for level '{}'/{}", serverLevel, serverLevel.dimension().identifier());
            }

            serverLevel.save(null, flush, SharedConstants.DEBUG_DONT_SAVE_WORLD || serverLevel.noSave && !force, close);
            flag = true;
        }

        if (flush) {
            for (ServerLevel serverLevel : this.getAllLevels()) {
                LOGGER.info("ThreadedAnvilChunkStorage ({}): All chunks are saved", serverLevel.getChunkSource().chunkMap.getStorageName());
            }

            LOGGER.info("ThreadedAnvilChunkStorage: All dimensions are saved");
        }

        return flag;
    }

    public boolean saveEverything(boolean suppressLogs, boolean flush, boolean force) {
        boolean var4;
        try {
            this.isSaving = true;
            this.getPlayerList().saveAll();
            var4 = this.saveAllChunks(suppressLogs, flush, force);
        } finally {
            this.isSaving = false;
        }

        return var4;
    }

    public void close() {
        this.stopServer();
    }

    public final boolean hasStopped() {
        synchronized (this.stopLock) {
            return this.hasStopped;
        }
    }

    public void stopServer() {
        synchronized (this.stopLock) {
            if (this.hasStopped) {
                return;
            }

            this.hasStopped = true;
        }

        if (!this.hasLoggedStop && this.isDebugging()) {
            TraceUtil.dumpTraceForThread("Server stopped");
        }

        this.shutdownThread = Thread.currentThread();
        WatchdogThread.doStop();
        this.packetProcessor.close();
        if (this.metricsRecorder.isRecording()) {
            this.cancelRecordingMetrics();
        }

        LOGGER.info("Stopping server");
        Commands.COMMAND_SENDING_POOL.shutdownNow();
        if (this.server != null) {
            this.server.spark.disable();
            this.server.disablePlugins();
            this.server.waitForAsyncTasksShutdown();
        }

        if (PluginInitializerManager.instance().pluginRemapper != null) {
            PluginInitializerManager.instance().pluginRemapper.shutdown();
        }

        this.getConnection().stop();
        this.isSaving = true;
        if (this.playerList != null) {
            LOGGER.info("Saving players");
            this.playerList.saveAll();
            this.playerList.removeAll(this.isRestarting);
            org.ulyxspigot.ulyxspigot.async.UlyxAsyncDataSaving.shutdown();

            try {
                Thread.sleep(100L);
            } catch (InterruptedException var5) {
            }
        }

        LOGGER.info("Saving worlds");

        for (ServerLevel serverLevel : this.getAllLevels()) {
            if (serverLevel != null) {
                serverLevel.noSave = false;
            }
        }

        for (ServerLevel world : this.getAllLevels()) {
            world.getChunkSource().deactivateTicketsOnClosing();
        }

        this.saveAllChunks(false, true, false, true);
        this.isSaving = false;
        this.resources.close();

        try {
            this.storageSource.close();
        } catch (IOException var4) {
            LOGGER.error("Failed to unlock level {}", this.storageSource.getLevelId(), var4);
        }

        MCUtil.ASYNC_EXECUTOR.shutdown();

        try {
            MCUtil.ASYNC_EXECUTOR.awaitTermination(30L, TimeUnit.SECONDS);
        } catch (InterruptedException var3) {
        }

        if (SpigotConfig.saveUserCacheOnStopOnly) {
            LOGGER.info("Saving usercache.json");
            this.services().nameToIdCache().save(false);
        }

        LOGGER.info("Waiting for all RegionFile I/O tasks to complete...");
        MoonriseRegionFileIO.flush(this);
        LOGGER.info("All RegionFile I/O tasks to complete");
        if (this instanceof DedicatedServer) {
            MoonriseCommon.haltExecutors();
        }

        Util.shutdownExecutors();
        this.onServerExit();
    }

    public String getLocalIp() {
        return this.localIp;
    }

    public void setLocalIp(String localIp) {
        this.localIp = localIp;
    }

    public boolean isRunning() {
        return this.running;
    }

    public void halt(boolean waitForShutdown) {
        this.safeShutdown(waitForShutdown, false);
    }

    public void safeShutdown(boolean waitForShutdown, boolean isRestarting) {
        this.isRestarting = isRestarting;
        this.hasLoggedStop = true;
        if (this.isDebugging()) {
            TraceUtil.dumpTraceForThread("Server stopped");
        }

        this.running = false;
        if (waitForShutdown) {
            try {
                this.serverThread.join();
            } catch (InterruptedException var4) {
                LOGGER.error("Error while shutting down", var4);
            }
        }
    }

    private void initTickSchedule() {
        long interval;
        if (!this.isPaused() && this.tickRateManager.isSprinting()) {
            interval = 0L;
        } else {
            interval = this.tickRateManager.nanosecondsPerTick();
        }

        this.tickSchedule.setNextPeriod(this.nextTickTimeNanos, interval);
        this.lastTickStart = Long.MIN_VALUE;
        this.scheduledTickStart = this.tickSchedule.getDeadline(interval);
    }

    private void recordEndOfTick() {
        long prevStart = this.lastTickStart;
        long currStart = this.currentTickStart;
        this.lastTickStart = this.currentTickStart;
        long scheduledStart = this.scheduledTickStart;
        this.scheduledTickStart = this.nextTickTimeNanos;
        long now = Util.getNanos();
        TickTime time = new TickTime(prevStart, scheduledStart, currStart, 0L, now, 0L, this.taskExecutionTime, 0L, false);
        this.taskExecutionTime = 0L;
        this.addTickTime(time);
    }

    private void runAllTasksAtTickStart() {
        this.startMeasuringTaskExecutionTime();
        ProfilerFiller profiler = Profiler.get();
        profiler.push("moonrise:run_all_tasks");
        profiler.push("moonrise:run_all_server");

        while (super.pollTask()) {
            this.moonrise$executeMidTickTasks();
            this.packetProcessor.executeSinglePacket();
        }

        profiler.popPush("moonrise:run_all_packets");

        while (this.packetProcessor.executeSinglePacket()) {
            this.moonrise$executeMidTickTasks();
        }

        profiler.popPush("moonrise:run_all_chunk");

        for (ServerLevel world : this.getAllLevels()) {
            profiler.push(world.toString() + " " + world.dimension().identifier());
            profiler.push("moonrise:distance_manager_update");
            world.moonrise$getChunkTaskScheduler().chunkHolderManager.processTicketUpdates();
            profiler.popPush("moonrise:legacy_chunk_tasks");
            world.getChunkSource().mainThreadProcessor.executeAllRecentInternalTasks();
            profiler.popPush("moonrise:chunk_system_tasks");
            world.moonrise$getChunkTaskScheduler().executeAllRecentlyQueuedMainThreadTasks();
            profiler.pop();
            profiler.pop();
        }

        profiler.pop();
        profiler.pop();
        this.finishMeasuringTaskExecutionTime();
    }

    private void recordTaskExecutionTimeWhileWaiting() {
        ProfilerFiller profiler = Profiler.get();
        profiler.push("moonrise:execute_tasks_until_tick");
        this.waitingForNextTick = true;
        boolean isLoggingEnabled = this.isTickTimeLoggingEnabled();

        try {
            long deadline = this.nextTickTimeNanos;

            while (true) {
                long start = Util.getNanos();
                if (start - deadline >= 0L) {
                    break;
                }

                while (this.pollTask() && Util.getNanos() - deadline < 0L) {
                }

                long now = Util.getNanos();
                this.taskExecutionTime += now - start;
                long toWait = deadline - now;
                if (toWait <= 0L) {
                    break;
                }

                LockSupport.parkNanos("waiting for tick or tasks", toWait);
                if (isLoggingEnabled) {
                    this.idleTimeNanos = this.idleTimeNanos + (Util.getNanos() - now);
                }
            }
        } finally {
            this.waitingForNextTick = false;
        }

        profiler.pop();
    }

    protected void runServer() {
        try {
            if (!this.initServer()) {
                throw new IllegalStateException("Failed to initialize server");
            }

            this.nextTickTimeNanos = Util.getNanos();
            this.initTickSchedule();
            this.statusIcon = this.loadStatusIcon().orElse(null);
            this.status = this.buildServerStatus();
            this.server.spark.enableBeforePlugins();
            LOGGER.info("Running delayed init tasks");
            new RegionizedServerInitEvent().callEvent();
            this.server.getScheduler().mainThreadHeartbeat();
            long actualDoneTimeMs = System.currentTimeMillis() - Main.BOOT_TIME.toEpochMilli();
            LOGGER.info("Done ({})! For help, type \"help\"", String.format(Locale.ROOT, "%.3fs", actualDoneTimeMs / 1000.0));
            WatchdogThread.tick();
            WatchdogThread.hasStarted = true;
            if (GlobalConfiguration.isFirstStart) {
                LOGGER.info("*************************************************************************************");
                LOGGER.info("This is the first time you're starting this server.");
                LOGGER.info("It's recommended you read our 'Getting Started' documentation for guidance.");
                LOGGER.info("View this and more helpful information here: https://docs.papermc.io/paper/next-steps");
                LOGGER.info("*************************************************************************************");
            }

            if (System.getProperty("paper.disableStartupVersionCheck") == null && GlobalConfiguration.get().updateChecker.enabled) {
                CompletableFuture.runAsync(PaperVersionFetcher::getUpdateStatusStartupMessage, MCUtil.ASYNC_EXECUTOR);
            }

            while (this.running) {
                long tickStart = System.nanoTime();
                long l;
                if (!this.isPaused() && this.tickRateManager.isSprinting() && this.tickRateManager.checkShouldSprintThisTick()) {
                    l = 0L;
                    this.tickSchedule.setNextPeriod(tickStart, l);
                } else {
                    l = this.tickRateManager.nanosecondsPerTick();
                    long ticksBehind = Math.max(1L, this.tickSchedule.getPeriodsAhead(l, tickStart));
                    long catchup = Math.max(1, PufferfishConfig.isTpsCatchup() ? 5 : 1);
                    if (ticksBehind > catchup) {
                        long difference = ticksBehind - catchup;
                        this.tickSchedule.advanceBy(difference, l);
                    }

                    this.tickSchedule.advanceBy(1L, l);
                }

                this.nextTickTimeNanos = this.tickSchedule.getDeadline(l);
                this.lastOverloadWarningNanos = this.nextTickTimeNanos;
                this.currentTickStart = tickStart;
                currentTick++;
                boolean flag = l == 0L;
                if (this.debugCommandProfilerDelayStart) {
                    this.debugCommandProfilerDelayStart = false;
                    this.debugCommandProfiler = new MinecraftServer.TimeProfiler(Util.getNanos(), this.tickCount);
                }

                try {
                    Scope scope = Profiler.use(this.createProfiler());

                    try {
                        this.processPacketsAndTick(flag);
                        ProfilerFiller profilerFiller = Profiler.get();
                        profilerFiller.push("nextTickWait");
                        this.mayHaveDelayedTasks = true;
                        this.delayedTasksMaxNextTickTimeNanos = Math.max(Util.getNanos() + l, this.nextTickTimeNanos);
                        this.startMeasuringTaskExecutionTime();
                        this.recordTaskExecutionTimeWhileWaiting();
                        this.finishMeasuringTaskExecutionTime();
                        if (flag) {
                            this.tickRateManager.endTickWork();
                        }

                        profilerFiller.pop();
                        this.logFullTickTime();
                    } catch (Throwable var73) {
                        if (scope != null) {
                            try {
                                scope.close();
                            } catch (Throwable var72) {
                                var73.addSuppressed(var72);
                            }
                        }

                        throw var73;
                    }

                    if (scope != null) {
                        scope.close();
                    }
                } finally {
                    this.endMetricsRecordingTick();
                }

                this.isReady = true;
                JvmProfiler.INSTANCE.onServerTick(this.smoothedTickTimeMillis);
            }
        } catch (Throwable var75) {
            LOGGER.error("Encountered an unexpected exception", var75);
            CrashReport crashReport = constructOrExtractCrashReport(var75);
            this.fillSystemReport(crashReport.getSystemReport());
            Path path = this.getServerDirectory().resolve("crash-reports").resolve("crash-" + Util.getFilenameFormattedDateTime() + "-server.txt");
            if (crashReport.saveToFile(path, ReportType.CRASH)) {
                LOGGER.error("This crash report has been saved to: {}", path.toAbsolutePath());
            } else {
                LOGGER.error("We were unable to save this crash report to disk.");
            }

            this.onServerCrash(crashReport);
        } finally {
            try {
                this.stopped = true;
                this.stopServer();
            } catch (Throwable var70) {
                LOGGER.error("Exception stopping the server", var70);
            } finally {
                ;
            }
        }
    }

    private void logFullTickTime() {
        long nanos = Util.getNanos();
        if (this.isTickTimeLoggingEnabled()) {
            this.getTickTimeLogger().logSample(nanos - this.lastTickNanos);
        }

        this.lastTickNanos = nanos;
    }

    private void startMeasuringTaskExecutionTime() {
        if (this.isTickTimeLoggingEnabled()) {
            this.taskExecutionStartNanos = Util.getNanos();
            this.idleTimeNanos = 0L;
        }
    }

    private void finishMeasuringTaskExecutionTime() {
        if (this.isTickTimeLoggingEnabled()) {
            SampleLogger tickTimeLogger = this.getTickTimeLogger();
            tickTimeLogger.logPartialSample(Util.getNanos() - this.taskExecutionStartNanos - this.idleTimeNanos, TpsDebugDimensions.SCHEDULED_TASKS.ordinal());
            tickTimeLogger.logPartialSample(this.idleTimeNanos, TpsDebugDimensions.IDLE.ordinal());
        }
    }

    private static CrashReport constructOrExtractCrashReport(Throwable cause) {
        ReportedException reportedException = null;

        for (Throwable throwable = cause; throwable != null; throwable = throwable.getCause()) {
            if (throwable instanceof ReportedException reportedException1) {
                reportedException = reportedException1;
            }
        }

        CrashReport report;
        if (reportedException != null) {
            report = reportedException.getReport();
            if (reportedException != cause) {
                report.addCategory("Wrapped in").setDetailError("Wrapping exception", cause);
            }
        } else {
            report = new CrashReport("Exception in server tick loop", cause);
        }

        return report;
    }

    private boolean haveTime() {
        return this.forceTicks
            || this.runningTask()
            || Util.getNanos() < (this.mayHaveDelayedTasks ? this.delayedTasksMaxNextTickTimeNanos : this.nextTickTimeNanos);
    }

    private void executeModerately() {
        this.runAllTasks();
        LockSupport.parkNanos("executing tasks", 1000L);
    }

    public static boolean throwIfFatalException() {
        RuntimeException runtimeException = fatalException.get();
        if (runtimeException != null) {
            throw runtimeException;
        } else {
            return true;
        }
    }

    public static void setFatalException(RuntimeException fatalException) {
        MinecraftServer.fatalException.compareAndSet(null, fatalException);
    }

    public void managedBlock(BooleanSupplier isDone) {
        super.managedBlock(() -> throwIfFatalException() && isDone.getAsBoolean());
    }

    public NotificationManager notificationManager() {
        return this.notificationManager;
    }

    protected void waitUntilNextTick() {
        this.waitingForNextTick = true;

        try {
            this.managedBlock(() -> Util.getNanos() - this.nextTickTimeNanos >= 0L);
        } finally {
            this.waitingForNextTick = false;
        }
    }

    public void waitForTasks() {
        boolean isTickTimeLoggingEnabled = this.isTickTimeLoggingEnabled();
        long l = isTickTimeLoggingEnabled ? Util.getNanos() : 0L;
        long l1 = this.waitingForNextTick ? this.nextTickTimeNanos - Util.getNanos() : 100000L;
        LockSupport.parkNanos("waiting for tasks", l1);
        if (isTickTimeLoggingEnabled) {
            this.idleTimeNanos = this.idleTimeNanos + (Util.getNanos() - l);
        }
    }

    public TickTask wrapRunnable(Runnable runnable) {
        if (this.hasStopped && Thread.currentThread().equals(this.shutdownThread)) {
            runnable.run();
            runnable = () -> {};
        }

        return new TickTask(this.tickCount, runnable);
    }

    protected boolean shouldRun(TickTask runnable) {
        return runnable.getTick() + 1 < this.tickCount || this.haveTime();
    }

    public boolean pollTask() {
        boolean flag = this.packetProcessor.executeSinglePacket() | this.pollTaskInternal();
        this.mayHaveDelayedTasks = flag;
        return flag;
    }

    private boolean pollTaskInternal() {
        if (super.pollTask()) {
            this.moonrise$executeMidTickTasks();
            return true;
        } else {
            boolean ulyxReduceChunkMidTick = UlyxConfig.isExperimentalReduceChunkMidTickTaskExecution();
            boolean ret = false;
            if (this.tickRateManager.isSprinting() || this.shouldRunAllTasks() || this.haveTime()) {
                for (ServerLevel serverLevel : this.getAllLevels()) {
                    if (serverLevel.getChunkSource().pollTask()) {
                        if (ulyxReduceChunkMidTick) {
                            return true;
                        }

                        ret = true;
                    }
                }
            }

            return ret;
        }
    }

    public void doRunTask(TickTask task) {
        Profiler.get().incrementCounter("runTask");
        super.doRunTask(task);
    }

    private Optional<Favicon> loadStatusIcon() {
        Optional<Path> optional = Optional.of(this.getFile("server-icon.png"))
            .filter(path -> Files.isRegularFile(path))
            .or(() -> this.storageSource.getIconFile().filter(path -> Files.isRegularFile(path)));
        return optional.flatMap(path -> {
            try {
                byte[] allBytes = Files.readAllBytes(path);
                PngInfo pngInfo = PngInfo.fromBytes(allBytes);
                if (pngInfo.width() == 64 && pngInfo.height() == 64) {
                    return Optional.of(new Favicon(allBytes));
                } else {
                    throw new IllegalArgumentException("Invalid world icon size [" + pngInfo.width() + ", " + pngInfo.height() + "], but expected [64, 64]");
                }
            } catch (Exception var31) {
                LOGGER.error("Couldn't load server icon", var31);
                return Optional.empty();
            }
        });
    }

    public Optional<Path> getWorldScreenshotFile() {
        return this.storageSource.getIconFile();
    }

    public Path getServerDirectory() {
        return Path.of("");
    }

    public ServerActivityMonitor getServerActivityMonitor() {
        return this.serverActivityMonitor;
    }

    public void onServerCrash(CrashReport report) {
    }

    public void onServerExit() {
    }

    public boolean isPaused() {
        return false;
    }

    public void tickServer(BooleanSupplier hasTimeLeft) {
        WatchdogThread.tick();
        long nanos = Util.getNanos();
        int i = this.pauseWhenEmptySeconds() * 20;
        this.removeDisabledPluginsBlockingSleep();
        if (i > 0) {
            if (this.playerList.getPlayerCount() == 0 && !this.tickRateManager.isSprinting() && this.pluginsBlockingSleep.isEmpty()) {
                this.emptyTicks++;
            } else {
                this.emptyTicks = 0;
            }

            if (this.emptyTicks >= i) {
                this.server.spark.tickStart();
                if (this.emptyTicks == i) {
                    LOGGER.info("Server empty for {} seconds, pausing", this.pauseWhenEmptySeconds());
                    this.autoSave();
                }

                this.server.getScheduler().mainThreadHeartbeat();

                Runnable task;
                while ((task = this.processQueue.poll()) != null) {
                    task.run();
                }

                for (ServerLevel level : this.levels.values()) {
                    level.getChunkSource().tick(() -> true, false);
                }

                this.server.spark.executeMainThreadTasks();
                this.tickConnection();
                this.server.spark.tickEnd((System.nanoTime() - this.currentTickStart) / 1000000.0);
                return;
            }
        }

        this.server.spark.tickStart();
        new ServerTickStartEvent(this.tickCount + 1).callEvent();
        this.tickCount++;
        this.tickRateManager.tick();
        this.tickChildren(hasTimeLeft);
        if (nanos - this.lastServerStatus >= STATUS_EXPIRE_TIME_NANOS) {
            this.lastServerStatus = nanos;
            this.status = this.buildServerStatus();
        }

        this.ticksUntilAutosave--;
        ProfilerFiller profiler = Profiler.get();
        int playerSaveInterval = GlobalConfiguration.get().playerAutoSave.rate;
        if (playerSaveInterval < 0) {
            playerSaveInterval = this.autosavePeriod;
        }

        profiler.push("save");
        boolean fullSave = this.autosavePeriod > 0 && this.tickCount % this.autosavePeriod == 0;

        try {
            this.isSaving = true;
            if (playerSaveInterval > 0) {
                this.playerList.saveAll(playerSaveInterval);
            }

            for (ServerLevel level : this.getAllLevels()) {
                if (level.paperConfig().chunks.autoSaveInterval.value() > 0) {
                    level.saveIncrementally(fullSave);
                }
            }
        } finally {
            this.isSaving = false;
        }

        profiler.pop();
        ProfilerFiller var21 = Profiler.get();
        this.server.spark.executeMainThreadTasks();
        long var22 = System.nanoTime();
        long remaining = this.nextTickTimeNanos - var22;
        new ServerTickEndEvent(this.tickCount, (var22 - this.currentTickStart) / 1000000.0, remaining).callEvent();
        this.server.spark.tickEnd((var22 - this.currentTickStart) / 1000000.0);
        var21.push("tallying");
        long l = Util.getNanos() - nanos;
        int i1 = this.tickCount % 100;
        this.aggregatedTickTimesNanos = this.aggregatedTickTimesNanos - this.tickTimesNanos[i1];
        this.aggregatedTickTimesNanos += l;
        this.tickTimesNanos[i1] = l;
        this.smoothedTickTimeMillis = this.smoothedTickTimeMillis * 0.8F + (float)l / (float)TimeUtil.NANOSECONDS_PER_MILLISECOND * 0.19999999F;
        this.logTickMethodTime(nanos);
        var21.pop();
    }

    protected void processPacketsAndTick(boolean sprinting) {
        ProfilerFiller profilerFiller = Profiler.get();
        profilerFiller.push("tick");
        this.tickFrame.start();
        this.runAllTasksAtTickStart();
        this.tickServer(sprinting ? () -> false : this::haveTime);
        Throwable crash = this.chunkSystemCrash;
        if (crash != null) {
            this.chunkSystemCrash = null;
            throw new RuntimeException("Chunk system crash propagated to tick()", crash);
        } else {
            this.tickFrame.end();
            this.recordEndOfTick();
            profilerFiller.pop();
        }
    }

    private void autoSave() {
        this.ticksUntilAutosave = this.autosavePeriod;
        LOGGER.debug("Autosave started");
        ProfilerFiller profilerFiller = Profiler.get();
        profilerFiller.push("save");
        this.saveEverything(true, false, false);
        profilerFiller.pop();
        LOGGER.debug("Autosave finished");
    }

    private void logTickMethodTime(long startTime) {
        if (this.isTickTimeLoggingEnabled()) {
            this.getTickTimeLogger().logPartialSample(Util.getNanos() - startTime, TpsDebugDimensions.TICK_SERVER_METHOD.ordinal());
        }
    }

    private int computeNextAutosaveInterval() {
        float f;
        if (this.tickRateManager.isSprinting()) {
            long l = this.getAverageTickTimeNanos() + 1L;
            f = (float)TimeUtil.NANOSECONDS_PER_SECOND / (float)l;
        } else {
            f = this.tickRateManager.tickrate();
        }

        int i = 300;
        return Math.max(100, (int)(f * 300.0F));
    }

    public void onTickRateChanged() {
        int i = this.computeNextAutosaveInterval();
        if (i < this.ticksUntilAutosave) {
            this.ticksUntilAutosave = i;
        }
    }

    protected abstract SampleLogger getTickTimeLogger();

    public abstract boolean isTickTimeLoggingEnabled();

    private ServerStatus buildServerStatus() {
        Players players = this.buildPlayerStatus();
        return new ServerStatus(
            PaperAdventure.asVanilla(this.motd),
            Optional.of(players),
            Optional.of(Version.current()),
            Optional.ofNullable(this.statusIcon),
            this.enforceSecureProfile()
        );
    }

    private Players buildPlayerStatus() {
        List<ServerPlayer> players = this.playerList.getPlayers();
        int maxPlayers = this.getMaxPlayers();
        if (this.hidesOnlinePlayers()) {
            return new Players(maxPlayers, players.size(), List.of());
        } else {
            int min = Math.min(players.size(), SpigotConfig.playerSample);
            ObjectArrayList<NameAndId> list = new ObjectArrayList(min);
            int randomInt = Mth.nextInt(this.random, 0, players.size() - min);

            for (int i = 0; i < min; i++) {
                ServerPlayer serverPlayer = players.get(randomInt + i);
                list.add(serverPlayer.allowsListing() ? serverPlayer.nameAndId() : ANONYMOUS_PLAYER_PROFILE);
            }

            Util.shuffle(list, this.random);
            return new Players(maxPlayers, players.size(), list);
        }
    }

    private void tickLevel(ServerLevel serverLevel, BooleanSupplier hasTimeLeft) {
        try {
            serverLevel.tick(hasTimeLeft);
        } catch (Throwable var5) {
            CrashReport crashReport = CrashReport.forThrowable(var5, "Exception ticking world");
            serverLevel.fillReportDetails(crashReport);
            throw new ReportedException(crashReport);
        }
    }

    protected void tickChildren(BooleanSupplier hasTimeLeft) {
        ProfilerFiller profilerFiller = Profiler.get();
        this.getPlayerList().getPlayers().forEach(serverPlayer1 -> serverPlayer1.connection.suspendFlushing());
        this.server.getScheduler().mainThreadHeartbeat();
        ((FoliaGlobalRegionScheduler)Bukkit.getGlobalRegionScheduler()).tick();

        for (EntityScheduler scheduler : this.entitySchedulerTickList.getAllSchedulers()) {
            if (!scheduler.isRetired()) {
                scheduler.executeTick();
            }
        }

        ClickCallbackProviderImpl.ADVENTURE_CLICK_MANAGER.handleQueue(this.tickCount);
        ClickCallbackProviderImpl.DIALOG_CLICK_MANAGER.handleQueue(this.tickCount);
        profilerFiller.push("commandFunctions");
        this.getFunctions().tick();
        profilerFiller.popPush("levels");
        this.updateEffectiveRespawnData();

        while (!this.processQueue.isEmpty()) {
            this.processQueue.remove().run();
        }

        for (ServerLevel level : this.getAllLevels()) {
            boolean doDaylight = (Boolean)level.getGameRules().get(GameRules.ADVANCE_TIME);
            long dayTime = level.getDayTime();
            long worldTime = level.getGameTime();
            ClientboundSetTimePacket worldPacket = new ClientboundSetTimePacket(worldTime, dayTime, doDaylight);

            for (Player entityhuman : level.players()) {
                if (entityhuman instanceof ServerPlayer && (this.tickCount + entityhuman.getId()) % 20 == 0) {
                    ServerPlayer entityplayer = (ServerPlayer)entityhuman;
                    long playerTime = entityplayer.getPlayerTime();
                    boolean relativeTime = entityplayer.relativeTime;
                    ClientboundSetTimePacket packet = (relativeTime || !doDaylight) && playerTime == dayTime
                        ? worldPacket
                        : new ClientboundSetTimePacket(worldTime, playerTime, relativeTime && doDaylight);
                    entityplayer.connection.send(packet);
                }
            }
        }

        this.isIteratingOverLevels = true;
        ArrayList<Future<?>> ulyxParallelWorldTicks = new ArrayList<>();

        for (ServerLevel serverLevel : this.getAllLevels()) {
            serverLevel.hasPhysicsEvent = BlockPhysicsEvent.getHandlerList().getRegisteredListeners().length > 0;
            serverLevel.hasEntityMoveEvent = EntityMoveEvent.getHandlerList().getRegisteredListeners().length > 0;
            serverLevel.updateLagCompensationTick();
            HopperBlockEntity.skipHopperEvents = serverLevel.paperConfig().hopper.disableMoveEvent
                || InventoryMoveItemEvent.getHandlerList().getRegisteredListeners().length == 0;
            profilerFiller.push(() -> serverLevel + " " + serverLevel.dimension().identifier());
            profilerFiller.push("tick");
            if (UlyxAsyncWorldTicking.isEnabled()) {
                ServerLevel ulyxLevel = serverLevel;
                ulyxParallelWorldTicks.add(UlyxAsyncWorldTicking.submitWorldTick(ulyxLevel, () -> this.tickLevel(ulyxLevel, hasTimeLeft)));
                profilerFiller.pop();
                profilerFiller.pop();
            } else {
                try {
                    serverLevel.tick(hasTimeLeft);
                } catch (Throwable var18) {
                    CrashReport crashReport = CrashReport.forThrowable(var18, "Exception ticking world");
                    serverLevel.fillReportDetails(crashReport);
                    throw new ReportedException(crashReport);
                }

                profilerFiller.pop();
                profilerFiller.pop();
                serverLevel.explosionDensityCache.clear();
            }
        }

        if (!ulyxParallelWorldTicks.isEmpty()) {
            UlyxAsyncWorldTicking.joinAll(ulyxParallelWorldTicks);

            for (ServerLevel serverLevelx : this.getAllLevels()) {
                serverLevelx.explosionDensityCache.clear();
            }
        }

        this.isIteratingOverLevels = false;
        profilerFiller.popPush("connection");
        this.tickConnection();
        profilerFiller.popPush("players");
        this.playerList.tick();
        profilerFiller.popPush("debugSubscribers");
        this.debugSubscribers.tick();
        if (this.tickRateManager.runsNormally()) {
            profilerFiller.popPush("gameTests");
            GameTestTicker.SINGLETON.tick();
        }

        profilerFiller.popPush("server gui refresh");

        for (Runnable runnable : this.tickables) {
            runnable.run();
        }

        profilerFiller.popPush("send chunks");

        for (ServerPlayer serverPlayer : this.playerList.getPlayers()) {
            serverPlayer.connection.chunkSender.sendNextChunks(serverPlayer);
            serverPlayer.connection.resumeFlushing();
        }

        profilerFiller.pop();
        this.serverActivityMonitor.tick();
    }

    public void updateEffectiveRespawnData() {
        ServerLevel serverLevel = this.findRespawnDimension();
        RespawnData respawnData = serverLevel.serverLevelData.getRespawnData();
        respawnData = respawnData.withLevel(serverLevel.dimension());
        this.effectiveRespawnData = serverLevel.getWorldBorderAdjustedRespawnData(respawnData);
    }

    public void tickConnection() {
        this.getConnection().tick();
    }

    private void synchronizeTime(ServerLevel level) {
        this.playerList
            .broadcastAll(
                new ClientboundSetTimePacket(level.getGameTime(), level.getDayTime(), (Boolean)level.getGameRules().get(GameRules.ADVANCE_TIME)),
                level.dimension()
            );
    }

    public void forceTimeSynchronization() {
        ProfilerFiller profilerFiller = Profiler.get();
        profilerFiller.push("timeSync");

        for (ServerLevel serverLevel : this.getAllLevels()) {
            this.synchronizeTime(serverLevel);
        }

        profilerFiller.pop();
    }

    public void addTickable(Runnable tickable) {
        this.tickables.add(tickable);
    }

    protected void setId(String serverId) {
        this.serverId = serverId;
    }

    public boolean isShutdown() {
        return !this.serverThread.isAlive();
    }

    public Path getFile(String path) {
        return this.getServerDirectory().resolve(path);
    }

    public final ServerLevel overworld() {
        return this.levels.get(Level.OVERWORLD);
    }

    public @Nullable ServerLevel getLevel(ResourceKey<Level> dimension) {
        return this.levels.get(dimension);
    }

    public void addLevel(ServerLevel level) {
        Map<ResourceKey<Level>, ServerLevel> oldLevels = this.levels;
        Map<ResourceKey<Level>, ServerLevel> newLevels = Maps.newLinkedHashMap(oldLevels);
        newLevels.put(level.dimension(), level);
        this.levels = Collections.unmodifiableMap(newLevels);
    }

    public void removeLevel(ServerLevel level) {
        Map<ResourceKey<Level>, ServerLevel> oldLevels = this.levels;
        Map<ResourceKey<Level>, ServerLevel> newLevels = Maps.newLinkedHashMap(oldLevels);
        newLevels.remove(level.dimension());
        this.levels = Collections.unmodifiableMap(newLevels);
    }

    public Set<ResourceKey<Level>> levelKeys() {
        return this.levels.keySet();
    }

    public Iterable<ServerLevel> getAllLevels() {
        return this.levels.values();
    }

    public String getServerVersion() {
        return SharedConstants.getCurrentVersion().name();
    }

    public int getPlayerCount() {
        return this.playerList.getPlayerCount();
    }

    public String[] getPlayerNames() {
        return this.playerList.getPlayerNamesArray();
    }

    @DontObfuscate
    public String getServerModName() {
        return UlyxConfig.getServerBrandNameDisplay();
    }

    public SystemReport fillSystemReport(SystemReport systemReport) {
        systemReport.setDetail("Server Running", () -> Boolean.toString(this.running));
        if (this.playerList != null) {
            systemReport.setDetail(
                "Player Count", () -> this.playerList.getPlayerCount() + " / " + this.playerList.getMaxPlayers() + "; " + this.playerList.getPlayers()
            );
        }

        systemReport.setDetail("Active Data Packs", () -> PackRepository.displayPackList(this.packRepository.getSelectedPacks()));
        systemReport.setDetail("Available Data Packs", () -> PackRepository.displayPackList(this.packRepository.getAvailablePacks()));
        systemReport.setDetail(
            "Enabled Feature Flags",
            () -> FeatureFlags.REGISTRY
                .toNames(this.worldData.enabledFeatures())
                .stream()
                .<CharSequence>map(Identifier::toString)
                .collect(Collectors.joining(", "))
        );
        systemReport.setDetail("World Generation", () -> this.worldData.worldGenSettingsLifecycle().toString());
        systemReport.setDetail("World Seed", () -> String.valueOf(this.worldData.worldGenOptions().seed()));
        systemReport.setDetail("Suppressed Exceptions", this.suppressedExceptions::dump);
        if (this.serverId != null) {
            systemReport.setDetail("Server Id", () -> this.serverId);
        }

        return this.fillServerSystemReport(systemReport);
    }

    public abstract SystemReport fillServerSystemReport(SystemReport var1);

    public ModCheck getModdedStatus() {
        return ModCheck.identify("vanilla", this::getServerModName, "Server", MinecraftServer.class);
    }

    public void sendSystemMessage(net.minecraft.network.chat.Component message) {
        LOGGER.info((String)PaperAdventure.ANSI_SERIALIZER.serialize(PaperAdventure.asAdventure(message)));
    }

    public KeyPair getKeyPair() {
        return Objects.requireNonNull(this.keyPair);
    }

    public int getPort() {
        return this.port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public @Nullable GameProfile getSingleplayerProfile() {
        return this.singleplayerProfile;
    }

    public void setSingleplayerProfile(@Nullable GameProfile singleplayerProfile) {
        this.singleplayerProfile = singleplayerProfile;
    }

    public boolean isSingleplayer() {
        return this.singleplayerProfile != null;
    }

    protected void initializeKeyPair() {
        LOGGER.info("Generating keypair");

        try {
            this.keyPair = Crypt.generateKeyPair();
        } catch (CryptException var2) {
            throw new IllegalStateException("Failed to generate key pair", var2);
        }
    }

    public void setDifficulty(ServerLevel level, Difficulty difficulty, @Nullable CommandSourceStack source, boolean forced) {
        PrimaryLevelData worldData = level.serverLevelData;
        if (forced || !worldData.isDifficultyLocked()) {
            new WorldDifficultyChangeEvent(level.getWorld(), source, CraftDifficulty.toBukkit(difficulty)).callEvent();
            worldData.setDifficulty(worldData.isHardcore() ? Difficulty.HARD : difficulty);
            level.setSpawnSettings(level.isSpawningMonsters());
        }
    }

    public int getScaledTrackingDistance(int trackingDistance) {
        return trackingDistance;
    }

    public void updateMobSpawningFlags() {
        for (ServerLevel serverLevel : this.getAllLevels()) {
            serverLevel.setSpawnSettings(serverLevel.isSpawningMonsters());
        }
    }

    public void setDifficultyLocked(boolean locked) {
        this.worldData.setDifficultyLocked(locked);
        this.getPlayerList().getPlayers().forEach(this::sendDifficultyUpdate);
    }

    private void sendDifficultyUpdate(ServerPlayer player) {
        LevelData levelData = player.level().getLevelData();
        player.connection.send(new ClientboundChangeDifficultyPacket(levelData.getDifficulty(), levelData.isDifficultyLocked()));
    }

    public boolean isDemo() {
        return this.isDemo;
    }

    public void setDemo(boolean demo) {
        this.isDemo = demo;
    }

    public Map<String, String> getCodeOfConducts() {
        return Map.of();
    }

    public Optional<MinecraftServer.ServerResourcePackInfo> getServerResourcePack() {
        return Optional.empty();
    }

    public boolean isResourcePackRequired() {
        return this.getServerResourcePack().filter(MinecraftServer.ServerResourcePackInfo::isRequired).isPresent();
    }

    public abstract boolean isDedicatedServer();

    public abstract int getRateLimitPacketsPerSecond();

    public boolean usesAuthentication() {
        return this.onlineMode;
    }

    public void setUsesAuthentication(boolean online) {
        this.onlineMode = online;
    }

    public boolean getPreventProxyConnections() {
        return this.preventProxyConnections;
    }

    public void setPreventProxyConnections(boolean preventProxyConnections) {
        this.preventProxyConnections = preventProxyConnections;
    }

    public abstract boolean useNativeTransport();

    public boolean allowFlight() {
        return true;
    }

    public String getMotd() {
        return LegacyComponentSerializer.legacySection().serialize(this.motd);
    }

    public void setMotd(String motd) {
        this.motd = LegacyComponentSerializer.legacySection().deserializeOr(motd, Component.empty());
    }

    public Component motd() {
        return this.motd;
    }

    public void motd(Component motd) {
        this.motd = motd;
    }

    public boolean isStopped() {
        return this.stopped;
    }

    public PlayerList getPlayerList() {
        return this.playerList;
    }

    public void setPlayerList(PlayerList list) {
        this.playerList = list;
    }

    public abstract boolean isPublished();

    public void setDefaultGameType(GameType gameMode) {
        this.worldData.setGameType(gameMode);
    }

    public int enforceGameTypeForPlayers(@Nullable GameType gameMode) {
        if (gameMode == null) {
            return 0;
        } else {
            int i = 0;

            for (ServerPlayer serverPlayer : this.getPlayerList().getPlayers()) {
                PlayerGameModeChangeEvent event = serverPlayer.setGameMode(
                    gameMode, org.bukkit.event.player.PlayerGameModeChangeEvent.Cause.DEFAULT_GAMEMODE, null
                );
                if (event != null && !event.isCancelled()) {
                    i++;
                }
            }

            return i;
        }
    }

    public ServerConnectionListener getConnection() {
        return this.connection == null ? (this.connection = new ServerConnectionListener(this)) : this.connection;
    }

    public boolean isReady() {
        return this.isReady;
    }

    public boolean publishServer(@Nullable GameType gameMode, boolean commands, int port) {
        return false;
    }

    public int getTickCount() {
        return this.tickCount;
    }

    public boolean isUnderSpawnProtection(ServerLevel level, BlockPos pos, Player player) {
        return false;
    }

    public boolean repliesToStatus() {
        return true;
    }

    public boolean hidesOnlinePlayers() {
        return false;
    }

    public Proxy getProxy() {
        return this.proxy;
    }

    public int playerIdleTimeout() {
        return this.playerIdleTimeout;
    }

    public void setPlayerIdleTimeout(int idleTimeout) {
        this.playerIdleTimeout = idleTimeout;
    }

    public Services services() {
        return this.services;
    }

    public @Nullable ServerStatus getStatus() {
        return this.status;
    }

    public void invalidateStatus() {
        this.lastServerStatus = 0L;
    }

    public int getAbsoluteMaxWorldSize() {
        return 29999984;
    }

    public boolean scheduleExecutables() {
        return super.scheduleExecutables() && !this.isStopped();
    }

    public void executeIfPossible(Runnable task) {
        if (this.isStopped()) {
            throw new ServerStopRejectedExecutionException("Server already shutting down");
        } else {
            super.executeIfPossible(task);
        }
    }

    public Thread getRunningThread() {
        return this.serverThread;
    }

    public int getCompressionThreshold() {
        return 256;
    }

    public boolean enforceSecureProfile() {
        return false;
    }

    public long getNextTickTime() {
        return this.nextTickTimeNanos;
    }

    public DataFixer getFixerUpper() {
        return this.fixerUpper;
    }

    public ServerAdvancementManager getAdvancements() {
        return this.resources.managers.getAdvancements();
    }

    public ServerFunctionManager getFunctions() {
        return this.functionManager;
    }

    @Deprecated
    @DoNotUse
    public CompletableFuture<Void> reloadResources(Collection<String> selectedIds) {
        return this.reloadResources(selectedIds, io.papermc.paper.event.server.ServerResourcesReloadedEvent.Cause.PLUGIN);
    }

    public CompletableFuture<Void> reloadResources(Collection<String> selectedIds, io.papermc.paper.event.server.ServerResourcesReloadedEvent.Cause cause) {
        CompletableFuture<Void> completableFuture = CompletableFuture.<ImmutableList>supplyAsync(
                () -> selectedIds.stream()
                    .<Pack>map(this.packRepository::getPack)
                    .filter(Objects::nonNull)
                    .map(Pack::open)
                    .collect(ImmutableList.toImmutableList()),
                this
            )
            .thenCompose(
                list -> {
                    CloseableResourceManager closeableResourceManager = new MultiPackResourceManager(PackType.SERVER_DATA, list);
                    List<PendingTags<?>> list1 = TagLoader.loadTagsForExistingRegistries(
                        closeableResourceManager, this.registries.compositeAccess(), Cause.RELOAD
                    );
                    return ReloadableServerResources.loadResources(
                            closeableResourceManager,
                            this.registries,
                            list1,
                            this.worldData.enabledFeatures(),
                            this.isDedicatedServer() ? CommandSelection.DEDICATED : CommandSelection.INTEGRATED,
                            this.getFunctionCompilationPermissions(),
                            this.executor,
                            this
                        )
                        .whenComplete((reloadableServerResources, throwable) -> {
                            if (throwable != null) {
                                closeableResourceManager.close();
                            }
                        })
                        .thenApply(reloadableServerResources -> new MinecraftServer.ReloadableResources(closeableResourceManager, reloadableServerResources));
                }
            )
            .thenAcceptAsync(
                reloadableResources -> {
                    PaperBrigadier.moveBukkitCommands(this.resources.managers().getCommands(), reloadableResources.managers().commands);
                    this.resources.close();
                    this.resources = reloadableResources;
                    this.packRepository.setSelected(selectedIds, false);
                    WorldDataConfiguration worldDataConfiguration = new WorldDataConfiguration(
                        getSelectedPacks(this.packRepository, true), this.worldData.enabledFeatures()
                    );
                    this.worldData.setDataConfiguration(worldDataConfiguration);
                    this.resources.managers.updateStaticRegistryTags();
                    this.resources.managers.getRecipeManager().finalizeRecipeLoading(this.worldData.enabledFeatures());
                    this.potionBrewing = this.potionBrewing.reload(this.worldData.enabledFeatures());
                    if (Thread.currentThread() == this.serverThread) {
                        for (ServerPlayer player : this.getPlayerList().getPlayers()) {
                            player.getAdvancements().save();
                        }

                        this.getPlayerList().reloadResources();
                        this.functionManager.replaceLibrary(this.resources.managers.getFunctionLibrary());
                        this.structureTemplateManager.onResourceManagerReload(this.resources.resourceManager);
                        this.fuelValues = FuelValues.vanillaBurnTimes(this.registries.compositeAccess(), this.worldData.enabledFeatures());
                        CraftBlockData.reloadCache();
                        PaperCommands.INSTANCE.setValid();
                        LifecycleEventRunner.INSTANCE
                            .callReloadableRegistrarEvent(LifecycleEvents.COMMANDS, PaperCommands.INSTANCE, Plugin.class, Cause.RELOAD);
                        SimpleHelpMap helpMap = (SimpleHelpMap)this.server.getHelpMap();
                        helpMap.clear();
                        helpMap.initializeGeneralTopics();
                        helpMap.initializeCommands();
                        this.server.syncCommands();
                        new ServerResourcesReloadedEvent(cause).callEvent();
                    }
                },
                this
            );
        if (this.isSameThread()) {
            this.managedBlock(completableFuture::isDone);
        }

        return completableFuture;
    }

    public static WorldDataConfiguration configurePackRepository(
        PackRepository packRepository, WorldDataConfiguration initialDataConfig, boolean initMode, boolean safeMode
    ) {
        DataPackConfig dataPackConfig = initialDataConfig.dataPacks();
        FeatureFlagSet featureFlagSet = initMode ? FeatureFlagSet.of() : initialDataConfig.enabledFeatures();
        FeatureFlagSet featureFlagSet1 = initMode ? FeatureFlags.REGISTRY.allFlags() : initialDataConfig.enabledFeatures();
        packRepository.reload(true);
        if (safeMode) {
            return configureRepositoryWithSelection(packRepository, List.of("vanilla"), featureFlagSet, false);
        } else {
            Set<String> set = Sets.newLinkedHashSet();

            for (String string : dataPackConfig.getEnabled()) {
                if (packRepository.isAvailable(string)) {
                    set.add(string);
                } else {
                    LOGGER.warn("Missing data pack {}", string);
                }
            }

            for (Pack pack : packRepository.getAvailablePacks()) {
                String id = pack.getId();
                if (!dataPackConfig.getDisabled().contains(id)) {
                    FeatureFlagSet requestedFeatures = pack.getRequestedFeatures();
                    boolean flag = set.contains(id);
                    if (!flag && pack.getPackSource().shouldAddAutomatically()) {
                        if (requestedFeatures.isSubsetOf(featureFlagSet1)) {
                            LOGGER.info("Found new data pack {}, loading it automatically", id);
                            set.add(id);
                        } else {
                            LOGGER.info(
                                "Found new data pack {}, but can't load it due to missing features {}",
                                id,
                                FeatureFlags.printMissingFlags(featureFlagSet1, requestedFeatures)
                            );
                        }
                    }

                    if (flag && !requestedFeatures.isSubsetOf(featureFlagSet1)) {
                        LOGGER.warn(
                            "Pack {} requires features {} that are not enabled for this world, disabling pack.",
                            id,
                            FeatureFlags.printMissingFlags(featureFlagSet1, requestedFeatures)
                        );
                        set.remove(id);
                    }
                }
            }

            if (set.isEmpty()) {
                LOGGER.info("No datapacks selected, forcing vanilla");
                set.add("vanilla");
            }

            return configureRepositoryWithSelection(packRepository, set, featureFlagSet, true);
        }
    }

    private static WorldDataConfiguration configureRepositoryWithSelection(
        PackRepository packRepository, Collection<String> selectedPacks, FeatureFlagSet enabledFeatures, boolean safeMode
    ) {
        packRepository.setSelected(selectedPacks, true);
        enableForcedFeaturePacks(packRepository, enabledFeatures);
        DataPackConfig selectedPacks1 = getSelectedPacks(packRepository, safeMode);
        FeatureFlagSet featureFlagSet = packRepository.getRequestedFeatureFlags().join(enabledFeatures);
        return new WorldDataConfiguration(selectedPacks1, featureFlagSet);
    }

    private static void enableForcedFeaturePacks(PackRepository packRepository, FeatureFlagSet enabledFeatures) {
        FeatureFlagSet requestedFeatureFlags = packRepository.getRequestedFeatureFlags();
        FeatureFlagSet featureFlagSet = enabledFeatures.subtract(requestedFeatureFlags);
        if (!featureFlagSet.isEmpty()) {
            Set<String> set = new ObjectArraySet(packRepository.getSelectedIds());

            for (Pack pack : packRepository.getAvailablePacks()) {
                if (featureFlagSet.isEmpty()) {
                    break;
                }

                if (pack.getPackSource() == PackSource.FEATURE) {
                    String id = pack.getId();
                    FeatureFlagSet requestedFeatures = pack.getRequestedFeatures();
                    if (!requestedFeatures.isEmpty() && requestedFeatures.intersects(featureFlagSet) && requestedFeatures.isSubsetOf(enabledFeatures)) {
                        if (!set.add(id)) {
                            throw new IllegalStateException("Tried to force '" + id + "', but it was already enabled");
                        }

                        LOGGER.info("Found feature pack ('{}') for requested feature, forcing to enabled", id);
                        featureFlagSet = featureFlagSet.subtract(requestedFeatures);
                    }
                }
            }

            packRepository.setSelected(set, true);
        }
    }

    private static DataPackConfig getSelectedPacks(PackRepository packRepository, boolean safeMode) {
        Collection<String> selectedIds = packRepository.getSelectedIds();
        List<String> list = ImmutableList.copyOf(selectedIds);
        List<String> list1 = safeMode ? packRepository.getAvailableIds().stream().filter(packId -> !selectedIds.contains(packId)).toList() : List.of();
        return new DataPackConfig(list, list1);
    }

    public void kickUnlistedPlayers() {
        if (this.isEnforceWhitelist() && this.isUsingWhitelist()) {
            PlayerList playerList = this.getPlayerList();
            UserWhiteList whiteList = playerList.getWhiteList();

            for (ServerPlayer serverPlayer : Lists.newArrayList(playerList.getPlayers())) {
                if (!whiteList.isWhiteListed(serverPlayer.nameAndId()) && !this.getPlayerList().isOp(serverPlayer.nameAndId())) {
                    serverPlayer.connection.disconnect(Component.text(SpigotConfig.whitelistMessage), org.bukkit.event.player.PlayerKickEvent.Cause.WHITELIST);
                }
            }
        }
    }

    public PackRepository getPackRepository() {
        return this.packRepository;
    }

    public Commands getCommands() {
        return this.resources.managers.getCommands();
    }

    public CommandSourceStack createCommandSourceStack() {
        ServerLevel serverLevel = this.findRespawnDimension();
        return new CommandSourceStack(
            this,
            Vec3.atLowerCornerOf(this.getRespawnData().pos()),
            Vec2.ZERO,
            serverLevel,
            LevelBasedPermissionSet.OWNER,
            "Server",
            net.minecraft.network.chat.Component.literal("Server"),
            this,
            null
        );
    }

    public ServerLevel findRespawnDimension() {
        ResourceKey<Level> resourceKey = ((PrimaryLevelData)this.getWorldData().overworldData()).respawnDimension;
        ServerLevel level = this.getLevel(resourceKey);
        return level != null ? level : this.overworld();
    }

    @DoNotUse
    @Deprecated(forRemoval = true)
    public void setRespawnData(RespawnData respawnData) {
        ServerLevelData serverLevelData = this.worldData.overworldData();
        RespawnData respawnData1 = serverLevelData.getRespawnData();
        if (!respawnData1.equals(respawnData)) {
            serverLevelData.setSpawn(respawnData);
            this.getPlayerList().broadcastAll(new ClientboundSetDefaultSpawnPositionPacket(respawnData));
            this.updateEffectiveRespawnData();
        }
    }

    public RespawnData getRespawnData() {
        return this.effectiveRespawnData;
    }

    public boolean acceptsSuccess() {
        return true;
    }

    public boolean acceptsFailure() {
        return true;
    }

    public abstract boolean shouldInformAdmins();

    public RecipeManager getRecipeManager() {
        return this.resources.managers.getRecipeManager();
    }

    public ServerScoreboard getScoreboard() {
        return this.scoreboard;
    }

    public CommandStorage getCommandStorage() {
        if (this.commandStorage == null) {
            throw new NullPointerException("Called before server init");
        } else {
            return this.commandStorage;
        }
    }

    public Stopwatches getStopwatches() {
        if (this.stopwatches == null) {
            throw new NullPointerException("Called before server init");
        } else {
            return this.stopwatches;
        }
    }

    public CustomBossEvents getCustomBossEvents() {
        return this.customBossEvents;
    }

    public boolean isEnforceWhitelist() {
        return this.enforceWhitelist;
    }

    public void setEnforceWhitelist(boolean enforceWhitelist) {
        this.enforceWhitelist = enforceWhitelist;
    }

    public boolean isUsingWhitelist() {
        return this.usingWhitelist;
    }

    public void setUsingWhitelist(boolean usingWhitelist) {
        this.usingWhitelist = usingWhitelist;
    }

    public float getCurrentSmoothedTickTime() {
        return this.smoothedTickTimeMillis;
    }

    public ServerTickRateManager tickRateManager() {
        return this.tickRateManager;
    }

    public long getAverageTickTimeNanos() {
        return this.aggregatedTickTimesNanos / Math.min(100, Math.max(this.tickCount, 1));
    }

    public long[] getTickTimesNanos() {
        return this.tickTimesNanos;
    }

    public LevelBasedPermissionSet getProfilePermissions(NameAndId nameAndId) {
        if (this.getPlayerList().isOp(nameAndId)) {
            ServerOpListEntry serverOpListEntry = (ServerOpListEntry)this.getPlayerList().getOps().get(nameAndId);
            if (serverOpListEntry != null) {
                return serverOpListEntry.permissions();
            } else if (this.isSingleplayerOwner(nameAndId)) {
                return LevelBasedPermissionSet.OWNER;
            } else if (this.isSingleplayer()) {
                return this.getPlayerList().isAllowCommandsForAllPlayers() ? LevelBasedPermissionSet.OWNER : LevelBasedPermissionSet.ALL;
            } else {
                return this.operatorUserPermissions();
            }
        } else {
            return LevelBasedPermissionSet.ALL;
        }
    }

    public abstract boolean isSingleplayerOwner(NameAndId var1);

    public void dumpServerProperties(Path path) throws IOException {
    }

    private void saveDebugReport(Path path) {
        Path path1 = path.resolve("levels");

        try {
            for (Entry<ResourceKey<Level>, ServerLevel> entry : this.levels.entrySet()) {
                Identifier identifier = entry.getKey().identifier();
                Path path2 = path1.resolve(identifier.getNamespace()).resolve(identifier.getPath());
                Files.createDirectories(path2);
                entry.getValue().saveDebugReport(path2);
            }

            this.dumpGameRules(path.resolve("gamerules.txt"));
            this.dumpClasspath(path.resolve("classpath.txt"));
            this.dumpMiscStats(path.resolve("stats.txt"));
            this.dumpThreads(path.resolve("threads.txt"));
            this.dumpServerProperties(path.resolve("server.properties.txt"));
            this.dumpNativeModules(path.resolve("modules.txt"));
        } catch (IOException var7) {
            LOGGER.warn("Failed to save debug report", var7);
        }
    }

    private void dumpMiscStats(Path path) throws IOException {
        try (Writer bufferedWriter = Files.newBufferedWriter(path)) {
            bufferedWriter.write(String.format(Locale.ROOT, "pending_tasks: %d\n", this.getPendingTasksCount()));
            bufferedWriter.write(String.format(Locale.ROOT, "average_tick_time: %f\n", this.getCurrentSmoothedTickTime()));
            bufferedWriter.write(String.format(Locale.ROOT, "tick_times: %s\n", Arrays.toString(this.tickTimesNanos)));
            bufferedWriter.write(String.format(Locale.ROOT, "queue: %s\n", Util.backgroundExecutor()));
        }
    }

    private void dumpGameRules(Path path) throws IOException {
        try (Writer bufferedWriter = Files.newBufferedWriter(path)) {
            final List<String> list = Lists.newArrayList();
            final GameRules gameRules = this.worldData.getGameRules();
            gameRules.visitGameRuleTypes(new GameRuleTypeVisitor() {
                public <T> void visit(GameRule<T> rule) {
                    list.add(String.format(Locale.ROOT, "%s=%s\n", rule.getIdentifier(), gameRules.getAsString(rule)));
                }
            });

            for (String string : list) {
                bufferedWriter.write(string);
            }
        }
    }

    private void dumpClasspath(Path path) throws IOException {
        try (Writer bufferedWriter = Files.newBufferedWriter(path)) {
            String property = System.getProperty("java.class.path");
            String string = File.pathSeparator;

            for (String string1 : Splitter.on(string).split(property)) {
                bufferedWriter.write(string1);
                bufferedWriter.write("\n");
            }
        }
    }

    private void dumpThreads(Path path) throws IOException {
        ThreadMXBean threadMxBean = ManagementFactory.getThreadMXBean();
        ThreadInfo[] threadInfos = threadMxBean.dumpAllThreads(true, true);
        Arrays.sort(threadInfos, Comparator.comparing(ThreadInfo::getThreadName));

        try (Writer bufferedWriter = Files.newBufferedWriter(path)) {
            for (ThreadInfo threadInfo : threadInfos) {
                bufferedWriter.write(threadInfo.toString());
                bufferedWriter.write(10);
            }
        }
    }

    private void dumpNativeModules(Path path) throws IOException {
        try (Writer bufferedWriter = Files.newBufferedWriter(path)) {
            List<NativeModuleInfo> list;
            try {
                list = Lists.newArrayList(NativeModuleLister.listModules());
            } catch (Throwable var7) {
                LOGGER.warn("Failed to list native modules", var7);
                return;
            }

            list.sort(Comparator.comparing(nativeModuleInfo1 -> nativeModuleInfo1.name));

            for (NativeModuleInfo nativeModuleInfo : list) {
                bufferedWriter.write(nativeModuleInfo.toString());
                bufferedWriter.write(10);
            }
        }
    }

    public boolean isSameThread() {
        return TickThread.isTickThread();
    }

    public boolean isDebugging() {
        return !UlyxConfig.isPerformanceDisableServerDebug() && LOGGER.isDebugEnabled();
    }

    public static MinecraftServer getServer() {
        return SERVER;
    }

    private ProfilerFiller createProfiler() {
        if (this.willStartRecordingMetrics) {
            this.metricsRecorder = ActiveMetricsRecorder.createStarted(
                new ServerMetricsSamplersProvider(Util.timeSource, this.isDedicatedServer()),
                Util.timeSource,
                Util.ioPool(),
                new MetricsPersister("server"),
                this.onMetricsRecordingStopped,
                path -> {
                    this.executeBlocking(() -> this.saveDebugReport(path.resolve("server")));
                    this.onMetricsRecordingFinished.accept(path);
                }
            );
            this.willStartRecordingMetrics = false;
        }

        this.metricsRecorder.startTick();
        return SingleTickProfiler.decorateFiller(this.metricsRecorder.getProfiler(), SingleTickProfiler.createTickProfiler("Server"));
    }

    public void endMetricsRecordingTick() {
        this.metricsRecorder.endTick();
    }

    public boolean isRecordingMetrics() {
        return this.metricsRecorder.isRecording();
    }

    public void startRecordingMetrics(Consumer<ProfileResults> output, Consumer<Path> onMetricsRecordingFinished) {
        this.onMetricsRecordingStopped = profileResults -> {
            this.stopRecordingMetrics();
            output.accept(profileResults);
        };
        this.onMetricsRecordingFinished = onMetricsRecordingFinished;
        this.willStartRecordingMetrics = true;
    }

    public void stopRecordingMetrics() {
        this.metricsRecorder = InactiveMetricsRecorder.INSTANCE;
    }

    public void finishRecordingMetrics() {
        this.metricsRecorder.end();
    }

    public void cancelRecordingMetrics() {
        this.metricsRecorder.cancel();
    }

    public Path getWorldPath(LevelResource levelResource) {
        return this.storageSource.getLevelPath(levelResource);
    }

    public boolean forceSynchronousWrites() {
        return true;
    }

    public StructureTemplateManager getStructureManager() {
        return this.structureTemplateManager;
    }

    public WorldData getWorldData() {
        return this.worldData;
    }

    public Frozen registryAccess() {
        return this.registries.compositeAccess();
    }

    public LayeredRegistryAccess<RegistryLayer> registries() {
        return this.registries;
    }

    public Holder reloadableRegistries() {
        return this.resources.managers.fullRegistries();
    }

    public TextFilter createTextFilterForPlayer(ServerPlayer player) {
        return TextFilter.DUMMY;
    }

    public ServerPlayerGameMode createGameModeForPlayer(ServerPlayer player) {
        return (ServerPlayerGameMode)(this.isDemo() ? new DemoMode(player) : new ServerPlayerGameMode(player));
    }

    public @Nullable GameType getForcedGameType() {
        return null;
    }

    public ResourceManager getResourceManager() {
        return this.resources.resourceManager;
    }

    public boolean isCurrentlySaving() {
        return this.isSaving;
    }

    public boolean isTimeProfilerRunning() {
        return this.debugCommandProfilerDelayStart || this.debugCommandProfiler != null;
    }

    public void startTimeProfiler() {
        this.debugCommandProfilerDelayStart = true;
    }

    public ProfileResults stopTimeProfiler() {
        if (this.debugCommandProfiler == null) {
            return EmptyProfileResults.EMPTY;
        } else {
            ProfileResults profileResults = this.debugCommandProfiler.stop(Util.getNanos(), this.tickCount);
            this.debugCommandProfiler = null;
            return profileResults;
        }
    }

    public int getMaxChainedNeighborUpdates() {
        return 1000000;
    }

    public void logChatMessage(net.minecraft.network.chat.Component content, Bound boundChatType, @Nullable String header) {
        Component string = PaperAdventure.asAdventure(boundChatType.decorate(content));
        if (header != null) {
            COMPONENT_LOGGER.info("[{}] {}", header, string);
        } else {
            COMPONENT_LOGGER.info("{}", string);
        }
    }

    public ChatDecorator getChatDecorator() {
        return this.improvedChatDecorator;
    }

    public boolean logIPs() {
        return true;
    }

    public void handleCustomClickAction(Identifier id, Optional<Tag> payload) {
        LOGGER.debug("Received custom click action {} with payload {}", id, payload.orElse(null));
    }

    @DoNotUse
    @Deprecated(forRemoval = true)
    public LevelLoadListener getLevelLoadListener() {
        throw new UnsupportedOperationException();
    }

    public boolean setAutoSave(boolean autoSave) {
        boolean flag = false;

        for (ServerLevel serverLevel : this.getAllLevels()) {
            if (serverLevel != null && serverLevel.noSave == autoSave) {
                serverLevel.noSave = !autoSave;
                flag = true;
            }
        }

        return flag;
    }

    public boolean isAutoSave() {
        for (ServerLevel serverLevel : this.getAllLevels()) {
            if (serverLevel != null && !serverLevel.noSave) {
                return true;
            }
        }

        return false;
    }

    public <T> void onGameRuleChanged(ServerLevel serverLevel, GameRule<T> rule, T value) {
        this.notificationManager().onGameRuleChanged(serverLevel, rule, value);
        if (rule == GameRules.REDUCED_DEBUG_INFO) {
            byte b = (byte)((Boolean)value ? 22 : 23);

            for (ServerPlayer serverPlayer : serverLevel.players()) {
                serverPlayer.connection.send(new ClientboundEntityEventPacket(serverPlayer, b));
            }
        } else if (rule == GameRules.LIMITED_CRAFTING || rule == GameRules.IMMEDIATE_RESPAWN) {
            Type type = rule == GameRules.LIMITED_CRAFTING ? ClientboundGameEventPacket.LIMITED_CRAFTING : ClientboundGameEventPacket.IMMEDIATE_RESPAWN;
            ClientboundGameEventPacket clientboundGameEventPacket = new ClientboundGameEventPacket(type, (Boolean)value ? 1.0F : 0.0F);
            serverLevel.players().forEach(serverPlayer1 -> serverPlayer1.connection.send(clientboundGameEventPacket));
        } else if (rule == GameRules.LOCATOR_BAR) {
            ServerWaypointManager waypointManager = serverLevel.getWaypointManager();
            if ((Boolean)value) {
                serverLevel.players().forEach(waypointManager::updatePlayer);
            } else {
                waypointManager.breakAllConnections();
            }
        } else if (rule == GameRules.SPAWN_MONSTERS) {
            serverLevel.setSpawnSettings(serverLevel.isSpawningMonsters());
        }
    }

    public boolean acceptsTransfers() {
        return false;
    }

    private void storeChunkIoError(CrashReport crashReport, ChunkPos chunkPos, RegionStorageInfo regionStorageInfo) {
        Util.ioPool().execute(() -> {
            try {
                Path file = this.getFile("debug");
                FileUtil.createDirectoriesSafe(file);
                String string = FileUtil.sanitizeName(regionStorageInfo.level());
                Path path = file.resolve("chunk-" + string + "-" + Util.getFilenameFormattedDateTime() + "-server.txt");
                FileStore fileStore = Files.getFileStore(file);
                long usableSpace = fileStore.getUsableSpace();
                if (usableSpace < 8192L) {
                    LOGGER.warn("Not storing chunk IO report due to low space on drive {}", fileStore.name());
                    return;
                }

                CrashReportCategory crashReportCategory = crashReport.addCategory("Chunk Info");
                crashReportCategory.setDetail("Level", regionStorageInfo::level);
                crashReportCategory.setDetail("Dimension", () -> regionStorageInfo.dimension().identifier().toString());
                crashReportCategory.setDetail("Storage", regionStorageInfo::type);
                crashReportCategory.setDetail("Position", chunkPos::toString);
                crashReport.saveToFile(path, ReportType.CHUNK_IO_ERROR);
                LOGGER.info("Saved details to {}", crashReport.getSaveFile());
            } catch (Exception var111) {
                LOGGER.warn("Failed to store chunk IO exception", var111);
            }
        });
    }

    public void reportChunkLoadFailure(Throwable throwable, RegionStorageInfo regionStorageInfo, ChunkPos chunkPos) {
        LOGGER.error("Failed to load chunk {},{}", new Object[]{chunkPos.x, chunkPos.z, throwable});
        this.suppressedExceptions.addEntry("chunk/load", throwable);
        this.storeChunkIoError(CrashReport.forThrowable(throwable, "Chunk load failure"), chunkPos, regionStorageInfo);
    }

    public void reportChunkSaveFailure(Throwable throwable, RegionStorageInfo regionStorageInfo, ChunkPos chunkPos) {
        LOGGER.error("Failed to save chunk {},{}", new Object[]{chunkPos.x, chunkPos.z, throwable});
        this.suppressedExceptions.addEntry("chunk/save", throwable);
        this.storeChunkIoError(CrashReport.forThrowable(throwable, "Chunk save failure"), chunkPos, regionStorageInfo);
    }

    public void reportPacketHandlingException(Throwable throwable, PacketType<?> packetType) {
        this.suppressedExceptions.addEntry("packet/" + packetType, throwable);
    }

    public PotionBrewing potionBrewing() {
        return this.potionBrewing;
    }

    public FuelValues fuelValues() {
        return this.fuelValues;
    }

    public ServerLinks serverLinks() {
        return ServerLinks.EMPTY;
    }

    protected int pauseWhenEmptySeconds() {
        return 0;
    }

    public PacketProcessor packetProcessor() {
        return this.packetProcessor;
    }

    public ServerDebugSubscribers debugSubscribers() {
        return this.debugSubscribers;
    }

    public boolean isTickPaused() {
        return this.emptyTicks > 0 && this.emptyTicks >= this.pauseWhenEmptySeconds() * 20;
    }

    public void addPluginAllowingSleep(String pluginName, boolean value) {
        if (!value) {
            this.pluginsBlockingSleep.add(pluginName);
        } else {
            this.pluginsBlockingSleep.remove(pluginName);
        }
    }

    private void removeDisabledPluginsBlockingSleep() {
        if (!this.pluginsBlockingSleep.isEmpty()) {
            this.pluginsBlockingSleep.removeIf(plugin -> !PaperPluginManagerImpl.getInstance().isPluginEnabled(plugin));
        }
    }

    public record ReloadableResources(CloseableResourceManager resourceManager, ReloadableServerResources managers) implements AutoCloseable {
        @Override
        public void close() {
            this.resourceManager.close();
        }
    }

    public record ServerResourcePackInfo(UUID id, String url, String hash, boolean isRequired, net.minecraft.network.chat.@Nullable Component prompt) {
    }

    public static class TickTimes {
        private final long[] times;

        public TickTimes(int length) {
            this.times = new long[length];
        }

        void add(int index, long time) {
            this.times[index % this.times.length] = time;
        }

        public long[] getTimes() {
            return (long[])this.times.clone();
        }

        public double getAverage() {
            long total = 0L;

            for (long value : this.times) {
                total += value;
            }

            return (double)total / this.times.length * 1.0E-6;
        }
    }

    static class TimeProfiler {
        final long startNanos;
        final int startTick;

        TimeProfiler(long startNanos, int startTick) {
            this.startNanos = startNanos;
            this.startTick = startTick;
        }

        ProfileResults stop(final long endTimeNano, final int endTimeTicks) {
            return new ProfileResults() {
                public List<ResultField> getTimes(String sectionPath) {
                    return Collections.emptyList();
                }

                public boolean saveResults(Path path) {
                    return false;
                }

                public long getStartTimeNano() {
                    return TimeProfiler.this.startNanos;
                }

                public int getStartTimeTicks() {
                    return TimeProfiler.this.startTick;
                }

                public long getEndTimeNano() {
                    return endTimeNano;
                }

                public int getEndTimeTicks() {
                    return endTimeTicks;
                }

                public String getProfilerResults() {
                    return "";
                }
            };
        }
    }
}
