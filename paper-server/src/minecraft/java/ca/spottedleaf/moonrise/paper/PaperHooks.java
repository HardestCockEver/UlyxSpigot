package ca.spottedleaf.moonrise.paper;

import ca.spottedleaf.dataconverter.minecraft.MCDataConverter;
import ca.spottedleaf.dataconverter.minecraft.datatypes.MCTypeRegistry;
import ca.spottedleaf.moonrise.common.PlatformHooks;
import ca.spottedleaf.moonrise.paper.util.BaseChunkSystemHooks;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.DSL.TypeReference;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Dynamic;
import io.papermc.paper.configuration.GlobalConfiguration;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.ProblemReporter.ScopedCollector;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import org.bukkit.event.entity.EntityRemoveEvent.Cause;
import org.slf4j.Logger;
import org.spigotmc.TrackingRange;

public final class PaperHooks extends BaseChunkSystemHooks implements PlatformHooks {
    private static final Logger LOGGER = LogUtils.getLogger();

    public String getBrand() {
        return "Paper";
    }

    public int getLightEmission(BlockState blockState, BlockGetter world, BlockPos pos) {
        return blockState.getLightEmission();
    }

    public Predicate<BlockState> maybeHasLightEmission() {
        return state -> state.getLightEmission() != 0;
    }

    public boolean hasCurrentlyLoadingChunk() {
        return false;
    }

    public LevelChunk getCurrentlyLoadingChunk(GenerationChunkHolder holder) {
        return null;
    }

    public void setCurrentlyLoading(GenerationChunkHolder holder, LevelChunk levelChunk) {
    }

    public void chunkFullStatusComplete(LevelChunk newChunk, ProtoChunk original) {
    }

    public boolean allowAsyncTicketUpdates() {
        return true;
    }

    public void onChunkHolderTicketChange(ServerLevel world, ChunkHolder holder, int oldLevel, int newLevel) {
    }

    public void chunkUnloadFromWorld(LevelChunk chunk) {
    }

    public void chunkSyncSave(ServerLevel world, ChunkAccess chunk, SerializableChunkData data) {
    }

    public void onChunkWatch(ServerLevel world, LevelChunk chunk, ServerPlayer player) {
    }

    public void onChunkUnWatch(ServerLevel world, ChunkPos chunk, ServerPlayer player) {
    }

    public void addToGetEntities(Level world, Entity entity, AABB boundingBox, Predicate<? super Entity> predicate, List<Entity> into) {
        Collection<EnderDragonPart> parts = world.dragonParts();
        if (!parts.isEmpty()) {
            for (EnderDragonPart part : parts) {
                if (part != entity && part.getBoundingBox().intersects(boundingBox) && (predicate == null || predicate.test(part))) {
                    into.add(part);
                }
            }
        }
    }

    public <T extends Entity> void addToGetEntities(
        Level world, EntityTypeTest<Entity, T> entityTypeTest, AABB boundingBox, Predicate<? super T> predicate, List<? super T> into, int maxCount
    ) {
        if (into.size() < maxCount) {
            Collection<EnderDragonPart> parts = world.dragonParts();
            if (!parts.isEmpty()) {
                for (EnderDragonPart part : parts) {
                    if (part.getBoundingBox().intersects(boundingBox)) {
                        T casted = (T)entityTypeTest.tryCast(part);
                        if (casted != null && (predicate == null || predicate.test(casted))) {
                            into.add(casted);
                            if (into.size() >= maxCount) {
                                break;
                            }
                        }
                    }
                }
            }
        }
    }

    public void entityMove(Entity entity, long oldSection, long newSection) {
    }

    public boolean screenEntity(ServerLevel world, Entity entity, boolean fromDisk, boolean event) {
        return true;
    }

    public long[] getCounterTypesUncached(TicketType type) {
        return new long[0];
    }

    public boolean configFixMC224294() {
        return true;
    }

    public boolean configAutoConfigSendDistance() {
        return GlobalConfiguration.get().chunkLoadingAdvanced.autoConfigSendDistance;
    }

    public double configPlayerMaxLoadRate() {
        return GlobalConfiguration.get().chunkLoadingBasic.playerMaxChunkLoadRate;
    }

