package org.bukkit.craftbukkit;

import com.google.common.base.Preconditions;
import com.google.common.base.Predicates;
import com.mojang.serialization.Codec;
import io.papermc.paper.FeatureHooks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.World;
import org.bukkit.Chunk.LoadLevel;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.craftbukkit.block.CraftBiome;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.generator.structure.Structure;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.Plugin;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class CraftChunk implements Chunk {
    private final ServerLevel level;
    private final int x;
    private final int z;
    private static final PalettedContainer<net.minecraft.world.level.block.state.BlockState> emptyBlockIDs = FeatureHooks.emptyPalettedBlockContainer();
    private static final byte[] FULL_LIGHT = new byte[2048];
    private static final byte[] EMPTY_LIGHT = new byte[2048];

    public CraftChunk(LevelChunk chunk) {
        this.level = chunk.level;
        this.x = chunk.getPos().x;
        this.z = chunk.getPos().z;
    }

    public CraftChunk(ServerLevel level, int x, int z) {
        this.level = level;
        this.x = x;
        this.z = z;
    }

    public World getWorld() {
        return this.level.getWorld();
    }

    public CraftWorld getCraftWorld() {
        return (CraftWorld)this.getWorld();
    }

    public ChunkAccess getHandle(ChunkStatus chunkStatus) {
        LevelChunk full = this.level.getChunkIfLoaded(this.x, this.z);
        if (full != null) {
            return full;
        } else {
            ChunkAccess chunkAccess = this.level.getChunk(this.x, this.z, chunkStatus);
            return (ChunkAccess)(chunkAccess instanceof ImposterProtoChunk extension ? extension.getWrapped() : chunkAccess);
        }
    }

    public int getX() {
        return this.x;
    }

    public int getZ() {
        return this.z;
    }

    @Override
    public String toString() {
        return "CraftChunk{x=" + this.getX() + "z=" + this.getZ() + "}";
    }

    public Block getBlock(int x, int y, int z) {
        validateChunkCoordinates(this.level.getMinY(), this.level.getMaxY(), x, y, z);
        return CraftBlock.at(this.level, new BlockPos(this.x << 4 | x, y, this.z << 4 | z));
    }

    public boolean isEntitiesLoaded() {
        return this.getCraftWorld().getHandle().areEntitiesLoaded(ChunkPos.asLong(this.x, this.z));
    }

    public Entity[] getEntities() {
        return FeatureHooks.getChunkEntities(this.level, this.x, this.z);
    }

    public BlockState[] getTileEntities() {
        return this.getTileEntities(true);
    }

    public BlockState[] getTileEntities(boolean useSnapshot) {
        if (!this.isLoaded()) {
            this.getWorld().getChunkAt(this.x, this.z);
        }

        int index = 0;
        ChunkAccess chunk = this.getHandle(ChunkStatus.FULL);
        BlockState[] states = new BlockState[chunk.blockEntities.size()];

        for (BlockPos pos : chunk.blockEntities.keySet()) {
            states[index++] = CraftBlock.at(this.level, pos).getState(useSnapshot);
        }

        return states;
    }

    public Collection<BlockState> getTileEntities(Predicate<? super Block> blockPredicate, boolean useSnapshot) {
        Preconditions.checkArgument(blockPredicate != null, "blockPredicate cannot be null");
        if (!this.isLoaded()) {
            this.getWorld().getChunkAt(this.x, this.z);
        }

        ChunkAccess chunk = this.getHandle(ChunkStatus.FULL);
        List<BlockState> states = new ArrayList<>();

        for (BlockPos pos : chunk.blockEntities.keySet()) {
            Block block = CraftBlock.at(this.level, pos);
            if (blockPredicate.test(block)) {
                states.add(block.getState(useSnapshot));
            }
        }

        return states;
    }

    public boolean isGenerated() {
        ChunkAccess chunk = this.getHandle(ChunkStatus.EMPTY);
        return chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL);
    }

    public boolean isLoaded() {
        return this.getWorld().isChunkLoaded(this);
    }

    public boolean load() {
        return this.getWorld().loadChunk(this.getX(), this.getZ(), true);
    }

    public boolean load(boolean generate) {
        return this.getWorld().loadChunk(this.getX(), this.getZ(), generate);
    }

    public boolean unload() {
        return this.getWorld().unloadChunk(this.getX(), this.getZ());
    }

    public boolean isSlimeChunk() {
        long ulyxSlimeSeed = UlyxConfig.isFixesUseSecureSeedLogic() ? BiomeManager.obfuscateSeed(this.getWorld().getSeed()) : this.getWorld().getSeed();
        return this.level.paperConfig().entities.spawning.allChunksAreSlimeChunks
            || WorldgenRandom.seedSlimeChunk(this.getX(), this.getZ(), ulyxSlimeSeed, this.level.spigotConfig.slimeSeed).nextInt(10) == 0;
    }

    public boolean unload(boolean save) {
        return this.getWorld().unloadChunk(this.getX(), this.getZ(), save);
    }

    public boolean isForceLoaded() {
        return this.getWorld().isChunkForceLoaded(this.getX(), this.getZ());
    }

    public void setForceLoaded(boolean forced) {
        this.getWorld().setChunkForceLoaded(this.getX(), this.getZ(), forced);
    }

    public boolean addPluginChunkTicket(Plugin plugin) {
        return this.getWorld().addPluginChunkTicket(this.getX(), this.getZ(), plugin);
    }

    public boolean removePluginChunkTicket(Plugin plugin) {
        return this.getWorld().removePluginChunkTicket(this.getX(), this.getZ(), plugin);
    }

    public Collection<Plugin> getPluginChunkTickets() {
        return this.getWorld().getPluginChunkTickets(this.getX(), this.getZ());
    }

    public long getInhabitedTime() {
        return this.getHandle(ChunkStatus.EMPTY).getInhabitedTime();
    }

    public void setInhabitedTime(long ticks) {
        Preconditions.checkArgument(ticks >= 0L, "ticks cannot be negative");
        this.getHandle(ChunkStatus.STRUCTURE_STARTS).setInhabitedTime(ticks);
    }

    public boolean contains(BlockData block) {
        Preconditions.checkArgument(block != null, "Block cannot be null");
        Predicate<net.minecraft.world.level.block.state.BlockState> filter = Predicates.equalTo(((CraftBlockData)block).getState());

        for (LevelChunkSection section : this.getHandle(ChunkStatus.FULL).getSections()) {
            if (section != null && section.getStates().maybeHas(filter)) {
                return true;
            }
        }

        return false;
    }

    public boolean contains(org.bukkit.block.Biome biome) {
        Preconditions.checkArgument(biome != null, "Biome cannot be null");
        ChunkAccess chunk = this.getHandle(ChunkStatus.BIOMES);
        Predicate<Holder<Biome>> filter = Predicates.equalTo(CraftBiome.bukkitToMinecraftHolder(biome));

        for (LevelChunkSection section : chunk.getSections()) {
            if (section != null && section.getBiomes().maybeHas(filter)) {
                return true;
            }
        }

        return false;
    }

    public ChunkSnapshot getChunkSnapshot(boolean includeMaxBlockY, boolean includeBiome, boolean includeBiomeTempRain, boolean includeLightData) {
        ChunkAccess chunk = this.getHandle(ChunkStatus.FULL);
        LevelChunkSection[] cs = chunk.getSections();
        PalettedContainer[] sectionBlockIDs = new PalettedContainer[cs.length];
        byte[][] sectionSkyLights = includeLightData ? new byte[cs.length][] : null;
        byte[][] sectionEmitLights = includeLightData ? new byte[cs.length][] : null;
        boolean[] sectionEmpty = new boolean[cs.length];
        PalettedContainerRO<Holder<Biome>>[] biome = !includeBiome && !includeBiomeTempRain ? null : new PalettedContainer[cs.length];

        for (int i = 0; i < cs.length; i++) {
            sectionEmpty[i] = cs[i].hasOnlyAir();
            if (!sectionEmpty[i]) {
                sectionBlockIDs[i] = cs[i].getStates().copy();
            } else {
                sectionBlockIDs[i] = emptyBlockIDs;
            }

            if (includeLightData) {
                LevelLightEngine lightEngine = this.level.getLightEngine();
                DataLayer skyLightArray = lightEngine.getLayerListener(LightLayer.SKY)
                    .getDataLayerData(SectionPos.of(this.x, chunk.getSectionYFromSectionIndex(i), this.z));
                if (skyLightArray == null) {
                    sectionSkyLights[i] = this.level.dimensionType().hasSkyLight() ? FULL_LIGHT : EMPTY_LIGHT;
                } else {
                    sectionSkyLights[i] = new byte[2048];
                    System.arraycopy(skyLightArray.getData(), 0, sectionSkyLights[i], 0, 2048);
                }

                DataLayer emitLightArray = lightEngine.getLayerListener(LightLayer.BLOCK)
                    .getDataLayerData(SectionPos.of(this.x, chunk.getSectionYFromSectionIndex(i), this.z));
                if (emitLightArray == null) {
                    sectionEmitLights[i] = EMPTY_LIGHT;
                } else {
                    sectionEmitLights[i] = new byte[2048];
                    System.arraycopy(emitLightArray.getData(), 0, sectionEmitLights[i], 0, 2048);
                }
            }

            if (biome != null) {
                biome[i] = cs[i].getBiomes().copy();
            }
        }

        Heightmap heightmap = null;
        if (includeMaxBlockY) {
            heightmap = new Heightmap(chunk, Types.MOTION_BLOCKING);
            heightmap.setRawData(chunk, Types.MOTION_BLOCKING, ((Heightmap)chunk.heightmaps.get(Types.MOTION_BLOCKING)).getRawData());
        }

        World world = this.getWorld();
        return new CraftChunkSnapshot(
            this.getX(),
            this.getZ(),
            chunk.getMinY(),
            chunk.getMaxY(),
            world.getSeaLevel(),
            world.getName(),
            world.getFullTime(),
            sectionBlockIDs,
            sectionSkyLights,
            sectionEmitLights,
            sectionEmpty,
            heightmap,
            biome
        );
    }

    public PersistentDataContainer getPersistentDataContainer() {
        return this.getHandle(ChunkStatus.STRUCTURE_STARTS).persistentDataContainer;
    }

    public LoadLevel getLoadLevel() {
        LevelChunk chunk = this.level.getChunkIfLoaded(this.getX(), this.getZ());
        return chunk == null ? LoadLevel.UNLOADED : LoadLevel.values()[chunk.getFullStatus().ordinal()];
    }

    public Collection<GeneratedStructure> getStructures() {
        return this.getCraftWorld().getStructures(this.getX(), this.getZ());
    }

    public Collection<GeneratedStructure> getStructures(Structure structure) {
        return this.getCraftWorld().getStructures(this.getX(), this.getZ(), structure);
    }

    public Collection<Player> getPlayersSeeingChunk() {
        return this.getWorld().getPlayersSeeingChunk(this);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        } else if (o != null && this.getClass() == o.getClass()) {
            CraftChunk that = (CraftChunk)o;
            if (this.x != that.x) {
                return false;
            } else {
                return this.z != that.z ? false : this.level.equals(that.level);
            }
        } else {
            return false;
        }
    }

    @Override
    public int hashCode() {
        int result = this.level.hashCode();
        result = 31 * result + this.x;
        return 31 * result + this.z;
    }

    public static ChunkSnapshot getEmptyChunkSnapshot(int x, int z, CraftWorld world, boolean includeBiome, boolean includeBiomeTempRain) {
        ChunkAccess actual = world.getHandle().getChunk(x, z, !includeBiome && !includeBiomeTempRain ? ChunkStatus.EMPTY : ChunkStatus.BIOMES);
        int hSection = actual.getSectionsCount();
        PalettedContainer[] blockIDs = new PalettedContainer[hSection];
        byte[][] skyLight = new byte[hSection][];
        byte[][] emitLight = new byte[hSection][];
        boolean[] empty = new boolean[hSection];
        PalettedContainer<Holder<Biome>>[] biome = !includeBiome && !includeBiomeTempRain ? null : new PalettedContainer[hSection];
        Codec<PalettedContainerRO<Holder<Biome>>> biomeCodec = world.getHandle().palettedContainerFactory().biomeContainerCodec();

        for (int i = 0; i < hSection; i++) {
            blockIDs[i] = emptyBlockIDs;
            skyLight[i] = world.getHandle().dimensionType().hasSkyLight() ? FULL_LIGHT : EMPTY_LIGHT;
            emitLight[i] = EMPTY_LIGHT;
            empty[i] = true;
            if (biome != null) {
                biome[i] = (PalettedContainer<Holder<Biome>>)biomeCodec.parse(
                        NbtOps.INSTANCE, (Tag)biomeCodec.encodeStart(NbtOps.INSTANCE, actual.getSection(i).getBiomes()).getOrThrow()
                    )
                    .getOrThrow(SerializableChunkData.ChunkReadException::new);
            }
        }

        return new CraftChunkSnapshot(
            x,
            z,
            world.getMinHeight(),
            world.getMaxY(),
            world.getSeaLevel(),
            world.getName(),
            world.getFullTime(),
            blockIDs,
            skyLight,
            emitLight,
            empty,
            new Heightmap(actual, Types.MOTION_BLOCKING),
            biome
        );
    }

    static void validateChunkCoordinates(int minY, int maxY, int x, int y, int z) {
        Preconditions.checkArgument(0 <= x && x <= 15, "x out of range (expected 0-15, got %s)", x);
        Preconditions.checkArgument(minY <= y && y <= maxY, "y out of range (expected %s-%s, got %s)", minY, maxY, y);
        Preconditions.checkArgument(0 <= z && z <= 15, "z out of range (expected 0-15, got %s)", z);
    }

    static {
        Arrays.fill(FULL_LIGHT, (byte)-1);
    }
}
