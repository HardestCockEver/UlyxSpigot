package org.bukkit;

import java.util.Collection;
import java.util.function.Predicate;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.generator.structure.Structure;
import org.bukkit.persistence.PersistentDataHolder;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public interface Chunk extends PersistentDataHolder {
    int getX();

    int getZ();

    default long getChunkKey() {
        return getChunkKey(this.getX(), this.getZ());
    }

    static long getChunkKey(@NotNull Location loc) {
        return getChunkKey((int)Math.floor(loc.getX()) >> 4, (int)Math.floor(loc.getZ()) >> 4);
    }

    static long getChunkKey(int x, int z) {
        return x & 4294967295L | (z & 4294967295L) << 32;
    }

    @NotNull
    World getWorld();

    @NotNull
    Block getBlock(int var1, int var2, int var3);

    @NotNull
    default ChunkSnapshot getChunkSnapshot() {
        return this.getChunkSnapshot(true, false, false);
    }

    @NotNull
    default ChunkSnapshot getChunkSnapshot(boolean includeMaxBlockY, boolean includeBiome, boolean includeBiomeTempRain) {
        return this.getChunkSnapshot(includeMaxBlockY, includeBiome, includeBiomeTempRain, true);
    }

    @NotNull
    ChunkSnapshot getChunkSnapshot(boolean var1, boolean var2, boolean var3, boolean var4);

    boolean isEntitiesLoaded();

    @NotNull
    Entity[] getEntities();

    @NotNull
    default BlockState[] getTileEntities() {
        return this.getTileEntities(true);
    }

    @NotNull
    BlockState[] getTileEntities(boolean var1);

    @NotNull
    Collection<BlockState> getTileEntities(@NotNull Predicate<? super Block> var1, boolean var2);

    boolean isGenerated();

    boolean isLoaded();

    boolean load(boolean var1);

    boolean load();

    boolean unload(boolean var1);

    boolean unload();

    boolean isSlimeChunk();

    boolean isForceLoaded();

    void setForceLoaded(boolean var1);

    boolean addPluginChunkTicket(@NotNull Plugin var1);

    boolean removePluginChunkTicket(@NotNull Plugin var1);

    @NotNull
    Collection<Plugin> getPluginChunkTickets();

    long getInhabitedTime();

    void setInhabitedTime(long var1);

    boolean contains(@NotNull BlockData var1);

    boolean contains(@NotNull Biome var1);

    @NotNull
    Chunk.LoadLevel getLoadLevel();

    @NotNull
    Collection<GeneratedStructure> getStructures();

    @NotNull
    Collection<GeneratedStructure> getStructures(@NotNull Structure var1);

    @NotNull
    Collection<Player> getPlayersSeeingChunk();

    public static enum LoadLevel {
        INACCESSIBLE,
        BORDER,
        TICKING,
        ENTITY_TICKING,
        UNLOADED;
    }
}
