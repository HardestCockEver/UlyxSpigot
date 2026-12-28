import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;
import ca.spottedleaf.moonrise.patches.chunk_system.player.RegionizedPlayerChunkLoader;
import io.papermc.paper.util.KeepAlive;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedPlayerList;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.waypoints.ServerWaypointManager;
import net.minecraft.util.debug.ServerDebugSubscribers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.minecraft.world.waypoints.WaypointTransmitter;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncDataSaving;
import org.ulyxspigot.ulyxspigot.util.BlockEntityTickersList;
import sun.misc.Unsafe;

/**
 * Standalone regression suite covering Wave 4 Leaf join and idle optimizations.
 * Compatible with both Minecraft 1.21.11 (JDK 21) and 26.2 (JDK 25).
 */
public final class LeafJoinAndIdleRegression {
    private static final Unsafe UNSAFE = lookupUnsafe();
    private static final Path CONFIG_FILE = Path.of("ulyxspigot", "ulyxspigot.yml");

    private LeafJoinAndIdleRegression() {
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        testBlockEntityTickersList();
        testPlayerListLatencyBuckets();
        testPlayerJoinTicket();
        testUlyxConfigLoadChunksEntityCache();
        testAsyncDataSavingPool();
        testServerDebugSubscribers();
        testKeepAliveListenerHandoff();
        testServerWaypointManagerLocatorBarDisabled();

        System.out.println("PASS: LeafJoinAndIdleRegression");
    }

    private static void testBlockEntityTickersList() throws Exception {
        Field backingField = findField(BlockEntityTickersList.class, "a");
        Field toRemoveField = findField(BlockEntityTickersList.class, "toRemove");
        Field minRemovalField = findField(BlockEntityTickersList.class, "minRemovalIndex");
        Field lastAddedField = findField(BlockEntityTickersList.class, "lastAddedRemoveIndex");
        Field isSortedField = findField(BlockEntityTickersList.class, "isSorted");

        // 1. Empty removeMarkedEntries() is a no-op.
        BlockEntityTickersList list = new BlockEntityTickersList();
        list.removeMarkedEntries();
        checkEquals(0, list.size(), "empty list stays empty after removeMarkedEntries");

        // Non-empty list with no marked indices is also a no-op.
        StubTicker lone = new StubTicker("lone", 0);
        list.add(lone);
        list.removeMarkedEntries();
        checkEquals(1, list.size(), "unmarked single element stays present");
        checkSame(lone, list.get(0), "unmarked single element identity preserved");

        // 2. Single removal (index 0).
        list.markAsRemoved(0);
        list.removeMarkedEntries();
        checkEquals(0, list.size(), "single removal empties list");
        assertTrailingNulls(backingField, list, 0, "after single removal");
        assertPendingStateReset(toRemoveField, minRemovalField, lastAddedField, isSortedField, list, "after single removal");

        // 3. Contiguous removal (indices 2, 3, 4 out of 0..6).
        List<StubTicker> base = makeTickers(7, "contig");
        list.addAll(base);
        list.markAsRemoved(2);
        list.markAsRemoved(3);
        list.markAsRemoved(4);
        list.removeMarkedEntries();
        assertExactIdentityOrder(list, List.of(base.get(0), base.get(1), base.get(5), base.get(6)), "contiguous removal");
        assertTrailingNulls(backingField, list, 4, "after contiguous removal");

        // 4. Sparse removal (indices 1, 4, 7, 9 out of 0..9).
        list.clear();
        base = makeTickers(10, "sparse");
        list.addAll(base);
        list.markAsRemoved(1);
        list.markAsRemoved(4);
        list.markAsRemoved(7);
        list.markAsRemoved(9);
        list.removeMarkedEntries();
        assertExactIdentityOrder(
            list,
            List.of(base.get(0), base.get(2), base.get(3), base.get(5), base.get(6), base.get(8)),
            "sparse removal"
        );
        assertTrailingNulls(backingField, list, 6, "after sparse removal");

        // 5. Tail removal: in-range tail, mixed in-range + out-of-range, and all out-of-range.
        list.clear();
        base = makeTickers(5, "tail");
        list.addAll(base);
        list.markAsRemoved(5);
        list.markAsRemoved(99);
        list.removeMarkedEntries();
        assertExactIdentityOrder(list, base, "all out-of-range tail indices are no-op");
        assertPendingStateReset(toRemoveField, minRemovalField, lastAddedField, isSortedField, list, "after out-of-range tail indices");

        list.markAsRemoved(1);
        list.markAsRemoved(4);
        list.markAsRemoved(8);
        list.removeMarkedEntries();
        assertExactIdentityOrder(list, List.of(base.get(0), base.get(2), base.get(3)), "mixed in-range and out-of-range tail removal");
        assertTrailingNulls(backingField, list, 3, "after mixed tail removal");

        // 6. Duplicate and unsorted removals (including duplicates at index 0 and last index).
        list.clear();
        base = makeTickers(10, "unsorted-dup");
        list.addAll(base);
        int[] marks = {8, 1, 4, 1, 0, 8, 9, 0, 4, 15, 9};
        for (int idx : marks) {
            list.markAsRemoved(idx);
        }
        list.removeMarkedEntries();
        assertExactIdentityOrder(
            list,
            List.of(base.get(2), base.get(3), base.get(5), base.get(6), base.get(7)),
            "duplicate and unsorted removals"
        );
        assertTrailingNulls(backingField, list, 5, "after duplicate and unsorted removals");
        assertPendingStateReset(toRemoveField, minRemovalField, lastAddedField, isSortedField, list, "after unsorted removals");

        // 7. Negative index rejected.
        for (int badIndex : new int[]{-1, Integer.MIN_VALUE}) {
            boolean rejected = false;
            try {
                list.markAsRemoved(badIndex);
            } catch (IllegalArgumentException | IndexOutOfBoundsException expected) {
                rejected = true;
            }
            check(rejected, "negative index must be rejected: " + badIndex);
        }
        assertPendingStateReset(toRemoveField, minRemovalField, lastAddedField, isSortedField, list, "after rejected negative indices");

        // 8. Reference identity preserved when distinct stubs are equals()-equivalent.
        list.clear();
        StubTicker first = new EqualStubTicker("dup", 1);
        StubTicker second = new EqualStubTicker("dup", 2);
        check(first != second && first.equals(second) && second.equals(first), "test stubs must be distinct yet equals-equivalent");
        list.add(first);
        list.add(second);
        list.markAsRemoved(0);
        list.removeMarkedEntries();
        checkEquals(1, list.size(), "identity removal leaves one element (remove index 0)");
        checkSame(second, list.get(0), "removing index 0 preserves exact second reference");
        assertTrailingNulls(backingField, list, 1, "after identity removal index 0");

        list.clear();
        list.add(first);
        list.add(second);
        list.markAsRemoved(1);
        list.removeMarkedEntries();
        checkEquals(1, list.size(), "identity removal leaves one element (remove index 1)");
        checkSame(first, list.get(0), "removing index 1 preserves exact first reference");
        assertTrailingNulls(backingField, list, 1, "after identity removal index 1");

        // 9. clear() resets pending removal state so subsequent entries are unaffected.
        list.clear();
        list.addAll(makeTickers(4, "before-clear"));
        list.markAsRemoved(2);
        list.markAsRemoved(0);
        list.clear();
        checkEquals(0, list.size(), "clear empties list");
        assertPendingStateReset(toRemoveField, minRemovalField, lastAddedField, isSortedField, list, "after clear with pending removals");
        StubTicker fresh0 = new StubTicker("fresh", 0);
        StubTicker fresh1 = new StubTicker("fresh", 1);
        list.add(fresh0);
        list.add(fresh1);
        list.removeMarkedEntries();
        assertExactIdentityOrder(list, List.of(fresh0, fresh1), "removeMarkedEntries after clear does not delete new entries");

        // 10. Quick ABBA timing log vs ArrayList.removeAll(ReferenceOpenHashSet) on 5,000 tickers with 500 removals.
        benchmarkBlockEntityTickersList();
    }

