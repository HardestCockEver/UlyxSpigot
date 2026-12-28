import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.CompositeByteBuf;
import io.netty.buffer.PooledByteBufAllocator;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.VarLong;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacketData;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SyncedDataHolder;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;
import sun.misc.Unsafe;

/**
 * Strict wire-level regression suite and ABBA microbenchmark for Leaf/Ulyx network optimizations:
 * {@link VarInt}, {@link VarLong}, {@link FriendlyByteBuf} bulk long arrays,
 * {@link ClientboundLightUpdatePacketData}, {@link SynchedEntityData#packDirty()},
 * {@link ClientboundCommandsPacket}, and {@link ServerEntity} useless-move filtering.
 *
 * Compatible with both Minecraft 1.21.11 (JDK 21, writeOld/getByteSizeOld) and 26.2 (JDK 25,
 * writeSlow/getByteSizeSlow) without JUnit dependencies.
 */
public final class LeafNetworkWireRegression {
    private static volatile long blackhole;

    public static void main(String[] args) throws Exception {
        // Capture raw descriptors before Bootstrap.bootStrap() wraps System.out/err in Log4j streams.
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

    private static void runAll(PrintStream out) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        // Run ABBA microbenchmarks before synthetic BufferKind tests pollute HotSpot's 2-slot inline cache.
        double[] varBench = benchmarkVarIntVarLong();
        double[] lightBench = benchmarkLightUpdatePacketData();

        int varIntCount = testVarInt();
        int varLongCount = testVarLong();
        testFriendlyByteBufLongArrays();
        testLightUpdatePacketData();
        testSynchedEntityData();
        testClientboundCommandsPacket();
        testServerEntityUselessMoveFilter();

        out.printf(
            Locale.ROOT,
            "INFO: checked %d VarInt values, %d VarLong values%n",
            varIntCount,
            varLongCount
        );
        out.printf(
            Locale.ROOT,
            "BENCH VarInt+VarLong ABBA: baseline=%.2f ns/op, ulyx=%.2f ns/op (speedup=%.2fx)%n",
            varBench[0],
            varBench[1],
            varBench[0] / varBench[1]
        );
        out.printf(
            Locale.ROOT,
            "BENCH LightUpdatePacketData ABBA: baseline=%.2f us/op, ulyx=%.2f us/op (speedup=%.2fx)%n",
            lightBench[0] / 1_000.0,
            lightBench[1] / 1_000.0,
            lightBench[0] / lightBench[1]
        );
        out.println("PASS: LeafNetworkWireRegression");
        out.flush();
    }

    private static int testVarInt() throws Exception {
        Method writeBase = findStaticMethod(VarInt.class, new String[]{"writeOld", "writeSlow"}, ByteBuf.class, int.class);
        Method sizeBase = findStaticMethod(VarInt.class, new String[]{"getByteSizeOld", "getByteSizeSlow"}, int.class);

        int[] values = buildVarIntTestValues();
        check(values.length >= 10_000, "Expected >= 10,000 VarInt test values, got " + values.length);

        ByteBuf actualHeap = Unpooled.buffer(16);
        ByteBuf baseHeap = Unpooled.buffer(16);
        ByteBuf refHeap = Unpooled.buffer(16);
        ByteBuf actualDirect = Unpooled.directBuffer(16);
        try {
            for (int v : values) {
                int actualSize = VarInt.getByteSize(v);
                int baseSize = (Integer) sizeBase.invoke(null, v);
                int refSize = referenceVarIntSize(v);
                check(actualSize == baseSize && actualSize == refSize,
                    "VarInt.getByteSize mismatch for " + v + ": actual=" + actualSize + " base=" + baseSize + " ref=" + refSize);
                check(actualSize >= 1 && actualSize <= 5, "VarInt byte size out of range for " + v + ": " + actualSize);

                actualHeap.clear();
                baseHeap.clear();
                refHeap.clear();
                actualDirect.clear();

                ByteBuf ret = VarInt.write(actualHeap, v);
                check(ret == actualHeap, "VarInt.write did not return target buffer");
                writeBase.invoke(null, baseHeap, v);
                referenceWriteVarInt(refHeap, v);
                VarInt.write(actualDirect, v);

                check(actualHeap.writerIndex() == actualSize, "VarInt actual writerIndex mismatch for " + v);
                assertBuffersEqual("VarInt heap vs baseline (" + v + ")", baseHeap, actualHeap);
                assertBuffersEqual("VarInt heap vs ref (" + v + ")", refHeap, actualHeap);
                assertBuffersEqual("VarInt direct vs baseline (" + v + ")", baseHeap, actualDirect);

                int roundTrip = VarInt.read(actualHeap);
                check(roundTrip == v && actualHeap.readableBytes() == 0,
                    "VarInt.read round-trip mismatch for " + v + ": got " + roundTrip + " rem=" + actualHeap.readableBytes());

                int directRoundTrip = VarInt.read(actualDirect);
                check(directRoundTrip == v && actualDirect.readableBytes() == 0,
                    "VarInt.read direct round-trip mismatch for " + v + ": got " + directRoundTrip);
            }

            // Verify writes preserve existing prefix bytes and advance writerIndex properly.
            int[] prefixSamples = {0, 127, 128, 16383, 16384, 2097151, 2097152, 268435455, 268435456, -1, Integer.MIN_VALUE, Integer.MAX_VALUE};
            for (int v : prefixSamples) {
                actualHeap.clear();
                baseHeap.clear();
                actualHeap.writeByte(0xAA).writeByte(0xBB).writeByte(0xCC);
                baseHeap.writeByte(0xAA).writeByte(0xBB).writeByte(0xCC);
                VarInt.write(actualHeap, v);
                writeBase.invoke(null, baseHeap, v);
                assertBuffersEqual("VarInt prefixed (" + v + ")", baseHeap, actualHeap);
                check(actualHeap.getByte(0) == (byte) 0xAA && actualHeap.getByte(1) == (byte) 0xBB && actualHeap.getByte(2) == (byte) 0xCC,
                    "VarInt.write corrupted prefix bytes for " + v);
                actualHeap.skipBytes(3);
                check(VarInt.read(actualHeap) == v && actualHeap.readableBytes() == 0,
                    "VarInt prefixed round-trip failed for " + v);
            }
        } finally {
            actualHeap.release();
            baseHeap.release();
            refHeap.release();
            actualDirect.release();
        }
        return values.length;
    }

    private static int testVarLong() throws Exception {
        Method writeBase = findStaticMethod(VarLong.class, new String[]{"writeOld", "writeSlow"}, ByteBuf.class, long.class);
        Method sizeBase = findStaticMethod(VarLong.class, new String[]{"getByteSizeOld", "getByteSizeSlow"}, long.class);

        long[] values = buildVarLongTestValues();
        check(values.length >= 20_000, "Expected >= 20,000 VarLong test values, got " + values.length);

        ByteBuf actualHeap = Unpooled.buffer(24);
        ByteBuf baseHeap = Unpooled.buffer(24);
        ByteBuf refHeap = Unpooled.buffer(24);
        ByteBuf actualDirect = Unpooled.directBuffer(24);
        try {
            for (long v : values) {
                int actualSize = VarLong.getByteSize(v);
                int baseSize = (Integer) sizeBase.invoke(null, v);
                int refSize = referenceVarLongSize(v);
                check(actualSize == baseSize && actualSize == refSize,
                    "VarLong.getByteSize mismatch for " + v + ": actual=" + actualSize + " base=" + baseSize + " ref=" + refSize);
                check(actualSize >= 1 && actualSize <= 10, "VarLong byte size out of range for " + v + ": " + actualSize);

                actualHeap.clear();
                baseHeap.clear();
                refHeap.clear();
                actualDirect.clear();

                ByteBuf ret = VarLong.write(actualHeap, v);
                check(ret == actualHeap, "VarLong.write did not return target buffer");
                writeBase.invoke(null, baseHeap, v);
                referenceWriteVarLong(refHeap, v);
                VarLong.write(actualDirect, v);

                check(actualHeap.writerIndex() == actualSize, "VarLong actual writerIndex mismatch for " + v);
                assertBuffersEqual("VarLong heap vs baseline (" + v + ")", baseHeap, actualHeap);
                assertBuffersEqual("VarLong heap vs ref (" + v + ")", refHeap, actualHeap);
                assertBuffersEqual("VarLong direct vs baseline (" + v + ")", baseHeap, actualDirect);

                long roundTrip = VarLong.read(actualHeap);
                check(roundTrip == v && actualHeap.readableBytes() == 0,
                    "VarLong.read round-trip mismatch for " + v + ": got " + roundTrip + " rem=" + actualHeap.readableBytes());

                long directRoundTrip = VarLong.read(actualDirect);
                check(directRoundTrip == v && actualDirect.readableBytes() == 0,
                    "VarLong.read direct round-trip mismatch for " + v + ": got " + directRoundTrip);
            }

            long[] prefixSamples = {
                0L, 127L, 128L, (1L << 14) - 1, 1L << 14, (1L << 21) - 1, 1L << 21,
                (1L << 28) - 1, 1L << 28, (1L << 35) - 1, 1L << 35, (1L << 42) - 1, 1L << 42,
                (1L << 49) - 1, 1L << 49, (1L << 56) - 1, 1L << 56, Long.MAX_VALUE, Long.MIN_VALUE, -1L
            };
            for (long v : prefixSamples) {
                actualHeap.clear();
                baseHeap.clear();
                actualHeap.writeByte(0x11).writeByte(0x22).writeByte(0x33);
                baseHeap.writeByte(0x11).writeByte(0x22).writeByte(0x33);
                VarLong.write(actualHeap, v);
                writeBase.invoke(null, baseHeap, v);
                assertBuffersEqual("VarLong prefixed (" + v + ")", baseHeap, actualHeap);
                check(actualHeap.getByte(0) == (byte) 0x11 && actualHeap.getByte(1) == (byte) 0x22 && actualHeap.getByte(2) == (byte) 0x33,
                    "VarLong.write corrupted prefix bytes for " + v);
                actualHeap.skipBytes(3);
                check(VarLong.read(actualHeap) == v && actualHeap.readableBytes() == 0,
                    "VarLong prefixed round-trip failed for " + v);
            }
        } finally {
            actualHeap.release();
            baseHeap.release();
            refHeap.release();
            actualDirect.release();
        }
        return values.length;
    }

