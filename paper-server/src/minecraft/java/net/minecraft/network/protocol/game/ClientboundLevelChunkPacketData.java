package net.minecraft.network.protocol.game;

import com.google.common.collect.Lists;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.papermc.paper.annotation.DoNotUse;
import io.papermc.paper.antixray.ChunkPacketInfo;
import it.unimi.dsi.fastutil.bytes.ByteArrays;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxAsyncChunkSend.AsyncChunkSendThread;

public class ClientboundLevelChunkPacketData {
    private static final StreamCodec<ByteBuf, Map<Types, long[]>> HEIGHTMAPS_STREAM_CODEC = ByteBufCodecs.map(
        i -> new EnumMap(Types.class), Types.STREAM_CODEC, ByteBufCodecs.LONG_ARRAY
    );
    private static final int TWO_MEGABYTES = 2097152;
    private final Map<Types, long[]> heightmaps;
    private final byte[] buffer;
    private final List<ClientboundLevelChunkPacketData.BlockEntityInfo> blockEntitiesData;
    private final List<Packet<?>> extraPackets = new ArrayList<>();
    private static final int BLOCK_ENTITY_LIMIT = Integer.getInteger("Paper.excessiveTELimit", 750);

    public List<Packet<?>> getExtraPackets() {
        return this.extraPackets;
    }

    @Deprecated
    @DoNotUse
    public ClientboundLevelChunkPacketData(LevelChunk levelChunk) {
        this(levelChunk, null);
    }

    public ClientboundLevelChunkPacketData(LevelChunk levelChunk, ChunkPacketInfo<BlockState> chunkPacketInfo) {
        this.heightmaps = levelChunk.getHeightmaps()
            .stream()
            .filter(entry1 -> ((Types)entry1.getKey()).sendToClient())
            .collect(Collectors.toMap(Entry::getKey, entry1 -> (long[])((Heightmap)entry1.getValue()).getRawData().clone()));
        this.buffer = new byte[calculateChunkSize(levelChunk)];
        if (chunkPacketInfo != null) {
            chunkPacketInfo.setBuffer(this.buffer);
        }

        extractChunkData(new FriendlyByteBuf(this.getWriteBuffer()), levelChunk, chunkPacketInfo);
        this.blockEntitiesData = Lists.newArrayList();
        int totalTileEntities = 0;

        for (Entry<BlockPos, BlockEntity> entry : levelChunk.getBlockEntities().entrySet()) {
            if (++totalTileEntities > BLOCK_ENTITY_LIMIT) {
                Packet<ClientGamePacketListener> packet = entry.getValue().getUpdatePacket();
                if (packet != null) {
                    this.extraPackets.add(packet);
                    continue;
                }
            }

            this.blockEntitiesData.add(ClientboundLevelChunkPacketData.BlockEntityInfo.create(entry.getValue()));
        }
    }

    public ClientboundLevelChunkPacketData(
        LevelChunk levelChunk, ChunkPacketInfo<BlockState> chunkPacketInfo, BlockEntity[] blockEntities, Map<Types, long[]> heightmaps
    ) {
        this.heightmaps = heightmaps;
        if (Thread.currentThread() instanceof AsyncChunkSendThread) {
            int size = calculateChunkSize(levelChunk);
            ByteBuf buffer = Unpooled.buffer(size);
            extractChunkData(new FriendlyByteBuf(buffer), levelChunk, chunkPacketInfo);

            while (size != buffer.writerIndex()) {
                buffer.writerIndex(0);
                size = calculateChunkSize(levelChunk);
                extractChunkData(new FriendlyByteBuf(buffer), levelChunk, chunkPacketInfo);
            }

            byte[] array = ByteArrays.setLength(buffer.array(), buffer.writerIndex());
            if (chunkPacketInfo != null) {
                chunkPacketInfo.setBuffer(array);
            }

            this.buffer = array;
        } else {
            this.buffer = new byte[calculateChunkSize(levelChunk)];
            if (chunkPacketInfo != null) {
                chunkPacketInfo.setBuffer(this.buffer);
            }

            extractChunkData(new FriendlyByteBuf(this.getWriteBuffer()), levelChunk, chunkPacketInfo);
        }

        this.blockEntitiesData = Lists.newArrayList();
        int totalTileEntities = 0;

        for (BlockEntity blockEntity : blockEntities) {
            if (++totalTileEntities > BLOCK_ENTITY_LIMIT) {
                Packet<ClientGamePacketListener> packet = blockEntity.getUpdatePacket();
                if (packet != null) {
                    this.extraPackets.add(packet);
                    continue;
                }
            }

            this.blockEntitiesData.add(ClientboundLevelChunkPacketData.BlockEntityInfo.create(blockEntity));
        }
    }

    public ClientboundLevelChunkPacketData(RegistryFriendlyByteBuf buffer, int x, int z) {
        this.heightmaps = (Map<Types, long[]>)HEIGHTMAPS_STREAM_CODEC.decode(buffer);
        int varInt = buffer.readVarInt();
        if (varInt > 2097152) {
            throw new RuntimeException("Chunk Packet trying to allocate too much memory on read.");
        } else {
            this.buffer = new byte[varInt];
            buffer.readBytes(this.buffer);
            this.blockEntitiesData = (List<ClientboundLevelChunkPacketData.BlockEntityInfo>)ClientboundLevelChunkPacketData.BlockEntityInfo.LIST_STREAM_CODEC
                .decode(buffer);
        }
    }