    private static void benchmarkBlockEntityTickersList() {
        final int total = 5000;
        final int removals = 500;
        final int rounds = 20;
        List<TickingBlockEntity> fixture = new ArrayList<>(total);
        int[] removeIndices = new int[removals];
        for (int i = 0; i < total; i++) {
            fixture.add(new StubTicker("bench", i));
        }
        for (int i = 0; i < removals; i++) {
            removeIndices[i] = i * 10 + (i % 7);
        }

        // Warmup both paths.
        for (int w = 0; w < 5; w++) {
            runDeferredRemovalOnce(fixture, removeIndices);
            runArrayListRemoveAllOnce(fixture, removeIndices);
        }

        long a1 = timeDeferredRemoval(fixture, removeIndices, rounds);
        long b1 = timeArrayListRemoveAll(fixture, removeIndices, rounds);
        long b2 = timeArrayListRemoveAll(fixture, removeIndices, rounds);
        long a2 = timeDeferredRemoval(fixture, removeIndices, rounds);
        long deferredAvgNs = (a1 + a2) / 2L;
        long removeAllAvgNs = (b1 + b2) / 2L;
        double speedup = deferredAvgNs > 0L ? (double) removeAllAvgNs / (double) deferredAvgNs : 0.0;
        System.out.printf(
            "INFO: BlockEntityTickersList ABBA (5000 tickers, 500 removals, %d rounds/leg): A1=%.3fms B1=%.3fms B2=%.3fms A2=%.3fms | avg deferred=%.3fms vs removeAll=%.3fms (%.1fx)%n",
            rounds, a1 / 1e6, b1 / 1e6, b2 / 1e6, a2 / 1e6, deferredAvgNs / 1e6, removeAllAvgNs / 1e6, speedup
        );
    }