    private enum BufferKind {
        HEAP_WITH_OFFSET,
        DIRECT,
        COMPOSITE_EMPTY_START,
        COMPOSITE_MULTI_READABLE,
        EXACT_MAX_HEAP,
        EXACT_MAX_DIRECT,
        SLACK_MAX_HEAP
    }

    private enum LongArrayCallMode {
        INSTANCE_VAR,
        STATIC_RAW_VAR,
        STATIC_FRIENDLY_VAR,
        INSTANCE_FIXED,
        STATIC_RAW_FIXED,
        STATIC_FRIENDLY_FIXED
    }

    private static void testFriendlyByteBufLongArrays() {
        int[] lengths = {0, 1, 7, 256};
        ByteOrder[] orders = {ByteOrder.BIG_ENDIAN, ByteOrder.LITTLE_ENDIAN};

        for (int len : lengths) {
            long[] data = buildLongArray(len);
            for (ByteOrder order : orders) {
                for (BufferKind kind : BufferKind.values()) {
                    for (LongArrayCallMode mode : LongArrayCallMode.values()) {
                        verifyLongArrayCase(data, order, kind, mode);
                    }
                }
            }
        }
    }

    private static void verifyLongArrayCase(long[] data, ByteOrder order, BufferKind kind, LongArrayCallMode mode) {
        boolean prefixed = mode == LongArrayCallMode.INSTANCE_VAR
            || mode == LongArrayCallMode.STATIC_RAW_VAR
            || mode == LongArrayCallMode.STATIC_FRIENDLY_VAR;
        int leadBytes = kind == BufferKind.COMPOSITE_MULTI_READABLE ? 3 : 0;
        int varPrefixSize = prefixed ? VarInt.getByteSize(data.length) : 0;
        int payloadBytes = data.length * Long.BYTES;
        int exactNeeded = leadBytes + varPrefixSize + payloadBytes;
        int cap = kind == BufferKind.SLACK_MAX_HEAP ? exactNeeded + 7 : exactNeeded;

        byte[] heapBacking = null;
        int heapOffset = 7;
        ByteBuf buf = null;
        ByteBuf ref = Unpooled.buffer(exactNeeded + 8).order(order);
        try {
            switch (kind) {
                case HEAP_WITH_OFFSET -> {
                    heapBacking = new byte[heapOffset + cap + 5];
                    Arrays.fill(heapBacking, (byte) 0x5A);
                    buf = Unpooled.wrappedBuffer(heapBacking, heapOffset, cap).writerIndex(0).order(order);
                    check(cap == 0 || (buf.hasArray() && buf.arrayOffset() == heapOffset),
                        "Expected heap buffer with offset " + heapOffset + ", got hasArray=" + buf.hasArray() + " offset=" + buf.arrayOffset());
                }
                case DIRECT -> {
                    buf = Unpooled.directBuffer(cap).order(order);
                    check(!buf.hasArray() && buf.nioBufferCount() == 1,
                        "Expected single-NIO-buffer direct buffer");
                }
                case COMPOSITE_EMPTY_START -> {
                    CompositeByteBuf comp = createMultiComponentBuffer(cap, 0);
                    buf = comp.order(order);
                }
                case COMPOSITE_MULTI_READABLE -> {
                    CompositeByteBuf comp = createMultiComponentBuffer(cap, leadBytes);
                    comp.setByte(0, 0xC1);
                    comp.setByte(1, 0xC2);
                    comp.setByte(2, 0xC3);
                    check(comp.nioBufferCount() >= 2,
                        "Expected composite nioBufferCount >= 2, got " + comp.nioBufferCount());
                    buf = comp.order(order);
                }
                case EXACT_MAX_HEAP -> {
                    buf = Unpooled.buffer(exactNeeded, exactNeeded).order(order);
                    check(buf.maxWritableBytes() == exactNeeded, "Expected exact maxWritableBytes=" + exactNeeded);
                }
                case EXACT_MAX_DIRECT -> {
                    buf = Unpooled.directBuffer(exactNeeded, exactNeeded).order(order);
                    check(buf.maxWritableBytes() == exactNeeded, "Expected exact direct maxWritableBytes=" + exactNeeded);
                }
                case SLACK_MAX_HEAP -> {
                    buf = Unpooled.buffer(cap, cap).order(order);
                    check(buf.maxWritableBytes() == exactNeeded + 7, "Expected slack maxWritableBytes");
                }
            }

            if (leadBytes > 0) {
                ref.writeByte(0xC1).writeByte(0xC2).writeByte(0xC3);
            }
            if (prefixed) {
                VarInt.write(ref, data.length);
            }
            for (long v : data) {
                ref.writeLong(v);
            }

            FriendlyByteBuf fbuf = new FriendlyByteBuf(buf);
            switch (mode) {
                case INSTANCE_VAR -> {
                    FriendlyByteBuf ret = fbuf.writeLongArray(data);
                    check(ret == fbuf, "writeLongArray instance did not return this");
                }
                case STATIC_RAW_VAR -> FriendlyByteBuf.writeLongArray(buf, data);
                case STATIC_FRIENDLY_VAR -> FriendlyByteBuf.writeLongArray(fbuf, data);
                case INSTANCE_FIXED -> {
                    FriendlyByteBuf ret = fbuf.writeFixedSizeLongArray(data);
                    check(ret == fbuf, "writeFixedSizeLongArray instance did not return this");
                }
                case STATIC_RAW_FIXED -> FriendlyByteBuf.writeFixedSizeLongArray(buf, data);
                case STATIC_FRIENDLY_FIXED -> FriendlyByteBuf.writeFixedSizeLongArray(fbuf, data);
            }

            String label = "LongArray len=" + data.length + " order=" + order + " kind=" + kind + " mode=" + mode;
            assertBuffersEqual(label, ref, buf);

            if (heapBacking != null) {
                for (int i = 0; i < heapOffset; i++) {
                    check(heapBacking[i] == (byte) 0x5A, label + " overwrote leading sentinel at " + i);
                }
                for (int i = heapOffset + cap; i < heapBacking.length; i++) {
                    check(heapBacking[i] == (byte) 0x5A, label + " overwrote trailing sentinel at " + i);
                }
            }

            if (leadBytes > 0) {
                check((buf.readByte() & 0xFF) == 0xC1 && (buf.readByte() & 0xFF) == 0xC2 && (buf.readByte() & 0xFF) == 0xC3,
                    label + " corrupted leading prefix bytes");
            }

            if (prefixed && (order == ByteOrder.BIG_ENDIAN || data.length < 128)) {
                long[] decoded = fbuf.readLongArray();
                check(Arrays.equals(data, decoded) && buf.readableBytes() == 0,
                    label + " readLongArray round-trip mismatch");
            } else {
                if (prefixed) {
                    // Vanilla VarInt.write uses ByteBuf.writeShort/writeMedium/writeInt (assumes BIG_ENDIAN);
                    // the 2-byte VarInt header is already verified equal to ref, so skip it and verify the
                    // LITTLE_ENDIAN long payload round-trips cleanly.
                    buf.skipBytes(varPrefixSize);
                }
                long[] decoded = new long[data.length];
                for (int i = 0; i < data.length; i++) {
                    decoded[i] = buf.readLong();
                }
                check(Arrays.equals(data, decoded) && buf.readableBytes() == 0,
                    label + " fixed readLong round-trip mismatch");
            }
        } finally {
            if (buf != null) {
                buf.release();
            }
            ref.release();
        }
    }

