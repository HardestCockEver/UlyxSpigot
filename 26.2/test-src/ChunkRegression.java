package net.minecraft.network.protocol.game;

import io.netty.buffer.Unpooled;
import io.papermc.paper.antixray.ChunkPacketBlockController;
import io.papermc.paper.antixray.ChunkPacketInfo;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.IdMapper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;
import sun.misc.Unsafe;

/** Run on the rebuilt server classpath. Tests the real chunk packet codec without opening a server. */
public final class ChunkRegression {
    public static void main(String[] args) throws Exception {
        System.setProperty("Paper.excessiveTELimit", "1");
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        RegistryAccess registries = new RegistryAccess.ImmutableRegistryAccess(List.of(BuiltInRegistries.BLOCK_ENTITY_TYPE));
        TestChunk fixture = new TestChunk(registries);
        var eager = new ClientboundLevelChunkWithLightPacket(fixture.chunk, fixture.lighting, null, null, false);
        var deferred = ClientboundLevelChunkWithLightPacket.withDeferredSections(fixture.chunk, fixture.lighting);
        check(eager.isReady() && deferred.isReady(), "ordinary chunk packets must be ready when queued");
        check(field(ClientboundLevelChunkPacketData.class, "buffer").get(deferred.getChunkData()) == null, "sections encoded at snapshot time");
        check(deferred.getExtraPackets().size() == 1 && deferred.getExtraPackets().getFirst() instanceof ClientboundBlockEntityDataPacket,
            "overflow block-entity updates must be known before the chunk is queued");
        check(deferred.getLightData().getBlockUpdates().size() == 1, "fixture did not supply packed block light");
        check(deferred.getChunkData().getHeightmaps().get(Heightmap.Types.MOTION_BLOCKING)[0] == 1L,
            "fixture did not supply a client heightmap");

        byte[] expected = encode(eager, registries);
        fixture.mutate();
        check(!Arrays.equals(expected, encode(new ClientboundLevelChunkWithLightPacket(fixture.chunk, fixture.lighting, null, null, false), registries)),
            "fixture mutations did not change the eager packet");
        var encoder = Executors.newVirtualThreadPerTaskExecutor();
        try {
            byte[] actual = encoder.submit(() -> encode(deferred, registries)).get(10, TimeUnit.SECONDS);
            check(Arrays.equals(expected, actual), "deferred codec changed chunk bytes after live sections, heights, light and NBT mutated");
        } finally {
            encoder.shutdownNow();
        }
        check(Arrays.equals(expected, encode(deferred, registries)), "a second encode returned different bytes");
        var overflow = (ClientboundBlockEntityDataPacket) deferred.getExtraPackets().getFirst();
        check(overflow.getTag().getIntOr("value", -1) == 2, "overflow update changed after enqueue");
        verifyControllerFallback(fixture);
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: deferred chunk snapshot, codec parity, overflow block entities and anti-xray controller handoff");
    }

    private static void verifyControllerFallback(TestChunk fixture) throws ReflectiveOperationException {
        var controller = new RecordingController();
        field(Level.class, "chunkPacketBlockController").set(fixture.level, controller);
        var packet = ClientboundLevelChunkWithLightPacket.withDeferredSections(fixture.chunk, fixture.lighting);
        check(!packet.isReady(), "chunk with a controller bypassed Paper's readiness gate");
        check(controller.info != null && controller.info.getChunkPacket() == packet && controller.info.getBuffer() != null
            && controller.info.isWritten(0), "controller did not receive the serialized section buffer and palette metadata");
        var sectionData = packet.getChunkData().getReadBuffer();
        try {
            check(controller.info.getBuffer() == sectionData.array(), "controller must modify the transmitted section buffer");
        } finally {
            sectionData.release();
        }
        packet.setReady(true);
        check(packet.isReady(), "the controller cannot release the chunk for sending");
    }

