package ca.spottedleaf.moonrise.patches.chunk_system.player;

import ca.spottedleaf.concurrentutil.util.ConcurrentUtil;
import ca.spottedleaf.concurrentutil.util.Priority;
import ca.spottedleaf.moonrise.common.PlatformHooks;
import ca.spottedleaf.moonrise.common.misc.AllocatingRateLimiter;
import ca.spottedleaf.moonrise.common.misc.SingleUserAreaMap;
import ca.spottedleaf.moonrise.common.util.CoordinateUtils;
import ca.spottedleaf.moonrise.common.util.MoonriseConstants;
import ca.spottedleaf.moonrise.common.util.TickThread;
import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ChunkHolderManager;
import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ChunkTaskScheduler;
import ca.spottedleaf.moonrise.patches.chunk_system.scheduling.ChunkHolderManager.TicketOperation;
import ca.spottedleaf.moonrise.patches.chunk_system.ticket.ChunkSystemTicketType;
import ca.spottedleaf.moonrise.patches.chunk_system.util.ParallelSearchRadiusIteration;
import com.google.gson.JsonObject;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.packet.PlayerChunkUnloadEvent;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongComparator;
import it.unimi.dsi.fastutil.longs.LongHeapPriorityQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.lang.invoke.VarHandle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheCenterPacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheRadiusPacket;
import net.minecraft.network.protocol.game.ClientboundSetSimulationDistancePacket;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.BelowZeroRetrogen;
import org.bukkit.craftbukkit.CraftChunk;
import org.ulyxspigot.ulyxspigot.UlyxAsyncChunkSend;

public final class RegionizedPlayerChunkLoader {
    public static final TicketType PLAYER_TICKET = ChunkSystemTicketType.create("chunk_system:player_ticket", Long::compareTo, 0L, 14);
    public static final TicketType PLAYER_TICKET_DELAYED = ChunkSystemTicketType.create("chunk_system:player_ticket_delayed", Long::compareTo, 1L, 14);
    public static final int GENERATED_TICKET_LEVEL = 33;
    public static final int LOADED_TICKET_LEVEL = ChunkTaskScheduler.getTicketLevel(ChunkStatus.EMPTY);
    public static final int TICK_TICKET_LEVEL = 31;
    private final ServerLevel world;

    public static void setUnloadDelay(long ticks) {
        ((ChunkSystemTicketType)PLAYER_TICKET_DELAYED).moonrise$setTimeout(Math.max(1L, ticks));
    }

    public static int getAPITickViewDistance(ServerPlayer player) {
        ServerLevel level = player.level();
        RegionizedPlayerChunkLoader.PlayerChunkLoaderData data = player.moonrise$getChunkLoader();
        return data == null ? level.moonrise$getPlayerChunkLoader().getAPITickDistance() : data.lastTickDistance;
    }

    public static int getAPIViewDistance(ServerPlayer player) {
        ServerLevel level = player.level();
        RegionizedPlayerChunkLoader.PlayerChunkLoaderData data = player.moonrise$getChunkLoader();
        return data == null ? level.moonrise$getPlayerChunkLoader().getAPIViewDistance() : data.lastLoadDistance - 1;
    }

    public static int getAPISendViewDistance(ServerPlayer player) {
        ServerLevel level = player.level();
        RegionizedPlayerChunkLoader.PlayerChunkLoaderData data = player.moonrise$getChunkLoader();
        return data == null ? level.moonrise$getPlayerChunkLoader().getAPISendViewDistance() : data.lastSendDistance;
    }

    public RegionizedPlayerChunkLoader(ServerLevel world) {
        this.world = world;
    }

    public void addPlayer(ServerPlayer player) {
        TickThread.ensureTickThread(player, "Cannot add player to player chunk loader async");
        if (player.moonrise$isRealPlayer()) {
            UlyxAsyncChunkSend.warnIfConfigured();
            if (player.moonrise$getChunkLoader() != null) {
                throw new IllegalStateException("Player is already added to player chunk loader");
            } else {
                RegionizedPlayerChunkLoader.PlayerChunkLoaderData loader = new RegionizedPlayerChunkLoader.PlayerChunkLoaderData(this.world, player);
                player.moonrise$setChunkLoader(loader);
                loader.add();
            }
        }
    }

    public void updatePlayer(ServerPlayer player) {
        RegionizedPlayerChunkLoader.PlayerChunkLoaderData loader = player.moonrise$getChunkLoader();
        if (loader != null && !loader.removed && loader.world == this.world) {
            loader.update();
            if (!loader.removed && player.moonrise$getChunkLoader() == loader) {
                loader.world.moonrise$getNearbyPlayers().tickPlayer(player);
            }
        }
    }

    public void removePlayer(ServerPlayer player) {
        TickThread.ensureTickThread(player, "Cannot remove player from player chunk loader async");
        if (player.moonrise$isRealPlayer()) {
            RegionizedPlayerChunkLoader.PlayerChunkLoaderData loader = player.moonrise$getChunkLoader();
            if (loader != null && !loader.removed && loader.world == this.world) {
                loader.remove();
                if (player.moonrise$getChunkLoader() == loader) {
                    player.moonrise$setChunkLoader(null);
                }
            }
        }
    }

    public void setSendDistance(int distance) {
        this.world.moonrise$getViewDistanceHolder().setSendViewDistance(distance);
    }

    public void setLoadDistance(int distance) {
        this.world.moonrise$getViewDistanceHolder().setLoadViewDistance(distance);
    }

    public void setTickDistance(int distance) {
        this.world.moonrise$getViewDistanceHolder().setTickViewDistance(distance);
    }

    public int getAPITickDistance() {
        RegionizedPlayerChunkLoader.ViewDistances distances = this.world.moonrise$getViewDistanceHolder().getViewDistances();
        return RegionizedPlayerChunkLoader.PlayerChunkLoaderData.getTickDistance(-1, distances.tickViewDistance, -1, distances.loadViewDistance);
    }