    private static CompositeByteBuf createMultiComponentBuffer(int totalCap, int initialWriterIndex) {
        CompositeByteBuf comp = Unpooled.compositeBuffer();
        if (totalCap == 0) {
            return comp;
        }
        int c0 = Math.min(2, totalCap);
        int rem = totalCap - c0;
        if (rem == 0) {
            ByteBuf b0 = Unpooled.buffer(c0, c0);
            b0.writeZero(c0);
            comp.addComponent(false, b0);
        } else {
            int c1 = Math.max(1, rem / 2);
            int c2 = rem - c1;
            ByteBuf b0 = Unpooled.buffer(c0, c0);
            b0.writeZero(c0);
            ByteBuf b1 = Unpooled.buffer(c1, c1);
            b1.writeZero(c1);
            if (c2 > 0) {
                ByteBuf b2 = Unpooled.buffer(c2, c2);
                b2.writeZero(c2);
                comp.addComponents(false, b0, b1, b2);
            } else {
                comp.addComponents(false, b0, b1);
            }
        }
        comp.writerIndex(initialWriterIndex);
        return comp;
    }

    private static void testLightUpdatePacketData() throws Exception {
        @SuppressWarnings("unchecked")
        ThreadLocal<byte[][]> skyTl = (ThreadLocal<byte[][]>) field(ClientboundLightUpdatePacketData.class, "SKY_BUFFER").get(null);
        @SuppressWarnings("unchecked")
        ThreadLocal<byte[][]> blockTl = (ThreadLocal<byte[][]>) field(ClientboundLightUpdatePacketData.class, "BLOCK_BUFFER").get(null);

        ChunkPos pos = new ChunkPos(13, -27);
        int minSection = -5;
        int sectionCount = 26;

        // 1. Mixed null / empty / non-empty layers with null, partial, disjoint, and empty filters.
        FakeLightEngine engine = new FakeLightEngine(minSection, sectionCount);
        for (int i = 0; i < sectionCount; i++) {
            SectionPos sp = SectionPos.of(pos, minSection + i);
            if (i % 3 == 0) {
                engine.sky.put(sp, new DataLayer(makePatternLayer(0x10 + i)));
            } else if (i % 3 == 1) {
                engine.sky.put(sp, new DataLayer());
            }
            if (i % 4 == 0) {
                engine.block.put(sp, new DataLayer(makePatternLayer(0x80 + i)));
            } else if (i % 4 == 2) {
                engine.block.put(sp, new DataLayer());
            }
        }

        BitSet oddSky = new BitSet(sectionCount);
        BitSet someBlock = new BitSet(sectionCount);
        for (int i = 0; i < sectionCount; i++) {
            if ((i & 1) == 1) {
                oddSky.set(i);
            }
        }
        someBlock.set(2);
        someBlock.set(5);
        someBlock.set(24);
        someBlock.set(25);

        BitSet emptyMask = new BitSet(sectionCount);
        BitSet disjointSky = new BitSet(sectionCount);
        disjointSky.set(0);
        disjointSky.set(3);
        BitSet disjointBlock = new BitSet(sectionCount);
        disjointBlock.set(4);
        disjointBlock.set(20);

        verifyLightCase("mixed-all", pos, 13, -27, engine, null, null, skyTl, blockTl);
        verifyLightCase("mixed-partial", pos, 13, -27, engine, oddSky, someBlock, skyTl, blockTl);
        verifyLightCase("mixed-disjoint", pos, 13, -27, engine, disjointSky, disjointBlock, skyTl, blockTl);
        verifyLightCase("mixed-empty-filter", pos, 13, -27, engine, emptyMask, emptyMask, skyTl, blockTl);

        // Verify defensive cloning of source DataLayer byte[] arrays.
        FakeLightEngine cloneEngine = new FakeLightEngine(0, 4);
        byte[] mutableSky = makePatternLayer(0x41);
        byte[] mutableBlock = makePatternLayer(0x73);
        byte[] expectedSkyCopy = mutableSky.clone();
        byte[] expectedBlockCopy = mutableBlock.clone();
        cloneEngine.sky.put(SectionPos.of(pos, 1), new DataLayer(mutableSky));
        cloneEngine.block.put(SectionPos.of(pos, 2), new DataLayer(mutableBlock));
        ClientboundLightUpdatePacketData cloneData = new ClientboundLightUpdatePacketData(pos, cloneEngine, null, null);
        Arrays.fill(mutableSky, (byte) 0xFF);
        Arrays.fill(mutableBlock, (byte) 0xEE);
        check(cloneData.getSkyUpdates().size() == 1 && Arrays.equals(expectedSkyCopy, cloneData.getSkyUpdates().get(0)),
            "ClientboundLightUpdatePacketData aliased sky layer array instead of cloning");
        check(cloneData.getBlockUpdates().size() == 1 && Arrays.equals(expectedBlockCopy, cloneData.getBlockUpdates().get(0)),
            "ClientboundLightUpdatePacketData aliased block layer array instead of cloning");
        assertBufferAllNull("SKY_BUFFER after clone check", skyTl.get());
        assertBufferAllNull("BLOCK_BUFFER after clone check", blockTl.get());

        // 2. Dynamic ThreadLocal resize check with >256 sections (300 sections, >256 non-empty sky & block).
        int largeSections = 300;
        FakeLightEngine largeEngine = new FakeLightEngine(-10, largeSections);
        for (int i = 0; i < largeSections; i++) {
            SectionPos sp = SectionPos.of(pos, -10 + i);
            if (i < 280) {
                largeEngine.sky.put(sp, new DataLayer(makePatternLayer(i * 3 + 1)));
            } else if (i % 2 == 0) {
                largeEngine.sky.put(sp, new DataLayer());
            }
            if (i < 275) {
                largeEngine.block.put(sp, new DataLayer(makePatternLayer(i * 5 + 7)));
            } else if (i % 2 == 1) {
                largeEngine.block.put(sp, new DataLayer());
            }
        }
        verifyLightCase("large-300", pos, 13, -27, largeEngine, null, null, skyTl, blockTl);
        check(skyTl.get().length >= largeSections, "SKY_BUFFER did not resize to >= 300: " + skyTl.get().length);
        check(blockTl.get().length >= largeSections, "BLOCK_BUFFER did not resize to >= 300: " + blockTl.get().length);
        assertBufferAllNull("SKY_BUFFER after 300-section scan", skyTl.get());
        assertBufferAllNull("BLOCK_BUFFER after 300-section scan", blockTl.get());

        // 3. Exception thrown mid-scan after both buffers hold live non-null byte[] references.
        FakeLightEngine throwingEngine = new FakeLightEngine(0, 12);
        for (int i = 0; i < 12; i++) {
            SectionPos sp = SectionPos.of(pos, i);
            throwingEngine.sky.put(sp, new DataLayer(makePatternLayer(0x20 + i)));
            throwingEngine.block.put(sp, new DataLayer(makePatternLayer(0x50 + i)));
        }
        throwingEngine.throwBlockAtSection = SectionPos.of(pos, 5);
        boolean caught = false;
        try {
            new ClientboundLightUpdatePacketData(pos, throwingEngine, null, null);
        } catch (IllegalStateException expected) {
            caught = "simulated mid-scan failure".equals(expected.getMessage());
        }
        check(caught, "Expected simulated mid-scan IllegalStateException from FakeLightEngine");
        check(throwingEngine.skyQueries >= 5 && throwingEngine.blockQueries >= 5,
            "Mid-scan failure occurred before buffers were populated (sky=" + throwingEngine.skyQueries + " block=" + throwingEngine.blockQueries + ")");
        assertBufferAllNull("SKY_BUFFER after mid-scan exception", skyTl.get());
        assertBufferAllNull("BLOCK_BUFFER after mid-scan exception", blockTl.get());
    }

