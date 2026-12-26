package net.minecraft.network.protocol.game;

import ca.spottedleaf.moonrise.common.util.TickThread;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.channel.local.LocalChannel;
import io.papermc.paper.antixray.BitStorageReader;
import io.papermc.paper.antixray.BitStorageWriter;
import io.papermc.paper.antixray.ChunkPacketBlockController;
import io.papermc.paper.antixray.ChunkPacketInfo;
import io.papermc.paper.configuration.GlobalConfiguration;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.IdMapper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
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
import net.minecraft.world.level.chunk.GlobalPalette;
import net.minecraft.world.level.chunk.HashMapPalette;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.chunk.LinearPalette;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PaletteResize;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.SingleValuePalette;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.ulyxspigot.ulyxspigot.UlyxAsyncChunkSend;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import sun.misc.Unsafe;

/**
 * Strict wire-level regression suite for {@link ClientboundLevelChunkPacketData},
 * {@link ClientboundLevelChunkWithLightPacket}, {@link UlyxAsyncChunkSend} deferred snapshots,
 * {@link ClientboundLevelChunkPacketData.BlockEntityInfo#LIST_STREAM_CODEC}, and Paper's
 * per-player Anti-Xray {@link ChunkPacketInfo} bit/byte storage offsets.
 */
public final class ChunkWireRegression {
    private static final int TEST_TE_LIMIT = 4;
    private static final int TWO_MEGABYTES = 2_097_152;

    public static void main(String[] args) throws Exception {
        // Capture raw descriptors before Bootstrap.bootStrap() wraps System.out/err in async Log4j streams.
        PrintStream rawOut = System.out;
        PrintStream rawErr = System.err;
        try {
            runAll(rawOut);
        } catch (Throwable t) {
            t.printStackTrace(rawErr);
            rawErr.flush();
            System.exit(1);
        }
    }

    private static void runAll(PrintStream rawOut) throws Exception {
        // Must be configured before ClientboundLevelChunkPacketData class initialization reads Paper.excessiveTELimit.
        System.setProperty("Paper.excessiveTELimit", Integer.toString(TEST_TE_LIMIT));
        // Prevent UlyxConfig#ensureLoaded() from creating ulyxspigot/ulyxspigot.yml in the shared test working directory.
        Field ulyxLoadedField = field(UlyxConfig.class, "loaded");
        boolean previousLoaded = ulyxLoadedField.getBoolean(null);
        ulyxLoadedField.setBoolean(null, true);
        try {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();

            RegistryAccess registries = new RegistryAccess.ImmutableRegistryAccess(List.of(BuiltInRegistries.BLOCK_ENTITY_TYPE));
            List<BlockState> stateCatalog = collectDistinctNonAirStates(320);
            int globalBlockBits = Mth.ceillog2(Block.BLOCK_STATE_REGISTRY.size());

            check(field(ClientboundLevelChunkPacketData.class, "BLOCK_ENTITY_LIMIT").getInt(null) == TEST_TE_LIMIT,
                "BLOCK_ENTITY_LIMIT did not honor Paper.excessiveTELimit=" + TEST_TE_LIMIT);

            WireChunkFixture fixture = new WireChunkFixture(registries, stateCatalog, globalBlockBits);

            // 1. Reverse-decode the entire wire stream of ClientboundLevelChunkPacketData#write(RegistryFriendlyByteBuf)
            //    and verify getReadBuffer() + TWO_MEGABYTES read guard.
            byte[] baselineDataWire = verifyChunkDataWireLayoutAndReverseDecode(fixture, registries);
            verifyReadSizeLimitGuard(registries);

            // 2. Verify byte-for-byte parity between deferSections=false and deferSections=true
            //    (including UlyxAsyncChunkSend gating & concurrent encodeSectionSnapshots() after live chunk mutation).
            verifyDeferredSnapshotParityAndUlyxGates(fixture, registries, baselineDataWire, stateCatalog);

            // 3. Dedicated standalone wire-level test of BlockEntityInfo.LIST_STREAM_CODEC & extraPackets boundary.
            WireChunkFixture freshFixture = new WireChunkFixture(registries, stateCatalog, globalBlockBits);
            verifyBlockEntityListCodecAndIsolation(freshFixture, registries);

            // 4. Verify ChunkPacketInfo<BlockState> Anti-Xray hook bit/byte offsets, presetValues injection,
            //    in-place BitStorageWriter obfuscation across 64-bit word boundaries, and per-player isolation.
            verifyAntiXrayHookOffsetsAndPerPlayerObfuscation(registries, stateCatalog, globalBlockBits);

            rawOut.println("PASS: chunk wire layout, reverse section decode, deferred snapshot byte parity, BlockEntityInfo wire codec and anti-xray ChunkPacketInfo offsets");
            rawOut.flush();
        } finally {
            ulyxLoadedField.setBoolean(null, previousLoaded);
        }
    }

    private static byte[] verifyChunkDataWireLayoutAndReverseDecode(
        WireChunkFixture fixture,
        RegistryAccess registries
    ) throws ReflectiveOperationException {
        ClientboundLevelChunkPacketData chunkData = new ClientboundLevelChunkPacketData(fixture.chunk, null);
        byte[] rawWire = encodeChunkData(chunkData, registries);

        RegistryFriendlyByteBuf wireBuf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(rawWire), registries);
        try {
            // --- A. Manual byte-level decode of HEIGHTMAPS_STREAM_CODEC ---
            int heightmapCount = VarInt.read(wireBuf);
            check(heightmapCount == 3, "Expected exactly 3 sendToClient heightmaps on wire, got " + heightmapCount);

            int heightBits = Mth.ceillog2(fixture.chunk.getHeight() + 1);
            int colsPerLong = 64 / heightBits;
            int expectedHeightLongs = (256 + colsPerLong - 1) / colsPerLong;
            Map<Heightmap.Types, long[]> wireHeightmaps = new EnumMap<>(Heightmap.Types.class);

            for (int i = 0; i < heightmapCount; i++) {
                int typeId = VarInt.read(wireBuf);
                Heightmap.Types type = heightmapTypeByWireId(typeId);
                check(type.sendToClient(), "Non-client heightmap leaked onto wire: " + type + " (id=" + typeId + ")");
                check(!wireHeightmaps.containsKey(type), "Duplicate heightmap type on wire: " + type);
                int longCount = VarInt.read(wireBuf);
                check(longCount == expectedHeightLongs,
                    "Unexpected heightmap long[] length for " + type + ": expected " + expectedHeightLongs + ", got " + longCount);
                long[] words = new long[longCount];
                for (int w = 0; w < longCount; w++) {
                    words[w] = wireBuf.readLong();
                }
                check(Arrays.equals(words, fixture.expectedClientHeightmaps.get(type)),
                    "Wire heightmap long[] mismatch for " + type);
                wireHeightmaps.put(type, words);
            }
            check(wireHeightmaps.keySet().equals(fixture.expectedClientHeightmaps.keySet()),
                "Decoded client heightmap key set mismatch: " + wireHeightmaps.keySet());

            // --- B. Manual byte-level decode of VarInt(sectionBytes.length) + every LevelChunkSection ---
            int sectionBytesLength = VarInt.read(wireBuf);
            check(sectionBytesLength == fixture.expectedTotalSectionBytes,
                "Wire sectionBytes VarInt length mismatch: expected " + fixture.expectedTotalSectionBytes + ", got " + sectionBytesLength);
            check(sectionBytesLength <= TWO_MEGABYTES, "Fixture sectionBytes exceeded TWO_MEGABYTES");

            int sectionsStartIndex = wireBuf.readerIndex();
            for (int s = 0; s < WireChunkFixture.SECTION_COUNT; s++) {
                int secStart = wireBuf.readerIndex();
                short wireNonEmpty = wireBuf.readShort();
                check(wireNonEmpty == fixture.expectedNonEmptyCounts[s],
                    "Section " + s + " nonEmptyBlockCount mismatch: expected " + fixture.expectedNonEmptyCounts[s] + ", got " + wireNonEmpty);
                // 26.2 serializes fluidCount immediately after nonEmptyBlockCount (4 header bytes total per section).
                short wireFluidCount = wireBuf.readShort();
                check(wireFluidCount == fixture.expectedFluidCounts[s],
                    "Section " + s + " fluidCount mismatch: expected " + fixture.expectedFluidCounts[s] + ", got " + wireFluidCount);

                // BlockState PalettedContainer (4096 entries)
                int stateBits = wireBuf.readUnsignedByte();
                check(stateBits == fixture.expectedStateBits[s],
                    "Section " + s + " block bitsPerEntry mismatch: expected " + fixture.expectedStateBits[s] + ", got " + stateBits);
                decodeAndVerifyPalettedWire(
                    wireBuf,
                    stateBits,
                    8,
                    4096,
                    fixture.expectedDistinctStates[s],
                    Block.BLOCK_STATE_REGISTRY,
                    fixture.expectedBlocks[s],
                    "section[" + s + "].states"
                );

                // Biome PalettedContainer (64 entries)
                int biomeBits = wireBuf.readUnsignedByte();
                check(biomeBits == fixture.expectedBiomeBits[s],
                    "Section " + s + " biome bitsPerEntry mismatch: expected " + fixture.expectedBiomeBits[s] + ", got " + biomeBits);
                decodeAndVerifyPalettedWire(
                    wireBuf,
                    biomeBits,
                    3,
                    64,
                    fixture.expectedDistinctBiomes[s],
                    fixture.biomeIds,
                    fixture.expectedBiomes[s],
                    "section[" + s + "].biomes"
                );

                int secConsumed = wireBuf.readerIndex() - secStart;
                check(secConsumed == fixture.expectedSectionSizes[s],
                    "Section " + s + " wire byte size mismatch: expected " + fixture.expectedSectionSizes[s] + ", got " + secConsumed);
            }

            int totalSectionsConsumed = wireBuf.readerIndex() - sectionsStartIndex;
            check(totalSectionsConsumed == sectionBytesLength,
                "Total section bytes consumed (" + totalSectionsConsumed + ") != sectionBytes.length (" + sectionBytesLength + ")");

            // --- C. Manual byte-level decode of trailing BlockEntityInfo.LIST_STREAM_CODEC ---
            verifyWireBlockEntityStream(wireBuf, fixture, false);

            check(wireBuf.readableBytes() == 0 && wireBuf.readerIndex() == rawWire.length,
                "Unconsumed trailing bytes in ClientboundLevelChunkPacketData stream: readable=" + wireBuf.readableBytes());
        } finally {
            wireBuf.release();
        }

        // --- D. Reverse-decode all sections via chunkData.getReadBuffer() + LevelChunkSection#read ---
        verifyGetReadBufferReverseDecode(chunkData, fixture);