    public double configPlayerMaxGenRate() {
        return GlobalConfiguration.get().chunkLoadingBasic.playerMaxChunkGenerateRate;
    }

    public double configPlayerMaxSendRate() {
        return GlobalConfiguration.get().chunkLoadingBasic.playerMaxChunkSendRate;
    }

    public int configPlayerMaxConcurrentLoads() {
        return GlobalConfiguration.get().chunkLoadingAdvanced.playerMaxConcurrentChunkLoads;
    }

    public int configPlayerMaxConcurrentGens() {
        return GlobalConfiguration.get().chunkLoadingAdvanced.playerMaxConcurrentChunkGenerates;
    }

    public long configAutoSaveInterval(ServerLevel world) {
        return world.paperConfig().chunks.autoSaveInterval.value();
    }

    public int configMaxAutoSavePerTick(ServerLevel world) {
        return world.paperConfig().chunks.maxAutoSaveChunksPerTick;
    }

    public int configMinChunkUnloadCount(ServerLevel world) {
        return 50;
    }

    public double configMinChunkUnloadFraction(ServerLevel world) {
        return 0.05;
    }

    public boolean configFixMC159283() {
        return true;
    }

    public boolean forceNoSave(ChunkAccess chunk) {
        return chunk instanceof LevelChunk levelChunk && levelChunk.mustNotSave;
    }

    public CompoundTag convertNBT(TypeReference type, DataFixer dataFixer, CompoundTag nbt, int fromVersion, int toVersion) {
        if (type == References.PLAYER) {
            return MCDataConverter.convertTag(MCTypeRegistry.PLAYER, nbt, fromVersion, toVersion);
        } else if (type == References.CHUNK) {
            return MCDataConverter.convertTag(MCTypeRegistry.CHUNK, nbt, fromVersion, toVersion);
        } else if (type == References.STRUCTURE) {
            return MCDataConverter.convertTag(MCTypeRegistry.STRUCTURE, nbt, fromVersion, toVersion);
        } else if (type == References.POI_CHUNK) {
            return MCDataConverter.convertTag(MCTypeRegistry.POI_CHUNK, nbt, fromVersion, toVersion);
        } else if (type == References.ENTITY_CHUNK) {
            return MCDataConverter.convertTag(MCTypeRegistry.ENTITY_CHUNK, nbt, fromVersion, toVersion);
        } else if (type == References.ITEM_STACK) {
            return MCDataConverter.convertTag(MCTypeRegistry.ITEM_STACK, nbt, fromVersion, toVersion);
        } else {
            return type != References.ENTITY && type != References.ENTITY_TREE
                ? (CompoundTag)dataFixer.update(type, new Dynamic(NbtOps.INSTANCE, nbt), fromVersion, toVersion).getValue()
                : MCDataConverter.convertTag(MCTypeRegistry.ENTITY, nbt, fromVersion, toVersion);
        }
    }

    public boolean hasMainChunkLoadHook() {
        return false;
    }

    public void mainChunkLoad(ChunkAccess chunk, SerializableChunkData chunkData) {
    }

    public List<Entity> modifySavedEntities(ServerLevel world, int chunkX, int chunkZ, List<Entity> entities) {
        return entities;
    }

    public void unloadEntity(Entity entity) {
        entity.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK, Cause.UNLOAD);
    }

    public void postLoadProtoChunk(ServerLevel world, ProtoChunk chunk) {
        ScopedCollector scopedCollector = new ScopedCollector(chunk.problemPath(), LOGGER);

        try {
            ChunkStatusTasks.postLoadProtoChunk(world, TagValueInput.create(scopedCollector, world.registryAccess(), chunk.getEntities()), chunk.getPos());
        } catch (Throwable var7) {
            try {
                scopedCollector.close();
            } catch (Throwable var6) {
                var7.addSuppressed(var6);
            }

            throw var7;
        }

        scopedCollector.close();
    }

    public int modifyEntityTrackingRange(Entity entity, int currentRange) {
        return TrackingRange.getEntityTrackingRange(entity, currentRange);
    }

    public boolean addTicketForEnderPearls(ServerLevel world) {
        return !world.paperConfig().misc.legacyEnderPearlBehavior;
    }
}