    private static long timeDeferredRemoval(List<TickingBlockEntity> fixture, int[] removeIndices, int rounds) {
        long start = System.nanoTime();
        for (int r = 0; r < rounds; r++) {
            checkEquals(fixture.size() - removeIndices.length, runDeferredRemovalOnce(fixture, removeIndices), "bench deferred size");
        }
        return (System.nanoTime() - start) / rounds;
    }

    private static long timeArrayListRemoveAll(List<TickingBlockEntity> fixture, int[] removeIndices, int rounds) {
        long start = System.nanoTime();
        for (int r = 0; r < rounds; r++) {
            checkEquals(fixture.size() - removeIndices.length, runArrayListRemoveAllOnce(fixture, removeIndices), "bench removeAll size");
        }
        return (System.nanoTime() - start) / rounds;
    }

    private static int runDeferredRemovalOnce(List<TickingBlockEntity> fixture, int[] removeIndices) {
        BlockEntityTickersList list = new BlockEntityTickersList(fixture);
        for (int idx : removeIndices) {
            list.markAsRemoved(idx);
        }
        list.removeMarkedEntries();
        return list.size();
    }

    private static int runArrayListRemoveAllOnce(List<TickingBlockEntity> fixture, int[] removeIndices) {
        ArrayList<TickingBlockEntity> list = new ArrayList<>(fixture);
        ReferenceOpenHashSet<TickingBlockEntity> toRemove = new ReferenceOpenHashSet<>(removeIndices.length);
        for (int idx : removeIndices) {
            toRemove.add(fixture.get(idx));
        }
        list.removeAll(toRemove);
        return list.size();
    }

    private static void testPlayerListLatencyBuckets() throws Exception {
        checkEquals(600, PlayerList.SEND_PLAYER_INFO_INTERVAL, "PlayerList.SEND_PLAYER_INFO_INTERVAL must be 600");
        Field intervalField = PlayerList.class.getDeclaredField("SEND_PLAYER_INFO_INTERVAL");
        int intervalMods = intervalField.getModifiers();
        check(
            Modifier.isPublic(intervalMods) && Modifier.isStatic(intervalMods) && Modifier.isFinal(intervalMods),
            "PlayerList.SEND_PLAYER_INFO_INTERVAL must be public static final"
        );

        Field bucketIndexField = Player.class.getDeclaredField("ulyx$sendAllPlayerInfoBucketIndex");
        int bucketIndexMods = bucketIndexField.getModifiers();
        check(
            bucketIndexField.getType() == int.class && Modifier.isPublic(bucketIndexMods) && Modifier.isFinal(bucketIndexMods),
            "Player.ulyx$sendAllPlayerInfoBucketIndex must be public final int"
        );
        bucketIndexField.setAccessible(true);

        Field uuidField = findField(Entity.class, "uuid");
        Field bucketsField = PlayerList.class.getDeclaredField("sendAllPlayerInfoBuckets");
        bucketsField.setAccessible(true);
        Method addMethod = PlayerList.class.getDeclaredMethod("addToSendAllPlayerInfoBuckets", ServerPlayer.class);
        Method removeMethod = PlayerList.class.getDeclaredMethod("removeFromSendAllPlayerInfoBuckets", ServerPlayer.class);
        addMethod.setAccessible(true);
        removeMethod.setAccessible(true);

        PlayerList playerList = (PlayerList) UNSAFE.allocateInstance(DedicatedPlayerList.class);
        ServerPlayer[][] buckets = new ServerPlayer[PlayerList.SEND_PLAYER_INFO_INTERVAL][];
        bucketsField.set(playerList, buckets);

        final int playerCount = 250;
        List<ServerPlayer> players = new ArrayList<>(playerCount);
        for (int i = 0; i < playerCount; i++) {
            UUID uuid = UUID.nameUUIDFromBytes(("ulyx-wave4-player-" + i).getBytes(StandardCharsets.UTF_8));
            ServerPlayer stub = newServerPlayerStub(uuid, uuidField, bucketIndexField);
            players.add(stub);
            addMethod.invoke(playerList, stub);
        }

        int distinctBuckets = 0;
        int totalVisits = 0;
        Set<ServerPlayer> seen = new ReferenceOpenHashSet<>(playerCount);
        for (int b = 0; b < PlayerList.SEND_PLAYER_INFO_INTERVAL; b++) {
            ServerPlayer[] bucket = buckets[b];
            if (bucket != null) {
                check(bucket.length > 0, "non-null bucket must not be empty at index " + b);
                distinctBuckets++;
                for (ServerPlayer entry : bucket) {
                    check(entry != null, "bucket entry must not be null at index " + b);
                    checkEquals(b, bucketIndexField.getInt(entry), "player stored in wrong bucket");
                    check(seen.add(entry), "duplicate entry found in bucket " + b);
                    totalVisits++;
                }
            }
        }
        check(distinctBuckets > 150, "expected > 150 distinct buckets for 250 players, got " + distinctBuckets);
        checkEquals(playerCount, totalVisits, "total visits across 600 buckets must equal 250");

        // Duplicate add is a no-op.
        ServerPlayer first = players.get(0);
        ServerPlayer last = players.get(playerCount - 1);
        addMethod.invoke(playerList, first);
        addMethod.invoke(playerList, last);
        checkEquals(playerCount, countTotalVisits(buckets), "duplicate add must not increase total entries");
        checkEquals(1, countPlayerOccurrences(buckets, first), "duplicate add must keep player count == 1");
        checkEquals(1, countPlayerOccurrences(buckets, last), "duplicate add must keep last player count == 1");

        // Respawn remove + re-add (both same instance and fresh instance sharing UUID/bucket) keeps count == 1.
        ServerPlayer target = players.get(42);
        removeMethod.invoke(playerList, target);
        checkEquals(playerCount - 1, countTotalVisits(buckets), "respawn remove decrements visit count");
        checkEquals(0, countPlayerOccurrences(buckets, target), "removed player no longer present");
        addMethod.invoke(playerList, target);
        checkEquals(playerCount, countTotalVisits(buckets), "respawn re-add restores visit count");
        checkEquals(1, countPlayerOccurrences(buckets, target), "respawn re-add keeps count == 1");

        ServerPlayer respawned = newServerPlayerStub((UUID) uuidField.get(target), uuidField, bucketIndexField);
        removeMethod.invoke(playerList, target);
        addMethod.invoke(playerList, respawned);
        players.set(42, respawned);
        checkEquals(playerCount, countTotalVisits(buckets), "respawn replacement keeps visit count == 250");
        checkEquals(0, countPlayerOccurrences(buckets, target), "old instance absent after respawn replacement");
        checkEquals(1, countPlayerOccurrences(buckets, respawned), "new instance count == 1 after respawn replacement");

        // Duplicate remove is a safe no-op.
        removeMethod.invoke(playerList, target);
        checkEquals(playerCount, countTotalVisits(buckets), "removing absent player is a no-op");

        // Removing all players leaves every bucket null.
        for (ServerPlayer player : players) {
            removeMethod.invoke(playerList, player);
        }
        for (int b = 0; b < PlayerList.SEND_PLAYER_INFO_INTERVAL; b++) {
            check(buckets[b] == null, "bucket " + b + " must be null after removing all players");
        }
        System.out.println("INFO: PlayerList 600-bucket spread = " + distinctBuckets + "/600 buckets for 250 players");
    }