    public void write(RegistryFriendlyByteBuf buffer) {
        HEIGHTMAPS_STREAM_CODEC.encode(buffer, this.heightmaps);
        buffer.writeVarInt(this.buffer.length);
        buffer.writeBytes(this.buffer);
        ClientboundLevelChunkPacketData.BlockEntityInfo.LIST_STREAM_CODEC.encode(buffer, this.blockEntitiesData);
    }

    private static int calculateChunkSize(LevelChunk chunk) {
        int i = 0;

        for (LevelChunkSection levelChunkSection : chunk.getSections()) {
            i += levelChunkSection.getSerializedSize();
        }

        return i;
    }

    private ByteBuf getWriteBuffer() {
        ByteBuf byteBuf = Unpooled.wrappedBuffer(this.buffer);
        byteBuf.writerIndex(0);
        return byteBuf;
    }

    @Deprecated
    @DoNotUse
    public static void extractChunkData(FriendlyByteBuf buffer, LevelChunk chunk) {
        extractChunkData(buffer, chunk, null);
    }

    public static void extractChunkData(FriendlyByteBuf buffer, LevelChunk chunk, ChunkPacketInfo<BlockState> chunkPacketInfo) {
        int chunkSectionIndex = 0;

        for (LevelChunkSection levelChunkSection : chunk.getSections()) {
            levelChunkSection.write(buffer, chunkPacketInfo, chunkSectionIndex);
            chunkSectionIndex++;
        }

        if (!(Thread.currentThread() instanceof AsyncChunkSendThread)) {
            if (buffer.writerIndex() != buffer.capacity()) {
                throw new IllegalStateException("Didn't fill chunk buffer: expected " + buffer.capacity() + " bytes, got " + buffer.writerIndex());
            }
        }
    }

    public Consumer<ClientboundLevelChunkPacketData.BlockEntityTagOutput> getBlockEntitiesTagsConsumer(int chunkX, int chunkZ) {
        return blockEntityTagOutput -> this.getBlockEntitiesTags(blockEntityTagOutput, chunkX, chunkZ);
    }

    private void getBlockEntitiesTags(ClientboundLevelChunkPacketData.BlockEntityTagOutput output, int chunkX, int chunkZ) {
        int i = 16 * chunkX;
        int i1 = 16 * chunkZ;
        MutableBlockPos mutableBlockPos = new MutableBlockPos();

        for (ClientboundLevelChunkPacketData.BlockEntityInfo blockEntityInfo : this.blockEntitiesData) {
            int i2 = i + SectionPos.sectionRelative(blockEntityInfo.packedXZ >> 4);
            int i3 = i1 + SectionPos.sectionRelative(blockEntityInfo.packedXZ);
            mutableBlockPos.set(i2, blockEntityInfo.y, i3);
            output.accept(mutableBlockPos, blockEntityInfo.type, blockEntityInfo.tag);
        }
    }

    public FriendlyByteBuf getReadBuffer() {
        return new FriendlyByteBuf(Unpooled.wrappedBuffer(this.buffer));
    }

    public Map<Types, long[]> getHeightmaps() {
        return this.heightmaps;
    }

    static class BlockEntityInfo {
        public static final StreamCodec<RegistryFriendlyByteBuf, ClientboundLevelChunkPacketData.BlockEntityInfo> STREAM_CODEC = StreamCodec.ofMember(
            ClientboundLevelChunkPacketData.BlockEntityInfo::write, ClientboundLevelChunkPacketData.BlockEntityInfo::new
        );
        public static final StreamCodec<RegistryFriendlyByteBuf, List<ClientboundLevelChunkPacketData.BlockEntityInfo>> LIST_STREAM_CODEC = STREAM_CODEC.apply(
            ByteBufCodecs.list()
        );
        final int packedXZ;
        final int y;
        final BlockEntityType<?> type;
        final @Nullable CompoundTag tag;

        private BlockEntityInfo(int packedXZ, int y, BlockEntityType<?> type, @Nullable CompoundTag tag) {
            this.packedXZ = packedXZ;
            this.y = y;
            this.type = type;
            this.tag = tag;
        }

        private BlockEntityInfo(RegistryFriendlyByteBuf buffer) {
            this.packedXZ = buffer.readByte();
            this.y = buffer.readShort();
            this.type = (BlockEntityType<?>)ByteBufCodecs.registry(Registries.BLOCK_ENTITY_TYPE).decode(buffer);
            this.tag = buffer.readNbt();
        }

        private void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeByte(this.packedXZ);
            buffer.writeShort(this.y);
            ByteBufCodecs.registry(Registries.BLOCK_ENTITY_TYPE).encode(buffer, this.type);
            buffer.writeNbt(this.tag);
        }

        static ClientboundLevelChunkPacketData.BlockEntityInfo create(BlockEntity blockEntity) {
            CompoundTag updateTag = blockEntity.getUpdateTag(blockEntity.getLevel().registryAccess());
            BlockPos blockPos = blockEntity.getBlockPos();
            int i = SectionPos.sectionRelative(blockPos.getX()) << 4 | SectionPos.sectionRelative(blockPos.getZ());
            blockEntity.sanitizeSentNbt(updateTag);
            return new ClientboundLevelChunkPacketData.BlockEntityInfo(i, blockPos.getY(), blockEntity.getType(), updateTag.isEmpty() ? null : updateTag);
        }
    }

    @FunctionalInterface
    public interface BlockEntityTagOutput {
        void accept(BlockPos var1, BlockEntityType<?> var2, @Nullable CompoundTag var3);
    }
}