    public int getAPIViewDistance() {
        RegionizedPlayerChunkLoader.ViewDistances distances = this.world.moonrise$getViewDistanceHolder().getViewDistances();
        int tickViewDistance = RegionizedPlayerChunkLoader.PlayerChunkLoaderData.getTickDistance(-1, distances.tickViewDistance, -1, distances.loadViewDistance);
        int loadDistance = RegionizedPlayerChunkLoader.PlayerChunkLoaderData.getLoadViewDistance(tickViewDistance, -1, distances.loadViewDistance);
        return loadDistance - 1;
    }

    public int getAPISendViewDistance() {
        RegionizedPlayerChunkLoader.ViewDistances distances = this.world.moonrise$getViewDistanceHolder().getViewDistances();
        int tickViewDistance = RegionizedPlayerChunkLoader.PlayerChunkLoaderData.getTickDistance(-1, distances.tickViewDistance, -1, distances.loadViewDistance);
        int loadDistance = RegionizedPlayerChunkLoader.PlayerChunkLoaderData.getLoadViewDistance(tickViewDistance, -1, distances.loadViewDistance);
        return RegionizedPlayerChunkLoader.PlayerChunkLoaderData.getSendViewDistance(loadDistance, -1, -1, distances.sendViewDistance);
    }

    public boolean isChunkSent(ServerPlayer player, int chunkX, int chunkZ, boolean borderOnly) {
        return borderOnly ? this.isChunkSentBorderOnly(player, chunkX, chunkZ) : this.isChunkSent(player, chunkX, chunkZ);
    }

    public boolean isChunkSent(ServerPlayer player, int chunkX, int chunkZ) {
        RegionizedPlayerChunkLoader.PlayerChunkLoaderData loader = player.moonrise$getChunkLoader();
        return loader != null && loader.world == this.world && !loader.removed && loader.sentChunks.contains(CoordinateUtils.getChunkKey(chunkX, chunkZ));
    }

    public boolean isChunkSentBorderOnly(ServerPlayer player, int chunkX, int chunkZ) {
        RegionizedPlayerChunkLoader.PlayerChunkLoaderData loader = player.moonrise$getChunkLoader();
        if (loader == null || loader.world != this.world || loader.removed || !loader.sentChunks.contains(CoordinateUtils.getChunkKey(chunkX, chunkZ))) {
            return false;
        } else {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (!loader.sentChunks.contains(CoordinateUtils.getChunkKey(dx + chunkX, dz + chunkZ))) {
                        return true;
                    }
                }
            }