    private static byte[] encode(ClientboundLevelChunkWithLightPacket packet, RegistryAccess registries) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            ClientboundLevelChunkWithLightPacket.STREAM_CODEC.encode(buffer, packet);
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return bytes;
        } finally {
            buffer.release();
        }
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class TestChunk {
        final ServerLevel level;
        final LevelChunk chunk;
        final LevelChunkSection section;
        final PalettedContainer<Holder<Biome>> biomes;
        final Holder<Biome> secondBiome;
        final Heightmap heightmap;
        final TestBlockEntity regular;
        final TestBlockEntity overflow;
        final DataLayer blockLight = new DataLayer();
        final Thread snapshotThread = Thread.currentThread();
        final LevelLightEngine lighting;

        TestChunk(RegistryAccess registries) throws ReflectiveOperationException {
            // Bare fixtures: normal LevelChunk construction requires MinecraftServer.getServer().
            Unsafe allocator = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
            this.level = (ServerLevel) allocator.allocateInstance(ServerLevel.class);
            field(Level.class, "registryAccess").set(this.level, registries);
            field(Level.class, "chunkPacketBlockController").set(this.level, ChunkPacketBlockController.NO_OPERATION_INSTANCE);
            this.chunk = (LevelChunk) allocator.allocateInstance(LevelChunk.class);
            field(LevelChunk.class, "level").set(this.chunk, this.level);
            field(ChunkAccess.class, "chunkPos").set(this.chunk, new ChunkPos(-2, 3));
            field(ChunkAccess.class, "levelHeightAccessor").set(this.chunk, LevelHeightAccessor.create(0, 16));

            var biomeIds = new IdMapper<Holder<Biome>>();
            Holder<Biome> firstBiome = biome(0x345678);
            this.secondBiome = biome(0x876543);
            biomeIds.add(firstBiome);
            biomeIds.add(this.secondBiome);
            this.biomes = new PalettedContainer<>(firstBiome, Strategy.createForBiomes(biomeIds));
            this.section = new LevelChunkSection(new PalettedContainer<>(Blocks.AIR.defaultBlockState(),
                Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY)), this.biomes);
            this.section.setBlockState(0, 0, 0, Blocks.STONE.defaultBlockState());
            field(ChunkAccess.class, "sections").set(this.chunk, new LevelChunkSection[]{this.section});

            this.heightmap = new Heightmap(this.chunk, Heightmap.Types.MOTION_BLOCKING);
            this.heightmap.getRawData()[0] = 1L;
            var heightmaps = new EnumMap<Heightmap.Types, Heightmap>(Heightmap.Types.class);
            heightmaps.put(Heightmap.Types.MOTION_BLOCKING, this.heightmap);
            field(ChunkAccess.class, "heightmaps").set(this.chunk, heightmaps);

            this.regular = new TestBlockEntity(this.level, new BlockPos(-32, 0, 48), 1);
            this.overflow = new TestBlockEntity(this.level, new BlockPos(-31, 0, 48), 2);
            var blockEntities = new LinkedHashMap<BlockPos, BlockEntity>();
            blockEntities.put(this.regular.getBlockPos(), this.regular);
            blockEntities.put(this.overflow.getBlockPos(), this.overflow);
            field(ChunkAccess.class, "blockEntities").set(this.chunk, blockEntities);

            this.blockLight.set(0, 0, 0, 7);
            this.lighting = new LevelLightEngine(new LightChunkGetter() {
                @Override
                public LightChunk getChunkForLighting(int x, int z) {
                    throw new AssertionError("Unexpected chunk lookup for light fixture");
                }

                @Override
                public EmptyBlockGetter getLevel() {
                    return EmptyBlockGetter.INSTANCE;
                }
            }, false, false) {
                @Override
                public LayerLightEventListener getLayerListener(LightLayer layer) {
                    if (layer == LightLayer.SKY) {
                        return LayerLightEventListener.DummyLightLayerEventListener.INSTANCE;
                    }
                    return (LayerLightEventListener) Proxy.newProxyInstance(
                        LayerLightEventListener.class.getClassLoader(), new Class<?>[]{LayerLightEventListener.class}, (proxy, method, args) -> {
                            check(Thread.currentThread() == snapshotThread, "encoder accessed the live light fixture");
                            check(method.getName().equals("getDataLayerData"), "unexpected light listener call: " + method.getName());
                            return ((SectionPos) args[0]).y() == 0 ? blockLight : null;
                        });
                }
            };
        }

        void mutate() {
            this.section.setBlockState(0, 0, 0, Blocks.DIRT.defaultBlockState());
            this.section.setBlockState(1, 0, 0, Blocks.STONE.defaultBlockState());
            this.biomes.set(0, 0, 0, this.secondBiome);
            this.heightmap.getRawData()[0] = 2L;
            this.blockLight.set(0, 0, 0, 1);
            this.regular.tag.putInt("value", 100);
            this.overflow.tag.putInt("value", 200);
        }

        private static Holder<Biome> biome(int color) {
            return Holder.direct(new Biome.BiomeBuilder().temperature(0.5F).downfall(0.5F)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(color).build())
                .generationSettings(BiomeGenerationSettings.EMPTY).mobSpawnSettings(MobSpawnSettings.EMPTY).build());
        }
    }

    private static final class TestBlockEntity extends BlockEntity {
        final CompoundTag tag = new CompoundTag();
        final Thread snapshotThread = Thread.currentThread();

        TestBlockEntity(ServerLevel level, BlockPos pos, int value) {
            super(BlockEntityTypes.CHEST, pos, Blocks.CHEST.defaultBlockState());
            this.setLevel(level);
            this.tag.putInt("value", value);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            check(Thread.currentThread() == this.snapshotThread, "encoder accessed the live block entity");
            return this.tag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            check(Thread.currentThread() == this.snapshotThread, "encoder requested an overflow update");
            return new ClientboundBlockEntityDataPacket(this.getBlockPos(), this.getType(), this.tag.copy());
        }
    }

    private static final class RecordingController extends ChunkPacketBlockController {
        ChunkPacketInfo<BlockState> info;

        @Override
        public ChunkPacketInfo<BlockState> getChunkPacketInfo(ClientboundLevelChunkWithLightPacket packet, LevelChunk chunk) {
            return new ChunkPacketInfo<>(packet, chunk);
        }

        @Override
        public void modifyBlocks(ClientboundLevelChunkWithLightPacket packet, ChunkPacketInfo<BlockState> chunkPacketInfo) {
            this.info = chunkPacketInfo;
        }
    }
}
