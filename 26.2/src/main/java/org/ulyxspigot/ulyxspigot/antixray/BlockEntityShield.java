package org.ulyxspigot.ulyxspigot.antixray;

import io.papermc.paper.antixray.ChunkPacketBlockController;
import io.papermc.paper.antixray.ChunkPacketInfo;
import io.papermc.paper.configuration.WorldConfiguration;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

/**
 * Shields fully enclosed underground BlockEntities from leaking via ClientboundLevelChunkPacketData
 * (both inline blockEntitiesData and overflow extraPackets) when Paper's Anti-Xray obfuscates a chunk
 * for a non-bypassed recipient, and triggers ordered BlockState + BlockEntityData reveal updates
 * when an adjacent obscuring block is broken or becomes non-obscuring.
 */
public final class BlockEntityShield {
    public static final List<String> DEFAULT_TYPES = List.of(
        "chest",
        "trapped_chest",
        "barrel",
        "mob_spawner",
        "ender_chest",
        "shulker_box",
        "trial_spawner",
        "vault",
        "hopper",
        "furnace",
        "blast_furnace",
        "smoker"
    );

    private static final int DEFAULT_MAX_BLOCK_HEIGHT = 64;
    private static final Direction[] DIRECTIONS = Direction.values();

    private record ResolvedTypes(Set<String> sourceKeys, Set<BlockEntityType<?>> types) {}

    private static volatile @Nullable ResolvedTypes cachedTypes;

    private BlockEntityShield() {
    }

    public static void invalidateCache() {
        cachedTypes = null;
    }

    /**
     * Returns true only when anti-xray.block-entities.enabled is true AND the chunk packet
     * is actively being obfuscated for this recipient (chunkPacketInfo != null).
     * Players with paper.antixray.bypass (when use-permission is enabled) have chunkPacketInfo == null
     * and therefore receive 100% of block entities unfiltered.
     */
    public static boolean shouldShieldChunk(@Nullable LevelChunk chunk, @Nullable ChunkPacketInfo<BlockState> chunkPacketInfo) {
        return UlyxConfig.isAntiXrayBlockEntitiesEnabled() && chunkPacketInfo != null && chunk != null;
    }

    public static boolean shouldHide(@Nullable LevelChunk chunk, @Nullable BlockEntity blockEntity) {
        if (chunk == null || blockEntity == null || blockEntity.isRemoved()) {
            return false;
        }
        if (!isShieldedType(blockEntity.getType())) {
            return false;
        }
        Level level = chunk.getLevel();
        BlockPos pos = blockEntity.getBlockPos();
        if (pos.getY() >= maxBlockHeight(level)) {
            return false;
        }
        return isFullyEnclosedBySolidBlocks(level, chunk, pos.getX(), pos.getY(), pos.getZ());
    }

    public static boolean isShieldedType(@Nullable BlockEntityType<?> type) {
        if (type == null) {
            return false;
        }
        Set<String> configuredKeys = UlyxConfig.getAntiXrayBlockEntitiesTypeKeys();
        if (configuredKeys.isEmpty()) {
            return false;
        }
        ResolvedTypes resolved = cachedTypes;
        if (resolved == null || resolved.sourceKeys() != configuredKeys) {
            resolved = resolveTypes(configuredKeys);
            cachedTypes = resolved;
        }
        return resolved.types().contains(type);
    }

    private static ResolvedTypes resolveTypes(Set<String> configuredKeys) {
        Set<BlockEntityType<?>> set = Collections.newSetFromMap(new IdentityHashMap<>(configuredKeys.size()));
        for (String key : configuredKeys) {
            Identifier id = Identifier.tryParse(key);
            if (id == null) {
                logger().warning("[UlyxSpigot] Invalid block entity type identifier in anti-xray.block-entities.types: " + key);
                continue;
            }
            Optional<BlockEntityType<?>> entry = BuiltInRegistries.BLOCK_ENTITY_TYPE.getOptional(id);
            if (entry.isPresent()) {
                set.add(entry.get());
            } else {
                logger().warning("[UlyxSpigot] Unknown block entity type in anti-xray.block-entities.types: " + key);
            }
        }
        return new ResolvedTypes(configuredKeys, Collections.unmodifiableSet(set));
    }

    private static Logger logger() {
        Server server = Bukkit.getServer();
        return server != null ? server.getLogger() : Logger.getLogger("UlyxSpigot");
    }