            return false;
        }
    }

    public void tick() {
        TickThread.ensureTickThread("Cannot tick player chunk loader async");
        long currTime = System.nanoTime();

        for (ServerPlayer player : new ArrayList<>(this.world.players())) {
            RegionizedPlayerChunkLoader.PlayerChunkLoaderData loader = player.moonrise$getChunkLoader();
            if (loader != null && !loader.removed && loader.world == this.world) {
                loader.update();
                // Unload event handlers can disconnect or transfer the player during update().
                if (!loader.removed && !loader.updatingView && !loader.viewUpdatePending && player.moonrise$getChunkLoader() == loader) {
                    loader.updateQueues(currTime);
                }
            }
        }
    }

    public static final class PlayerChunkLoaderData {
        private static final AtomicLong ID_GENERATOR = new AtomicLong();
        private final long id = ID_GENERATOR.incrementAndGet();
        private final Long idBoxed = this.id;
        private static final long MAX_RATE = 10000L;
        private final ServerPlayer player;
        private final ServerLevel world;
        private int lastChunkX = Integer.MIN_VALUE;
        private int lastChunkZ = Integer.MIN_VALUE;
        private int lastSendDistance = Integer.MIN_VALUE;
        private int lastLoadDistance = Integer.MIN_VALUE;
        private int lastTickDistance = Integer.MIN_VALUE;
        private int lastSentChunkCenterX = Integer.MIN_VALUE;
        private int lastSentChunkCenterZ = Integer.MIN_VALUE;
        private int lastSentChunkRadius = Integer.MIN_VALUE;
        private int lastSentSimulationDistance = Integer.MIN_VALUE;
        private boolean canGenerateChunks = true;
        private final ArrayDeque<TicketOperation<?, ?>> delayedTicketOps = new ArrayDeque<>();
        private final LongOpenHashSet sentChunks = new LongOpenHashSet();
        private static final byte CHUNK_TICKET_STAGE_NONE = 0;
        private static final byte CHUNK_TICKET_STAGE_LOADING = 1;
        private static final byte CHUNK_TICKET_STAGE_LOADED = 2;
        private static final byte CHUNK_TICKET_STAGE_GENERATING = 3;
        private static final byte CHUNK_TICKET_STAGE_GENERATED = 4;
        private static final byte CHUNK_TICKET_STAGE_TICK = 5;
        private static final int[] TICKET_STAGE_TO_LEVEL = new int[]{
            ChunkHolderManager.MAX_TICKET_LEVEL + 1,
            RegionizedPlayerChunkLoader.LOADED_TICKET_LEVEL,
            RegionizedPlayerChunkLoader.LOADED_TICKET_LEVEL,
            33,
            33,
            31
        };
        private final Long2ByteOpenHashMap chunkTicketStage = new Long2ByteOpenHashMap();
        private static final long ALLOCATION_GRANULARITY = TimeUnit.SECONDS.toNanos(1L);
        private final AllocatingRateLimiter chunkSendLimiter;
        private final AllocatingRateLimiter chunkLoadTicketLimiter;
        private final AllocatingRateLimiter chunkGenerateTicketLimiter;
        private final LongComparator CLOSEST_MANHATTAN_DIST;
        private final LongHeapPriorityQueue sendQueue;
        private final LongHeapPriorityQueue tickingQueue;
        private final LongHeapPriorityQueue generatingQueue;
        private final LongHeapPriorityQueue genQueue;
        private final LongHeapPriorityQueue loadingQueue;
        private final LongHeapPriorityQueue loadQueue;
        private volatile boolean removed;
        private boolean updatingView;
        private boolean viewUpdatePending;
        private final SingleUserAreaMap<RegionizedPlayerChunkLoader.PlayerChunkLoaderData> broadcastMap;
        private final SingleUserAreaMap<RegionizedPlayerChunkLoader.PlayerChunkLoaderData> loadTicketCleanup;
        private final SingleUserAreaMap<RegionizedPlayerChunkLoader.PlayerChunkLoaderData> tickMap;

        public PlayerChunkLoaderData(ServerLevel world, ServerPlayer player) {
            this.chunkTicketStage.defaultReturnValue((byte)0);
            this.chunkSendLimiter = new AllocatingRateLimiter(ALLOCATION_GRANULARITY);
            this.chunkLoadTicketLimiter = new AllocatingRateLimiter(ALLOCATION_GRANULARITY);
            this.chunkGenerateTicketLimiter = new AllocatingRateLimiter(ALLOCATION_GRANULARITY);
            this.CLOSEST_MANHATTAN_DIST = (c1, c2) -> {
                int c1x = CoordinateUtils.getChunkX(c1);
                int c1z = CoordinateUtils.getChunkZ(c1);
                int c2x = CoordinateUtils.getChunkX(c2);
                int c2z = CoordinateUtils.getChunkZ(c2);
                int centerX = this.lastChunkX;
                int centerZ = this.lastChunkZ;
                return Integer.compare(Math.abs(c1x - centerX) + Math.abs(c1z - centerZ), Math.abs(c2x - centerX) + Math.abs(c2z - centerZ));
            };
            this.sendQueue = new LongHeapPriorityQueue(this.CLOSEST_MANHATTAN_DIST);
            this.tickingQueue = new LongHeapPriorityQueue(this.CLOSEST_MANHATTAN_DIST);
            this.generatingQueue = new LongHeapPriorityQueue(this.CLOSEST_MANHATTAN_DIST);
            this.genQueue = new LongHeapPriorityQueue(this.CLOSEST_MANHATTAN_DIST);
            this.loadingQueue = new LongHeapPriorityQueue(this.CLOSEST_MANHATTAN_DIST);
            this.loadQueue = new LongHeapPriorityQueue(this.CLOSEST_MANHATTAN_DIST);
            this.broadcastMap = new SingleUserAreaMap<RegionizedPlayerChunkLoader.PlayerChunkLoaderData>(this) {
                protected void addCallback(RegionizedPlayerChunkLoader.PlayerChunkLoaderData parameter, int chunkX, int chunkZ) {
                }

                protected void removeCallback(RegionizedPlayerChunkLoader.PlayerChunkLoaderData parameter, int chunkX, int chunkZ) {
                    parameter.sendUnloadChunk(chunkX, chunkZ);
                }
            };
            this.loadTicketCleanup = new SingleUserAreaMap<RegionizedPlayerChunkLoader.PlayerChunkLoaderData>(this) {
                protected void addCallback(RegionizedPlayerChunkLoader.PlayerChunkLoaderData parameter, int chunkX, int chunkZ) {
                }

                protected void removeCallback(RegionizedPlayerChunkLoader.PlayerChunkLoaderData parameter, int chunkX, int chunkZ) {
                    long chunk = CoordinateUtils.getChunkKey(chunkX, chunkZ);
                    byte ticketStage = parameter.chunkTicketStage.remove(chunk);
                    int level = RegionizedPlayerChunkLoader.PlayerChunkLoaderData.TICKET_STAGE_TO_LEVEL[ticketStage];
                    if (level <= ChunkHolderManager.MAX_TICKET_LEVEL) {
                        parameter.pushDelayedTicketOp(
                            TicketOperation.addAndRemove(
                                chunk,
                                RegionizedPlayerChunkLoader.PLAYER_TICKET_DELAYED,
                                level,
                                parameter.idBoxed,
                                RegionizedPlayerChunkLoader.PLAYER_TICKET,
                                level,
                                parameter.idBoxed
                            )
                        );
                    }
                }
            };
            this.tickMap = new SingleUserAreaMap<RegionizedPlayerChunkLoader.PlayerChunkLoaderData>(this) {
                protected void addCallback(RegionizedPlayerChunkLoader.PlayerChunkLoaderData parameter, int chunkX, int chunkZ) {
                }

                protected void removeCallback(RegionizedPlayerChunkLoader.PlayerChunkLoaderData parameter, int chunkX, int chunkZ) {
                    long chunk = CoordinateUtils.getChunkKey(chunkX, chunkZ);
                    if (parameter.chunkTicketStage.replace(chunk, (byte)5, (byte)4)) {
                        parameter.pushDelayedTicketOp(
                            TicketOperation.addAndRemove(
                                chunk,
                                RegionizedPlayerChunkLoader.PLAYER_TICKET_DELAYED,
                                31,
                                parameter.idBoxed,
                                RegionizedPlayerChunkLoader.PLAYER_TICKET,
                                31,
                                parameter.idBoxed
                            )
                        );
                        parameter.pushDelayedTicketOp(TicketOperation.addOp(chunk, RegionizedPlayerChunkLoader.PLAYER_TICKET, 33, parameter.idBoxed));
                    }
                }
            };
            this.world = world;
            this.player = player;
        }

        private void flushDelayedTicketOps() {
            if (!this.delayedTicketOps.isEmpty()) {
                this.world.moonrise$getChunkTaskScheduler().chunkHolderManager.performTicketUpdates(this.delayedTicketOps);
                this.delayedTicketOps.clear();
            }
        }

        private void pushDelayedTicketOp(TicketOperation<?, ?> op) {
            this.delayedTicketOps.addLast(op);
        }

        private void sendChunk(int chunkX, int chunkZ, LevelChunk chunk) {
            if (!this.sentChunks.add(CoordinateUtils.getChunkKey(chunkX, chunkZ))) {
                throw new IllegalStateException();
            } else {
                this.world
                    .moonrise$getChunkTaskScheduler()
                    .chunkHolderManager
                    .getChunkHolder(chunkX, chunkZ)
                    .vanillaChunkHolder
                    .moonrise$addReceivedChunk(this.player);
                PlatformHooks.get().onChunkWatch(this.world, chunk, this.player);
                if (this.removed || !this.sentChunks.contains(CoordinateUtils.getChunkKey(chunkX, chunkZ))) {
                    return;
                }
                // Copy live sections, heightmaps, light and block entities on the owning thread.
                // Queue the packet before event handlers can send deltas, unload or transfer.
                this.player.connection.send(new ClientboundLevelChunkWithLightPacket(chunk, this.world.getLightEngine(), null, null, true));

                if (PlayerChunkLoadEvent.getHandlerList().getRegisteredListeners().length > 0) {
                    new PlayerChunkLoadEvent(new CraftChunk(chunk), this.player.getBukkitEntity()).callEvent();
                }
            }
        }

        private void sendUnloadChunk(int chunkX, int chunkZ) {
            if (this.sentChunks.remove(CoordinateUtils.getChunkKey(chunkX, chunkZ))) {
                this.sendUnloadChunkRaw(chunkX, chunkZ);
            }
        }

        private void sendUnloadChunkRaw(int chunkX, int chunkZ) {
            PlatformHooks.get().onChunkUnWatch(this.world, new ChunkPos(chunkX, chunkZ), this.player);
            this.world
                .moonrise$getChunkTaskScheduler()
                .chunkHolderManager
                .getChunkHolder(chunkX, chunkZ)
                .vanillaChunkHolder
                .moonrise$removeReceivedChunk(this.player);
            this.player.connection.send(new ClientboundForgetLevelChunkPacket(new ChunkPos(chunkX, chunkZ)));

            if (PlayerChunkUnloadEvent.getHandlerList().getRegisteredListeners().length > 0) {
                new PlayerChunkUnloadEvent(
                        this.player.getBukkitEntity().getWorld().getChunkAt((new ChunkPos(chunkX, chunkZ)).longKey), this.player.getBukkitEntity()
                    )
                    .callEvent();
            }
        }

        private static boolean wantChunkLoaded(int centerX, int centerZ, int chunkX, int chunkZ, int sendRadius) {
            return ChunkTrackingView.isWithinDistance(centerX, centerZ, sendRadius, chunkX, chunkZ, true);
        }

        private static int getClientViewDistance(ServerPlayer player) {
            Integer vd = player.requestedViewDistance();
            return vd == null ? -1 : Math.max(0, vd);
        }

        private static int getTickDistance(int playerTickViewDistance, int worldTickViewDistance, int playerLoadViewDistance, int worldLoadViewDistance) {
            return Math.min(
                playerTickViewDistance < 0 ? worldTickViewDistance : playerTickViewDistance,
                playerLoadViewDistance < 0 ? worldLoadViewDistance - 1 : playerLoadViewDistance - 1
            );
        }

        private static int getLoadViewDistance(int tickViewDistance, int playerLoadViewDistance, int worldLoadViewDistance) {
            return Math.max(tickViewDistance + 1, playerLoadViewDistance < 0 ? worldLoadViewDistance : playerLoadViewDistance);
        }

        private static int getSendViewDistance(int loadViewDistance, int clientViewDistance, int playerSendViewDistance, int worldSendViewDistance) {
            return Math.min(
                loadViewDistance - 1,
                playerSendViewDistance < 0
                    ? (
                        PlatformHooks.get().configAutoConfigSendDistance() && clientViewDistance >= 0
                            ? clientViewDistance + 1
                            : (worldSendViewDistance < 0 ? loadViewDistance - 1 : worldSendViewDistance)
                    )
                    : playerSendViewDistance
            );
        }

        private Packet<?> updateClientChunkRadius(int radius) {
            this.lastSentChunkRadius = radius;
            return new ClientboundSetChunkCacheRadiusPacket(radius);
        }

        private Packet<?> updateClientSimulationDistance(int distance) {
            this.lastSentSimulationDistance = distance;
            return new ClientboundSetSimulationDistancePacket(distance);
        }

        private Packet<?> updateClientChunkCenter(int chunkX, int chunkZ) {
            this.lastSentChunkCenterX = chunkX;
            this.lastSentChunkCenterZ = chunkZ;
            return new ClientboundSetChunkCacheCenterPacket(chunkX, chunkZ);
        }

        private boolean canPlayerGenerateChunks() {
            return !this.player.isSpectator() || (Boolean)this.world.getGameRules().get(GameRules.SPECTATORS_GENERATE_CHUNKS);
        }

        private double getMaxChunkLoadRate() {
            double configRate = PlatformHooks.get().configPlayerMaxLoadRate();
            return !(configRate <= 0.0) && !(configRate > 10000.0) ? Math.max(1.0, configRate) : 10000.0;
        }

        private double getMaxChunkGenRate() {
            double configRate = PlatformHooks.get().configPlayerMaxGenRate();
            return !(configRate <= 0.0) && !(configRate > 10000.0) ? Math.max(1.0, configRate) : 10000.0;
        }

        private double getMaxChunkSendRate() {
            double configRate = PlatformHooks.get().configPlayerMaxSendRate();
            return !(configRate <= 0.0) && !(configRate > 10000.0) ? Math.max(1.0, configRate) : 10000.0;
        }

        private long getMaxChunkLoads() {
            long radiusChunks = (2L * this.lastLoadDistance + 1L) * (2L * this.lastLoadDistance + 1L);
            long configLimit = PlatformHooks.get().configPlayerMaxConcurrentLoads();
            if (configLimit == 0L) {
                configLimit = Math.max(5L, radiusChunks / 5L);
            } else if (configLimit < 0L) {
                configLimit = 2147483647L;
            }

            return configLimit - this.loadingQueue.size();
        }

        private long getMaxChunkGenerates() {
            long radiusChunks = (2L * this.lastLoadDistance + 1L) * (2L * this.lastLoadDistance + 1L);
            long configLimit = PlatformHooks.get().configPlayerMaxConcurrentGens();
            if (configLimit == 0L) {
                configLimit = Math.max(5L, radiusChunks / 5L);
            } else if (configLimit < 0L) {
                configLimit = 2147483647L;
            }

            return configLimit - this.generatingQueue.size();
        }

        private boolean wantChunkSent(int chunkX, int chunkZ) {
            int dx = this.lastChunkX - chunkX;
            int dz = this.lastChunkZ - chunkZ;
            return Math.max(Math.abs(dx), Math.abs(dz)) <= this.lastSendDistance + 1
                && wantChunkLoaded(this.lastChunkX, this.lastChunkZ, chunkX, chunkZ, this.lastSendDistance);
        }

        private boolean wantChunkTicked(int chunkX, int chunkZ) {
            int dx = this.lastChunkX - chunkX;
            int dz = this.lastChunkZ - chunkZ;
            return Math.max(Math.abs(dx), Math.abs(dz)) <= this.lastTickDistance;
        }

        private boolean areNeighboursGenerated(int chunkX, int chunkZ, int radius) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if ((dx | dz) != 0) {
                        long neighbour = CoordinateUtils.getChunkKey(dx + chunkX, dz + chunkZ);
                        byte stage = this.chunkTicketStage.get(neighbour);
                        if (stage != 4 && stage != 5) {
                            return false;
                        }
                    }
                }
            }

            return true;
        }

        void updateQueues(long time) {
            TickThread.ensureTickThread(this.player, "Cannot tick player chunk loader async");
            if (this.removed) {
                throw new IllegalStateException("Ticking removed player chunk loader");
            } else {
                double loadRate = this.getMaxChunkLoadRate();
                double genRate = this.getMaxChunkGenRate();
                double sendRate = this.getMaxChunkSendRate();
                this.chunkLoadTicketLimiter.tickAllocation(time, loadRate, loadRate);
                this.chunkGenerateTicketLimiter.tickAllocation(time, genRate, genRate);
                this.chunkSendLimiter.tickAllocation(time, sendRate, sendRate);

                while (!this.loadingQueue.isEmpty()) {
                    long pendingLoadChunk = this.loadingQueue.firstLong();
                    int pendingChunkX = CoordinateUtils.getChunkX(pendingLoadChunk);
                    int pendingChunkZ = CoordinateUtils.getChunkZ(pendingLoadChunk);
                    ChunkAccess pending = this.world.moonrise$getAnyChunkIfLoaded(pendingChunkX, pendingChunkZ);
                    if (pending == null) {
                        break;
                    }

                    this.loadingQueue.dequeueLong();
                    byte prev = this.chunkTicketStage.put(pendingLoadChunk, (byte)2);
                    if (prev != 1) {
                        throw new IllegalStateException("Previous state should be 1, not " + prev);
                    }

                    if (this.canGenerateChunks || this.isLoadedChunkGeneratable(pending)) {
                        this.genQueue.enqueue(pendingLoadChunk);
                    }
                }

                long maxLoads = Math.max(0L, Math.min(10000L, Math.min((long)this.loadQueue.size(), this.getMaxChunkLoads())));
                int maxLoadsThisTick = (int)this.chunkLoadTicketLimiter.takeAllocation(time, loadRate, maxLoads);
                if (maxLoadsThisTick > 0) {
                    LongArrayList chunks = new LongArrayList(maxLoadsThisTick);

                    for (int i = 0; i < maxLoadsThisTick; i++) {
                        long chunk = this.loadQueue.dequeueLong();
                        byte prevx = this.chunkTicketStage.put(chunk, (byte)1);
                        if (prevx != 0) {
                            throw new IllegalStateException("Previous state should be 0, not " + prevx);
                        }

                        this.pushDelayedTicketOp(
                            TicketOperation.addOp(
                                chunk, RegionizedPlayerChunkLoader.PLAYER_TICKET, RegionizedPlayerChunkLoader.LOADED_TICKET_LEVEL, this.idBoxed
                            )
                        );
                        chunks.add(chunk);
                        this.loadingQueue.enqueue(chunk);
                    }

                    this.flushDelayedTicketOps();
                    this.world.moonrise$getChunkTaskScheduler().chunkHolderManager.processTicketUpdates();
                    if (this.removed) {
                        return;
                    }

                    for (int i = 0; i < maxLoadsThisTick; i++) {
                        long queuedLoadChunk = chunks.getLong(i);
                        int queuedChunkX = CoordinateUtils.getChunkX(queuedLoadChunk);
                        int queuedChunkZ = CoordinateUtils.getChunkZ(queuedLoadChunk);
                        this.world
                            .moonrise$getChunkTaskScheduler()
                            .scheduleChunkLoad(queuedChunkX, queuedChunkZ, ChunkStatus.EMPTY, false, Priority.NORMAL, null);
                        if (this.removed) {
                            return;
                        }
                    }
                }

                while (!this.generatingQueue.isEmpty()) {
                    long pendingGenChunk = this.generatingQueue.firstLong();
                    int pendingChunkXx = CoordinateUtils.getChunkX(pendingGenChunk);
                    int pendingChunkZx = CoordinateUtils.getChunkZ(pendingGenChunk);
                    LevelChunk pendingx = this.world.moonrise$getFullChunkIfLoaded(pendingChunkXx, pendingChunkZx);
                    if (pendingx == null) {
                        break;
                    }

                    this.generatingQueue.dequeueLong();
                    byte prevx = this.chunkTicketStage.put(pendingGenChunk, (byte)4);
                    if (prevx != 3) {
                        throw new IllegalStateException("Previous state should be 3, not " + prevx);
                    }

                    if (this.wantChunkSent(pendingChunkXx, pendingChunkZx)) {
                        this.sendQueue.enqueue(pendingGenChunk);
                    }

                    if (this.wantChunkTicked(pendingChunkXx, pendingChunkZx)) {
                        this.tickingQueue.enqueue(pendingGenChunk);
                    }
                }

                long maxGens = Math.max(0L, Math.min(10000L, Math.min((long)this.genQueue.size(), this.getMaxChunkGenerates())));
                long maxGensThisTick = this.chunkGenerateTicketLimiter.previewAllocation(time, genRate, maxGens);
                long ratedGensThisTick = 0L;

                while (!this.genQueue.isEmpty()) {
                    long chunkKey = this.genQueue.firstLong();
                    int chunkX = CoordinateUtils.getChunkX(chunkKey);
                    int chunkZ = CoordinateUtils.getChunkZ(chunkKey);
                    ChunkAccess chunk = this.world.moonrise$getAnyChunkIfLoaded(chunkX, chunkZ);
                    if (chunk.getPersistedStatus() != ChunkStatus.FULL) {
                        if (ratedGensThisTick + 1L > maxGensThisTick) {
                            break;
                        }

                        ratedGensThisTick++;
                    }

                    this.genQueue.dequeueLong();
                    byte prevxx = this.chunkTicketStage.put(chunkKey, (byte)3);
                    if (prevxx != 2) {
                        throw new IllegalStateException("Previous state should be 2, not " + prevxx);
                    }

                    this.pushDelayedTicketOp(
                        TicketOperation.addAndRemove(
                            chunkKey,
                            RegionizedPlayerChunkLoader.PLAYER_TICKET,
                            33,
                            this.idBoxed,
                            RegionizedPlayerChunkLoader.PLAYER_TICKET,
                            RegionizedPlayerChunkLoader.LOADED_TICKET_LEVEL,
                            this.idBoxed
                        )
                    );
                    this.generatingQueue.enqueue(chunkKey);
                }

                this.chunkGenerateTicketLimiter.takeAllocation(time, genRate, ratedGensThisTick);

                while (!this.tickingQueue.isEmpty()) {
                    long pendingTicking = this.tickingQueue.firstLong();
                    int pendingChunkXxx = CoordinateUtils.getChunkX(pendingTicking);
                    int pendingChunkZxx = CoordinateUtils.getChunkZ(pendingTicking);
                    if (!this.areNeighboursGenerated(pendingChunkXxx, pendingChunkZxx, 2)) {
                        break;
                    }

                    this.tickingQueue.dequeueLong();
                    this.pushDelayedTicketOp(
                        TicketOperation.addAndRemove(
                            pendingTicking,
                            RegionizedPlayerChunkLoader.PLAYER_TICKET,
                            31,
                            this.idBoxed,
                            RegionizedPlayerChunkLoader.PLAYER_TICKET,
                            33,
                            this.idBoxed
                        )
                    );
                    byte prevxx = this.chunkTicketStage.put(pendingTicking, (byte)5);
                    if (prevxx != 4) {
                        throw new IllegalStateException("Previous state should be 4, not " + prevxx);
                    }
                }

                long maxSends = Math.max(0L, Math.min(10000L, 2147483647L));
                int maxSendsThisTick = Math.min((int)this.chunkSendLimiter.takeAllocation(time, sendRate, maxSends), this.sendQueue.size());

                // PlayerChunkLoadEvent can rebuild or empty the queue while this loop runs.
                for (int ix = 0; ix < maxSendsThisTick && !this.sendQueue.isEmpty(); ix++) {
                    long pendingSend = this.sendQueue.firstLong();
                    int pendingSendX = CoordinateUtils.getChunkX(pendingSend);
                    int pendingSendZ = CoordinateUtils.getChunkZ(pendingSend);
                    LevelChunk chunkx = this.world.moonrise$getFullChunkIfLoaded(pendingSendX, pendingSendZ);
                    if (chunkx != null && this.areNeighboursGenerated(pendingSendX, pendingSendZ, 1) && TickThread.isTickThreadFor(this.world, pendingSendX, pendingSendZ)) {
                        if (!chunkx.moonrise$isPostProcessingDone()) {
                            chunkx.postProcessGeneration(this.world);
                            if (this.removed || this.sendQueue.isEmpty() || this.sendQueue.firstLong() != pendingSend
                                || this.world.moonrise$getFullChunkIfLoaded(pendingSendX, pendingSendZ) != chunkx) {
                                return;
                            }
                        }

                        this.sendQueue.dequeueLong();
                        this.sendChunk(pendingSendX, pendingSendZ, chunkx);
                        if (this.removed) {
                            return;
                        }
                        continue;
                    }
                    break;
                }

                this.flushDelayedTicketOps();
                return;
            }
        }

        void add() {
            TickThread.ensureTickThread(this.player, "Cannot add player asynchronously");
            if (this.removed) {
                throw new IllegalStateException("Adding removed player chunk loader");
            } else {
                RegionizedPlayerChunkLoader.ViewDistances playerDistances = this.player.moonrise$getViewDistanceHolder().getViewDistances();
                RegionizedPlayerChunkLoader.ViewDistances worldDistances = this.world.moonrise$getViewDistanceHolder().getViewDistances();
                int chunkX = this.player.chunkPosition().x;
                int chunkZ = this.player.chunkPosition().z;
                int tickViewDistance = getTickDistance(
                    playerDistances.tickViewDistance, worldDistances.tickViewDistance, playerDistances.loadViewDistance, worldDistances.loadViewDistance
                );
                int loadViewDistance = getLoadViewDistance(tickViewDistance, playerDistances.loadViewDistance, worldDistances.loadViewDistance);
                int clientViewDistance = getClientViewDistance(this.player);
                int sendViewDistance = getSendViewDistance(
                    loadViewDistance, clientViewDistance, playerDistances.sendViewDistance, worldDistances.sendViewDistance
                );
                this.player.connection.send(this.updateClientChunkRadius(sendViewDistance));
                this.player.connection.send(this.updateClientSimulationDistance(tickViewDistance));
                this.broadcastMap.add(chunkX, chunkZ, sendViewDistance + 1);
                this.loadTicketCleanup.add(chunkX, chunkZ, loadViewDistance + 1);
                this.tickMap.add(chunkX, chunkZ, tickViewDistance);
                this.player.connection.send(this.updateClientChunkCenter(chunkX, chunkZ));
                long time = System.nanoTime();
                this.chunkLoadTicketLimiter.reset(time);
                this.chunkGenerateTicketLimiter.reset(time);
                this.chunkSendLimiter.reset(time);
                this.update();
            }
        }

        private boolean isLoadedChunkGeneratable(int chunkX, int chunkZ) {
            return this.isLoadedChunkGeneratable(this.world.moonrise$getAnyChunkIfLoaded(chunkX, chunkZ));
        }

        private boolean isLoadedChunkGeneratable(ChunkAccess chunkAccess) {
            BelowZeroRetrogen belowZeroRetrogen;
            return chunkAccess != null
                && (
                    chunkAccess.getPersistedStatus() == ChunkStatus.FULL
                        || (belowZeroRetrogen = chunkAccess.getBelowZeroRetrogen()) != null && belowZeroRetrogen.targetStatus().isOrAfter(ChunkStatus.SPAWN)
                );
        }

        void update() {
            TickThread.ensureTickThread(this.player, "Cannot update player asynchronously");
            if (this.removed) {
                throw new IllegalStateException("Updating removed player chunk loader");
            }
            // A synchronous unload listener can move the player or change their view
            // distance. Finish this map traversal before rebuilding the same queues.
            if (this.updatingView) {
                this.viewUpdatePending = true;
                return;
            }
            this.updateView();
            if (this.viewUpdatePending && !this.removed) {
                // One extra pass per update; further changes wait for the next tick.
                this.updateView();
            }
        }

        private void updateView() {
            this.updatingView = true;
            this.viewUpdatePending = false;
            try {
                RegionizedPlayerChunkLoader.ViewDistances playerDistances = this.player.moonrise$getViewDistanceHolder().getViewDistances();
                RegionizedPlayerChunkLoader.ViewDistances worldDistances = this.world.moonrise$getViewDistanceHolder().getViewDistances();
                int tickViewDistance = getTickDistance(
                    playerDistances.tickViewDistance, worldDistances.tickViewDistance, playerDistances.loadViewDistance, worldDistances.loadViewDistance
                );
                int loadViewDistance = getLoadViewDistance(tickViewDistance, playerDistances.loadViewDistance, worldDistances.loadViewDistance);
                int clientViewDistance = getClientViewDistance(this.player);
                int sendViewDistance = getSendViewDistance(
                    loadViewDistance, clientViewDistance, playerDistances.sendViewDistance, worldDistances.sendViewDistance
                );
                ChunkPos playerPos = this.player.chunkPosition();
                boolean canGenerateChunks = this.canPlayerGenerateChunks();
                int currentChunkX = playerPos.x;
                int currentChunkZ = playerPos.z;
                int prevChunkX = this.lastChunkX;
                int prevChunkZ = this.lastChunkZ;
                if (sendViewDistance != this.lastSendDistance
                    || loadViewDistance != this.lastLoadDistance
                    || tickViewDistance != this.lastTickDistance
                    || prevChunkX != currentChunkX
                    || prevChunkZ != currentChunkZ
                    || this.canGenerateChunks != canGenerateChunks) {
                    this.broadcastMap.update(currentChunkX, currentChunkZ, sendViewDistance + 1);
                    if (this.removed) {
                        return;
                    }
                    this.loadTicketCleanup.update(currentChunkX, currentChunkZ, loadViewDistance + 1);
                    this.tickMap.update(currentChunkX, currentChunkZ, tickViewDistance);
                    if (sendViewDistance <= loadViewDistance && tickViewDistance <= loadViewDistance) {
                        if (this.lastSentChunkRadius != sendViewDistance) {
                            this.player.connection.send(this.updateClientChunkRadius(sendViewDistance));
                        }

                        if (this.lastSentSimulationDistance != tickViewDistance) {
                            this.player.connection.send(this.updateClientSimulationDistance(tickViewDistance));
                        }

                        this.sendQueue.clear();
                        this.tickingQueue.clear();
                        this.generatingQueue.clear();
                        this.genQueue.clear();
                        this.loadingQueue.clear();
                        this.loadQueue.clear();
                        this.lastChunkX = currentChunkX;
                        this.lastChunkZ = currentChunkZ;
                        this.lastSendDistance = sendViewDistance;
                        this.lastLoadDistance = loadViewDistance;
                        this.lastTickDistance = tickViewDistance;
                        this.canGenerateChunks = canGenerateChunks;
                        long[] toIterate = ParallelSearchRadiusIteration.getSearchIteration(loadViewDistance + 1);

                        for (long deltaChunk : toIterate) {
                            int dx = CoordinateUtils.getChunkX(deltaChunk);
                            int dz = CoordinateUtils.getChunkZ(deltaChunk);
                            int chunkX = dx + currentChunkX;
                            int chunkZ = dz + currentChunkZ;
                            long chunk = CoordinateUtils.getChunkKey(chunkX, chunkZ);
                            int squareDistance = Math.max(Math.abs(dx), Math.abs(dz));
                            int manhattanDistance = Math.abs(dx) + Math.abs(dz);
                            boolean sendChunk = squareDistance <= sendViewDistance + 1
                                && wantChunkLoaded(currentChunkX, currentChunkZ, chunkX, chunkZ, sendViewDistance);
                            boolean sentChunk = sendChunk ? this.sentChunks.contains(chunk) : this.sentChunks.remove(chunk);
                            if (!sendChunk && sentChunk) {
                                this.sendUnloadChunkRaw(chunkX, chunkZ);
                                if (this.removed) {
                                    return;
                                }
                            }

                            byte stage = this.chunkTicketStage.get(chunk);
                            switch (stage) {
                                case 0:
                                    this.loadQueue.enqueue(chunk);
                                    break;
                                case 1:
                                    this.loadingQueue.enqueue(chunk);
                                    break;
                                case 2:
                                    if (canGenerateChunks || this.isLoadedChunkGeneratable(chunkX, chunkZ)) {
                                        this.genQueue.enqueue(chunk);
                                    }
                                    break;
                                case 3:
                                    this.generatingQueue.enqueue(chunk);
                                    break;
                                case 4:
                                    if (sendChunk && !sentChunk) {
                                        this.sendQueue.enqueue(chunk);
                                    }

                                    if (squareDistance <= tickViewDistance) {
                                        this.tickingQueue.enqueue(chunk);
                                    }
                                    break;
                                case 5:
                                    if (sendChunk && !sentChunk) {
                                        this.sendQueue.enqueue(chunk);
                                    }
                                    break;
                                default:
                                    throw new IllegalStateException("Unknown stage: " + stage);
                            }
                        }

                        if (this.lastSentChunkCenterX != currentChunkX || this.lastSentChunkCenterZ != currentChunkZ) {
                            this.player.connection.send(this.updateClientChunkCenter(currentChunkX, currentChunkZ));
                        }

                        this.flushDelayedTicketOps();
                    } else {
                        throw new IllegalStateException();
                    }
                }
            } finally {
                this.updatingView = false;
            }
        }

        void remove() {
            TickThread.ensureTickThread(this.player, "Cannot remove player asynchronously");
            if (this.removed) {
                throw new IllegalStateException("Removing removed player chunk loader");
            } else {
                this.removed = true;
                this.broadcastMap.remove();
                // A nested removal from an unload event may see the new map bounds
                // before all chunks outside those bounds have been unwatched.
                if (!this.sentChunks.isEmpty()) {
                    for (long key : this.sentChunks.toLongArray()) {
                        this.sendUnloadChunk(CoordinateUtils.getChunkX(key), CoordinateUtils.getChunkZ(key));
                    }
                }
                this.loadTicketCleanup.remove();
                this.tickMap.remove();
                this.sendQueue.clear();
                this.tickingQueue.clear();
                this.generatingQueue.clear();
                this.genQueue.clear();
                this.loadingQueue.clear();
                this.loadQueue.clear();
                this.flushDelayedTicketOps();
            }
        }

        public LongOpenHashSet getSentChunksRaw() {
            return this.sentChunks;
        }
    }

    public static final class ViewDistanceHolder {
        private volatile RegionizedPlayerChunkLoader.ViewDistances viewDistances;
        private static final VarHandle VIEW_DISTANCES_HANDLE = ConcurrentUtil.getVarHandle(
            RegionizedPlayerChunkLoader.ViewDistanceHolder.class, "viewDistances", RegionizedPlayerChunkLoader.ViewDistances.class
        );

        public ViewDistanceHolder() {
            VIEW_DISTANCES_HANDLE.setVolatile(
                (RegionizedPlayerChunkLoader.ViewDistanceHolder)this,
                (RegionizedPlayerChunkLoader.ViewDistances)(new RegionizedPlayerChunkLoader.ViewDistances(-1, -1, -1))
            );
        }

        public RegionizedPlayerChunkLoader.ViewDistances getViewDistances() {
            return (RegionizedPlayerChunkLoader.ViewDistances)VIEW_DISTANCES_HANDLE.getVolatile((RegionizedPlayerChunkLoader.ViewDistanceHolder)this);
        }

        public RegionizedPlayerChunkLoader.ViewDistances compareAndExchangeViewDistance(
            RegionizedPlayerChunkLoader.ViewDistances expect, RegionizedPlayerChunkLoader.ViewDistances update
        ) {
            return (RegionizedPlayerChunkLoader.ViewDistances)VIEW_DISTANCES_HANDLE.compareAndExchange(
                (RegionizedPlayerChunkLoader.ViewDistanceHolder)this,
                (RegionizedPlayerChunkLoader.ViewDistances)expect,
                (RegionizedPlayerChunkLoader.ViewDistances)update
            );
        }

        public void updateViewDistance(Function<RegionizedPlayerChunkLoader.ViewDistances, RegionizedPlayerChunkLoader.ViewDistances> update) {
            int failures = 0;
            RegionizedPlayerChunkLoader.ViewDistances curr = this.getViewDistances();

            while (true) {
                for (int i = 0; i < failures; i++) {
                    ConcurrentUtil.backoff();
                }

                if (curr == (curr = this.compareAndExchangeViewDistance(curr, update.apply(curr)))) {
                    return;
                }

                failures++;
            }
        }

        public void setTickViewDistance(int distance) {
            this.updateViewDistance(param -> param.setTickViewDistance(distance));
        }

        public void setLoadViewDistance(int distance) {
            this.updateViewDistance(param -> param.setLoadViewDistance(distance));
        }

        public void setSendViewDistance(int distance) {
            this.updateViewDistance(param -> param.setSendViewDistance(distance));
        }

        public JsonObject toJson() {
            return this.getViewDistances().toJson();
        }
    }

    public record ViewDistances(int tickViewDistance, int loadViewDistance, int sendViewDistance) {
        public RegionizedPlayerChunkLoader.ViewDistances setTickViewDistance(int distance) {
            if (distance == -1 || distance >= 0 && distance <= MoonriseConstants.MAX_VIEW_DISTANCE) {
                return new RegionizedPlayerChunkLoader.ViewDistances(distance, this.loadViewDistance, this.sendViewDistance);
            } else {
                throw new IllegalArgumentException(Integer.toString(distance));
            }
        }

        public RegionizedPlayerChunkLoader.ViewDistances setLoadViewDistance(int distance) {
            if (distance == -1 || distance >= 3 && distance <= MoonriseConstants.MAX_VIEW_DISTANCE + 1) {
                return new RegionizedPlayerChunkLoader.ViewDistances(this.tickViewDistance, distance, this.sendViewDistance);
            } else {
                throw new IllegalArgumentException(Integer.toString(distance));
            }
        }

        public RegionizedPlayerChunkLoader.ViewDistances setSendViewDistance(int distance) {
            if (distance == -1 || distance >= 0 && distance <= MoonriseConstants.MAX_VIEW_DISTANCE) {
                return new RegionizedPlayerChunkLoader.ViewDistances(this.tickViewDistance, this.loadViewDistance, distance);
            } else {
                throw new IllegalArgumentException(Integer.toString(distance));
            }
        }

        public JsonObject toJson() {
            JsonObject ret = new JsonObject();
            ret.addProperty("tick-view-distance", this.tickViewDistance);
            ret.addProperty("load-view-distance", this.loadViewDistance);
            ret.addProperty("send-view-distance", this.sendViewDistance);
            return ret;
        }
    }
}
