package net.minecraft.stats;

import com.google.common.collect.Sets;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonIOException;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.datafixers.DataFixer;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.game.ClientboundAwardStatsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FileUtil;
import net.minecraft.util.StrictJsonParser;
import net.minecraft.util.Util;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.spigotmc.SpigotConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class ServerStatsCounter extends StatsCounter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Codec<Map<Stat<?>, Integer>> STATS_CODEC = Codec.dispatchedMap(
            BuiltInRegistries.STAT_TYPE.byNameCodec(), Util.memoize(ServerStatsCounter::createTypedStatsCodec)
        )
        .xmap(map -> {
            Map<Stat<?>, Integer> map1 = new HashMap<>();
            map.forEach((statType, map2) -> map1.putAll((Map<? extends Stat<?>, ? extends Integer>)map2));
            return map1;
        }, map -> map.entrySet().stream().collect(Collectors.groupingBy(entry -> ((Stat)entry.getKey()).getType(), Util.toMap())));
    private final Path file;
    private final Set<Stat<?>> dirty = Sets.newHashSet();

    private static <T> Codec<Map<Stat<?>, Integer>> createTypedStatsCodec(StatType<T> type) {
        Codec<T> codec = type.getRegistry().byNameCodec();
        Codec<Stat<?>> codec1 = codec.flatComapMap(
            type::get,
            stat -> stat.getType() == type
                ? DataResult.success((T)stat.getValue())
                : DataResult.error(() -> "Expected type " + type + ", but got " + stat.getType())
        );
        return Codec.unboundedMap(codec1, Codec.INT);
    }

    public ServerStatsCounter(MinecraftServer server, Path file) {
        this.file = file;
        if (Files.isRegularFile(file)) {
            try (Reader bufferedReader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                JsonElement jsonElement = StrictJsonParser.parse(bufferedReader);
                this.parse(server.getFixerUpper(), jsonElement);
            } catch (IOException var8) {
                LOGGER.error("Couldn't read statistics file {}", file, var8);
            } catch (JsonParseException var91) {
                LOGGER.error("Couldn't parse statistics file {}", file, var91);
            }
        }

        for (Entry<Identifier, Integer> entry : SpigotConfig.forcedStats.entrySet()) {
            Stat<Identifier> wrapper = Stats.CUSTOM.get((Identifier)Objects.requireNonNull((Identifier)BuiltInRegistries.CUSTOM_STAT.getValue(entry.getKey())));
            super.stats.put(wrapper, entry.getValue());
        }
    }

    public void save() {
        if (!SpigotConfig.disableStatSaving && !UlyxConfig.isBehaviorDisablePlayerStats()) {
            try {
                FileUtil.createDirectoriesSafe(this.file.getParent());

                try (Writer bufferedWriter = Files.newBufferedWriter(this.file, StandardCharsets.UTF_8)) {
                    GSON.toJson(this.toJson(), GSON.newJsonWriter(bufferedWriter));
                }
            } catch (IOException | JsonIOException var61) {
                LOGGER.error("Couldn't save stats to {}", this.file, var61);
            }
        }
    }

    public void setValue(Player player, Stat<?> stat, int value) {
        if (!SpigotConfig.disableStatSaving && !UlyxConfig.isBehaviorDisablePlayerStats()) {
            if (stat.getType() != Stats.CUSTOM || !(stat.getValue() instanceof Identifier key && SpigotConfig.forcedStats.get(key) != null)) {
                super.setValue(player, stat, value);
                // REQUEST_STATS can arrive on any tick. The set coalesces repeated writes until then.
                this.dirty.add(stat);
            }
        }
    }

    private Set<Stat<?>> getDirty() {
        Set<Stat<?>> set = Sets.newHashSet(this.dirty);
        this.dirty.clear();
        return set;
    }

    public void parse(DataFixer fixerUpper, JsonElement json) {
        Dynamic<JsonElement> dynamic = new Dynamic(JsonOps.INSTANCE, json);
        dynamic = DataFixTypes.STATS.updateToCurrentVersion(fixerUpper, dynamic, NbtUtils.getDataVersion(dynamic, 1343));
        super.stats
            .putAll(
                STATS_CODEC.parse(dynamic.get("stats").orElseEmptyMap())
                    .resultOrPartial(string -> LOGGER.error("Failed to parse statistics for {}: {}", this.file, string))
                    .orElse(Map.of())
            );
    }

    protected JsonElement toJson() {
        JsonObject jsonObject = new JsonObject();
        jsonObject.add("stats", (JsonElement)STATS_CODEC.encodeStart(JsonOps.INSTANCE, super.stats).getOrThrow());
        jsonObject.addProperty("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
        return jsonObject;
    }

    public void markAllDirty() {
        this.dirty.addAll(super.stats.keySet());
    }

    public void sendStats(ServerPlayer player) {
        Object2IntMap<Stat<?>> map = new Object2IntOpenHashMap();

        for (Stat<?> stat : this.getDirty()) {
            map.put(stat, this.getValue(stat));
        }

        player.connection.send(new ClientboundAwardStatsPacket(map));
    }
}