    private static void verifyLightCase(
        String name,
        ChunkPos pos,
        int chunkX,
        int chunkZ,
        FakeLightEngine engine,
        BitSet skyFilter,
        BitSet blockFilter,
        ThreadLocal<byte[][]> skyTl,
        ThreadLocal<byte[][]> blockTl
    ) {
        BitSet refSkyMask = new BitSet();
        BitSet refBlockMask = new BitSet();
        BitSet refEmptySkyMask = new BitSet();
        BitSet refEmptyBlockMask = new BitSet();
        List<byte[]> refSkyUpdates = new ArrayList<>();
        List<byte[]> refBlockUpdates = new ArrayList<>();
        referenceScanLight(pos, engine, skyFilter, blockFilter, refSkyMask, refBlockMask, refEmptySkyMask, refEmptyBlockMask, refSkyUpdates, refBlockUpdates);

        ClientboundLightUpdatePacketData data = new ClientboundLightUpdatePacketData(pos, engine, skyFilter, blockFilter);
        check(refSkyMask.equals(data.getSkyYMask()), name + " skyYMask mismatch");
        check(refBlockMask.equals(data.getBlockYMask()), name + " blockYMask mismatch");
        check(refEmptySkyMask.equals(data.getEmptySkyYMask()), name + " emptySkyYMask mismatch");
        check(refEmptyBlockMask.equals(data.getEmptyBlockYMask()), name + " emptyBlockYMask mismatch");
        assertByteArraysListEqual(name + " skyUpdates", refSkyUpdates, data.getSkyUpdates());
        assertByteArraysListEqual(name + " blockUpdates", refBlockUpdates, data.getBlockUpdates());

        ByteBuf rawActual = Unpooled.buffer();
        ByteBuf rawRef = Unpooled.buffer();
        ByteBuf rawReencoded = Unpooled.buffer();
        try {
            FriendlyByteBuf actualBuf = new FriendlyByteBuf(rawActual);
            FriendlyByteBuf refBuf = new FriendlyByteBuf(rawRef);
            data.write(actualBuf);
            referenceEncodeLight(refBuf, refSkyMask, refBlockMask, refEmptySkyMask, refEmptyBlockMask, refSkyUpdates, refBlockUpdates);
            assertBuffersEqual("LightUpdate wire " + name, rawRef, rawActual);

            ClientboundLightUpdatePacketData decoded = new ClientboundLightUpdatePacketData(new FriendlyByteBuf(rawActual.duplicate()), chunkX, chunkZ);
            check(refSkyMask.equals(decoded.getSkyYMask()), name + " decoded skyYMask mismatch");
            check(refBlockMask.equals(decoded.getBlockYMask()), name + " decoded blockYMask mismatch");
            check(refEmptySkyMask.equals(decoded.getEmptySkyYMask()), name + " decoded emptySkyYMask mismatch");
            check(refEmptyBlockMask.equals(decoded.getEmptyBlockYMask()), name + " decoded emptyBlockYMask mismatch");
            assertByteArraysListEqual(name + " decoded skyUpdates", refSkyUpdates, decoded.getSkyUpdates());
            assertByteArraysListEqual(name + " decoded blockUpdates", refBlockUpdates, decoded.getBlockUpdates());

            decoded.write(new FriendlyByteBuf(rawReencoded));
            assertBuffersEqual("LightUpdate re-encode " + name, rawActual, rawReencoded);
        } finally {
            rawActual.release();
            rawRef.release();
            rawReencoded.release();
        }

        assertBufferAllNull("SKY_BUFFER after " + name, skyTl.get());
        assertBufferAllNull("BLOCK_BUFFER after " + name, blockTl.get());
    }

    private static void referenceScanLight(
        ChunkPos pos,
        LevelLightEngine engine,
        BitSet skyFilter,
        BitSet blockFilter,
        BitSet skyMask,
        BitSet blockMask,
        BitSet emptySkyMask,
        BitSet emptyBlockMask,
        List<byte[]> skyUpdates,
        List<byte[]> blockUpdates
    ) {
        int count = engine.getLightSectionCount();
        int minY = engine.getMinLightSection();
        LayerLightEventListener skyListener = engine.getLayerListener(LightLayer.SKY);
        LayerLightEventListener blockListener = engine.getLayerListener(LightLayer.BLOCK);
        for (int i = 0; i < count; i++) {
            SectionPos sp = SectionPos.of(pos, minY + i);
            if (skyFilter == null || skyFilter.get(i)) {
                DataLayer dl = skyListener.getDataLayerData(sp);
                if (dl != null) {
                    if (dl.isEmpty()) {
                        emptySkyMask.set(i);
                    } else {
                        skyMask.set(i);
                        skyUpdates.add(dl.getData().clone());
                    }
                }
            }
            if (blockFilter == null || blockFilter.get(i)) {
                DataLayer dl = blockListener.getDataLayerData(sp);
                if (dl != null) {
                    if (dl.isEmpty()) {
                        emptyBlockMask.set(i);
                    } else {
                        blockMask.set(i);
                        blockUpdates.add(dl.getData().clone());
                    }
                }
            }
        }
    }

    private static void referenceEncodeLight(
        FriendlyByteBuf buf,
        BitSet skyMask,
        BitSet blockMask,
        BitSet emptySkyMask,
        BitSet emptyBlockMask,
        List<byte[]> skyUpdates,
        List<byte[]> blockUpdates
    ) {
        buf.writeBitSet(skyMask);
        buf.writeBitSet(blockMask);
        buf.writeBitSet(emptySkyMask);
        buf.writeBitSet(emptyBlockMask);
        buf.writeVarInt(skyUpdates.size());
        for (byte[] layer : skyUpdates) {
            check(layer.length == 2048, "Expected 2048-byte light layer");
            buf.writeVarInt(layer.length);
            buf.writeBytes(layer);
        }
        buf.writeVarInt(blockUpdates.size());
        for (byte[] layer : blockUpdates) {
            check(layer.length == 2048, "Expected 2048-byte light layer");
            buf.writeVarInt(layer.length);
            buf.writeBytes(layer);
        }
    }

    private static void testSynchedEntityData() {
        DummyDataHolder holder = new DummyDataHolder();
        SynchedEntityData data = new SynchedEntityData.Builder(holder)
            .define(DummyDataHolder.ID_INT, 10)
            .define(DummyDataHolder.ID_BOOL, false)
            .define(DummyDataHolder.ID_FLOAT, 1.5f)
            .define(DummyDataHolder.ID_STRING, "init")
            .build();

        check(!data.isDirty(), "Fresh SynchedEntityData should be clean");
        check(data.packDirty() == null, "Clean SynchedEntityData.packDirty() must return null");

        data.set(DummyDataHolder.ID_INT, 10);
        check(!data.isDirty() && data.packDirty() == null, "Setting identical value should stay clean");

        data.set(DummyDataHolder.ID_INT, 42);
        data.set(DummyDataHolder.ID_STRING, "hello-world");
        check(data.isDirty(), "SynchedEntityData should be dirty after updates");

        List<SynchedEntityData.DataValue<?>> packed = data.packDirty();
        check(packed != null && packed.size() == 2, "Expected 2 dirty items, got " + (packed == null ? "null" : packed.size()));
        check(!data.isDirty(), "isDirty() must be false after packDirty()");
        check(data.packDirty() == null, "Second packDirty() must return null");
        check(!data.getItem(DummyDataHolder.ID_INT).isDirty(), "INT dirty flag not cleared");
        check(!data.getItem(DummyDataHolder.ID_STRING).isDirty(), "STRING dirty flag not cleared");

        check(packed.get(0).id() == DummyDataHolder.ID_INT.id() && Integer.valueOf(42).equals(packed.get(0).value()),
            "Unexpected packed INT entry: " + packed.get(0));
        check(packed.get(1).id() == DummyDataHolder.ID_STRING.id() && "hello-world".equals(packed.get(1).value()),
            "Unexpected packed STRING entry: " + packed.get(1));

        RegistryAccess registryAccess = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        verifyDataValuesWire("dirty-2", packed, registryAccess);

        // Force-dirty with unchanged value.
        data.set(DummyDataHolder.ID_BOOL, false, true);
        List<SynchedEntityData.DataValue<?>> forced = data.packDirty();
        check(forced != null && forced.size() == 1, "Expected 1 forced dirty item");
        check(!data.isDirty() && !data.getItem(DummyDataHolder.ID_BOOL).isDirty(), "Forced dirty flag not cleared");
        check(forced.get(0).id() == DummyDataHolder.ID_BOOL.id() && Boolean.FALSE.equals(forced.get(0).value()),
            "Unexpected forced BOOL entry: " + forced.get(0));
        verifyDataValuesWire("forced-bool", forced, registryAccess);

        // All 4 dirty including UTF-8 multibyte text and negative zero float.
        data.set(DummyDataHolder.ID_INT, -123456);
        data.set(DummyDataHolder.ID_BOOL, true);
        data.set(DummyDataHolder.ID_FLOAT, 3.25f);
        data.set(DummyDataHolder.ID_STRING, "Ti\u1EBFng Vi\u1EC7t \u2713");
        List<SynchedEntityData.DataValue<?>> allDirty = data.packDirty();
        check(allDirty != null && allDirty.size() == 4, "Expected 4 dirty items");
        check(!data.isDirty() && data.packDirty() == null, "Expected clean state after packing 4 dirty items");
        verifyDataValuesWire("dirty-4-utf8", allDirty, registryAccess);
    }