        // --- E. Full constructor round-trip ClientboundLevelChunkPacketData(RegistryFriendlyByteBuf, x, z) ---
        RegistryFriendlyByteBuf decodeBuf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(rawWire), registries);
        try {
            ClientboundLevelChunkPacketData decodedData = new ClientboundLevelChunkPacketData(
                decodeBuf, fixture.chunkPos.x(), fixture.chunkPos.z()
            );
            check(decodeBuf.readableBytes() == 0, "Constructor decode left trailing bytes: " + decodeBuf.readableBytes());
            check(decodedData.getHeightmaps().size() == 3, "Decoded heightmap count != 3");
            for (Map.Entry<Heightmap.Types, long[]> entry : fixture.expectedClientHeightmaps.entrySet()) {
                check(Arrays.equals(entry.getValue(), decodedData.getHeightmaps().get(entry.getKey())),
                    "Constructor-decoded heightmap mismatch for " + entry.getKey());
            }
            verifyGetReadBufferReverseDecode(decodedData, fixture);
        } finally {
            decodeBuf.release();
        }

        return rawWire;
    }

    private static <T> void decodeAndVerifyPalettedWire(
        FriendlyByteBuf buf,
        int bits,
        int maxIndirectBits,
        int entryCount,
        int expectedPaletteSize,
        net.minecraft.core.IdMap<T> globalMap,
        T[] expectedEntries,
        String label
    ) {
        if (bits == 0) {
            int singleId = VarInt.read(buf);
            T singleVal = globalMap.byIdOrThrow(singleId);
            // ZeroBitStorage writes 0 longs via writeFixedSizeLongArray.
            for (int idx = 0; idx < entryCount; idx++) {
                check(singleVal == expectedEntries[idx],
                    label + " single-palette mismatch at index " + idx + ": expected " + expectedEntries[idx] + ", got " + singleVal);
            }
            return;
        }

        List<T> wirePalette = null;
        if (bits <= maxIndirectBits) {
            int paletteLen = VarInt.read(buf);
            check(paletteLen == expectedPaletteSize,
                label + " palette length mismatch: expected " + expectedPaletteSize + ", got " + paletteLen);
            wirePalette = new ArrayList<>(paletteLen);
            for (int p = 0; p < paletteLen; p++) {
                int globalId = VarInt.read(buf);
                wirePalette.add(globalMap.byIdOrThrow(globalId));
            }
        }

        int valuesPerLong = 64 / bits;
        int longCount = (entryCount + valuesPerLong - 1) / valuesPerLong;
        long entryMask = (1L << bits) - 1L;
        int usedBitsPerFullWord = valuesPerLong * bits;
        long fullWordPaddingMask = usedBitsPerFullWord == 64 ? 0L : (~0L << usedBitsPerFullWord);

        long[] words = new long[longCount];
        for (int w = 0; w < longCount; w++) {
            words[w] = buf.readLong();
            if (w < longCount - 1 && fullWordPaddingMask != 0L) {
                check((words[w] & fullWordPaddingMask) == 0L,
                    label + " non-zero high padding bits in word " + w + ": 0x" + Long.toHexString(words[w]));
            }
        }
        int entriesInLastWord = entryCount - (longCount - 1) * valuesPerLong;
        int usedBitsInLastWord = entriesInLastWord * bits;
        if (usedBitsInLastWord < 64) {
            long lastWordPaddingMask = ~0L << usedBitsInLastWord;
            check((words[longCount - 1] & lastWordPaddingMask) == 0L,
                label + " non-zero trailing bits in final word: 0x" + Long.toHexString(words[longCount - 1]));
        }

        for (int idx = 0; idx < entryCount; idx++) {
            int wordIdx = idx / valuesPerLong;
            int bitShift = (idx % valuesPerLong) * bits;
            int rawId = (int) ((words[wordIdx] >>> bitShift) & entryMask);
            T actual = wirePalette != null ? wirePalette.get(rawId) : globalMap.byIdOrThrow(rawId);
            check(actual == expectedEntries[idx],
                label + " entry mismatch at index " + idx + ": expected " + expectedEntries[idx] + ", got " + actual);
        }
    }

    private static void verifyGetReadBufferReverseDecode(
        ClientboundLevelChunkPacketData chunkData,
        WireChunkFixture fixture
    ) throws ReflectiveOperationException {
        Field nonEmptyField = field(LevelChunkSection.class, "nonEmptyBlockCount");
        Field fluidCountField = field(LevelChunkSection.class, "fluidCount");
        FriendlyByteBuf readBuf = chunkData.getReadBuffer();
        try {
            check(readBuf.readerIndex() == 0 && readBuf.readableBytes() == fixture.expectedTotalSectionBytes,
                "getReadBuffer() initial readableBytes (" + readBuf.readableBytes() + ") != expected (" + fixture.expectedTotalSectionBytes + ")");

            Strategy<BlockState> blockStrategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
            Strategy<Holder<Biome>> biomeStrategy = Strategy.createForBiomes(fixture.biomeIds);

            for (int s = 0; s < WireChunkFixture.SECTION_COUNT; s++) {
                int before = readBuf.readerIndex();
                LevelChunkSection decoded = new LevelChunkSection(
                    new PalettedContainer<>(Blocks.AIR.defaultBlockState(), blockStrategy),
                    new PalettedContainer<>(fixture.defaultBiome, biomeStrategy)
                );
                decoded.read(readBuf);
                int readBytes = readBuf.readerIndex() - before;
                check(readBytes == fixture.expectedSectionSizes[s],
                    "LevelChunkSection#read consumed " + readBytes + " bytes for section " + s + ", expected " + fixture.expectedSectionSizes[s]);

                short actualNonEmpty = nonEmptyField.getShort(decoded);
                check(actualNonEmpty == fixture.expectedNonEmptyCounts[s],
                    "Decoded section " + s + " nonEmptyBlockCount=" + actualNonEmpty + ", expected " + fixture.expectedNonEmptyCounts[s]);
                short actualFluidCount = fluidCountField.getShort(decoded);
                check(actualFluidCount == fixture.expectedFluidCounts[s],
                    "Decoded section " + s + " fluidCount=" + actualFluidCount + ", expected " + fixture.expectedFluidCounts[s]);
                check(decoded.hasOnlyAir() == (fixture.expectedNonEmptyCounts[s] == 0),
                    "Decoded section " + s + " hasOnlyAir() mismatch");

                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            int idx = ((y << 4) | z) << 4 | x;
                            BlockState got = decoded.getBlockState(x, y, z);
                            check(got == fixture.expectedBlocks[s][idx],
                                "Decoded section " + s + " block mismatch at (" + x + "," + y + "," + z + ")");
                        }
                    }
                }

                for (int by = 0; by < 4; by++) {
                    for (int bz = 0; bz < 4; bz++) {
                        for (int bx = 0; bx < 4; bx++) {
                            int bIdx = ((by << 2) | bz) << 2 | bx;
                            Holder<Biome> gotBiome = decoded.getNoiseBiome(bx, by, bz);
                            check(gotBiome == fixture.expectedBiomes[s][bIdx],
                                "Decoded section " + s + " biome mismatch at (" + bx + "," + by + "," + bz + ")");
                        }
                    }
                }
            }

            check(readBuf.readableBytes() == 0 && readBuf.readerIndex() == fixture.expectedTotalSectionBytes,
                "getReadBuffer() left " + readBuf.readableBytes() + " unread bytes after reading all sections");
        } finally {
            readBuf.release();
        }
    }

    private static void verifyReadSizeLimitGuard(RegistryAccess registries) {
        RegistryFriendlyByteBuf oversized = new RegistryFriendlyByteBuf(Unpooled.buffer(16), registries);
        try {
            VarInt.write(oversized, 0); // 0 heightmaps
            VarInt.write(oversized, TWO_MEGABYTES + 1); // exceeds 2 MiB section cap
            boolean rejected = false;
            try {
                new ClientboundLevelChunkPacketData(oversized, 0, 0);
            } catch (RuntimeException expected) {
                rejected = expected.getMessage() != null && expected.getMessage().contains("too much memory");
            }
            check(rejected, "ClientboundLevelChunkPacketData did not reject sectionBytes > TWO_MEGABYTES");
        } finally {
            oversized.release();
        }
    }

    private static void verifyDeferredSnapshotParityAndUlyxGates(
        WireChunkFixture fixture,
        RegistryAccess registries,
        byte[] expectedChunkDataBytes,
        List<BlockState> stateCatalog
    ) throws Exception {
        Field bufferField = field(ClientboundLevelChunkPacketData.class, "buffer");
        Field snapshotsField = field(ClientboundLevelChunkPacketData.class, "sectionSnapshots");

        // Ensure UlyxConfig is initialized before saving/toggling asyncChunkSendingEnabled.
        boolean originalAsyncFlag = UlyxConfig.isAsyncChunkSendingEnabled();
        Field asyncFlagField = field(UlyxConfig.class, "asyncChunkSendingEnabled");

        EmbeddedChannel networkChannel = new EmbeddedChannel();
        LocalChannel memoryChannel = (LocalChannel) unsafe().allocateInstance(LocalChannel.class);
        try {
            // Baseline eager full packet before any live mutation.
            ClientboundLevelChunkWithLightPacket eagerFull = new ClientboundLevelChunkWithLightPacket(
                fixture.chunk, fixture.lighting, null, null, false
            );
            check(bufferField.get(eagerFull.getChunkData()) != null && snapshotsField.get(eagerFull.getChunkData()) == null,
                "Eager packet must serialize sections immediately and keep sectionSnapshots=null");
            byte[] expectedFullPacketBytes = encodeFullPacket(eagerFull, registries);

            // Direct package-private deferred ClientboundLevelChunkPacketData(chunk, true).
            ClientboundLevelChunkPacketData deferredData = new ClientboundLevelChunkPacketData(fixture.chunk, true);
            assertDeferredSnapshotState(deferredData, fixture.chunk, bufferField, snapshotsField);

            // UlyxAsyncChunkSend#createPacket gate matrix:
            ServerGamePacketListenerImpl netListener = allocateListener(networkChannel);
            ServerGamePacketListenerImpl memListener = allocateListener(memoryChannel);

            // Gate 1: asyncChunkSendingEnabled = false on TickThread -> eager fallback.
            asyncFlagField.setBoolean(null, false);
            ClientboundLevelChunkWithLightPacket disabledGatePacket = callOnTickThread(
                () -> UlyxAsyncChunkSend.createPacket(netListener, fixture.level, fixture.chunk)
            );
            check(bufferField.get(disabledGatePacket.getChunkData()) != null
                && snapshotsField.get(disabledGatePacket.getChunkData()) == null,
                "Disabled async-chunks-sending must use eager serialization");
            check(Arrays.equals(expectedFullPacketBytes, encodeFullPacket(disabledGatePacket, registries)),
                "Disabled gate packet wire bytes diverged from eager packet");

            // Gate 2: asyncChunkSendingEnabled = true, but called off TickThread -> eager fallback.
            asyncFlagField.setBoolean(null, true);
            ClientboundLevelChunkWithLightPacket nonTickThreadPacket =
                UlyxAsyncChunkSend.createPacket(netListener, fixture.level, fixture.chunk);
            check(bufferField.get(nonTickThreadPacket.getChunkData()) != null
                && snapshotsField.get(nonTickThreadPacket.getChunkData()) == null,
                "Non-TickThread caller must fall back to eager serialization");

            // Gate 3: asyncChunkSendingEnabled = true on TickThread, but memory connection (LocalChannel) -> eager fallback.
            ClientboundLevelChunkWithLightPacket memoryConnPacket = callOnTickThread(
                () -> UlyxAsyncChunkSend.createPacket(memListener, fixture.level, fixture.chunk)
            );
            check(bufferField.get(memoryConnPacket.getChunkData()) != null
                && snapshotsField.get(memoryConnPacket.getChunkData()) == null,
                "Memory connection must fall back to eager serialization");

            // Gate 4: asyncChunkSendingEnabled = true on TickThread + network channel + NO_OPERATION_INSTANCE -> DEFERRED!
            ClientboundLevelChunkWithLightPacket ulyxDeferredPacket = callOnTickThread(
                () -> UlyxAsyncChunkSend.createPacket(netListener, fixture.level, fixture.chunk)
            );
            check(ulyxDeferredPacket.isReady(), "Deferred UlyxAsyncChunkSend packet must be marked ready");
            assertDeferredSnapshotState(ulyxDeferredPacket.getChunkData(), fixture.chunk, bufferField, snapshotsField);

            // Aggressively mutate every live section (including palette resizes), biomes, heightmaps, light, and nested BE NBT!
            fixture.mutateEverythingInPlace(stateCatalog);

            // Post-mutation eager serialization MUST differ on the wire.
            byte[] mutatedDataBytes = encodeChunkData(new ClientboundLevelChunkPacketData(fixture.chunk, null), registries);
            byte[] mutatedFullBytes = encodeFullPacket(
                new ClientboundLevelChunkWithLightPacket(fixture.chunk, fixture.lighting, null, null, false), registries
            );
            check(!Arrays.equals(expectedChunkDataBytes, mutatedDataBytes),
                "Live chunk mutations failed to change eager ClientboundLevelChunkPacketData bytes");
            check(!Arrays.equals(expectedFullPacketBytes, mutatedFullBytes),
                "Live chunk mutations failed to change eager ClientboundLevelChunkWithLightPacket bytes");

            // Seal live chunk access: deferred encoding must never touch live light listeners or live BlockEntities!
            fixture.allowLiveAccess = false;

            // Concurrently encode deferredData & ulyxDeferredPacket across 4 worker threads to stress synchronized encodeSectionSnapshots().
            ExecutorService pool = Executors.newFixedThreadPool(4);
            try {
                CountDownLatch ready = new CountDownLatch(4);
                CountDownLatch startGun = new CountDownLatch(1);
                List<Future<byte[]>> dataFutures = new ArrayList<>(4);
                for (int t = 0; t < 4; t++) {
                    final boolean alsoCheckReadBuf = (t & 1) == 1;
                    dataFutures.add(pool.submit(() -> {
                        ready.countDown();
                        if (!startGun.await(10, TimeUnit.SECONDS)) {
                            throw new AssertionError("Timed out waiting for concurrent encode start gun");
                        }
                        if (alsoCheckReadBuf) {
                            FriendlyByteBuf rb = deferredData.getReadBuffer();
                            try {
                                check(rb.readableBytes() == fixture.expectedTotalSectionBytes,
                                    "Concurrent getReadBuffer() returned wrong byte count");
                            } finally {
                                rb.release();
                            }
                        }
                        return encodeChunkData(deferredData, registries);
                    }));
                }
                check(ready.await(10, TimeUnit.SECONDS), "Worker threads did not reach barrier");
                startGun.countDown();
                for (Future<byte[]> f : dataFutures) {
                    byte[] actual = f.get(15, TimeUnit.SECONDS);
                    check(Arrays.equals(expectedChunkDataBytes, actual),
                        "Deferred ClientboundLevelChunkPacketData bytes diverged after live chunk mutation");
                }

                byte[] actualFullBytes = pool.submit(() -> encodeFullPacket(ulyxDeferredPacket, registries))
                    .get(15, TimeUnit.SECONDS);
                check(Arrays.equals(expectedFullPacketBytes, actualFullBytes),
                    "UlyxAsyncChunkSend deferred packet bytes diverged from eager packet after live chunk mutation");
            } finally {
                pool.shutdownNow();
            }

            // Confirm sectionSnapshots were released after encodeSectionSnapshots() cached buffer.
            check(snapshotsField.get(deferredData) == null && bufferField.get(deferredData) != null,
                "encodeSectionSnapshots() did not release sectionSnapshots on deferredData");
            check(snapshotsField.get(ulyxDeferredPacket.getChunkData()) == null
                && bufferField.get(ulyxDeferredPacket.getChunkData()) != null,
                "encodeSectionSnapshots() did not release sectionSnapshots on ulyxDeferredPacket");

            // Confirm overflow extraPackets captured at snapshot time remained isolated from live NBT mutations.
            verifyExtraPacketsWireAndValues(ulyxDeferredPacket.getExtraPackets(), registries);
        } finally {
            asyncFlagField.setBoolean(null, originalAsyncFlag);
            networkChannel.finishAndReleaseAll();
        }
    }

    private static void assertDeferredSnapshotState(
        ClientboundLevelChunkPacketData data,
        LevelChunk liveChunk,
        Field bufferField,
        Field snapshotsField
    ) throws ReflectiveOperationException {
        check(bufferField.get(data) == null, "Deferred chunk packet serialized buffer prematurely on tick thread");
        LevelChunkSection[] snapshots = (LevelChunkSection[]) snapshotsField.get(data);
        check(snapshots != null && snapshots.length == liveChunk.getSections().length,
            "Deferred chunk packet missing sectionSnapshots array");
        for (int i = 0; i < snapshots.length; i++) {
            check(snapshots[i] != null && snapshots[i] != liveChunk.getSections()[i],
                "Section snapshot " + i + " aliases live LevelChunkSection");
            check(snapshots[i].getStates() != liveChunk.getSections()[i].getStates(),
                "Section snapshot " + i + " aliases live BlockState PalettedContainer");
            check(snapshots[i].getBiomes() != liveChunk.getSections()[i].getBiomes(),
                "Section snapshot " + i + " aliases live Biome PalettedContainer");
        }
    }

    private static void verifyBlockEntityListCodecAndIsolation(
        WireChunkFixture fixture,
        RegistryAccess registries
    ) throws Exception {
        // Capture deferred data, then mutate every live BlockEntity tag (including nested compounds, int[] and previously empty tags)
        // BEFORE encoding to the wire, proving copyTag=true deep-copy isolation!
        ClientboundLevelChunkPacketData deferred = new ClientboundLevelChunkPacketData(fixture.chunk, true);
        ClientboundLevelChunkPacketData eager = new ClientboundLevelChunkPacketData(fixture.chunk, null);

        check(eager.getExtraPackets().size() == 2 && deferred.getExtraPackets().size() == 2,
            "Expected 2 overflow extraPackets beyond BLOCK_ENTITY_LIMIT=" + TEST_TE_LIMIT);

        byte[] eagerWire = encodeChunkData(eager, registries);

        // Mutate live BE tags in-place before encoding `deferred`.
        fixture.mutateBlockEntityTagsOnly();
        byte[] deferredWire = encodeChunkData(deferred, registries);
        check(Arrays.equals(eagerWire, deferredWire),
            "BlockEntity CompoundTag deep-copy isolation failed when deferSections=true");

        // Decode ClientboundLevelChunkPacketData and verify getBlockEntitiesTagsConsumer reconstructs exact world coordinates
        // (including negative chunk base (-48, 80) + high-bit packedXZ=0xFF at local (15, 15) -> (-33, 95) and negative/positive Y).
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(deferredWire), registries);
        try {
            ClientboundLevelChunkPacketData decoded = new ClientboundLevelChunkPacketData(
                buf, fixture.chunkPos.x(), fixture.chunkPos.z()
            );
            check(buf.readableBytes() == 0, "Unread bytes after decoding chunk data");

            List<DecodedBlockEntity> received = new ArrayList<>();
            decoded.getBlockEntitiesTagsConsumer(fixture.chunkPos.x(), fixture.chunkPos.z())
                .accept((pos, type, tag) -> received.add(new DecodedBlockEntity(pos.immutable(), type, tag)));

            // 4 inline within BLOCK_ENTITY_LIMIT + 1 overflow fallback whose getUpdatePacket() returned null = 5 inline entries.
            check(received.size() == 5, "Expected 5 inline BlockEntityInfo entries, got " + received.size());

            // Entry 0: local (0, 0) -> packedXZ=0x00, y=-64, CHEST, rich nested tag with PublicBukkitValues stripped
            assertDecodedBe(received.get(0), new BlockPos(-48, -64, 80), BlockEntityTypes.CHEST, false);
            CompoundTag chestTag = received.get(0).tag();
            check(!chestTag.contains("PublicBukkitValues"), "sanitizeSentNbt failed to strip PublicBukkitValues");
            check(chestTag.getIntOr("gamma", -1) == 11, "CHEST gamma tag mismatch");
            check(chestTag.getIntOr("tier", -1) == 2 && chestTag.getIntOr("mode", -1) == 3
                && chestTag.getLongOr("seed", -1L) == 9876543210L, "CHEST auxiliary primitive tags mismatch");
            check(chestTag.getCompoundOrEmpty("nested").getStringOr("owner", "").equals("ulyx"),
                "CHEST nested CompoundTag mismatch");
            check(Arrays.equals(chestTag.getIntArray("slots").orElseThrow(), new int[]{3, 1, 4, 1, 5}),
                "CHEST int[] tag mutated across snapshot boundary");
            check(chestTag.getListOrEmpty("hist").size() == 2 && chestTag.getListOrEmpty("hist").getIntOr(0, -1) == 77,
                "CHEST ListTag mutated across snapshot boundary");

            // Entry 1: local (15, 15) -> packedXZ=0xFF ((byte)-1 sign-extension test!), y=-1, HOPPER, empty updateTag -> null
            assertDecodedBe(received.get(1), new BlockPos(-33, -1, 95), BlockEntityTypes.HOPPER, true);

            // Entry 2: local (15, 0) -> packedXZ=0xF0, y=0, SIGN, PublicBukkitValues-only tag -> stripped to empty -> null
            assertDecodedBe(received.get(2), new BlockPos(-33, 0, 80), BlockEntityTypes.SIGN, true);

            // Entry 3: local (0, 15) -> packedXZ=0x0F, y=319, BEACON (exact BLOCK_ENTITY_LIMIT=4 boundary)
            assertDecodedBe(received.get(3), new BlockPos(-48, 319, 95), BlockEntityTypes.BEACON, false);
            check(received.get(3).tag().getIntOr("Levels", -1) == 4, "BEACON Levels mismatch");

            // Entry 4: local (8, 7) -> packedXZ=0x87, y=2031, BARREL (overflow #2 with null getUpdatePacket() -> inline fallback!)
            assertDecodedBe(received.get(4), new BlockPos(-40, 2031, 87), BlockEntityTypes.BARREL, false);
            check(received.get(4).tag().getIntOr("fallback", -1) == 66, "BARREL inline fallback tag mismatch");
        } finally {
            buf.release();
        }

        // Direct standalone LIST_STREAM_CODEC round-trip verification on private static BlockEntityInfo (26.2).
        Class<?> blockEntityInfoClass = Class.forName(
            "net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData$BlockEntityInfo"
        );
        Method createBlockEntityInfo = blockEntityInfoClass.getDeclaredMethod("create", BlockEntity.class, boolean.class);
        createBlockEntityInfo.setAccessible(true);
        Field packedXZField = field(blockEntityInfoClass, "packedXZ");
        Field yField = field(blockEntityInfoClass, "y");
        Field typeField = field(blockEntityInfoClass, "type");
        Field tagField = field(blockEntityInfoClass, "tag");
        @SuppressWarnings("unchecked")
        StreamCodec<RegistryFriendlyByteBuf, Object> blockEntityInfoCodec =
            (StreamCodec<RegistryFriendlyByteBuf, Object>) field(blockEntityInfoClass, "STREAM_CODEC").get(null);
        @SuppressWarnings("unchecked")
        StreamCodec<RegistryFriendlyByteBuf, List<Object>> blockEntityInfoListCodec =
            (StreamCodec<RegistryFriendlyByteBuf, List<Object>>) field(blockEntityInfoClass, "LIST_STREAM_CODEC").get(null);

        RegistryFriendlyByteBuf listBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            List<Object> directList = List.of(
                createBlockEntityInfo.invoke(
                    null,
                    new FixtureBlockEntity(
                        fixture.level, new BlockPos(-33, -2032, 95), BlockEntityTypes.COMPARATOR,
                        Blocks.COMPARATOR.defaultBlockState(), tagWithValue("cmp", 9), true, () -> true
                    ),
                    true
                ),
                createBlockEntityInfo.invoke(
                    null,
                    new FixtureBlockEntity(
                        fixture.level, new BlockPos(-48, 2031, 80), BlockEntityTypes.HOPPER,
                        Blocks.HOPPER.defaultBlockState(), new CompoundTag(), true, () -> true
                    ),
                    true
                )
            );
            blockEntityInfoListCodec.encode(listBuf, directList);

            // Inspect raw wire bytes of standalone LIST_STREAM_CODEC before decoding via LIST_STREAM_CODEC.decode!
            FriendlyByteBuf rawInspector = new FriendlyByteBuf(listBuf.slice());
            check(rawInspector.readVarInt() == 2, "Standalone LIST_STREAM_CODEC count != 2");
            check(rawInspector.readUnsignedByte() == 0xFF, "Expected packedXZ=0xFF for (-33, 95)");
            check(rawInspector.readShort() == -2032, "Expected y=-2032 signed short");
            check(rawInspector.readVarInt() == BuiltInRegistries.BLOCK_ENTITY_TYPE.getId(BlockEntityTypes.COMPARATOR),
                "Expected COMPARATOR registry VarInt ID");
            check(rawInspector.getByte(rawInspector.readerIndex()) == Tag.TAG_COMPOUND, "Expected TAG_COMPOUND 0x0A");
            check(rawInspector.readNbt().getIntOr("cmp", -1) == 9, "Expected cmp=9 in wire NBT");

            check(rawInspector.readUnsignedByte() == 0x00, "Expected packedXZ=0x00 for (-48, 80)");
            check(rawInspector.readShort() == 2031, "Expected y=2031 signed short");
            check(rawInspector.readVarInt() == BuiltInRegistries.BLOCK_ENTITY_TYPE.getId(BlockEntityTypes.HOPPER),
                "Expected HOPPER registry VarInt ID");
            check(rawInspector.getByte(rawInspector.readerIndex()) == Tag.TAG_END, "Expected TAG_END 0x00 for null tag");
            check(rawInspector.readNbt() == null, "Expected null CompoundTag on TAG_END");
            check(rawInspector.readableBytes() == 0, "Standalone LIST_STREAM_CODEC left trailing bytes");

            List<Object> roundTripped = blockEntityInfoListCodec.decode(listBuf);
            check(listBuf.readableBytes() == 0 && roundTripped.size() == 2, "LIST_STREAM_CODEC decode failed");
            Object firstInfo = roundTripped.get(0);
            CompoundTag firstTag = (CompoundTag) tagField.get(firstInfo);
            check((packedXZField.getInt(firstInfo) & 0xFF) == 0xFF && yField.getInt(firstInfo) == -2032
                && typeField.get(firstInfo) == BlockEntityTypes.COMPARATOR
                && firstTag != null && firstTag.getIntOr("cmp", -1) == 9,
                "First decoded BlockEntityInfo field mismatch");
            Object secondInfo = roundTripped.get(1);
            check((packedXZField.getInt(secondInfo) & 0xFF) == 0x00 && yField.getInt(secondInfo) == 2031
                && typeField.get(secondInfo) == BlockEntityTypes.HOPPER
                && tagField.get(secondInfo) == null,
                "Second decoded BlockEntityInfo field mismatch");
        } finally {
            listBuf.release();
        }

        // Also verify compact 4-key CompoundTag copy semantics (fastutil Object2ObjectOpenHashMap shrinks 16 -> 8 buckets on copy()
        // for 2..6 keys, preserving exact wire byte length and CompoundTag#equals while isolating post-snapshot mutations).
        CompoundTag compactLive = new CompoundTag();
        compactLive.putInt("a", 1);
        compactLive.putInt("b", 2);
        compactLive.putString("c", "three");
        compactLive.putIntArray("d", new int[]{4, 5});
        Object eagerCompact = createBlockEntityInfo.invoke(
            null,
            new FixtureBlockEntity(fixture.level, new BlockPos(-47, -10, 81), BlockEntityTypes.CHEST,
                Blocks.CHEST.defaultBlockState(), compactLive, true, () -> true),
            false
        );
        Object deferredCompact = createBlockEntityInfo.invoke(
            null,
            new FixtureBlockEntity(fixture.level, new BlockPos(-47, -10, 81), BlockEntityTypes.CHEST,
                Blocks.CHEST.defaultBlockState(), compactLive, true, () -> true),
            true
        );
        RegistryFriendlyByteBuf eagerCompactBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        RegistryFriendlyByteBuf deferredCompactBuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            blockEntityInfoCodec.encode(eagerCompactBuf, eagerCompact);
            CompoundTag expectedCompactSnapshot = compactLive.copy();
            compactLive.putInt("a", 999);
            compactLive.getIntArray("d").orElseThrow()[0] = 888;
            blockEntityInfoCodec.encode(deferredCompactBuf, deferredCompact);
            check(eagerCompactBuf.readableBytes() == deferredCompactBuf.readableBytes(),
                "Compact multi-key CompoundTag copy changed serialized wire byte length");
            Object decodedDeferredCompact = blockEntityInfoCodec.decode(deferredCompactBuf);
            check(expectedCompactSnapshot.equals(tagField.get(decodedDeferredCompact)),
                "Compact multi-key CompoundTag copy failed deep isolation after live mutation");
        } finally {
            eagerCompactBuf.release();
            deferredCompactBuf.release();
        }

        // Verify overflow extraPackets wire round-trip.
        verifyExtraPacketsWireAndValues(deferred.getExtraPackets(), registries);
    }

    private static void verifyWireBlockEntityStream(
        RegistryFriendlyByteBuf wireBuf,
        WireChunkFixture fixture,
        boolean mutated
    ) {
        int count = VarInt.read(wireBuf);
        check(count == 5, "Expected 5 inline BlockEntityInfo entries on wire, got " + count);

        int[] expectedPacked = {0x00, 0xFF, 0xF0, 0x0F, 0x87};
        int[] expectedY = {-64, -1, 0, 319, 2031};
        BlockEntityType<?>[] expectedTypes = {
            BlockEntityTypes.CHEST,
            BlockEntityTypes.HOPPER,
            BlockEntityTypes.SIGN,
            BlockEntityTypes.BEACON,
            BlockEntityTypes.BARREL
        };
        boolean[] expectedNullNbt = {false, true, true, false, false};

        for (int i = 0; i < count; i++) {
            int packedXZ = wireBuf.readUnsignedByte();
            check(packedXZ == expectedPacked[i],
                "Wire BE[" + i + "] packedXZ mismatch: expected 0x" + Integer.toHexString(expectedPacked[i])
                    + ", got 0x" + Integer.toHexString(packedXZ));
            int y = wireBuf.readShort();
            check(y == expectedY[i], "Wire BE[" + i + "] y mismatch: expected " + expectedY[i] + ", got " + y);
            int typeId = VarInt.read(wireBuf);
            int expectedTypeId = BuiltInRegistries.BLOCK_ENTITY_TYPE.getId(expectedTypes[i]);
            check(typeId == expectedTypeId,
                "Wire BE[" + i + "] BlockEntityType ID mismatch: expected " + expectedTypeId + ", got " + typeId);

            byte tagTypeByte = wireBuf.getByte(wireBuf.readerIndex());
            if (expectedNullNbt[i]) {
                check(tagTypeByte == Tag.TAG_END,
                    "Wire BE[" + i + "] expected TAG_END (0x00) for empty/sanitized tag, got " + tagTypeByte);
                check(wireBuf.readNbt() == null, "Wire BE[" + i + "] expected null tag");
            } else {
                check(tagTypeByte == Tag.TAG_COMPOUND,
                    "Wire BE[" + i + "] expected TAG_COMPOUND (0x0A), got " + tagTypeByte);
                CompoundTag tag = wireBuf.readNbt();
                check(tag != null && !tag.contains("PublicBukkitValues"),
                    "Wire BE[" + i + "] null or leaked PublicBukkitValues");
                if (i == 0 && !mutated) {
                    check(tag.getIntOr("gamma", -1) == 11, "Wire BE[0] gamma mismatch");
                }
            }
        }
    }

    private static void verifyExtraPacketsWireAndValues(List<Packet<?>> extraPackets, RegistryAccess registries) {
        check(extraPackets.size() == 2, "Expected 2 extraPackets, got " + extraPackets.size());

        ClientboundBlockEntityDataPacket first = (ClientboundBlockEntityDataPacket) extraPackets.get(0);
        ClientboundBlockEntityDataPacket second = (ClientboundBlockEntityDataPacket) extraPackets.get(1);

        ClientboundBlockEntityDataPacket decodedFirst = roundTripBlockEntityDataPacket(first, registries);
        check(decodedFirst.getPos().equals(new BlockPos(-39, -2032, 86)),
            "Overflow extraPacket[0] BlockPos mismatch: " + decodedFirst.getPos());
        check(decodedFirst.getType() == BlockEntityTypes.COMPARATOR, "Overflow extraPacket[0] type mismatch");
        check(decodedFirst.getTag().getIntOr("overflow", -1) == 55, "Overflow extraPacket[0] tag mutated or wrong");

        ClientboundBlockEntityDataPacket decodedSecond = roundTripBlockEntityDataPacket(second, registries);
        check(decodedSecond.getPos().equals(new BlockPos(-34, 63, 94)),
            "Overflow extraPacket[1] BlockPos mismatch: " + decodedSecond.getPos());
        check(decodedSecond.getType() == BlockEntityTypes.ENDER_CHEST, "Overflow extraPacket[1] type mismatch");
        check(decodedSecond.getTag().getIntOr("overflow", -1) == 77, "Overflow extraPacket[1] tag mutated or wrong");
    }

    private static ClientboundBlockEntityDataPacket roundTripBlockEntityDataPacket(
        ClientboundBlockEntityDataPacket packet,
        RegistryAccess registries
    ) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            ClientboundBlockEntityDataPacket.STREAM_CODEC.encode(buf, packet);
            ClientboundBlockEntityDataPacket decoded = ClientboundBlockEntityDataPacket.STREAM_CODEC.decode(buf);
            check(buf.readableBytes() == 0, "ClientboundBlockEntityDataPacket round-trip left unread bytes");
            return decoded;
        } finally {
            buf.release();
        }
    }

    private static void verifyAntiXrayHookOffsetsAndPerPlayerObfuscation(
        RegistryAccess registries,
        List<BlockState> stateCatalog,
        int globalBlockBits
    ) throws ReflectiveOperationException {
        AntiXrayChunkFixture xrayFixture = new AntiXrayChunkFixture(registries, stateCatalog, globalBlockBits);
        WireVerifyingAntiXrayController controller = new WireVerifyingAntiXrayController(xrayFixture);
        field(Level.class, "chunkPacketBlockController").set(xrayFixture.level, controller);

        // 1. Obfuscated player packet (modifyBlocks = true; also exercised by withDeferredSections fallback when controller != NO_OP).
        ClientboundLevelChunkWithLightPacket obfuscatedPacket =
            ClientboundLevelChunkWithLightPacket.withDeferredSections(xrayFixture.chunk, xrayFixture.lighting);
        check(!obfuscatedPacket.isReady(), "Controller-managed packet must wait for controller readiness release");
        check(controller.capturedInfo != null, "Controller did not receive ChunkPacketInfo<BlockState>");

        // Perform strict wire offset + presetValues + BitStorageReader verification and in-place BitStorageWriter obfuscation.
        controller.verifyAndObfuscateInPlace();
        check(obfuscatedPacket.isReady(), "Controller obfuscation did not release packet readiness");

        // 2. Bypass player packet (modifyBlocks = false, e.g. paper.antixray.bypass permission).
        ClientboundLevelChunkWithLightPacket bypassPacket = new ClientboundLevelChunkWithLightPacket(
            xrayFixture.chunk, xrayFixture.lighting, null, null, false
        );
        check(bypassPacket.isReady(), "Bypass packet must be immediately ready");

        // Encode both packets over the wire and decode them as two distinct clients.
        byte[] obfuscatedWire = encodeFullPacket(obfuscatedPacket, registries);
        byte[] bypassWire = encodeFullPacket(bypassPacket, registries);
        check(!Arrays.equals(obfuscatedWire, bypassWire), "Obfuscated wire stream did not differ from bypass wire stream");

        LevelChunkSection[] obfuscatedSections = decodeSectionsFromFullPacketWire(
            obfuscatedWire, registries, xrayFixture.biomeIds, xrayFixture.defaultBiome, AntiXrayChunkFixture.SECTION_COUNT
        );
        LevelChunkSection[] bypassSections = decodeSectionsFromFullPacketWire(
            bypassWire, registries, xrayFixture.biomeIds, xrayFixture.defaultBiome, AntiXrayChunkFixture.SECTION_COUNT
        );

        // Verify per-coordinate accuracy across all 6 sections for both players AND confirm live server chunk was untouched!
        for (int s = 0; s < AntiXrayChunkFixture.SECTION_COUNT; s++) {
            LevelChunkSection liveSec = xrayFixture.chunk.getSections()[s];
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int idx = ((y << 4) | z) << 4 | x;
                        BlockState original = xrayFixture.originalBlocks[s][idx];
                        BlockState expectedObf = xrayFixture.expectedAfterObfuscation[s][idx];

                        check(liveSec.getBlockState(x, y, z) == original,
                            "Anti-Xray wire write mutated live server section " + s + " at idx=" + idx);
                        check(bypassSections[s].getBlockState(x, y, z) == original,
                            "Bypass player received altered block in section " + s + " at idx=" + idx);
                        check(obfuscatedSections[s].getBlockState(x, y, z) == expectedObf,
                            "Obfuscated player received wrong block in section " + s + " at idx=" + idx
                                + ": expected " + expectedObf + ", got " + obfuscatedSections[s].getBlockState(x, y, z));
                    }
                }
            }
            for (int by = 0; by < 4; by++) {
                for (int bz = 0; bz < 4; bz++) {
                    for (int bx = 0; bx < 4; bx++) {
                        Holder<Biome> expectedBiome = xrayFixture.expectedBiomes[s][((by << 2) | bz) << 2 | bx];
                        check(obfuscatedSections[s].getNoiseBiome(bx, by, bz) == expectedBiome,
                            "Anti-Xray bit write corrupted trailing biome container in section " + s);
                    }
                }
            }
        }
    }

    private static LevelChunkSection[] decodeSectionsFromFullPacketWire(
        byte[] packetWire,
        RegistryAccess registries,
        IdMapper<Holder<Biome>> biomeIds,
        Holder<Biome> defaultBiome,
        int sectionCount
    ) {
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(packetWire), registries);
        try {
            ClientboundLevelChunkWithLightPacket decodedPacket =
                ClientboundLevelChunkWithLightPacket.STREAM_CODEC.decode(wire);
            check(wire.readableBytes() == 0, "Full packet decode left trailing bytes");

            FriendlyByteBuf readBuf = decodedPacket.getChunkData().getReadBuffer();
            try {
                Strategy<BlockState> blockStrategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
                Strategy<Holder<Biome>> biomeStrategy = Strategy.createForBiomes(biomeIds);
                LevelChunkSection[] out = new LevelChunkSection[sectionCount];
                for (int s = 0; s < sectionCount; s++) {
                    out[s] = new LevelChunkSection(
                        new PalettedContainer<>(Blocks.AIR.defaultBlockState(), blockStrategy),
                        new PalettedContainer<>(defaultBiome, biomeStrategy)
                    );
                    out[s].read(readBuf);
                }
                check(readBuf.readableBytes() == 0,
                    "Section read after Anti-Xray left " + readBuf.readableBytes() + " trailing bytes");
                return out;
            } finally {
                readBuf.release();
            }
        } finally {
            wire.release();
        }
    }

    private static byte[] encodeChunkData(ClientboundLevelChunkPacketData chunkData, RegistryAccess registries) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            chunkData.write(buffer);
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return bytes;
        } finally {
            buffer.release();
        }
    }

    private static byte[] encodeFullPacket(ClientboundLevelChunkWithLightPacket packet, RegistryAccess registries) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            ClientboundLevelChunkWithLightPacket.STREAM_CODEC.encode(buffer, packet);
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return bytes;
        } finally {
            buffer.release();
        }
    }

    private static <V> V callOnTickThread(Callable<V> action) throws Exception {
        AtomicReference<V> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        TickThread tickThread = new TickThread(() -> {
            try {
                result.set(action.call());
            } catch (Throwable t) {
                failure.set(t);
            }
        }, "ChunkWireRegression-TickThread");
        tickThread.start();
        tickThread.join(10_000L);
        check(!tickThread.isAlive(), "TickThread action timed out");
        if (failure.get() != null) {
            if (failure.get() instanceof Exception ex) {
                throw ex;
            }
            throw new AssertionError("TickThread action failed", failure.get());
        }
        return result.get();
    }

    private static ServerGamePacketListenerImpl allocateListener(io.netty.channel.Channel channel)
        throws ReflectiveOperationException {
        if (GlobalConfiguration.get() == null) {
            GlobalConfiguration globalCfg = new GlobalConfiguration();
            globalCfg.misc = globalCfg.new Misc();
            field(GlobalConfiguration.class, "instance").set(null, globalCfg);
        }
        Unsafe unsafe = unsafe();
        Connection connection = (Connection) unsafe.allocateInstance(Connection.class);
        connection.channel = channel;
        ServerGamePacketListenerImpl listener =
            (ServerGamePacketListenerImpl) unsafe.allocateInstance(ServerGamePacketListenerImpl.class);
        field(ServerCommonPacketListenerImpl.class, "connection").set(listener, connection);
        return listener;
    }

    private static List<BlockState> collectDistinctNonAirStates(int required) {
        List<BlockState> states = new ArrayList<>(required);
        for (BlockState state : Block.BLOCK_STATE_REGISTRY) {
            if (!state.isAir()) {
                states.add(state);
                if (states.size() == required) {
                    return states;
                }
            }
        }
        throw new AssertionError("Block.BLOCK_STATE_REGISTRY yielded fewer than " + required + " non-air states");
    }

    private static Heightmap.Types heightmapTypeByWireId(int id) {
        return switch (id) {
            case 0 -> Heightmap.Types.WORLD_SURFACE_WG;
            case 1 -> Heightmap.Types.WORLD_SURFACE;
            case 2 -> Heightmap.Types.OCEAN_FLOOR_WG;
            case 3 -> Heightmap.Types.OCEAN_FLOOR;
            case 4 -> Heightmap.Types.MOTION_BLOCKING;
            case 5 -> Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
            default -> throw new AssertionError("Unknown Heightmap.Types wire ID: " + id);
        };
    }

    private static Holder<Biome> makeBiome(int waterColor) {
        return Holder.direct(new Biome.BiomeBuilder()
            .temperature(0.5F)
            .downfall(0.5F)
            .specialEffects(new BiomeSpecialEffects.Builder().waterColor(waterColor).build())
            .generationSettings(BiomeGenerationSettings.EMPTY)
            .mobSpawnSettings(MobSpawnSettings.EMPTY)
            .build());
    }

    private static CompoundTag tagWithValue(String key, int val) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(key, val);
        return tag;
    }

    private static void assertDecodedBe(
        DecodedBlockEntity actual,
        BlockPos expectedPos,
        BlockEntityType<?> expectedType,
        boolean expectNullTag
    ) {
        check(actual.pos().equals(expectedPos),
            "Decoded BlockEntityInfo world pos mismatch: expected " + expectedPos + ", got " + actual.pos());
        check(actual.type() == expectedType,
            "Decoded BlockEntityInfo type mismatch at " + expectedPos + ": expected " + expectedType + ", got " + actual.type());
        if (expectNullTag) {
            check(actual.tag() == null, "Expected null CompoundTag at " + expectedPos + ", got " + actual.tag());
        } else {
            check(actual.tag() != null, "Expected non-null CompoundTag at " + expectedPos);
        }
    }

    private static Unsafe unsafe() throws ReflectiveOperationException {
        return (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private record DecodedBlockEntity(BlockPos pos, BlockEntityType<?> type, CompoundTag tag) {
    }

    private static final class FixtureLightEngine extends ThreadedLevelLightEngine {
        private final DataLayer skyLayer;
        private final DataLayer blockLayer;
        private final BooleanSupplier liveAccessAllowed;

        private FixtureLightEngine() {
            super(null, null, false, null, null);
            throw new AssertionError("Allocate via Unsafe");
        }

        static FixtureLightEngine create(
            LevelHeightAccessor heightAccessor,
            DataLayer skyLayer,
            DataLayer blockLayer,
            BooleanSupplier liveAccessAllowed
        ) throws ReflectiveOperationException {
            FixtureLightEngine engine = (FixtureLightEngine) unsafe().allocateInstance(FixtureLightEngine.class);
            field(LevelLightEngine.class, "levelHeightAccessor").set(engine, heightAccessor);
            field(FixtureLightEngine.class, "skyLayer").set(engine, skyLayer);
            field(FixtureLightEngine.class, "blockLayer").set(engine, blockLayer);
            field(FixtureLightEngine.class, "liveAccessAllowed").set(engine, liveAccessAllowed);
            return engine;
        }

        @Override
        public LayerLightEventListener getLayerListener(LightLayer layer) {
            DataLayer target = layer == LightLayer.SKY ? this.skyLayer : this.blockLayer;
            if (target == null) {
                return LayerLightEventListener.DummyLightLayerEventListener.INSTANCE;
            }
            return (LayerLightEventListener) Proxy.newProxyInstance(
                LayerLightEventListener.class.getClassLoader(),
                new Class<?>[]{LayerLightEventListener.class},
                (proxy, method, args) -> {
                    check(this.liveAccessAllowed.getAsBoolean(),
                        "Deferred encoder accessed live light listener on thread: " + Thread.currentThread());
                    if ("getDataLayerData".equals(method.getName())) {
                        return ((SectionPos) args[0]).y() == 0 ? target : null;
                    }
                    throw new AssertionError("Unexpected light listener call: " + method.getName());
                }
            );
        }
    }

    /**
     * 8-section chunk fixture spanning y = -64..63 (minSectionY = -4, height = 128) covering every
     * PalettedContainer regime for both BlockStates and Biomes, all 6 Heightmap.Types, light nibbles,
     * and 7 BlockEntities crossing BLOCK_ENTITY_LIMIT = 4.
     */
    private static final class WireChunkFixture {
        static final int SECTION_COUNT = 8;

        final ServerLevel level;
        final LevelChunk chunk;
        final ChunkPos chunkPos = new ChunkPos(-3, 5); // baseX = -48, baseZ = 80
        final IdMapper<Holder<Biome>> biomeIds = new IdMapper<>();
        final List<Holder<Biome>> biomeCatalog = new ArrayList<>(12);
        final Holder<Biome> defaultBiome;
        final LevelLightEngine lighting;
        final DataLayer skyLight = new DataLayer();
        final DataLayer blockLight = new DataLayer();
        volatile boolean allowLiveAccess = true;

        final short[] expectedNonEmptyCounts = new short[SECTION_COUNT];
        final short[] expectedFluidCounts = new short[SECTION_COUNT];
        final int[] expectedStateBits = new int[SECTION_COUNT];
        final int[] expectedDistinctStates = new int[SECTION_COUNT];
        final int[] expectedBiomeBits = new int[SECTION_COUNT];
        final int[] expectedDistinctBiomes = new int[SECTION_COUNT];
        final int[] expectedSectionSizes = new int[SECTION_COUNT];
        final int expectedTotalSectionBytes;
        final BlockState[][] expectedBlocks = new BlockState[SECTION_COUNT][4096];
        @SuppressWarnings("unchecked")
        final Holder<Biome>[][] expectedBiomes = new Holder[SECTION_COUNT][64];
        final Map<Heightmap.Types, long[]> expectedClientHeightmaps = new EnumMap<>(Heightmap.Types.class);
        final Map<Heightmap.Types, Heightmap> liveHeightmaps = new EnumMap<>(Heightmap.Types.class);
        final List<FixtureBlockEntity> blockEntities = new ArrayList<>(7);

        WireChunkFixture(RegistryAccess registries, List<BlockState> catalog, int globalBlockBits)
            throws ReflectiveOperationException {
            Unsafe allocator = unsafe();
            this.level = (ServerLevel) allocator.allocateInstance(ServerLevel.class);
            field(Level.class, "registryAccess").set(this.level, registries);
            field(Level.class, "chunkPacketBlockController").set(this.level, ChunkPacketBlockController.NO_OPERATION_INSTANCE);

            LevelHeightAccessor heightAccessor = LevelHeightAccessor.create(-64, 128);
            this.skyLight.set(3, 5, 7, 14);
            this.blockLight.set(1, 2, 3, 9);
            FixtureLightEngine lightEngine = FixtureLightEngine.create(
                heightAccessor, this.skyLight, this.blockLight, () -> this.allowLiveAccess
            );
            ServerChunkCache chunkCache = (ServerChunkCache) allocator.allocateInstance(ServerChunkCache.class);
            field(ServerChunkCache.class, "lightEngine").set(chunkCache, lightEngine);
            field(ServerLevel.class, "chunkSource").set(this.level, chunkCache);
            this.lighting = lightEngine;

            this.chunk = (LevelChunk) allocator.allocateInstance(LevelChunk.class);
            field(LevelChunk.class, "level").set(this.chunk, this.level);
            field(ChunkAccess.class, "chunkPos").set(this.chunk, this.chunkPos);
            field(ChunkAccess.class, "levelHeightAccessor").set(this.chunk, heightAccessor);

            // 12 biomes -> globalPaletteBitsInMemory = Mth.ceillog2(12) = 4.
            for (int i = 0; i < 12; i++) {
                Holder<Biome> b = makeBiome(0x102030 + i * 0x050403);
                this.biomeIds.add(b);
                this.biomeCatalog.add(b);
            }
            this.defaultBiome = this.biomeCatalog.get(0);

            Strategy<BlockState> blockStrategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
            Strategy<Holder<Biome>> biomeStrategy = Strategy.createForBiomes(this.biomeIds);
            LevelChunkSection[] sections = new LevelChunkSection[SECTION_COUNT];

            // Section 0 (y=-64..-49): 100% empty AIR (0-bit SingleValuePalette, 0-bit Biome SingleValuePalette)
            sections[0] = buildSection(0, Blocks.AIR.defaultBlockState(), 1, List.of(Blocks.AIR.defaultBlockState()),
                1, blockStrategy, biomeStrategy, 0, 0);

            // Section 1 (y=-48..-33): Uniform single non-air entry DEEPSLATE across all 4096 positions (0-bit SingleValuePalette, 1-bit Biome LinearPalette)
            sections[1] = buildSection(1, Blocks.DEEPSLATE.defaultBlockState(), 1, List.of(Blocks.DEEPSLATE.defaultBlockState()),
                2, blockStrategy, biomeStrategy, 0, 1);

            // Section 2 (y=-32..-17): 3 distinct states -> 4-bit LinearPalette, 4 biomes -> 2-bit LinearPalette
            sections[2] = buildSection(2, Blocks.AIR.defaultBlockState(), 3,
                List.of(Blocks.AIR.defaultBlockState(), Blocks.STONE.defaultBlockState(), Blocks.GRANITE.defaultBlockState()),
                4, blockStrategy, biomeStrategy, 4, 2);

            // Section 3 (y=-16..-1): 15 distinct states -> 4-bit LinearPalette near capacity, 7 biomes -> 3-bit LinearPalette (21 entries/long)
            sections[3] = buildSection(3, Blocks.AIR.defaultBlockState(), 15,
                prependAir(catalog.subList(0, 14)), 7, blockStrategy, biomeStrategy, 4, 3);

            // Section 4 (y=0..15): 25 distinct states -> 5-bit HashMapPalette (12 entries/long, 4 padding bits/long), 10 biomes -> 4-bit GlobalPalette!
            sections[4] = buildSection(4, Blocks.AIR.defaultBlockState(), 25,
                prependAir(catalog.subList(0, 24)), 10, blockStrategy, biomeStrategy, 5, 4);

            // Section 5 (y=16..31): 160 distinct states -> 8-bit HashMapPalette, 1 biome -> 0-bit SingleValuePalette
            sections[5] = buildSection(5, Blocks.AIR.defaultBlockState(), 160,
                prependAir(catalog.subList(0, 159)), 1, blockStrategy, biomeStrategy, 8, 0);

            // Section 6 (y=32..47): 300 distinct states -> direct GlobalPalette (0 wire palette bytes!), 2 biomes -> 1-bit LinearPalette
            sections[6] = buildSection(6, Blocks.AIR.defaultBlockState(), 300,
                prependAir(catalog.subList(0, 299)), 2, blockStrategy, biomeStrategy, globalBlockBits, 1);

            // Section 7 (y=48..63): AIR + CAVE_AIR -> 4-bit LinearPalette (2 states) with nonEmptyBlockCount == 0!
            sections[7] = buildSection(7, Blocks.AIR.defaultBlockState(), 2,
                List.of(Blocks.AIR.defaultBlockState(), Blocks.CAVE_AIR.defaultBlockState()),
                4, blockStrategy, biomeStrategy, 4, 2);

            field(ChunkAccess.class, "sections").set(this.chunk, sections);

            int totalSize = 0;
            for (int s = 0; s < SECTION_COUNT; s++) {
                this.expectedSectionSizes[s] = sections[s].getSerializedSize();
                totalSize += this.expectedSectionSizes[s];
            }
            this.expectedTotalSectionBytes = totalSize;

            // Attach all 6 Heightmap.Types (3 client + 3 non-client) to verify sendToClient() filtering & cloning.
            int seed = 1;
            for (Heightmap.Types type : Heightmap.Types.values()) {
                Heightmap hm = new Heightmap(this.chunk, type);
                long[] raw = hm.getRawData();
                for (int i = 0; i < raw.length; i++) {
                    raw[i] = 0x0102030405060708L * (seed + i + 1L) ^ (type.ordinal() * 0x1111L);
                }
                seed += 17;
                this.liveHeightmaps.put(type, hm);
                if (type.sendToClient()) {
                    this.expectedClientHeightmaps.put(type, raw.clone());
                }
            }
            field(ChunkAccess.class, "heightmaps").set(this.chunk, this.liveHeightmaps);

            // Populate 7 BlockEntities across negative & positive Y and corner localXZ, crossing BLOCK_ENTITY_LIMIT = 4.
            int baseX = this.chunkPos.getMinBlockX(); // -48
            int baseZ = this.chunkPos.getMinBlockZ(); // 80

            // BE #1 (inline #1): local (0, 0) -> packedXZ=0x00, y=-64, CHEST, 7 collision-free keys (16-bucket fastutil table parity
            // across new CompoundTag() and CompoundTag#copy()) + nested CompoundTag + int[] + ListTag + PublicBukkitValues
            CompoundTag chestTag = new CompoundTag();
            chestTag.putInt("gamma", 11);
            chestTag.putInt("tier", 2);
            chestTag.putInt("mode", 3);
            chestTag.putLong("seed", 9876543210L);
            CompoundTag nested = new CompoundTag();
            nested.putString("owner", "ulyx");
            chestTag.put("nested", nested);
            chestTag.putIntArray("slots", new int[]{3, 1, 4, 1, 5});
            ListTag hist = new ListTag();
            hist.add(IntTag.valueOf(77));
            hist.add(IntTag.valueOf(88));
            chestTag.put("hist", hist);
            CompoundTag pdc = new CompoundTag();
            pdc.putString("plugin:secret", "strip-me");
            chestTag.put("PublicBukkitValues", pdc);
            this.blockEntities.add(new FixtureBlockEntity(
                this.level, new BlockPos(baseX, -64, baseZ), BlockEntityTypes.CHEST,
                Blocks.CHEST.defaultBlockState(), chestTag, true, () -> this.allowLiveAccess
            ));

            // BE #2 (inline #2): local (15, 15) -> packedXZ=0xFF ((byte)-1), y=-1, HOPPER, empty tag -> null on wire
            this.blockEntities.add(new FixtureBlockEntity(
                this.level, new BlockPos(baseX + 15, -1, baseZ + 15), BlockEntityTypes.HOPPER,
                Blocks.HOPPER.defaultBlockState(), new CompoundTag(), true, () -> this.allowLiveAccess
            ));

            // BE #3 (inline #3): local (15, 0) -> packedXZ=0xF0, y=0, SIGN, ONLY PublicBukkitValues -> stripped to empty -> null on wire
            CompoundTag onlyPdc = new CompoundTag();
            CompoundTag innerPdc = new CompoundTag();
            innerPdc.putInt("k", 1);
            onlyPdc.put("PublicBukkitValues", innerPdc);
            this.blockEntities.add(new FixtureBlockEntity(
                this.level, new BlockPos(baseX + 15, 0, baseZ), BlockEntityTypes.SIGN,
                Blocks.OAK_SIGN.defaultBlockState(), onlyPdc, true, () -> this.allowLiveAccess
            ));

            // BE #4 (inline #4, exact limit=4): local (0, 15) -> packedXZ=0x0F, y=319, BEACON
            this.blockEntities.add(new FixtureBlockEntity(
                this.level, new BlockPos(baseX, 319, baseZ + 15), BlockEntityTypes.BEACON,
                Blocks.BEACON.defaultBlockState(), tagWithValue("Levels", 4), true, () -> this.allowLiveAccess
            ));

            // BE #5 (overflow #1, count=5 > 4, non-null update packet -> extraPackets[0]): local (9, 6), y=-2032, COMPARATOR
            this.blockEntities.add(new FixtureBlockEntity(
                this.level, new BlockPos(baseX + 9, -2032, baseZ + 6), BlockEntityTypes.COMPARATOR,
                Blocks.COMPARATOR.defaultBlockState(), tagWithValue("overflow", 55), true, () -> this.allowLiveAccess
            ));

            // BE #6 (overflow #2, count=6 > 4, NULL update packet -> falls back to inline blockEntitiesData[4]!): local (8, 7) -> 0x87, y=2031, BARREL
            this.blockEntities.add(new FixtureBlockEntity(
                this.level, new BlockPos(baseX + 8, 2031, baseZ + 7), BlockEntityTypes.BARREL,
                Blocks.BARREL.defaultBlockState(), tagWithValue("fallback", 66), false, () -> this.allowLiveAccess
            ));

            // BE #7 (overflow #3, count=7 > 4, non-null update packet -> extraPackets[1]): local (14, 14), y=63, ENDER_CHEST
            this.blockEntities.add(new FixtureBlockEntity(
                this.level, new BlockPos(baseX + 14, 63, baseZ + 14), BlockEntityTypes.ENDER_CHEST,
                Blocks.ENDER_CHEST.defaultBlockState(), tagWithValue("overflow", 77), true, () -> this.allowLiveAccess
            ));

            Map<BlockPos, BlockEntity> beMap = new LinkedHashMap<>();
            for (FixtureBlockEntity be : this.blockEntities) {
                beMap.put(be.getBlockPos(), be);
            }
            field(ChunkAccess.class, "blockEntities").set(this.chunk, beMap);
        }

        private static List<BlockState> prependAir(List<BlockState> nonAir) {
            List<BlockState> list = new ArrayList<>(nonAir.size() + 1);
            list.add(Blocks.AIR.defaultBlockState());
            list.addAll(nonAir);
            return list;
        }

        private LevelChunkSection buildSection(
            int sectionIdx,
            BlockState initialBlock,
            int distinctStatesCount,
            List<BlockState> palettePool,
            int distinctBiomesCount,
            Strategy<BlockState> blockStrategy,
            Strategy<Holder<Biome>> biomeStrategy,
            int expectedBlockBits,
            int expectedBiomeBits
        ) throws ReflectiveOperationException {
            check(palettePool.size() == distinctStatesCount, "Pool size mismatch for section " + sectionIdx);
            PalettedContainer<BlockState> states = new PalettedContainer<>(initialBlock, blockStrategy);
            PalettedContainer<Holder<Biome>> biomes = new PalettedContainer<>(this.defaultBiome, biomeStrategy);
            LevelChunkSection section = new LevelChunkSection(states, biomes);

            short nonEmpty = 0;
            short expectedFluids = 0;
            for (int idx = 0; idx < 4096; idx++) {
                int x = idx & 15;
                int z = (idx >> 4) & 15;
                int y = (idx >> 8) & 15;
                // Ensure every state in palettePool appears at least once, then distribute deterministically.
                BlockState chosen = idx < distinctStatesCount
                    ? palettePool.get(idx)
                    : palettePool.get((idx * 31 + sectionIdx * 7) % distinctStatesCount);
                if (chosen != initialBlock) {
                    section.setBlockState(x, y, z, chosen);
                } else if (!initialBlock.isAir()) {
                    // Already filled with initialBlock; nonEmpty counted below.
                }
                if (!chosen.isAir()) {
                    nonEmpty++;
                }
                if (!chosen.getFluidState().isEmpty()) {
                    expectedFluids++;
                }
                this.expectedBlocks[sectionIdx][idx] = chosen;
            }

            for (int bIdx = 0; bIdx < 64; bIdx++) {
                int bx = bIdx & 3;
                int bz = (bIdx >> 2) & 3;
                int by = (bIdx >> 4) & 3;
                Holder<Biome> chosenBiome = bIdx < distinctBiomesCount
                    ? this.biomeCatalog.get(bIdx)
                    : this.biomeCatalog.get((bIdx * 13 + sectionIdx * 3) % distinctBiomesCount);
                if (chosenBiome != this.defaultBiome) {
                    ((PalettedContainer<Holder<Biome>>) section.getBiomes()).set(bx, by, bz, chosenBiome);
                }
                this.expectedBiomes[sectionIdx][bIdx] = chosenBiome;
            }

            short actualNonEmpty = field(LevelChunkSection.class, "nonEmptyBlockCount").getShort(section);
            check(actualNonEmpty == nonEmpty,
                "Fixture section " + sectionIdx + " nonEmpty count mismatch: actual=" + actualNonEmpty + ", expected=" + nonEmpty);
            short actualFluids = field(LevelChunkSection.class, "fluidCount").getShort(section);
            check(actualFluids == expectedFluids,
                "Fixture section " + sectionIdx + " fluid count mismatch: actual=" + actualFluids + ", expected=" + expectedFluids);
            check(section.getStates().bitsPerEntry() == expectedBlockBits,
                "Fixture section " + sectionIdx + " block bitsPerEntry=" + section.getStates().bitsPerEntry() + ", expected=" + expectedBlockBits);
            check(((PalettedContainer<Holder<Biome>>) section.getBiomes()).bitsPerEntry() == expectedBiomeBits,
                "Fixture section " + sectionIdx + " biome bitsPerEntry mismatch");

            this.expectedNonEmptyCounts[sectionIdx] = nonEmpty;
            this.expectedFluidCounts[sectionIdx] = expectedFluids;
            this.expectedStateBits[sectionIdx] = expectedBlockBits;
            this.expectedDistinctStates[sectionIdx] = distinctStatesCount;
            this.expectedBiomeBits[sectionIdx] = expectedBiomeBits;
            this.expectedDistinctBiomes[sectionIdx] = distinctBiomesCount;
            return section;
        }

        void mutateEverythingInPlace(List<BlockState> catalog) {
            LevelChunkSection[] sections = this.chunk.getSections();
            // Promote section 0 from 0-bit AIR to 4-bit multi-block
            sections[0].setBlockState(0, 0, 0, Blocks.DIAMOND_BLOCK.defaultBlockState());
            sections[0].setBlockState(15, 15, 15, Blocks.OBSIDIAN.defaultBlockState());
            // Promote section 1 from 0-bit DEEPSLATE to 5-bit HashMapPalette
            for (int i = 0; i < 20; i++) {
                sections[1].setBlockState(i & 15, (i >> 4) & 15, (i * 3) & 15, catalog.get(i));
            }
            // Promote section 3 from 4-bit LinearPalette to 15-bit GlobalPalette
            for (int i = 0; i < 280; i++) {
                sections[3].setBlockState(i & 15, (i >> 8) & 15, (i >> 4) & 15, catalog.get(i));
            }
            // Mutate remaining sections and all biome containers
            for (int s = 0; s < SECTION_COUNT; s++) {
                sections[s].setBlockState(7, 7, 7, Blocks.GOLD_ORE.defaultBlockState());
                ((PalettedContainer<Holder<Biome>>) sections[s].getBiomes()).set(0, 0, 0, this.biomeCatalog.get(11));
                ((PalettedContainer<Holder<Biome>>) sections[s].getBiomes()).set(3, 3, 3, this.biomeCatalog.get(10));
            }
            // Mutate live heightmaps and light layers
            for (Heightmap hm : this.liveHeightmaps.values()) {
                long[] raw = hm.getRawData();
                Arrays.fill(raw, ~0L);
            }
            this.skyLight.set(3, 5, 7, 1);
            this.blockLight.set(1, 2, 3, 2);
            mutateBlockEntityTagsOnly();
        }

        void mutateBlockEntityTagsOnly() {
            // Mutate BE #1 nested compound, int[] elements in-place, ListTag, and top-level primitives
            CompoundTag chest = this.blockEntities.get(0).liveTag;
            chest.putInt("gamma", 999);
            chest.putInt("tier", 999);
            chest.getCompoundOrEmpty("nested").putString("owner", "corrupted");
            chest.getIntArray("slots").orElseThrow()[0] = 9999;
            chest.getListOrEmpty("hist").set(0, IntTag.valueOf(9999));

            // Populate BE #2's previously empty tag
            this.blockEntities.get(1).liveTag.putInt("lateKey", 42);

            // Mutate BE #4..#7 tags
            for (int i = 3; i < this.blockEntities.size(); i++) {
                this.blockEntities.get(i).liveTag.putInt("Levels", 999);
                this.blockEntities.get(i).liveTag.putInt("overflow", 999);
                this.blockEntities.get(i).liveTag.putInt("fallback", 999);
            }
        }
    }

    private static final class FixtureBlockEntity extends BlockEntity {
        final CompoundTag liveTag;
        final boolean hasUpdatePacket;
        final BooleanSupplier liveAccessAllowed;

        FixtureBlockEntity(
            ServerLevel level,
            BlockPos pos,
            BlockEntityType<?> type,
            BlockState validBlockState,
            CompoundTag initialTag,
            boolean hasUpdatePacket,
            BooleanSupplier liveAccessAllowed
        ) {
            super(type, pos, validBlockState);
            this.setLevel(level);
            this.liveTag = initialTag;
            this.hasUpdatePacket = hasUpdatePacket;
            this.liveAccessAllowed = liveAccessAllowed;
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            check(this.liveAccessAllowed.getAsBoolean(),
                "Deferred encoder accessed live BlockEntity#getUpdateTag on thread: " + Thread.currentThread());
            return this.liveTag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            check(this.liveAccessAllowed.getAsBoolean(),
                "Deferred encoder accessed live BlockEntity#getUpdatePacket on thread: " + Thread.currentThread());
            if (!this.hasUpdatePacket) {
                return null;
            }
            CompoundTag sanitized = this.sanitizeSentNbt(this.liveTag.copy());
            return new ClientboundBlockEntityDataPacket(this.getBlockPos(), this.getType(), sanitized);
        }
    }

    /**
     * 6-section chunk fixture with presetValues (predefinedObjects) configured per section to test
     * Paper's ChunkPacketInfo<BlockState> Anti-Xray wire hook across SingleValuePalette (0-bit),
     * LinearPalette (4-bit EngineMode.HIDE), HashMapPalette (5-bit EngineMode.OBFUSCATE & 8-bit),
     * and GlobalPalette (15-bit).
     */
    private static final class AntiXrayChunkFixture {
        static final int SECTION_COUNT = 6;

        final ServerLevel level;
        final LevelChunk chunk;
        final LevelLightEngine lighting;
        final IdMapper<Holder<Biome>> biomeIds = new IdMapper<>();
        final Holder<Biome> defaultBiome;
        final Holder<Biome> altBiome;
        final BlockState[][] presets = new BlockState[SECTION_COUNT][];
        final int[] expectedBits = new int[SECTION_COUNT];
        final BlockState[][] originalBlocks = new BlockState[SECTION_COUNT][4096];
        final BlockState[][] expectedAfterObfuscation = new BlockState[SECTION_COUNT][4096];
        @SuppressWarnings("unchecked")
        final Holder<Biome>[][] expectedBiomes = new Holder[SECTION_COUNT][64];

        AntiXrayChunkFixture(RegistryAccess registries, List<BlockState> catalog, int globalBlockBits)
            throws ReflectiveOperationException {
            Unsafe allocator = unsafe();
            this.level = (ServerLevel) allocator.allocateInstance(ServerLevel.class);
            field(Level.class, "registryAccess").set(this.level, registries);
            field(Level.class, "chunkPacketBlockController").set(this.level, ChunkPacketBlockController.NO_OPERATION_INSTANCE);

            this.lighting = new LevelLightEngine(new LightChunkGetter() {
                @Override
                public LightChunk getChunkForLighting(int x, int z) {
                    return null;
                }

                @Override
                public EmptyBlockGetter getLevel() {
                    return EmptyBlockGetter.INSTANCE;
                }
            }, false, false);

            this.chunk = (LevelChunk) allocator.allocateInstance(LevelChunk.class);
            field(LevelChunk.class, "level").set(this.chunk, this.level);
            field(ChunkAccess.class, "chunkPos").set(this.chunk, new ChunkPos(4, -7));
            field(ChunkAccess.class, "levelHeightAccessor").set(this.chunk, LevelHeightAccessor.create(-64, 96));

            this.defaultBiome = makeBiome(0x224466);
            this.altBiome = makeBiome(0x664422);
            this.biomeIds.add(this.defaultBiome);
            this.biomeIds.add(this.altBiome);

            Strategy<BlockState> blockStrategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
            Strategy<Holder<Biome>> biomeStrategy = Strategy.createForBiomes(this.biomeIds);

            // Section 0: All AIR (0-bit SingleValuePalette), presetValues=[DEEPSLATE, DEEPSLATE_DIAMOND_ORE]
            this.presets[0] = new BlockState[]{
                Blocks.DEEPSLATE.defaultBlockState(),
                Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState()
            };
            this.expectedBits[0] = 0;

            // Section 1: Uniform DEEPSLATE (0-bit SingleValuePalette), presetValues=[DEEPSLATE, DEEPSLATE_GOLD_ORE]
            this.presets[1] = new BlockState[]{
                Blocks.DEEPSLATE.defaultBlockState(),
                Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState()
            };
            this.expectedBits[1] = 0;

            // Section 2: EngineMode.HIDE 1-preset [DEEPSLATE] -> 4-bit LinearPalette (16 + 1 - 1 = 16 -> ceillog2(16) = 4!)
            this.presets[2] = new BlockState[]{Blocks.DEEPSLATE.defaultBlockState()};
            this.expectedBits[2] = 4;

            // Section 3: EngineMode.OBFUSCATE 5-preset -> 5-bit HashMapPalette (12 entries/long, 4 unused MSB bits/long)
            // Note: EMERALD_ORE & LAPIS/GOLD_ORE are NOT placed in the chunk; they only enter the wire palette via presetValues!
            this.presets[3] = new BlockState[]{
                Blocks.STONE.defaultBlockState(),
                Blocks.EMERALD_ORE.defaultBlockState(),
                Blocks.GOLD_ORE.defaultBlockState(),
                Blocks.IRON_ORE.defaultBlockState(),
                Blocks.COAL_ORE.defaultBlockState()
            };
            this.expectedBits[3] = 5;

            // Section 4: 8-bit HashMapPalette (140 distinct states), presetValues=[STONE, COPPER_ORE]
            this.presets[4] = new BlockState[]{
                Blocks.STONE.defaultBlockState(),
                Blocks.COPPER_ORE.defaultBlockState()
            };
            this.expectedBits[4] = 8;

            // Section 5: 15-bit GlobalPalette (300 distinct states), presetValues=[STONE, DIAMOND_ORE]
            this.presets[5] = new BlockState[]{
                Blocks.STONE.defaultBlockState(),
                Blocks.DIAMOND_ORE.defaultBlockState()
            };
            this.expectedBits[5] = globalBlockBits;

            LevelChunkSection[] sections = new LevelChunkSection[SECTION_COUNT];
            for (int s = 0; s < SECTION_COUNT; s++) {
                BlockState initState = (s == 0) ? Blocks.AIR.defaultBlockState()
                    : (s <= 2 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState());
                PalettedContainer<BlockState> states = new PalettedContainer<>(initState, blockStrategy, this.presets[s]);
                PalettedContainer<Holder<Biome>> biomes = new PalettedContainer<>(this.defaultBiome, biomeStrategy);
                LevelChunkSection sec = new LevelChunkSection(states, biomes);

                for (int idx = 0; idx < 4096; idx++) {
                    BlockState chosen = initState;
                    if (s == 2) {
                        if (idx % 17 == 0) {
                            chosen = Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState();
                        } else if (idx % 29 == 0) {
                            chosen = Blocks.TUFF.defaultBlockState();
                        }
                    } else if (s == 3) {
                        if (idx == 11 || idx == 12 || idx == 2048 || idx == 4095) {
                            chosen = Blocks.DIAMOND_ORE.defaultBlockState();
                        } else if (idx % 19 == 0) {
                            chosen = Blocks.GRANITE.defaultBlockState();
                        }
                    } else if (s == 4) {
                        // Populate 140 distinct states while keeping COPPER_ORE absent from placed blocks unless in catalog.
                        if (idx < 140) {
                            BlockState candidate = catalog.get(idx);
                            chosen = candidate == Blocks.COPPER_ORE.defaultBlockState()
                                ? Blocks.OBSIDIAN.defaultBlockState() : candidate;
                        }
                    } else if (s == 5) {
                        if (idx < 300) {
                            chosen = catalog.get(idx);
                        }
                    }
                    if (chosen != initState) {
                        sec.setBlockState(idx & 15, (idx >> 8) & 15, (idx >> 4) & 15, chosen);
                    }
                    this.originalBlocks[s][idx] = chosen;
                    this.expectedAfterObfuscation[s][idx] = chosen;
                }

                for (int bIdx = 0; bIdx < 64; bIdx++) {
                    Holder<Biome> b = ((bIdx + s) & 1) == 0 ? this.defaultBiome : this.altBiome;
                    if (b != this.defaultBiome) {
                        ((PalettedContainer<Holder<Biome>>) sec.getBiomes()).set(bIdx & 3, (bIdx >> 4) & 3, (bIdx >> 2) & 3, b);
                    }
                    this.expectedBiomes[s][bIdx] = b;
                }

                check(sec.getStates().bitsPerEntry() == this.expectedBits[s],
                    "AntiXray section " + s + " bitsPerEntry=" + sec.getStates().bitsPerEntry() + ", expected=" + this.expectedBits[s]);
                sections[s] = sec;
            }

            field(ChunkAccess.class, "sections").set(this.chunk, sections);
            field(ChunkAccess.class, "heightmaps").set(this.chunk, new EnumMap<>(Heightmap.Types.class));
            field(ChunkAccess.class, "blockEntities").set(this.chunk, new LinkedHashMap<>());
        }
    }

    private static final class WireVerifyingAntiXrayController extends ChunkPacketBlockController {
        private final AntiXrayChunkFixture fixture;
        ChunkPacketInfo<BlockState> capturedInfo;

        WireVerifyingAntiXrayController(AntiXrayChunkFixture fixture) {
            this.fixture = fixture;
        }

        @Override
        public BlockState[] getPresetBlockStates(Level level, ChunkPos chunkPos, int chunkSectionY) {
            int idx = chunkSectionY - (-4);
            return idx >= 0 && idx < AntiXrayChunkFixture.SECTION_COUNT ? this.fixture.presets[idx] : null;
        }

        @Override
        public boolean shouldModify(net.minecraft.server.level.ServerPlayer player, LevelChunk chunk) {
            return true;
        }

        @Override
        public ChunkPacketInfo<BlockState> getChunkPacketInfo(
            ClientboundLevelChunkWithLightPacket chunkPacket,
            LevelChunk chunk
        ) {
            return new ChunkPacketInfo<>(chunkPacket, chunk);
        }

        @Override
        public void modifyBlocks(
            ClientboundLevelChunkWithLightPacket chunkPacket,
            ChunkPacketInfo<BlockState> chunkPacketInfo
        ) {
            if (chunkPacketInfo == null) {
                chunkPacket.setReady(true);
                return;
            }
            // Leave packet unready until verifyAndObfuscateInPlace() runs, mirroring async ChunkPacketInfoAntiXray.
            this.capturedInfo = chunkPacketInfo;
        }

        void verifyAndObfuscateInPlace() {
            ChunkPacketInfo<BlockState> info = this.capturedInfo;
            byte[] buffer = info.getBuffer();
            check(buffer != null && buffer.length > 0, "ChunkPacketInfo#getBuffer() is null or empty");

            FriendlyByteBuf sectionCursor = new FriendlyByteBuf(Unpooled.wrappedBuffer(buffer));
            BitStorageReader reader = new BitStorageReader();
            reader.setBuffer(buffer);
            try {
                for (int s = 0; s < AntiXrayChunkFixture.SECTION_COUNT; s++) {
                    int sectionOffset = sectionCursor.readerIndex();
                    sectionCursor.readShort(); // nonEmptyBlockCount (2 bytes)
                    sectionCursor.readShort(); // fluidCount (2 bytes, 26.2+)
                    int wireBits = sectionCursor.readUnsignedByte(); // bitsPerEntry (1 byte)

                    check(wireBits == this.fixture.expectedBits[s],
                        "Section " + s + " wire bitsPerEntry=" + wireBits + ", expected=" + this.fixture.expectedBits[s]);
                    check(info.getBits(s) == wireBits,
                        "ChunkPacketInfo#getBits(" + s + ")=" + info.getBits(s) + " != wireBits=" + wireBits);
                    check(Arrays.equals(info.getPresetValues(s), this.fixture.presets[s]),
                        "ChunkPacketInfo#getPresetValues(" + s + ") mismatch");

                    Palette<BlockState> palette = info.getPalette(s);
                    check(palette != null, "ChunkPacketInfo#getPalette(" + s + ") is null");

                    List<BlockState> wirePalette = null;
                    if (wireBits == 0) {
                        check(!info.isWritten(s), "0-bit SingleValuePalette section " + s + " must report isWritten=false");
                        check(palette instanceof SingleValuePalette, "Expected SingleValuePalette for section " + s);
                        int singleId = VarInt.read(sectionCursor);
                        check(palette.valueFor(0) == Block.BLOCK_STATE_REGISTRY.byIdOrThrow(singleId),
                            "SingleValuePalette entry mismatch on wire in section " + s);
                    } else if (wireBits <= 8) {
                        check(info.isWritten(s), "Multi-entry section " + s + " must report isWritten=true");
                        if (wireBits == 4) {
                            check(palette instanceof LinearPalette, "Expected 4-bit LinearPalette for section " + s);
                        } else {
                            check(palette instanceof HashMapPalette, "Expected HashMapPalette for section " + s);
                        }
                        int palSize = VarInt.read(sectionCursor);
                        wirePalette = new ArrayList<>(palSize);
                        for (int p = 0; p < palSize; p++) {
                            BlockState entry = Block.BLOCK_STATE_REGISTRY.byIdOrThrow(VarInt.read(sectionCursor));
                            check(palette.valueFor(p) == entry,
                                "ChunkPacketInfo palette[" + p + "] diverged from wire palette in section " + s);
                            wirePalette.add(entry);
                        }
                        // Every preset BlockState (predefinedObject) MUST already be pre-registered in the palette!
                        for (BlockState preset : info.getPresetValues(s)) {
                            int presetId = palette.idFor(preset, PaletteResize.noResizeExpected());
                            check(presetId >= 0 && presetId < palSize && wirePalette.get(presetId) == preset,
                                "Preset state " + preset + " missing from wire palette of section " + s);
                        }
                    } else {
                        check(info.isWritten(s), "GlobalPalette section " + s + " must report isWritten=true");
                        check(palette instanceof GlobalPalette, "Expected GlobalPalette for section " + s);
                    }

                    // CRITICAL WIRE ASSERTION: ChunkPacketInfo#getIndex(s) must equal the exact byte offset
                    // where the section's BitStorage raw long[] begins in buffer!
                    int expectedStorageByteOffset = sectionCursor.readerIndex();
                    check(info.getIndex(s) == expectedStorageByteOffset,
                        "ChunkPacketInfo#getIndex(" + s + ")=" + info.getIndex(s)
                            + " != actual wire storage offset " + expectedStorageByteOffset);

                    if (wireBits > 0) {
                        int valuesPerLong = 64 / wireBits;
                        int longCount = (4096 + valuesPerLong - 1) / valuesPerLong;
                        long mask = (1L << wireBits) - 1L;

                        // Verify BitStorageReader AND direct big-endian bit/byte offset math across all 4096 positions!
                        reader.setBits(wireBits);
                        reader.setIndex(info.getIndex(s));
                        for (int idx = 0; idx < 4096; idx++) {
                            int readerId = reader.read();
                            int wordByteOffset = info.getIndex(s) + (idx / valuesPerLong) * 8;
                            int bitOffsetInLong = (idx % valuesPerLong) * wireBits;
                            long rawWord = readBigEndianLong(buffer, wordByteOffset);
                            int manualId = (int) ((rawWord >>> bitOffsetInLong) & mask);
                            check(readerId == manualId,
                                "BitStorageReader vs manual bit offset mismatch in section " + s + " at idx=" + idx);
                            BlockState resolved = palette.valueFor(readerId);
                            check(resolved == this.fixture.originalBlocks[s][idx],
                                "ChunkPacketInfo storage decode mismatch in section " + s + " at idx=" + idx);
                        }

                        // Advance sectionCursor past block storage longs.
                        sectionCursor.skipBytes(longCount * 8);
                    }

                    // Advance sectionCursor past trailing biome PalettedContainer to align with next section!
                    int biomeBits = sectionCursor.readUnsignedByte();
                    if (biomeBits == 0) {
                        VarInt.read(sectionCursor);
                    } else {
                        if (biomeBits <= 3) {
                            int bPalLen = VarInt.read(sectionCursor);
                            for (int p = 0; p < bPalLen; p++) {
                                VarInt.read(sectionCursor);
                            }
                        }
                        int bValsPerLong = 64 / biomeBits;
                        int bLongs = (64 + bValsPerLong - 1) / bValsPerLong;
                        sectionCursor.skipBytes(bLongs * 8);
                    }

                    check(sectionCursor.readerIndex() - sectionOffset == this.fixture.chunk.getSections()[s].getSerializedSize(),
                        "Cursor advance mismatch for AntiXray section " + s);
                }

                check(sectionCursor.readableBytes() == 0,
                    "ChunkPacketInfo buffer had trailing bytes after walking all sections: " + sectionCursor.readableBytes());
            } finally {
                sectionCursor.release();
            }

            // Now apply real in-place BitStorageWriter obfuscation using presetValues palette IDs:
            // - Section 2 (4-bit LinearPalette, EngineMode.HIDE): hide DEEPSLATE_REDSTONE_ORE -> DEEPSLATE
            obfuscateTargetIndices(
                info, 2, Blocks.DEEPSLATE.defaultBlockState(),
                idx -> this.fixture.originalBlocks[2][idx] == Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState()
            );
            // - Section 3 (5-bit HashMapPalette, 12 entries/long): replace idx=11 (bits 55..59 of word 0),
            //   idx=12 (bits 0..4 of word 1 — right across the 64-bit word boundary!), idx=2048, idx=4095 -> EMERALD_ORE
            obfuscateTargetIndices(
                info, 3, Blocks.EMERALD_ORE.defaultBlockState(),
                idx -> idx == 11 || idx == 12 || idx == 2048 || idx == 4095
            );
            // - Section 4 (8-bit HashMapPalette): replace idx=0, 255, 1337, 4095 -> COPPER_ORE (present ONLY via presetValues!)
            obfuscateTargetIndices(
                info, 4, Blocks.COPPER_ORE.defaultBlockState(),
                idx -> idx == 0 || idx == 255 || idx == 1337 || idx == 4095
            );
            // - Section 5 (15-bit GlobalPalette): replace idx=3 (end of word 0), idx=4 (start of word 1), idx=4095 -> DIAMOND_ORE
            obfuscateTargetIndices(
                info, 5, Blocks.DIAMOND_ORE.defaultBlockState(),
                idx -> idx == 3 || idx == 4 || idx == 4095
            );

            info.getChunkPacket().setReady(true);
        }

        private void obfuscateTargetIndices(
            ChunkPacketInfo<BlockState> info,
            int sectionIdx,
            BlockState replacementPreset,
            java.util.function.IntPredicate selector
        ) {
            Palette<BlockState> palette = info.getPalette(sectionIdx);
            int replacementBits = palette instanceof GlobalPalette
                ? Block.BLOCK_STATE_REGISTRY.getId(replacementPreset)
                : palette.idFor(replacementPreset, PaletteResize.noResizeExpected());
            check(replacementBits >= 0, "Invalid replacement palette ID for " + replacementPreset);

            BitStorageWriter writer = new BitStorageWriter();
            writer.setBuffer(info.getBuffer());
            writer.setBits(info.getBits(sectionIdx));
            writer.setIndex(info.getIndex(sectionIdx));
            for (int idx = 0; idx < 4096; idx++) {
                if (selector.test(idx)) {
                    writer.write(replacementBits);
                    this.fixture.expectedAfterObfuscation[sectionIdx][idx] = replacementPreset;
                } else {
                    writer.skip();
                }
            }
            writer.flush();
        }

        private static long readBigEndianLong(byte[] buf, int idx) {
            return (((long) buf[idx]) << 56)
                | (((long) buf[idx + 1] & 0xFFL) << 48)
                | (((long) buf[idx + 2] & 0xFFL) << 40)
                | (((long) buf[idx + 3] & 0xFFL) << 32)
                | (((long) buf[idx + 4] & 0xFFL) << 24)
                | (((long) buf[idx + 5] & 0xFFL) << 16)
                | (((long) buf[idx + 6] & 0xFFL) << 8)
                | ((long) buf[idx + 7] & 0xFFL);
        }
    }
}