    private static ServerPlayer newServerPlayerStub(UUID uuid, Field uuidField, Field bucketIndexField) throws Exception {
        ServerPlayer stub = (ServerPlayer) UNSAFE.allocateInstance(ServerPlayer.class);
        uuidField.set(stub, uuid);
        bucketIndexField.setInt(stub, Math.floorMod(uuid.hashCode(), PlayerList.SEND_PLAYER_INFO_INTERVAL));
        return stub;
    }

    private static int countTotalVisits(ServerPlayer[][] buckets) {
        int count = 0;
        for (ServerPlayer[] bucket : buckets) {
            if (bucket != null) {
                count += bucket.length;
            }
        }
        return count;
    }

    private static int countPlayerOccurrences(ServerPlayer[][] buckets, ServerPlayer target) {
        int count = 0;
        for (ServerPlayer[] bucket : buckets) {
            if (bucket == null) {
                continue;
            }
            for (ServerPlayer entry : bucket) {
                if (entry == target) {
                    count++;
                }
            }
        }
        return count;
    }

    private static void testPlayerJoinTicket() throws Exception {
        Field field = RegionizedPlayerChunkLoader.class.getDeclaredField("PLAYER_JOIN");
        int mods = field.getModifiers();
        check(
            Modifier.isPublic(mods) && Modifier.isStatic(mods) && Modifier.isFinal(mods),
            "RegionizedPlayerChunkLoader.PLAYER_JOIN must be public static final"
        );
        TicketType<?> playerJoin = RegionizedPlayerChunkLoader.PLAYER_JOIN;
        check(playerJoin != null, "RegionizedPlayerChunkLoader.PLAYER_JOIN must be non-null");
        checkEquals(100L, playerJoin.timeout(), "PLAYER_JOIN timeout must be 100 ticks (5 * 20)");
        check(playerJoin.hasTimeout(), "PLAYER_JOIN must report hasTimeout() == true");
        check(playerJoin.doesLoad(), "PLAYER_JOIN must have FLAG_LOADING");
        check(playerJoin.doesSimulate(), "PLAYER_JOIN must have FLAG_SIMULATION");
        check(playerJoin.shouldKeepDimensionActive(), "PLAYER_JOIN must have FLAG_KEEP_DIMENSION_ACTIVE");
    }

