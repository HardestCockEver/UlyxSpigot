package co.aikar.timings;

import co.aikar.util.JSONUtil;
import co.aikar.util.LoadingMap;
import co.aikar.util.MRUMapCache;
import com.google.common.base.Function;
import com.google.common.collect.Sets;
import java.lang.management.ManagementFactory;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public class TimingHistory {
    public static long lastMinuteTime;
    public static long timedTicks;
    public static long playerTicks;
    public static long entityTicks;
    public static long tileEntityTicks;
    public static long activatedEntityTicks;
    private static int worldIdPool = 1;
    static Map<String, Integer> worldMap = LoadingMap.newHashMap(new Function<String, Integer>() {
        @NotNull
        public Integer apply(@Nullable String input) {
            return TimingHistory.worldIdPool++;
        }
    });
    private final long endTime;
    private final long startTime;
    private final long totalTicks;
    private final long totalTime;
    private final TimingHistory.MinuteReport[] minuteReports;
    private final TimingHistoryEntry[] entries;
    final Set<Material> tileEntityTypeSet = Sets.newHashSet();
    final Set<EntityType> entityTypeSet = Sets.newHashSet();
    private final Map<Object, Object> worlds;

    TimingHistory() {
        this.endTime = System.currentTimeMillis() / 1000L;
        this.startTime = TimingsManager.historyStart / 1000L;
        if (timedTicks % 1200L == 0L && !TimingsManager.MINUTE_REPORTS.isEmpty()) {
            this.minuteReports = TimingsManager.MINUTE_REPORTS.toArray(new TimingHistory.MinuteReport[TimingsManager.MINUTE_REPORTS.size()]);
        } else {
            this.minuteReports = TimingsManager.MINUTE_REPORTS.toArray(new TimingHistory.MinuteReport[TimingsManager.MINUTE_REPORTS.size() + 1]);
            this.minuteReports[this.minuteReports.length - 1] = new TimingHistory.MinuteReport();
        }

        long ticks = 0L;

        for (TimingHistory.MinuteReport mp : this.minuteReports) {
            ticks += mp.ticksRecord.timed;
        }

        this.totalTicks = ticks;
        this.totalTime = TimingsManager.FULL_SERVER_TICK.record.getTotalTime();
        this.entries = new TimingHistoryEntry[TimingsManager.HANDLERS.size()];
        int i = 0;

        for (TimingHandler handler : TimingsManager.HANDLERS) {
            this.entries[i++] = new TimingHistoryEntry(handler);
        }

        this.worlds = JSONUtil.toObjectMapper(
            Bukkit.getWorlds(),
            new Function<World, JSONUtil.JSONPair>() {
                @NotNull
                public JSONUtil.JSONPair apply(World world) {
                    Map<TimingHistory.RegionData.RegionId, TimingHistory.RegionData> regions = LoadingMap.newHashMap(TimingHistory.RegionData.LOADER);

                    for (Chunk chunk : world.getLoadedChunks()) {
                        TimingHistory.RegionData data = regions.get(new TimingHistory.RegionData.RegionId(chunk.getX(), chunk.getZ()));

                        for (Entity entity : chunk.getEntities()) {
                            if (entity == null) {
                                Bukkit.getLogger().warning("Null entity detected in chunk at position x: " + chunk.getX() + ", z: " + chunk.getZ());
                            } else {
                                data.entityCounts.get(entity.getType()).increment();
                            }
                        }

                        for (BlockState tileEntity : chunk.getTileEntities(false)) {
                            if (tileEntity == null) {
                                Bukkit.getLogger().warning("Null tileentity detected in chunk at position x: " + chunk.getX() + ", z: " + chunk.getZ());
                            } else {
                                data.tileEntityCounts.get(tileEntity.getBlock().getType()).increment();
                            }
                        }
                    }

                    return JSONUtil.pair(
                        TimingHistory.worldMap.get(world.getName()).intValue(),
                        JSONUtil.toArrayMapper(
                            regions.values(),
                            new Function<TimingHistory.RegionData, Object>() {
                                @NotNull
                                public Object apply(TimingHistory.RegionData input) {
                                    return JSONUtil.toArray(
                                        input.regionId.x,
                                        input.regionId.z,
                                        JSONUtil.toObjectMapper(
                                            input.entityCounts.entrySet(), new Function<Entry<EntityType, TimingHistory.Counter>, JSONUtil.JSONPair>() {
                                                @NotNull
                                                public JSONUtil.JSONPair apply(Entry<EntityType, TimingHistory.Counter> entry) {
                                                    TimingHistory.this.entityTypeSet.add(entry.getKey());
                                                    return JSONUtil.pair(String.valueOf(entry.getKey().ordinal()), entry.getValue().count());
                                                }
                                            }
                                        ),
                                        JSONUtil.toObjectMapper(input.tileEntityCounts.entrySet(), entry -> {
                                            TimingHistory.this.tileEntityTypeSet.add((Material)entry.getKey());
                                            return JSONUtil.pair(
                                                String.valueOf(((Material)entry.getKey()).ordinal()), ((TimingHistory.Counter)entry.getValue()).count()
                                            );
                                        })
                                    );
                                }
                            }
                        )
                    );
                }
            }
        );
    }

    static void resetTicks(boolean fullReset) {
        if (fullReset) {
            timedTicks = 0L;
        }

        lastMinuteTime = System.nanoTime();
        playerTicks = 0L;
        tileEntityTicks = 0L;
        entityTicks = 0L;
        activatedEntityTicks = 0L;
    }

    @NotNull
    Object export() {
        return JSONUtil.createObject(
            JSONUtil.pair("s", this.startTime),
            JSONUtil.pair("e", this.endTime),
            JSONUtil.pair("tk", this.totalTicks),
            JSONUtil.pair("tm", this.totalTime),
            JSONUtil.pair("w", this.worlds),
            JSONUtil.pair("h", JSONUtil.toArrayMapper(this.entries, new Function<TimingHistoryEntry, Object>() {
                @Nullable
                public Object apply(TimingHistoryEntry entry) {
                    TimingData record = entry.data;
                    return !record.hasData() ? null : entry.export();
                }
            })),
            JSONUtil.pair("mp", JSONUtil.toArrayMapper(this.minuteReports, new Function<TimingHistory.MinuteReport, Object>() {
                @NotNull
                public Object apply(TimingHistory.MinuteReport input) {
                    return input.export();
                }
            }))
        );
    }

    private static class Counter {
        private int count = 0;

        public int increment() {
            return ++this.count;
        }

        public int count() {
            return this.count;
        }
    }

    static class MinuteReport {
        final long time = System.currentTimeMillis() / 1000L;
        final TimingHistory.TicksRecord ticksRecord = new TimingHistory.TicksRecord();
        final TimingHistory.PingRecord pingRecord = new TimingHistory.PingRecord();
        final TimingData fst = TimingsManager.FULL_SERVER_TICK.minuteData.clone();
        final double tps = 1.0E9 / (System.nanoTime() - TimingHistory.lastMinuteTime) * this.ticksRecord.timed;
        final double usedMemory = TimingsManager.FULL_SERVER_TICK.avgUsedMemory;
        final double freeMemory = TimingsManager.FULL_SERVER_TICK.avgFreeMemory;
        final double loadAvg = ManagementFactory.getOperatingSystemMXBean().getSystemLoadAverage();

        @NotNull
        List<Object> export() {
            return JSONUtil.toArray(
                this.time,
                Math.round(this.tps * 100.0) / 100.0,
                Math.round(this.pingRecord.avg * 100.0) / 100.0,
                this.fst.export(),
                JSONUtil.toArray(
                    this.ticksRecord.timed, this.ticksRecord.player, this.ticksRecord.entity, this.ticksRecord.activatedEntity, this.ticksRecord.tileEntity
                ),
                this.usedMemory,
                this.freeMemory,
                this.loadAvg
            );
        }
    }

    private static class PingRecord {
        final double avg;

        PingRecord() {
            Collection<? extends Player> onlinePlayers = Bukkit.getOnlinePlayers();
            int totalPing = 0;

            for (Player player : onlinePlayers) {
                totalPing += player.spigot().getPing();
            }

            this.avg = onlinePlayers.isEmpty() ? 0.0 : totalPing / onlinePlayers.size();
        }
    }

    static class RegionData {
        final TimingHistory.RegionData.RegionId regionId;
        static Function<TimingHistory.RegionData.RegionId, TimingHistory.RegionData> LOADER = new Function<TimingHistory.RegionData.RegionId, TimingHistory.RegionData>() {
            @NotNull
            public TimingHistory.RegionData apply(@NotNull TimingHistory.RegionData.RegionId id) {
                return new TimingHistory.RegionData(id);
            }
        };
        final Map<EntityType, TimingHistory.Counter> entityCounts = MRUMapCache.of(
            LoadingMap.of(new EnumMap<>(EntityType.class), k -> new TimingHistory.Counter())
        );
        final Map<Material, TimingHistory.Counter> tileEntityCounts = MRUMapCache.of(
            LoadingMap.of(new EnumMap<>(Material.class), k -> new TimingHistory.Counter())
        );

        RegionData(@NotNull TimingHistory.RegionData.RegionId id) {
            this.regionId = id;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            } else if (o != null && this.getClass() == o.getClass()) {
                TimingHistory.RegionData that = (TimingHistory.RegionData)o;
                return this.regionId.equals(that.regionId);
            } else {
                return false;
            }
        }

        @Override
        public int hashCode() {
            return this.regionId.hashCode();
        }

        static class RegionId {
            final int x;
            final int z;
            final long regionId;

            RegionId(int x, int z) {
                this.x = x >> 5 << 5;
                this.z = z >> 5 << 5;
                this.regionId = ((long)this.x << 32) + (this.z >> 5 << 5) - -2147483648L;
            }

            @Override
            public boolean equals(Object o) {
                if (this == o) {
                    return true;
                } else if (o != null && this.getClass() == o.getClass()) {
                    TimingHistory.RegionData.RegionId regionId1 = (TimingHistory.RegionData.RegionId)o;
                    return this.regionId == regionId1.regionId;
                } else {
                    return false;
                }
            }

            @Override
            public int hashCode() {
                return (int)(this.regionId ^ this.regionId >>> 32);
            }
        }
    }

    private static class TicksRecord {
        final long timed = TimingHistory.timedTicks - TimingsManager.MINUTE_REPORTS.size() * 1200;
        final long player = TimingHistory.playerTicks;
        final long entity = TimingHistory.entityTicks;
        final long tileEntity = TimingHistory.tileEntityTicks;
        final long activatedEntity = TimingHistory.activatedEntityTicks;

        TicksRecord() {
        }
    }
}