    /**
     * Matches Paper's ChunkPacketBlockControllerAntiXray section-aligned maxBlockHeight boundary.
     */
    public static int maxBlockHeight(@Nullable Level level) {
        WorldConfiguration paperConfig = level != null ? level.paperConfig() : null;
        if (paperConfig != null && paperConfig.anticheat != null && paperConfig.anticheat.antiXray != null) {
            return paperConfig.anticheat.antiXray.maxBlockHeight >> 4 << 4;
        }
        return DEFAULT_MAX_BLOCK_HEIGHT;
    }

    private static boolean lavaObscures(@Nullable Level level) {
        WorldConfiguration paperConfig = level != null ? level.paperConfig() : null;
        return paperConfig != null
            && paperConfig.anticheat != null
            && paperConfig.anticheat.antiXray != null
            && paperConfig.anticheat.antiXray.lavaObscures;
    }

    /**
     * A block face obscures a neighbor only if it is a full opaque solid render cube
     * (never air, glass, leaves, slabs, stairs, chests, signs, banners, spawners, barriers, fluids),
     * or stationary lava when Paper's lava-obscures option is enabled.
     */
    public static boolean isObscuring(@Nullable Level level, @Nullable BlockState state) {
        if (state == null || state.isAir()) {
            return false;
        }
        if (state.isSolidRender()) {
            return true;
        }
        return lavaObscures(level) && state == Blocks.LAVA.defaultBlockState();
    }

    public static boolean isFullyEnclosedBySolidBlocks(@Nullable Level level, LevelChunk centerChunk, int x, int y, int z) {
        for (Direction dir : DIRECTIONS) {
            BlockState neighbor = getBlockStateIfLoaded(
                level,
                centerChunk,
                x + dir.getStepX(),
                y + dir.getStepY(),
                z + dir.getStepZ()
            );
            if (!isObscuring(level, neighbor)) {
                return false;
            }
        }
        return true;
    }

    private static @Nullable BlockState getBlockStateIfLoaded(@Nullable Level level, LevelChunk centerChunk, int x, int y, int z) {
        if (centerChunk.isOutsideBuildHeight(y)) {
            return null;
        }
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        LevelChunk targetChunk;
        if (chunkX == centerChunk.getPos().x() && chunkZ == centerChunk.getPos().z()) {
            targetChunk = centerChunk;
        } else {
            targetChunk = level != null ? level.getChunkIfLoaded(chunkX, chunkZ) : null;
        }
        if (targetChunk == null) {
            return null;
        }
        int sectionIndex = targetChunk.getSectionIndex(y);
        LevelChunkSection[] sections = targetChunk.getSections();
        if (sectionIndex < 0 || sectionIndex >= sections.length) {
            return null;
        }
        LevelChunkSection section = sections[sectionIndex];
        if (section == null || section.hasOnlyAir()) {
            return Blocks.AIR.defaultBlockState();
        }
        return section.getBlockState(x & 15, y & 15, z & 15);
    }

    /**
     * Called after an obscuring block changes to a non-obscuring state and notifies clients.
     * Marks any adjacent shielded BlockEntity below maxBlockHeight as changed on ServerChunkCache,
     * causing ChunkHolder#broadcastChanges to send the BlockState update packet first and
     * BlockEntity#getUpdatePacket() (ClientboundBlockEntityDataPacket) second.
     */
    public static void onBlockChange(Level level, BlockPos changedPos, @Nullable BlockState oldState, @Nullable BlockState newState) {
        if (!UlyxConfig.isAntiXrayBlockEntitiesEnabled() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (serverLevel.chunkPacketBlockController == ChunkPacketBlockController.NO_OPERATION_INSTANCE) {
            return;
        }
        if (!isObscuring(serverLevel, oldState) || isObscuring(serverLevel, newState)) {
            return;
        }
        int maxY = maxBlockHeight(serverLevel);
        int cx = changedPos.getX();
        int cy = changedPos.getY();
        int cz = changedPos.getZ();
        if (cy - 1 >= maxY) {
            return;
        }
        for (Direction dir : DIRECTIONS) {
            int nx = cx + dir.getStepX();
            int ny = cy + dir.getStepY();
            int nz = cz + dir.getStepZ();
            if (ny >= maxY || serverLevel.isOutsideBuildHeight(ny)) {
                continue;
            }
            LevelChunk neighborChunk = serverLevel.getChunkIfLoaded(nx >> 4, nz >> 4);
            if (neighborChunk == null || neighborChunk.getBlockEntities().isEmpty()) {
                continue;
            }
            BlockPos neighborPos = new BlockPos(nx, ny, nz);
            BlockEntity blockEntity = neighborChunk.getBlockEntities().get(neighborPos);
            if (blockEntity != null && !blockEntity.isRemoved() && isShieldedType(blockEntity.getType())) {
                serverLevel.getChunkSource().blockChanged(neighborPos);
            }
        }
    }
}