    private static void testUlyxConfigLoadChunksEntityCache() throws Exception {
        Identifier enderPearlId = Identifier.withDefaultNamespace("ender_pearl");
        Identifier cowId = Identifier.withDefaultNamespace("cow");
        EntityType<?> enderPearlType = BuiltInRegistries.ENTITY_TYPE.getValue(enderPearlId);
        EntityType<?> cowType = BuiltInRegistries.ENTITY_TYPE.getValue(cowId);
        check(enderPearlType != null && enderPearlId.equals(BuiltInRegistries.ENTITY_TYPE.getKey(enderPearlType)), "resolved ender_pearl EntityType");
        check(cowType != null && cowId.equals(BuiltInRegistries.ENTITY_TYPE.getKey(cowType)), "resolved cow EntityType");
        check(enderPearlType != cowType, "ender_pearl and cow EntityTypes must differ");

        Path parentDir = CONFIG_FILE.getParent();
        boolean hadDir = parentDir != null && Files.exists(parentDir);
        boolean hadFile = Files.isRegularFile(CONFIG_FILE);
        byte[] previousBytes = hadFile ? Files.readAllBytes(CONFIG_FILE) : null;
        Field cacheField = UlyxConfig.class.getDeclaredField("resolvedLoadChunksEntityTypes");
        cacheField.setAccessible(true);

        try {
            // Default ["EXAMPLE"] from shipped config.
            writeShippedConfig(CONFIG_FILE);
            UlyxConfig.reload();
            check(!UlyxConfig.hasLoadChunksEntities(), "default [\"EXAMPLE\"] must have hasLoadChunksEntities() == false");
            check(!UlyxConfig.isLoadChunksEntity(enderPearlType), "default config must not match ender_pearl");
            check(!UlyxConfig.isLoadChunksEntity(cowType), "default config must not match cow");

            // Configure load-chunks.entities: ["minecraft:ender_pearl"].
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(CONFIG_FILE.toFile());
            yaml.set("load-chunks.entities", List.of("minecraft:ender_pearl"));
            yaml.save(CONFIG_FILE.toFile());
            UlyxConfig.reload();

            check(UlyxConfig.hasLoadChunksEntities(), "configured minecraft:ender_pearl must set hasLoadChunksEntities() == true");
            check(UlyxConfig.isLoadChunksEntity(enderPearlType), "isLoadChunksEntity(ender_pearl) must return true");
            check(!UlyxConfig.isLoadChunksEntity(cowType), "isLoadChunksEntity(cow) must return false");

            Object resolvedCache = cacheField.get(null);
            check(resolvedCache instanceof Set<?>, "resolvedLoadChunksEntityTypes cache must be populated as Set");
            Set<?> cacheSet = (Set<?>) resolvedCache;
            check(cacheSet.contains(enderPearlType), "resolvedLoadChunksEntityTypes must contain ender_pearl");
            check(!cacheSet.contains(cowType), "resolvedLoadChunksEntityTypes must not contain cow");
            // Repeat query returns identical cached instance (O(1) cache hit).
            check(UlyxConfig.isLoadChunksEntity(enderPearlType), "repeated cache lookup for ender_pearl must return true");
            checkSame(resolvedCache, cacheField.get(null), "resolvedLoadChunksEntityTypes cache instance reused");
        } finally {
            if (hadFile && previousBytes != null) {
                if (parentDir != null) {
                    Files.createDirectories(parentDir);
                }
                Files.write(CONFIG_FILE, previousBytes);
                UlyxConfig.reload();
            } else {
                writeShippedConfig(CONFIG_FILE);
                UlyxConfig.reload();
                Files.deleteIfExists(CONFIG_FILE);
                if (!hadDir && parentDir != null && Files.isDirectory(parentDir)) {
                    try (var stream = Files.list(parentDir)) {
                        if (stream.findAny().isEmpty()) {
                            Files.deleteIfExists(parentDir);
                        }
                    }
                }
            }
            UlyxAsyncDataSaving.shutdown();
        }
    }