    private static void verifyDataValuesWire(
        String label,
        List<SynchedEntityData.DataValue<?>> values,
        RegistryAccess registryAccess
    ) {
        ByteBuf rawActual = Unpooled.buffer();
        ByteBuf rawRef = Unpooled.buffer();
        try {
            RegistryFriendlyByteBuf actual = new RegistryFriendlyByteBuf(rawActual, registryAccess);
            RegistryFriendlyByteBuf ref = new RegistryFriendlyByteBuf(rawRef, registryAccess);
            for (SynchedEntityData.DataValue<?> dv : values) {
                dv.write(actual);
                ref.writeByte(dv.id());
                int serId = EntityDataSerializers.getSerializedId(dv.serializer());
                check(serId >= 0, label + " serializer not registered: " + dv.serializer());
                ref.writeVarInt(serId);
                Object val = dv.value();
                if (dv.serializer() == EntityDataSerializers.INT) {
                    ref.writeVarInt((Integer) val);
                } else if (dv.serializer() == EntityDataSerializers.BOOLEAN) {
                    ref.writeBoolean((Boolean) val);
                } else if (dv.serializer() == EntityDataSerializers.FLOAT) {
                    ref.writeFloat((Float) val);
                } else if (dv.serializer() == EntityDataSerializers.STRING) {
                    ref.writeUtf((String) val);
                } else {
                    throw new AssertionError("Unsupported serializer in test: " + dv.serializer());
                }
            }
            assertBuffersEqual("SynchedEntityData wire " + label, rawRef, rawActual);

            for (SynchedEntityData.DataValue<?> expected : values) {
                int id = actual.readUnsignedByte();
                SynchedEntityData.DataValue<?> readBack = SynchedEntityData.DataValue.read(actual, id);
                check(expected.equals(readBack), label + " DataValue round-trip mismatch: expected=" + expected + " actual=" + readBack);
            }
            check(actual.readableBytes() == 0, label + " trailing bytes after DataValue.read: " + actual.readableBytes());
        } finally {
            rawActual.release();
            rawRef.release();
        }
    }

    @SuppressWarnings("unchecked")
    private static void testClientboundCommandsPacket() throws Exception {
        RootCommandNode<Object> root = new RootCommandNode<>();
        LiteralCommandNode<Object> shared = LiteralArgumentBuilder.<Object>literal("shared")
            .executes(ctx -> 1)
            .then(RequiredArgumentBuilder.<Object, Integer>argument("count", IntegerArgumentType.integer(0, 100)).executes(ctx -> 2))
            .build();
        LiteralCommandNode<Object> alpha = LiteralArgumentBuilder.<Object>literal("alpha").build();
        LiteralCommandNode<Object> beta = LiteralArgumentBuilder.<Object>literal("beta").build();
        LiteralCommandNode<Object> sub = LiteralArgumentBuilder.<Object>literal("sub").redirect(beta).build();
        LiteralCommandNode<Object> loop = LiteralArgumentBuilder.<Object>literal("loop").redirect(root).build();
        LiteralCommandNode<Object> alias = LiteralArgumentBuilder.<Object>literal("alias").redirect(alpha).build();
        CommandNode<Object> arg = RequiredArgumentBuilder.<Object, String>argument("name", StringArgumentType.word())
            .executes(ctx -> 3)
            .build();

        alpha.addChild(shared);
        alpha.addChild(sub);
        alpha.addChild(arg);
        beta.addChild(shared);
        beta.addChild(loop);
        root.addChild(alpha);
        root.addChild(beta);
        root.addChild(alias);

        Method enumMethod = method(ClientboundCommandsPacket.class, "enumerateNodes", RootCommandNode.class);
        Object2IntMap<CommandNode<Object>> nodeIds = (Object2IntMap<CommandNode<Object>>) enumMethod.invoke(null, root);
        check(nodeIds.getInt(root) == 0, "Root command node must have ID 0, got " + nodeIds.getInt(root));
        int expectedNodes = 9; // root, alpha, beta, alias, shared, sub, arg, loop, count
        check(nodeIds.size() == expectedNodes, "Expected " + expectedNodes + " enumerated nodes, got " + nodeIds.size());
        int[] sortedIds = nodeIds.values().toIntArray();
        Arrays.sort(sortedIds);
        for (int i = 0; i < sortedIds.length; i++) {
            check(sortedIds[i] == i, "enumerateNodes IDs not contiguous at " + i + ": " + Arrays.toString(sortedIds));
        }

        ClientboundCommandsPacket.NodeInspector<Object> inspector = new ClientboundCommandsPacket.NodeInspector<>() {
            @Override
            public Identifier suggestionId(ArgumentCommandNode<Object, ?> node) {
                return null;
            }

            @Override
            public boolean isExecutable(CommandNode<Object> node) {
                return node.getCommand() != null;
            }

            @Override
            public boolean isRestricted(CommandNode<Object> node) {
                return node == beta;
            }
        };

        ClientboundCommandsPacket packet = new ClientboundCommandsPacket(root, inspector);
        int rootIndex = field(ClientboundCommandsPacket.class, "rootIndex").getInt(packet);
        List<?> entries = (List<?>) field(ClientboundCommandsPacket.class, "entries").get(packet);
        check(rootIndex == 0 && entries.size() == expectedNodes,
            "Unexpected packet rootIndex=" + rootIndex + " entries=" + entries.size());

        ByteBuf wire1 = Unpooled.buffer();
        ByteBuf wire2 = Unpooled.buffer();
        ByteBuf wire3 = Unpooled.buffer();
        try {
            ClientboundCommandsPacket.STREAM_CODEC.encode(new FriendlyByteBuf(wire1), packet);
            FriendlyByteBuf decodeBuf = new FriendlyByteBuf(wire1.duplicate());
            ClientboundCommandsPacket decoded = ClientboundCommandsPacket.STREAM_CODEC.decode(decodeBuf);
            check(decodeBuf.readableBytes() == 0, "Trailing bytes after ClientboundCommandsPacket decode: " + decodeBuf.readableBytes());

            ClientboundCommandsPacket.STREAM_CODEC.encode(new FriendlyByteBuf(wire2), decoded);
            assertBuffersEqual("ClientboundCommandsPacket round-trip wire", wire1, wire2);

            RegistryAccess regAccess = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
            CommandBuildContext buildContext = CommandBuildContext.simple(regAccess, FeatureFlags.DEFAULT_FLAGS);
            ClientboundCommandsPacket.NodeBuilder<Object> builder = new ClientboundCommandsPacket.NodeBuilder<>() {
                @Override
                public ArgumentBuilder<Object, ?> createLiteral(String name) {
                    return LiteralArgumentBuilder.literal(name);
                }

                @Override
                public ArgumentBuilder<Object, ?> createArgument(String name, com.mojang.brigadier.arguments.ArgumentType<?> type, Identifier suggestionId) {
                    return RequiredArgumentBuilder.argument(name, type);
                }

                @Override
                public ArgumentBuilder<Object, ?> configure(ArgumentBuilder<Object, ?> ab, boolean executable, boolean restricted) {
                    if (executable) {
                        ab.executes(ctx -> 0);
                    }
                    if (restricted) {
                        ab.requires(s -> false);
                    }
                    return ab;
                }
            };

            RootCommandNode<Object> rebuilt = decoded.getRoot(buildContext, builder);
            CommandNode<Object> rAlpha = rebuilt.getChild("alpha");
            CommandNode<Object> rBeta = rebuilt.getChild("beta");
            CommandNode<Object> rAlias = rebuilt.getChild("alias");
            check(rAlpha != null && rBeta != null && rAlias != null, "Missing top-level rebuilt nodes");
            check(rAlias.getRedirect() == rAlpha, "alias redirect did not resolve to alpha");
            check(rAlpha.getChild("sub").getRedirect() == rBeta, "sub redirect did not resolve to beta");
            check(rBeta.getChild("loop").getRedirect() == rebuilt, "loop redirect root cycle did not resolve to root");
            CommandNode<Object> rSharedFromAlpha = rAlpha.getChild("shared");
            CommandNode<Object> rSharedFromBeta = rBeta.getChild("shared");
            check(rSharedFromAlpha != null && rSharedFromAlpha == rSharedFromBeta, "shared child identity was not preserved");
            check(rSharedFromAlpha.getChild("count") != null, "shared child argument 'count' missing");
            check(rAlpha.getChild("name") != null && rAlpha.getChild("name").getCommand() != null, "alpha argument 'name' missing or not executable");
            check(rSharedFromAlpha.getCommand() != null && rAlpha.getCommand() == null, "executable flag mismatch");
            check(!rBeta.getRequirement().test(new Object()), "restricted flag on beta was not preserved");

            ClientboundCommandsPacket rebuiltPacket = new ClientboundCommandsPacket(rebuilt, new ClientboundCommandsPacket.NodeInspector<>() {
                @Override
                public Identifier suggestionId(ArgumentCommandNode<Object, ?> node) {
                    return null;
                }

                @Override
                public boolean isExecutable(CommandNode<Object> node) {
                    return node.getCommand() != null;
                }

                @Override
                public boolean isRestricted(CommandNode<Object> node) {
                    return !node.getRequirement().test(new Object());
                }
            });
            ClientboundCommandsPacket.STREAM_CODEC.encode(new FriendlyByteBuf(wire3), rebuiltPacket);
            assertBuffersEqual("ClientboundCommandsPacket rebuilt wire", wire1, wire3);
        } finally {
            wire1.release();
            wire2.release();
            wire3.release();
        }
    }