    private static void writeShippedConfig(Path target) throws Exception {
        if (target.getParent() != null) {
            Files.createDirectories(target.getParent());
        }
        try (var in = UlyxConfig.class.getClassLoader().getResourceAsStream("configurations/ulyxspigot.yml")) {
            Objects.requireNonNull(in, "Missing bundled configurations/ulyxspigot.yml");
            Files.copy(in, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void testAsyncDataSavingPool() throws Exception {
        Field bukkitServerField = findField(Bukkit.class, "server");
        Object previousServer = bukkitServerField.get(null);
        Field executorField = UlyxAsyncDataSaving.class.getDeclaredField("executor");
        executorField.setAccessible(true);

        Logger silentLogger = Logger.getLogger("LeafJoinAndIdleRegression");
        silentLogger.setUseParentHandlers(false);
        Server stubServer = (Server) Proxy.newProxyInstance(
            Server.class.getClassLoader(),
            new Class<?>[]{Server.class},
            (proxy, method, methodArgs) -> {
                if ("getLogger".equals(method.getName())) {
                    return silentLogger;
                }
                return defaultValue(method.getReturnType());
            }
        );

        try {
            bukkitServerField.set(null, stubServer);
            UlyxAsyncDataSaving.reconfigure(true);
            Object raw = executorField.get(null);
            check(raw instanceof ThreadPoolExecutor, "UlyxAsyncDataSaving executor must be ThreadPoolExecutor");
            ThreadPoolExecutor pool = (ThreadPoolExecutor) raw;
            check(pool.allowsCoreThreadTimeOut(), "UlyxAsyncDataSaving pool must allow core thread timeout");
            checkEquals(60L, pool.getKeepAliveTime(TimeUnit.SECONDS), "UlyxAsyncDataSaving keepAliveTime must be 60s");
        } finally {
            UlyxAsyncDataSaving.shutdown();
            Object afterShutdown = executorField.get(null);
            check(afterShutdown == null, "UlyxAsyncDataSaving executor must be null after shutdown");
            check(rawShutdownSafe(afterShutdown), "UlyxAsyncDataSaving shutdown state verified");
            bukkitServerField.set(null, previousServer);
        }
    }

    private static boolean rawShutdownSafe(Object value) {
        return !(value instanceof ExecutorService exec) || exec.isShutdown();
    }

    private static void testServerDebugSubscribers() throws Exception {
        AtomicInteger isEmptyCalls = new AtomicInteger();
        List<ServerPlayer> countingEmptyPlayers = new AbstractList<>() {
            @Override
            public ServerPlayer get(int index) {
                throw new IndexOutOfBoundsException(index);
            }

            @Override
            public int size() {
                return 0;
            }

            @Override
            public boolean isEmpty() {
                isEmptyCalls.incrementAndGet();
                return true;
            }
        };

        PlayerList stubPlayerList = (PlayerList) UNSAFE.allocateInstance(DedicatedPlayerList.class);
        findField(PlayerList.class, "players").set(stubPlayerList, countingEmptyPlayers);

        DedicatedServer stubServer = (DedicatedServer) UNSAFE.allocateInstance(DedicatedServer.class);
        findField(MinecraftServer.class, "playerList").set(stubServer, stubPlayerList);

        ServerDebugSubscribers subscribers = new ServerDebugSubscribers(stubServer);
        Field subsField = ServerDebugSubscribers.class.getDeclaredField("enabledSubscriptions");
        subsField.setAccessible(true);
        Object subsMap = subsField.get(subscribers);
        check(
            subsMap instanceof Reference2ObjectOpenHashMap<?, ?>,
            "ServerDebugSubscribers.enabledSubscriptions must be Reference2ObjectOpenHashMap, got "
                + (subsMap == null ? "null" : subsMap.getClass().getName())
        );

        Field tickCountField = ServerDebugSubscribers.class.getDeclaredField("tickCount");
        tickCountField.setAccessible(true);

        for (int tick = 0; tick < 21; tick++) {
            subscribers.tick();
            if (tick == 0) {
                checkEquals(1, isEmptyCalls.get(), "tick 0 must evaluate empty player/subscription fast path");
            } else if (tick == 19) {
                checkEquals(1, isEmptyCalls.get(), "ticks 1..19 must be throttled");
            } else if (tick == 20) {
                checkEquals(2, isEmptyCalls.get(), "tick 20 must evaluate fast path again");
            }
        }
        checkEquals(21, tickCountField.getInt(subscribers), "tickCount must advance to 21");
    }

    private static void testKeepAliveListenerHandoff() {
        KeepAlive original = new KeepAlive();
        original.lastKeepAliveTx = 123_456_789L;
        original.pendingKeepAlives.add(new KeepAlive.PendingKeepAlive(1_000L, 42L));
        original.pingCalculator1m.update(new KeepAlive.KeepAliveResponse(1_000_000_000L, 1_050_000_000L));
        original.pingCalculator1m.update(new KeepAlive.KeepAliveResponse(2_000_000_000L, 2_070_000_000L));
        original.pingCalculator5s.update(new KeepAlive.KeepAliveResponse(2_000_000_000L, 2_040_000_000L));

        KeepAlive copy = original.copyForListenerHandoff();
        check(copy != original, "copyForListenerHandoff must return a distinct KeepAlive instance");
        checkEquals(123_456_789L, copy.lastKeepAliveTx, "lastKeepAliveTx preserved");
        check(copy.pendingKeepAlives.isEmpty(), "copied pendingKeepAlives must be cleared");
        checkEquals(1, original.pendingKeepAlives.size(), "original pendingKeepAlives untouched");

        checkEquals(60_000_000L, copy.pingCalculator1m.getAvgLatencyNS(), "1m average latency preserved");
        checkEquals(new LongArrayList(new long[]{50_000_000L, 70_000_000L}), copy.pingCalculator1m.getAllNS(), "1m ping history preserved");
        checkEquals(40_000_000L, copy.pingCalculator5s.getAvgLatencyNS(), "5s average latency preserved");
        checkEquals(new LongArrayList(new long[]{40_000_000L}), copy.pingCalculator5s.getAllNS(), "5s ping history preserved");

        // Mutate original and copy independently to verify full isolation.
        original.lastKeepAliveTx = 999L;
        original.pendingKeepAlives.add(new KeepAlive.PendingKeepAlive(2_000L, 99L));
        original.pingCalculator1m.update(new KeepAlive.KeepAliveResponse(3_000_000_000L, 3_180_000_000L));
        copy.pingCalculator5s.update(new KeepAlive.KeepAliveResponse(3_000_000_000L, 3_100_000_000L));

        checkEquals(123_456_789L, copy.lastKeepAliveTx, "copy lastKeepAliveTx isolated from original mutation");
        check(copy.pendingKeepAlives.isEmpty(), "copy pendingKeepAlives isolated from original mutation");
        checkEquals(100_000_000L, original.pingCalculator1m.getAvgLatencyNS(), "original 1m average updated");
        checkEquals(60_000_000L, copy.pingCalculator1m.getAvgLatencyNS(), "copy 1m average isolated");
        checkEquals(new LongArrayList(new long[]{50_000_000L, 70_000_000L}), copy.pingCalculator1m.getAllNS(), "copy 1m history isolated");
        checkEquals(70_000_000L, copy.pingCalculator5s.getAvgLatencyNS(), "copy 5s average updated");
        checkEquals(40_000_000L, original.pingCalculator5s.getAvgLatencyNS(), "original 5s average isolated");
        checkEquals(new LongArrayList(new long[]{40_000_000L}), original.pingCalculator5s.getAllNS(), "original 5s history isolated");
    }

    private static void testServerWaypointManagerLocatorBarDisabled() throws Exception {
        ServerWaypointManager manager = allocateWaypointManager();
        Field enabledField = ServerWaypointManager.class.getDeclaredField("locatorBarEnabled");
        check(
            enabledField.getType() == boolean.class && Modifier.isPublic(enabledField.getModifiers()),
            "ServerWaypointManager.locatorBarEnabled must be public boolean"
        );
        manager.locatorBarEnabled = false;

        Field waypointsField = findField(ServerWaypointManager.class, "waypoints");
        Field playersField = findField(ServerWaypointManager.class, "players");
        Field connectionsField = findField(ServerWaypointManager.class, "connections");
        Set<?> waypoints = (Set<?>) waypointsField.get(manager);
        Set<?> players = (Set<?>) playersField.get(manager);
        Table<?, ?, ?> connections = (Table<?, ?, ?>) connectionsField.get(manager);

        WaypointTransmitter strictTransmitter = (WaypointTransmitter) Proxy.newProxyInstance(
            WaypointTransmitter.class.getClassLoader(),
            new Class<?>[]{WaypointTransmitter.class},
            (proxy, method, methodArgs) -> {
                if ("equals".equals(method.getName())) {
                    return proxy == methodArgs[0];
                }
                if ("hashCode".equals(method.getName())) {
                    return System.identityHashCode(proxy);
                }
                if ("toString".equals(method.getName())) {
                    return "StrictStubWaypointTransmitter";
                }
                throw new AssertionError("Disabled locator bar must not invoke WaypointTransmitter." + method.getName());
            }
        );
        ServerPlayer stubPlayer = (ServerPlayer) UNSAFE.allocateInstance(ServerPlayer.class);
        findField(Entity.class, "id").setInt(stubPlayer, 4242);
        findField(net.minecraft.world.entity.LivingEntity.class, "attributes").set(
            stubPlayer,
            new net.minecraft.world.entity.ai.attributes.AttributeMap(Player.createAttributes().build())
        );

        manager.trackWaypoint(strictTransmitter);
        manager.updateWaypoint(strictTransmitter);
        manager.addPlayer(stubPlayer);
        manager.updatePlayer(stubPlayer);
        manager.remakeConnections(strictTransmitter);
        manager.breakAllConnections();

        boolean isBackported = false;
        try {
            ServerWaypointManager.class.getDeclaredConstructor();
            isBackported = true;
        } catch (NoSuchMethodException ignored) {
        }
        if (isBackported) {
            check(waypoints.isEmpty(), "trackWaypoint must not add entries when locatorBarEnabled == false");
            check(manager.transmitters().isEmpty(), "transmitters() must stay empty when locatorBarEnabled == false");
            check(players.isEmpty(), "addPlayer must not add entries when locatorBarEnabled == false");
        }
        check(connections.isEmpty(), "connections must stay empty when locatorBarEnabled == false");

        Method isEnabledMethod = ServerWaypointManager.class.getDeclaredMethod("isLocatorBarEnabledFor", ServerPlayer.class);
        isEnabledMethod.setAccessible(true);
        Object enabledResult = isEnabledMethod.invoke(Modifier.isStatic(isEnabledMethod.getModifiers()) ? null : manager, stubPlayer);
        checkEquals(Boolean.FALSE, enabledResult, "isLocatorBarEnabledFor must return false when locatorBarEnabled == false");
    }

    private static ServerWaypointManager allocateWaypointManager() throws Exception {
        for (Constructor<?> ctor : ServerWaypointManager.class.getDeclaredConstructors()) {
            if (ctor.getParameterCount() == 0) {
                ctor.setAccessible(true);
                return (ServerWaypointManager) ctor.newInstance();
            }
        }
        // 26.2 constructor requires a live ServerLevel to read GameRules.LOCATOR_BAR.
        ServerWaypointManager manager = (ServerWaypointManager) UNSAFE.allocateInstance(ServerWaypointManager.class);
        findField(ServerWaypointManager.class, "waypoints").set(manager, new HashSet<>());
        findField(ServerWaypointManager.class, "players").set(manager, new HashSet<>());
        findField(ServerWaypointManager.class, "connections").set(manager, HashBasedTable.create());
        return manager;
    }

    private static List<StubTicker> makeTickers(int count, String prefix) {
        List<StubTicker> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(new StubTicker(prefix, i));
        }
        return list;
    }

    private static void assertExactIdentityOrder(BlockEntityTickersList actual, List<? extends TickingBlockEntity> expected, String label) {
        checkEquals(expected.size(), actual.size(), label + " size");
        for (int i = 0; i < expected.size(); i++) {
            checkSame(expected.get(i), actual.get(i), label + " element[" + i + "]");
        }
    }

    private static void assertTrailingNulls(Field backingField, BlockEntityTickersList list, int expectedSize, String label) throws Exception {
        Object[] backing = (Object[]) backingField.get(list);
        for (int i = expectedSize; i < backing.length; i++) {
            check(backing[i] == null, label + ": trailing slot [" + i + "] must be null");
        }
    }

    private static void assertPendingStateReset(
        Field toRemoveField,
        Field minRemovalField,
        Field lastAddedField,
        Field isSortedField,
        BlockEntityTickersList list,
        String label
    ) throws Exception {
        IntArrayList toRemove = (IntArrayList) toRemoveField.get(list);
        check(toRemove.isEmpty(), label + ": toRemove must be empty");
        checkEquals(Integer.MAX_VALUE, minRemovalField.getInt(list), label + ": minRemovalIndex must be Integer.MAX_VALUE");
        checkEquals(-1, lastAddedField.getInt(list), label + ": lastAddedRemoveIndex must be -1");
        check(isSortedField.getBoolean(list), label + ": isSorted must be true");
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // Walk superclass hierarchy.
            }
        }
        throw new NoSuchFieldException(type.getName() + "#" + name);
    }

    private static Unsafe lookupUnsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static Object defaultValue(Class<?> returnType) {
        if (!returnType.isPrimitive() || returnType == void.class) {
            return null;
        }
        if (returnType == boolean.class) {
            return false;
        }
        if (returnType == byte.class) {
            return (byte) 0;
        }
        if (returnType == short.class) {
            return (short) 0;
        }
        if (returnType == char.class) {
            return (char) 0;
        }
        if (returnType == int.class) {
            return 0;
        }
        if (returnType == long.class) {
            return 0L;
        }
        if (returnType == float.class) {
            return 0.0F;
        }
        return 0.0D;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void checkEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + ": expected=" + expected + " actual=" + actual);
        }
    }

    private static void checkSame(Object expected, Object actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected=" + expected + " actual=" + actual);
        }
    }

    private static class StubTicker implements TickingBlockEntity {
        private final String type;
        private final BlockPos pos;

        StubTicker(String type, int id) {
            this.type = type;
            this.pos = new BlockPos(id, 64, 0);
        }

        @Override
        public void tick() {
        }

        @Override
        public boolean isRemoved() {
            return false;
        }

        @Override
        public BlockPos getPos() {
            return this.pos;
        }

        @Override
        public String getType() {
            return this.type;
        }

        @Override
        public String toString() {
            return this.type + "#" + this.pos.getX();
        }
    }

    private static final class EqualStubTicker extends StubTicker {
        private final int identity;

        EqualStubTicker(String type, int identity) {
            super(type, 0);
            this.identity = identity;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof EqualStubTicker;
        }

        @Override
        public int hashCode() {
            return 42;
        }

        @Override
        public String toString() {
            return "EqualStubTicker#" + this.identity;
        }
    }
}