    private static void testServerEntityUselessMoveFilter() throws Exception {
        Unsafe unsafe = unsafe();
        ServerEntity entity = (ServerEntity) unsafe.allocateInstance(ServerEntity.class);
        Field lastSentYRot = field(ServerEntity.class, "lastSentYRot");
        Field lastSentXRot = field(ServerEntity.class, "lastSentXRot");
        Method isUseless = method(ServerEntity.class, "ulyx$isUselessMoveEntityPacket", Packet.class);

        // Zero baseline angles.
        lastSentYRot.setByte(entity, (byte) 0);
        lastSentXRot.setByte(entity, (byte) 0);
        check(!(Boolean) isUseless.invoke(entity, (Object) null), "null must return false");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundKeepAlivePacket(7L)), "non-move packet must return false");
        check((Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Pos(1, (short) 0, (short) 0, (short) 0, true)),
            "Pos(0,0,0) must return true");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Pos(1, (short) 1, (short) 0, (short) 0, true)),
            "Pos(1,0,0) must return false");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Pos(1, (short) 0, (short) -1, (short) 0, false)),
            "Pos(0,-1,0) must return false");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Pos(1, (short) 0, (short) 0, (short) 1, true)),
            "Pos(0,0,1) must return false");
        check((Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Rot(1, (byte) 0, (byte) 0, true)),
            "Rot(0,0) with lastSent=(0,0) must return true");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Rot(1, (byte) 1, (byte) 0, true)),
            "Rot(1,0) with lastSent=(0,0) must return false");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Rot(1, (byte) 0, (byte) -1, true)),
            "Rot(0,-1) with lastSent=(0,0) must return false");
        check((Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.PosRot(1, (short) 0, (short) 0, (short) 0, (byte) 0, (byte) 0, true)),
            "PosRot(0,0,0,0,0) with lastSent=(0,0) must return true");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.PosRot(1, (short) 1, (short) 0, (short) 0, (byte) 0, (byte) 0, true)),
            "PosRot(1,0,0,0,0) must return false");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.PosRot(1, (short) 0, (short) 0, (short) 0, (byte) 1, (byte) 0, true)),
            "PosRot(0,0,0,1,0) with lastSent=(0,0) must return false");

        // Regression guard for absolute-angle comparison bug: non-zero lastSentYRot/lastSentXRot.
        byte y90 = Mth.packDegrees(90.0f);
        byte xNeg45 = Mth.packDegrees(-45.0f);
        check(y90 != 0 && xNeg45 != 0, "Expected non-zero packed angles");
        lastSentYRot.setByte(entity, y90);
        lastSentXRot.setByte(entity, xNeg45);

        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Rot(1, (byte) 0, (byte) 0, true)),
            "REGRESSION: Rot(0,0) must return false when lastSentYRot/lastSentXRot != 0");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.PosRot(1, (short) 0, (short) 0, (short) 0, (byte) 0, (byte) 0, true)),
            "REGRESSION: PosRot(0,0,0,0,0) must return false when lastSentYRot/lastSentXRot != 0");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Rot(1, y90, (byte) 0, true)),
            "Rot(y90,0) must return false when lastSentXRot != 0");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Rot(1, (byte) 0, xNeg45, true)),
            "Rot(0,xNeg45) must return false when lastSentYRot != 0");
        check((Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Rot(1, y90, xNeg45, true)),
            "Rot(y90,xNeg45) matching lastSent must return true");
        check((Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.PosRot(1, (short) 0, (short) 0, (short) 0, y90, xNeg45, true)),
            "PosRot(0,0,0,y90,xNeg45) matching lastSent must return true");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.PosRot(1, (short) 0, (short) 1, (short) 0, y90, xNeg45, true)),
            "PosRot(0,1,0,y90,xNeg45) must return false");
        check((Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Pos(1, (short) 0, (short) 0, (short) 0, true)),
            "Pos(0,0,0) must still return true when angles != 0");

        // Signed byte extremes.
        lastSentYRot.setByte(entity, (byte) -128);
        lastSentXRot.setByte(entity, (byte) 127);
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Rot(1, (byte) 0, (byte) 0, false)),
            "Rot(0,0) must return false for (-128,127)");
        check((Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.Rot(1, (byte) -128, (byte) 127, false)),
            "Rot(-128,127) must return true for (-128,127)");
        check(!(Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.PosRot(1, (short) 0, (short) 0, (short) 0, (byte) 0, (byte) 0, false)),
            "PosRot(0,0,0,0,0) must return false for (-128,127)");
        check((Boolean) isUseless.invoke(entity, new ClientboundMoveEntityPacket.PosRot(1, (short) 0, (short) 0, (short) 0, (byte) -128, (byte) 127, false)),
            "PosRot(0,0,0,-128,127) must return true for (-128,127)");
    }

    private static double[] benchmarkVarIntVarLong() {
        int sampleCount = 512;
        int[] ints = new int[sampleCount];
        long[] longs = new long[sampleCount];
        long s = 0x123456789ABCDEF0L;
        for (int i = 0; i < sampleCount; i++) {
            s = splitMix64(s);
            int bucketPct = i & 3;
            if (bucketPct < 3) {
                // 75% realistic 1-2 byte packet, entity, and block IDs.
                ints[i] = (i & 1) == 0 ? (int) (s & 0x7FL) : (int) ((s & 0x3F7FL) | 0x80L);
                s = splitMix64(s);
                longs[i] = (i & 1) == 0 ? (s & 0x7FL) : ((s & 0x3F7FL) | 0x80L);
            } else {
                // 25% 3-5 byte VarInts and 3-10 byte VarLongs including negatives.
                int intTier = (i >>> 2) % 3;
                ints[i] = intTier == 0 ? (int) ((s & 0x1FFFFFL) | 0x4000L)
                    : (intTier == 1 ? (int) ((s & 0x0FFFFFFFL) | 0x200000L) : (int) (s | Integer.MIN_VALUE));
                s = splitMix64(s);
                int longBucket = 2 + ((i >>> 2) % 8);
                longs[i] = (longBucket == 9) ? (s | Long.MIN_VALUE)
                    : (longBucket == 8 ? (s & Long.MAX_VALUE) : ((s & ((1L << (longBucket * 7 + 6)) - 1L)) | (1L << (longBucket * 7))));
            }
        }

        ByteBuf raw = PooledByteBufAllocator.DEFAULT.directBuffer(sampleCount * 16);
        FriendlyByteBuf friendly = new FriendlyByteBuf(PooledByteBufAllocator.DEFAULT.directBuffer(sampleCount * 16));
        try {
            // Warm both PooledDirect and FriendlyByteBuf(PooledDirect) to match real Minecraft Netty packet encoding.
            int warmup = 1000;
            int measure = 3000;
            for (int r = 0; r < warmup; r++) {
                runVarBenchRound(raw, ints, longs, false);
                runVarBenchRound(raw, ints, longs, true);
                runVarBenchRound(friendly, ints, longs, false);
                runVarBenchRound(friendly, ints, longs, true);
            }
            long a1 = timeVarBench(friendly, ints, longs, false, measure);
            long b1 = timeVarBench(friendly, ints, longs, true, measure);
            long b2 = timeVarBench(friendly, ints, longs, true, measure);
            long a2 = timeVarBench(friendly, ints, longs, false, measure);
            double ops = 2.0 * measure * sampleCount;
            return new double[]{(a1 + a2) / ops, (b1 + b2) / ops};
        } finally {
            friendly.release();
            raw.release();
        }
    }

    private static long timeVarBench(ByteBuf buf, int[] ints, long[] longs, boolean ulyx, int rounds) {
        long start = System.nanoTime();
        long acc = 0L;
        for (int r = 0; r < rounds; r++) {
            acc += runVarBenchRound(buf, ints, longs, ulyx);
        }
        blackhole ^= acc;
        return System.nanoTime() - start;
    }

    private static long runVarBenchRound(ByteBuf buf, int[] ints, long[] longs, boolean ulyx) {
        buf.clear();
        if (ulyx) {
            for (int i = 0; i < ints.length; i++) {
                VarInt.write(buf, ints[i]);
                VarLong.write(buf, longs[i]);
            }
        } else {
            for (int i = 0; i < ints.length; i++) {
                referenceWriteVarInt(buf, ints[i]);
                referenceWriteVarLong(buf, longs[i]);
            }
        }
        return buf.writerIndex();
    }

    private static double[] benchmarkLightUpdatePacketData() {
        ChunkPos pos = new ChunkPos(4, -9);
        FakeLightEngine engine = new FakeLightEngine(-4, 24);
        for (int i = 0; i < 24; i++) {
            SectionPos sp = SectionPos.of(pos, -4 + i);
            if (i < 18) {
                engine.sky.put(sp, new DataLayer(makePatternLayer(0x11 + i)));
            } else if (i % 2 == 0) {
                engine.sky.put(sp, new DataLayer());
            }
            if (i < 10) {
                engine.block.put(sp, new DataLayer(makePatternLayer(0x61 + i)));
            } else if (i % 3 == 0) {
                engine.block.put(sp, new DataLayer());
            }
        }

        ByteBuf raw = Unpooled.buffer(64 * 1024);
        try {
            FriendlyByteBuf fbuf = new FriendlyByteBuf(raw);
            int warmup = 800;
            int measure = 3_000;
            for (int i = 0; i < warmup; i++) {
                runLightBenchIter(pos, engine, raw, fbuf, false);
                runLightBenchIter(pos, engine, raw, fbuf, true);
            }
            long a1 = timeLightBench(pos, engine, raw, fbuf, false, measure);
            long b1 = timeLightBench(pos, engine, raw, fbuf, true, measure);
            long b2 = timeLightBench(pos, engine, raw, fbuf, true, measure);
            long a2 = timeLightBench(pos, engine, raw, fbuf, false, measure);
            double ops = 2.0 * measure;
            return new double[]{(a1 + a2) / ops, (b1 + b2) / ops};
        } finally {
            raw.release();
        }
    }

    private static long timeLightBench(ChunkPos pos, FakeLightEngine engine, ByteBuf raw, FriendlyByteBuf fbuf, boolean ulyx, int iters) {
        long start = System.nanoTime();
        long acc = 0L;
        for (int i = 0; i < iters; i++) {
            acc += runLightBenchIter(pos, engine, raw, fbuf, ulyx);
        }
        blackhole ^= acc;
        return System.nanoTime() - start;
    }

    private static long runLightBenchIter(ChunkPos pos, FakeLightEngine engine, ByteBuf raw, FriendlyByteBuf fbuf, boolean ulyx) {
        raw.clear();
        if (ulyx) {
            ClientboundLightUpdatePacketData data = new ClientboundLightUpdatePacketData(pos, engine, null, null);
            data.write(fbuf);
        } else {
            BitSet skyMask = new BitSet();
            BitSet blockMask = new BitSet();
            BitSet emptySkyMask = new BitSet();
            BitSet emptyBlockMask = new BitSet();
            List<byte[]> skyUpdates = new ArrayList<>();
            List<byte[]> blockUpdates = new ArrayList<>();
            referenceScanLight(pos, engine, null, null, skyMask, blockMask, emptySkyMask, emptyBlockMask, skyUpdates, blockUpdates);
            referenceEncodeLight(fbuf, skyMask, blockMask, emptySkyMask, emptyBlockMask, skyUpdates, blockUpdates);
        }
        return raw.writerIndex();
    }

    private static int[] buildVarIntTestValues() {
        Set<Integer> out = new LinkedHashSet<>(16_384);
        int[] fixed = {
            0, 1, -1, 127, 128, 16_383, 16_384, 2_097_151, 2_097_152,
            268_435_455, 268_435_456, Integer.MIN_VALUE, Integer.MAX_VALUE,
            Integer.MIN_VALUE + 1, Integer.MAX_VALUE - 1
        };
        for (int v : fixed) {
            out.add(v);
        }
        int[] stripes = {
            0x55555555, 0xAAAAAAAA, 0x33333333, 0xCCCCCCCC,
            0x0F0F0F0F, 0xF0F0F0F0, 0x7F7F7F7F, 0x80808080,
            0x0000007F, 0x00003FFF, 0x001FFFFF, 0x0FFFFFFF
        };
        for (int k = 0; k < 32; k++) {
            int shifted = 1 << k;
            out.add(shifted);
            out.add(shifted - 1);
            out.add(shifted + 1);
            out.add(~shifted);
            out.add(-shifted);
            out.add(~(shifted - 1));
            out.add(-(shifted - 1));
            for (int p : stripes) {
                out.add(p >>> k);
                out.add(p << k);
                out.add((p ^ shifted));
            }
        }
        // Uniform coverage across all 5 VarInt byte-length buckets (all 128 for 1-byte, 2,600 each for 2..5).
        for (int v = 0; v < 128; v++) {
            out.add(v);
        }
        long state = 0xC0FFEE123456789AL;
        int[] mins = {0, 1 << 7, 1 << 14, 1 << 21, 1 << 28};
        int[] maxs = {(1 << 7) - 1, (1 << 14) - 1, (1 << 21) - 1, (1 << 28) - 1, -1};
        for (int bucket = 1; bucket < 5; bucket++) {
            int generated = 0;
            while (generated < 2_600) {
                state = splitMix64(state);
                int v;
                if (bucket < 4) {
                    int span = maxs[bucket] - mins[bucket] + 1;
                    v = mins[bucket] + Integer.remainderUnsigned((int) state, span);
                } else {
                    int high = (int) (state & 0xFFFFFFFFL);
                    v = ((high & 0xF0000000) == 0) ? (high | 0x10000000) : high;
                }
                if (out.add(v)) {
                    generated++;
                }
            }
        }
        int[] result = new int[out.size()];
        int idx = 0;
        for (int v : out) {
            result[idx++] = v;
        }
        return result;
    }

    private static long[] buildVarLongTestValues() {
        Set<Long> out = new LinkedHashSet<>(32_768);
        long[] fixed = {
            0L, 1L, -1L, Long.MIN_VALUE, Long.MAX_VALUE, Long.MIN_VALUE + 1L, Long.MAX_VALUE - 1L
        };
        for (long v : fixed) {
            out.add(v);
        }
        long[] stripes = {
            0x5555555555555555L, 0xAAAAAAAAAAAAAAAAL, 0x3333333333333333L, 0xCCCCCCCCCCCCCCCCL,
            0x0F0F0F0F0F0F0F0FL, 0xF0F0F0F0F0F0F0F0L, 0x7F7F7F7F7F7F7F7FL, 0x8080808080808080L,
            0x00000000FFFFFFFFL, 0xFFFFFFFF00000000L, 0x0000FFFF0000FFFFL, 0xFFFF0000FFFF0000L
        };
        for (int k = 0; k < 64; k++) {
            long shifted = 1L << k;
            out.add(shifted);
            out.add(shifted - 1L);
            out.add(shifted + 1L);
            out.add(~shifted);
            out.add(-shifted);
            out.add(~(shifted - 1L));
            out.add(-(shifted - 1L));
            for (long p : stripes) {
                out.add(p >>> k);
                out.add(p << k);
                out.add(p ^ shifted);
            }
        }
        for (int b = 1; b <= 9; b++) {
            long edge = 1L << (7 * b);
            out.add(edge - 1L);
            out.add(edge);
            out.add(edge + 1L);
            out.add(-(edge - 1L));
            out.add(-edge);
            out.add(~edge);
        }
        // Uniform coverage across all 10 VarLong byte-length buckets (128 values for 1-byte bucket, 2,400 each for 2..10).
        long state = 0xDEADBEEFCAFEBABEL;
        for (int v = 0; v < 128; v++) {
            out.add((long) v);
        }
        for (int len = 2; len <= 10; len++) {
            int target = 2_400;
            int generated = 0;
            while (generated < target) {
                state = splitMix64(state);
                long v;
                if (len < 10) {
                    long lo = 1L << (7 * (len - 1));
                    long mask = len == 9 ? Long.MAX_VALUE : ((1L << (7 * len)) - 1L);
                    v = (state & mask) | lo;
                    if (len == 9) {
                        v &= Long.MAX_VALUE;
                    }
                } else {
                    v = state | Long.MIN_VALUE;
                }
                if (out.add(v)) {
                    generated++;
                }
            }
        }
        long[] result = new long[out.size()];
        int idx = 0;
        for (long v : out) {
            result[idx++] = v;
        }
        return result;
    }

    private static long[] buildLongArray(int len) {
        long[] out = new long[len];
        long[] extremes = {
            0L, -1L, Long.MIN_VALUE, Long.MAX_VALUE,
            0x0102030405060708L, 0xFEDCBA9876543210L, 0x55AA55AA55AA55AAL
        };
        long state = 0x9E3779B97F4A7C15L ^ len;
        for (int i = 0; i < len; i++) {
            if (i < extremes.length) {
                out[i] = extremes[i];
            } else {
                state = splitMix64(state);
                out[i] = state;
            }
        }
        return out;
    }

    private static byte[] makePatternLayer(int seed) {
        byte[] bytes = new byte[2048];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) ((seed * 31 + i * 17) & 0xFF);
        }
        bytes[0] = (byte) (bytes[0] | 1); // Guarantee non-empty even when pattern happens to zero out.
        return bytes;
    }

    private static int referenceVarIntSize(int value) {
        for (int i = 1; i < 5; i++) {
            if ((value & (-1 << (i * 7))) == 0) {
                return i;
            }
        }
        return 5;
    }

    private static ByteBuf referenceWriteVarInt(ByteBuf buf, int value) {
        while ((value & -128) != 0) {
            buf.writeByte(value & 127 | 128);
            value >>>= 7;
        }
        buf.writeByte(value);
        return buf;
    }

    private static int referenceVarLongSize(long value) {
        for (int i = 1; i < 10; i++) {
            if ((value & (-1L << (i * 7))) == 0L) {
                return i;
            }
        }
        return 10;
    }

    private static ByteBuf referenceWriteVarLong(ByteBuf buf, long value) {
        while ((value & -128L) != 0L) {
            buf.writeByte((int) (value & 127L) | 128);
            value >>>= 7;
        }
        buf.writeByte((int) value);
        return buf;
    }

    private static long splitMix64(long x) {
        long z = x + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static void assertBuffersEqual(String label, ByteBuf expected, ByteBuf actual) {
        check(expected.writerIndex() == actual.writerIndex(),
            label + " writerIndex mismatch: expected=" + expected.writerIndex() + " actual=" + actual.writerIndex());
        int len = expected.writerIndex();
        for (int i = 0; i < len; i++) {
            int eb = expected.getByte(i) & 0xFF;
            int ab = actual.getByte(i) & 0xFF;
            if (eb != ab) {
                throw new AssertionError(String.format(
                    Locale.ROOT,
                    "%s byte mismatch at index %d (len=%d): expected=0x%02X actual=0x%02X",
                    label, i, len, eb, ab
                ));
            }
        }
    }

    private static void assertByteArraysListEqual(String label, List<byte[]> expected, List<byte[]> actual) {
        check(expected.size() == actual.size(), label + " size mismatch: expected=" + expected.size() + " actual=" + actual.size());
        for (int i = 0; i < expected.size(); i++) {
            check(Arrays.equals(expected.get(i), actual.get(i)), label + " layer mismatch at index " + i);
        }
    }

    private static void assertBufferAllNull(String label, byte[][] buffer) {
        check(buffer != null, label + " was null");
        for (int i = 0; i < buffer.length; i++) {
            check(buffer[i] == null, label + " leaked non-null reference at index " + i);
        }
    }

    private static Method findStaticMethod(Class<?> owner, String[] candidateNames, Class<?>... params) {
        for (String name : candidateNames) {
            try {
                Method m = owner.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
                // Try next version-specific baseline helper name.
            }
        }
        throw new IllegalStateException("None of " + Arrays.toString(candidateNames) + " found on " + owner.getName());
    }

    private static Method method(Class<?> owner, String name, Class<?>... params) throws NoSuchMethodException {
        Method m = owner.getDeclaredMethod(name, params);
        m.setAccessible(true);
        return m;
    }

    private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Unsafe unsafe() throws Exception {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return (Unsafe) f.get(null);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class DummyDataHolder implements SyncedDataHolder {
        static final EntityDataAccessor<Integer> ID_INT = SynchedEntityData.defineId(DummyDataHolder.class, EntityDataSerializers.INT);
        static final EntityDataAccessor<Boolean> ID_BOOL = SynchedEntityData.defineId(DummyDataHolder.class, EntityDataSerializers.BOOLEAN);
        static final EntityDataAccessor<Float> ID_FLOAT = SynchedEntityData.defineId(DummyDataHolder.class, EntityDataSerializers.FLOAT);
        static final EntityDataAccessor<String> ID_STRING = SynchedEntityData.defineId(DummyDataHolder.class, EntityDataSerializers.STRING);

        @Override
        public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        }

        @Override
        public void onSyncedDataUpdated(List<SynchedEntityData.DataValue<?>> values) {
        }
    }

    private static final class FakeLightEngine extends LevelLightEngine {
        private static final LightChunkGetter EMPTY_GETTER = new LightChunkGetter() {
            @Override
            public LightChunk getChunkForLighting(int x, int z) {
                return null;
            }

            @Override
            public BlockGetter getLevel() {
                return EmptyBlockGetter.INSTANCE;
            }
        };

        final Map<SectionPos, DataLayer> sky = new HashMap<>();
        final Map<SectionPos, DataLayer> block = new HashMap<>();
        final int minLightSection;
        final int lightSectionCount;
        SectionPos throwBlockAtSection;
        int skyQueries;
        int blockQueries;

        private final LayerLightEventListener skyListener = new LayerLightEventListener() {
            @Override
            public DataLayer getDataLayerData(SectionPos pos) {
                skyQueries++;
                return sky.get(pos);
            }

            @Override
            public int getLightValue(net.minecraft.core.BlockPos pos) {
                return 0;
            }

            @Override
            public void checkBlock(net.minecraft.core.BlockPos pos) {
            }

            @Override
            public boolean hasLightWork() {
                return false;
            }

            @Override
            public int runLightUpdates() {
                return 0;
            }

            @Override
            public void updateSectionStatus(SectionPos pos, boolean isEmpty) {
            }

            @Override
            public void setLightEnabled(ChunkPos pos, boolean enabled) {
            }

            @Override
            public void propagateLightSources(ChunkPos pos) {
            }
        };

        private final LayerLightEventListener blockListener = new LayerLightEventListener() {
            @Override
            public DataLayer getDataLayerData(SectionPos pos) {
                blockQueries++;
                if (pos.equals(throwBlockAtSection)) {
                    throw new IllegalStateException("simulated mid-scan failure");
                }
                return block.get(pos);
            }

            @Override
            public int getLightValue(net.minecraft.core.BlockPos pos) {
                return 0;
            }

            @Override
            public void checkBlock(net.minecraft.core.BlockPos pos) {
            }

            @Override
            public boolean hasLightWork() {
                return false;
            }

            @Override
            public int runLightUpdates() {
                return 0;
            }

            @Override
            public void updateSectionStatus(SectionPos pos, boolean isEmpty) {
            }

            @Override
            public void setLightEnabled(ChunkPos pos, boolean enabled) {
            }

            @Override
            public void propagateLightSources(ChunkPos pos) {
            }
        };

        FakeLightEngine(int minLightSection, int lightSectionCount) {
            super(EMPTY_GETTER, false, false);
            this.minLightSection = minLightSection;
            this.lightSectionCount = lightSectionCount;
        }

        @Override
        public LayerLightEventListener getLayerListener(LightLayer layer) {
            return layer == LightLayer.SKY ? this.skyListener : this.blockListener;
        }

        @Override
        public int getLightSectionCount() {
            return this.lightSectionCount;
        }

        @Override
        public int getMinLightSection() {
            return this.minLightSection;
        }
    }
}
