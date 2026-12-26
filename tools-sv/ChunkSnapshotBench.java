package net.minecraft.network.protocol.game;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sun.management.ThreadMXBean;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.papermc.paper.antixray.ChunkPacketBlockController;
import io.papermc.paper.antixray.ChunkPacketInfo;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.IdMapper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.configuration.ClientboundFinishConfigurationPacket;
import net.minecraft.network.protocol.configuration.ClientboundSelectKnownPacks;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.configuration.ServerboundFinishConfigurationPacket;
import net.minecraft.network.protocol.configuration.ServerboundSelectKnownPacks;
import net.minecraft.network.protocol.handshake.ClientIntent;
import net.minecraft.network.protocol.handshake.ClientIntentionPacket;
import net.minecraft.network.protocol.handshake.HandshakeProtocols;
import net.minecraft.network.protocol.login.ClientboundLoginCompressionPacket;
import net.minecraft.network.protocol.login.ClientboundLoginFinishedPacket;
import net.minecraft.network.protocol.login.LoginProtocols;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import sun.misc.Unsafe;

/**
 * S5 / Prompt 5 — Measure-Before-Code Chunk Snapshot & Serialization Benchmark.
 *
 * <p>Executes two complementary ABBA suites after JVM warmup:
 * <ol>
 *   <li><b>Suite 1 (Codec & Micro ABBA)</b>: Vanilla 1.21.11 protocol verification (proving why all
 *       {@code sections.length} sections must remain in stream), exact wire-byte & allocation breakdown
 *       across 9 section types ({@code section.copy()} vs {@code section.write()}), full 24-section
 *       Overworld chunk ABBA ({@code deferSections=false} vs {@code deferSections=true}), isolated
 *       component decomposition (heightmaps, empty vs terrain section copies, light {@code DataLayer}s,
 *       NBT {@code CompoundTag.copy()}), and multi-viewer fanout ({@code k = 1, 4, 10}).</li>
 *   <li><b>Suite 2 (Disposable Live Server ABBA in /tmp)</b>: Launches the built {@code UlyxSpigot-0.1.0.jar}
 *       with fixed seed {@code 20261226}, fixed RAM {@code -Xms1024m -Xmx1024m -XX:+UseG1GC}, temporary
 *       {@code eula=true} confined strictly to {@code /tmp}, pre-generated disjoint Overworld arenas,
 *       {@code 8} real loopback TCP client connections ({@code network-compression-threshold=256}),
 *       Netty outbound unload/delta ordering verification, 8 interleaved ABBA windows split into
 *       boundary-crossing and teleport-burst segments, 4 {@code chunk-send-budget} ABBA windows, and
 *       in-server Paper Anti-Xray ({@code EngineMode.HIDE} & {@code EngineMode.OBFUSCATE}) ABBA.</li>
 * </ol>
 */
public final class ChunkSnapshotBench {
    private static final int OVERWORLD_MIN_Y = -64;
    private static final int OVERWORLD_HEIGHT = 384;
    private static final int OVERWORLD_SECTIONS = 24;
    private static final int OVERWORLD_LIGHT_SECTIONS = 26;
    private static final long FIXED_SEED = 20261226L;

    private static final ThreadMXBean THREAD_MX = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final List<GarbageCollectorMXBean> GC_BEANS = ManagementFactory.getGarbageCollectorMXBeans();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static volatile Object blackhole;

    private static final MethodHandle MH_COPY_HEIGHTMAPS;
    private static final MethodHandle MH_SERIALIZE_SECTIONS;

    static {
        if (THREAD_MX.isThreadAllocatedMemorySupported() && !THREAD_MX.isThreadAllocatedMemoryEnabled()) {
            THREAD_MX.setThreadAllocatedMemoryEnabled(true);
        }
        try {
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(ClientboundLevelChunkPacketData.class, MethodHandles.lookup());
            MH_COPY_HEIGHTMAPS = lookup.findStatic(
                ClientboundLevelChunkPacketData.class,
                "copyHeightmaps",
                MethodType.methodType(Map.class, LevelChunk.class)
            );
            MH_SERIALIZE_SECTIONS = lookup.findStatic(
                ClientboundLevelChunkPacketData.class,
                "serializeSections",
                MethodType.methodType(byte[].class, LevelChunkSection[].class, ChunkPacketInfo.class)
            );
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private ChunkSnapshotBench() {
    }

    public static void main(String[] args) throws Exception {
        Path repoRoot = null;
        Path outDir = null;
        boolean skipLiveServer = false;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--repo-root" -> repoRoot = Path.of(args[++i]).toAbsolutePath().normalize();
                case "--out-dir" -> outDir = Path.of(args[++i]).toAbsolutePath().normalize();
                case "--skip-live-server" -> skipLiveServer = true;
                default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }
        if (repoRoot == null || outDir == null) {
            throw new IllegalArgumentException("Usage: ChunkSnapshotBench --repo-root <path> --out-dir <path> [--skip-live-server]");
        }
        Path cwd = Path.of("").toAbsolutePath().normalize();
        if (cwd.equals(repoRoot)) {
            throw new IllegalStateException("Run ChunkSnapshotBench from a temporary working directory so UlyxConfig does not write into repoRoot");
        }
        Files.createDirectories(outDir);

        long benchStartMs = System.currentTimeMillis();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        UlyxConfig.ensureLoaded();

        RegistryAccess.Frozen registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

        JsonObject root = new JsonObject();
        root.addProperty("benchmark", "ChunkSnapshotBench");
        root.addProperty("timestamp_utc", Instant.now().toString());
        root.addProperty("minecraft_version", SharedConstants.getCurrentVersion().name());
        root.addProperty("protocol_version", SharedConstants.getProtocolVersion());
        root.addProperty("seed", FIXED_SEED);
        root.add("environment", collectEnvironmentInfo(repoRoot));

        System.out.println("[ChunkSnapshotBench] 1/4 Running Vanilla 1.21.11 protocol & client decode verification...");
        JsonObject protocolReport = runProtocolVerification(registries);
        root.add("protocol_verification", protocolReport);

        System.out.println("[ChunkSnapshotBench] 2/4 Running per-section ABBA micro-benchmark (9 section profiles)...");
        JsonArray sectionReport = runSectionMicroAbba();
        root.add("section_micro_abba", sectionReport);

        System.out.println("[ChunkSnapshotBench] 3/4 Running 24-section Overworld chunk ABBA + component & fanout benchmarks...");
        JsonObject chunkMicroReport = runFullChunkAbba(registries);
        root.add("chunk_micro_abba", chunkMicroReport);

        if (!skipLiveServer) {
            System.out.println("[ChunkSnapshotBench] 4/4 Running disposable live-server ABBA benchmark in /tmp (8 TCP bots + Anti-Xray)...");
            JsonObject liveReport = runLiveDisposableServerSuite(repoRoot, registries);
            root.add("live_server_abba", liveReport);
        } else {
            System.out.println("[ChunkSnapshotBench] 4/4 Skipping live-server suite (--skip-live-server).");
        }

        root.addProperty("total_elapsed_ms", System.currentTimeMillis() - benchStartMs);

        Path jsonPath = outDir.resolve("chunk-bench-results.json");
        Path mdPath = outDir.resolve("chunk-bench-summary.md");
        Files.writeString(jsonPath, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
        Files.writeString(mdPath, renderMarkdownSummary(root), StandardCharsets.UTF_8);
        System.out.println("[ChunkSnapshotBench] COMPLETE. Results written to " + jsonPath + " and " + mdPath);
    }

    private static JsonObject collectEnvironmentInfo(Path repoRoot) throws IOException {
        JsonObject env = new JsonObject();
        env.addProperty("java_version", System.getProperty("java.version"));
        env.addProperty("java_vm_name", System.getProperty("java.vm.name"));
        env.addProperty("java_vm_version", System.getProperty("java.vm.version"));
        env.addProperty("os_name", System.getProperty("os.name"));
        env.addProperty("os_arch", System.getProperty("os.arch"));
        env.addProperty("os_version", System.getProperty("os.version"));
        env.addProperty("available_processors", Runtime.getRuntime().availableProcessors());
        env.addProperty("max_heap_bytes", Runtime.getRuntime().maxMemory());
        Path cpuInfo = Path.of("/proc/cpuinfo");
        if (Files.isReadable(cpuInfo)) {
            try (Stream<String> lines = Files.lines(cpuInfo, StandardCharsets.UTF_8)) {
                String model = lines.filter(l -> l.startsWith("model name"))
                    .map(l -> l.substring(l.indexOf(':') + 1).trim())
                    .findFirst().orElse("unknown");
                env.addProperty("cpu_model", model);
            }
        }
        Path verFile = repoRoot.resolve("VERSION");
        if (Files.isReadable(verFile)) {
            env.addProperty("ulyx_version", Files.readString(verFile, StandardCharsets.UTF_8).trim());
        }
        JsonArray gcs = new JsonArray();
        for (GarbageCollectorMXBean gc : GC_BEANS) {
            gcs.add(gc.getName());
        }
        env.add("gc_collectors", gcs);
        env.addProperty("runner_note",
            "Shared GitHub-hosted runner vCPUs: use exclusively for relative within-run ABBA comparisons, never for direct MSPT comparison against KingHost.");
        return env;
    }

    // =========================================================================
    // SUITE 1A: VANILLA PROTOCOL & CLIENT SECTION-INDEX INVARIANT VERIFICATION
    // =========================================================================

    private static JsonObject runProtocolVerification(RegistryAccess registries) throws Exception {
        BiomePaletteFixture biomes = new BiomePaletteFixture();
        List<BlockState> distinctStates = collectDistinctBlockStates(320);

        // Build a 24-section Overworld chunk (-64..319):
        // 0..1: uniform deepslate, 2..7: 4/6-bit terrain, 8..22: 15 empty air sections, 23: sky marker at Y=306
        LevelChunkSection[] serverSections = new LevelChunkSection[OVERWORLD_SECTIONS];
        serverSections[0] = buildUniformSection(Blocks.DEEPSLATE.defaultBlockState(), biomes, false);
        serverSections[1] = buildUniformSection(Blocks.DEEPSLATE.defaultBlockState(), biomes, false);
        for (int i = 2; i < 8; i++) {
            serverSections[i] = buildDiverseSection(distinctStates, (i % 2 == 0) ? 8 : 32, biomes, FIXED_SEED + i, false);
        }
        for (int i = 8; i < 23; i++) {
            serverSections[i] = buildEmptySection(biomes);
        }
        LevelChunkSection topSkySection = buildEmptySection(biomes);
        topSkySection.setBlockState(5, 2, 7, Blocks.SEA_LANTERN.defaultBlockState()); // Global Y = 304 + 2 = 306
        serverSections[23] = topSkySection;

        SyntheticChunk serverFixture = new SyntheticChunk(
            registries, new ChunkPos(12, -7), serverSections,
            createRichBlockEntities(4, 12, -7),
            createLightPattern(true, true, 18, 4)
        );

        ClientboundLevelChunkWithLightPacket eager = new ClientboundLevelChunkWithLightPacket(
            serverFixture.chunk, serverFixture.lighting, null, null, false
        );
        ClientboundLevelChunkWithLightPacket deferred = ClientboundLevelChunkWithLightPacket.withDeferredSections(
            serverFixture.chunk, serverFixture.lighting
        );

        Field bufferField = field(ClientboundLevelChunkPacketData.class, "buffer");
        boolean deferredNullBeforeEncode = bufferField.get(deferred.getChunkData()) == null;
        boolean eagerNonNullBeforeEncode = bufferField.get(eager.getChunkData()) != null;
        check(deferredNullBeforeEncode && eagerNonNullBeforeEncode, "Expected deferred buffer==null and eager buffer!=null before encode");

        byte[] wireEager = encodeFullChunkPacket(eager, registries);
        byte[] wireDeferred = encodeFullChunkPacket(deferred, registries);
        boolean exactWireLengthParity = (wireEager.length == wireDeferred.length);
        check(exactWireLengthParity,
            "Deferred packet wire length (" + wireDeferred.length + ") != eager wire length (" + wireEager.length + ")");

        byte[] eagerSectionStream = readAllBytesAndRelease(eager.getChunkData().getReadBuffer());
        byte[] deferredSectionStream = readAllBytesAndRelease(deferred.getChunkData().getReadBuffer());
        boolean exactSectionStreamParity = Arrays.equals(eagerSectionStream, deferredSectionStream);
        check(exactSectionStreamParity, "Deferred 24-section stream bytes diverged from eager 24-section stream bytes");

        // Note: CompoundTag() uses Object2ObjectOpenHashMap(8, 0.8f) [16 buckets], whereas CompoundTag.copy()
        // uses Object2ObjectOpenHashMap(tag.size(), 0.8f) [4 buckets for 2 keys], which can permute unordered
        // NBT map key iteration order while keeping wire byte length and decoded CompoundTag.equals() identical.
        boolean rawPacketBytesIdentical = Arrays.equals(wireEager, wireDeferred);
        boolean decodedSemanticParity = verifyDecodedPacketParity(wireEager, wireDeferred, registries);
        check(decodedSemanticParity, "Decoded eager vs deferred ClientboundLevelChunkWithLightPacket semantic parity failed");

        // Decode into a fresh 24-section client LevelChunk via Vanilla LevelChunk.replaceWithPacketData
        LevelChunkSection[] clientSections = new LevelChunkSection[OVERWORLD_SECTIONS];
        for (int i = 0; i < OVERWORLD_SECTIONS; i++) {
            clientSections[i] = buildEmptySection(biomes);
        }
        SyntheticChunk clientFixture = new SyntheticChunk(
            registries, new ChunkPos(12, -7), clientSections, List.of(), createLightPattern(false, false, 0, 0)
        );

        AtomicInteger decodedBeTags = new AtomicInteger();
        FriendlyByteBuf fullReadBuf = deferred.getChunkData().getReadBuffer();
        int fullSectionStreamBytes = fullReadBuf.readableBytes();
        int remainingAfterValidRead;
        try {
            clientFixture.chunk.replaceWithPacketData(
                fullReadBuf,
                deferred.getChunkData().getHeightmaps(),
                tagOutput -> deferred.getChunkData().getBlockEntitiesTagsConsumer(12, -7)
                    .accept((pos, type, tag) -> decodedBeTags.incrementAndGet())
            );
            remainingAfterValidRead = fullReadBuf.readableBytes();
        } finally {
            fullReadBuf.release();
        }
        check(remainingAfterValidRead == 0, "Client replaceWithPacketData left unread bytes: " + remainingAfterValidRead);
        check(decodedBeTags.get() == 4, "Expected 4 decoded block-entity tags, got " + decodedBeTags.get());
        check(clientFixture.chunk.getSections()[23].getBlockState(5, 2, 7) == Blocks.SEA_LANTERN.defaultBlockState(),
            "Sky marker at Y=306 missing after valid 24-section decode");
        check(clientFixture.chunk.getSections()[8].hasOnlyAir(), "Section 8 (Y=64..79) must be empty air");

        // Negative proof: omit the 15 empty air sections (8..22) from the section stream
        ByteBuf truncatedRaw = Unpooled.buffer();
        FriendlyByteBuf truncatedBuf = new FriendlyByteBuf(truncatedRaw);
        int nonEmptyWritten = 0;
        int truncatedBytes;
        String omitFailureException = null;
        boolean skyBlockShiftedToY66 = false;
        try {
            for (LevelChunkSection sec : serverSections) {
                if (!sec.hasOnlyAir()) {
                    sec.write(truncatedBuf, null, nonEmptyWritten++);
                }
            }
            truncatedBytes = truncatedBuf.readableBytes();

            LevelChunkSection[] brokenClientSections = new LevelChunkSection[OVERWORLD_SECTIONS];
            for (int i = 0; i < OVERWORLD_SECTIONS; i++) {
                brokenClientSections[i] = buildEmptySection(biomes);
            }
            SyntheticChunk brokenClient = new SyntheticChunk(
                registries, new ChunkPos(12, -7), brokenClientSections, List.of(), createLightPattern(false, false, 0, 0)
            );
            try {
                brokenClient.chunk.replaceWithPacketData(
                    truncatedBuf,
                    deferred.getChunkData().getHeightmaps(),
                    tagOutput -> {}
                );
            } catch (IndexOutOfBoundsException ex) {
                omitFailureException = ex.getClass().getName() + ": " + ex.getMessage();
            }
            // Section 23 (Y=306) was the 9th non-empty section, so replaceWithPacketData read it into index 8 (Y=66)!
            skyBlockShiftedToY66 = brokenClient.chunk.getSections()[8].getBlockState(5, 2, 7) == Blocks.SEA_LANTERN.defaultBlockState();
        } finally {
            truncatedRaw.release();
        }
        check(omitFailureException != null, "Expected replaceWithPacketData to throw IndexOutOfBoundsException when empty sections are omitted");
        check(skyBlockShiftedToY66, "Expected omitting 15 empty sections to shift section 23 (Y=306) into section 8 (Y=66)");

        // Light round-trip verification across 26 light sections
        ByteBuf lightRaw = Unpooled.buffer();
        int lightWireBytes;
        boolean lightRoundTripMatch;
        try {
            FriendlyByteBuf lightBuf = new FriendlyByteBuf(lightRaw);
            deferred.getLightData().write(lightBuf);
            lightWireBytes = lightBuf.readableBytes();
            ClientboundLightUpdatePacketData decodedLight = new ClientboundLightUpdatePacketData(lightBuf, 12, -7);
            check(lightBuf.readableBytes() == 0, "Unread bytes after ClientboundLightUpdatePacketData decode");
            lightRoundTripMatch = deferred.getLightData().getSkyYMask().equals(decodedLight.getSkyYMask())
                && deferred.getLightData().getEmptySkyYMask().equals(decodedLight.getEmptySkyYMask())
                && deferred.getLightData().getBlockYMask().equals(decodedLight.getBlockYMask())
                && deferred.getLightData().getEmptyBlockYMask().equals(decodedLight.getEmptyBlockYMask())
                && deferred.getLightData().getSkyUpdates().size() == decodedLight.getSkyUpdates().size()
                && deferred.getLightData().getBlockUpdates().size() == decodedLight.getBlockUpdates().size();
            for (int i = 0; i < deferred.getLightData().getSkyUpdates().size(); i++) {
                lightRoundTripMatch &= Arrays.equals(
                    deferred.getLightData().getSkyUpdates().get(i),
                    decodedLight.getSkyUpdates().get(i)
                );
            }
            for (int i = 0; i < deferred.getLightData().getBlockUpdates().size(); i++) {
                lightRoundTripMatch &= Arrays.equals(
                    deferred.getLightData().getBlockUpdates().get(i),
                    decodedLight.getBlockUpdates().get(i)
                );
            }
        } finally {
            lightRaw.release();
        }
        check(lightRoundTripMatch, "ClientboundLightUpdatePacketData round-trip mismatch");

        JsonObject out = new JsonObject();
        out.addProperty("status", "PASS");
        out.addProperty("overworld_sections_required", OVERWORLD_SECTIONS);
        out.addProperty("overworld_light_sections_required", OVERWORLD_LIGHT_SECTIONS);
        out.addProperty("deferred_buffer_null_before_encode", deferredNullBeforeEncode);
        out.addProperty("eager_and_deferred_exact_wire_length_parity", exactWireLengthParity);
        out.addProperty("eager_and_deferred_exact_section_stream_parity", exactSectionStreamParity);
        out.addProperty("eager_and_deferred_decoded_semantic_parity", decodedSemanticParity);
        out.addProperty("eager_and_deferred_raw_packet_bytes_identical", rawPacketBytesIdentical);
        out.addProperty("nbt_copy_rehashes_map_buckets", !rawPacketBytesIdentical && decodedSemanticParity);
        out.addProperty("full_packet_wire_bytes", wireDeferred.length);
        out.addProperty("full_24_section_stream_bytes", fullSectionStreamBytes);
        out.addProperty("omitted_empty_9_section_stream_bytes", truncatedBytes);
        out.addProperty("saved_bytes_if_15_empty_omitted", fullSectionStreamBytes - truncatedBytes);
        out.addProperty("bytes_per_empty_section", (fullSectionStreamBytes - truncatedBytes) / 15);
        out.addProperty("omit_empty_sections_client_y_shift_blocks", -240);
        out.addProperty("omit_empty_sections_sky_y306_corrupted_to_y66", skyBlockShiftedToY66);
        out.addProperty("omit_empty_sections_client_exception", omitFailureException);
        out.addProperty("light_26_section_roundtrip_match", lightRoundTripMatch);
        out.addProperty("light_wire_bytes", lightWireBytes);
        return out;
    }

    private static byte[] readAllBytesAndRelease(FriendlyByteBuf buf) {
        try {
            byte[] out = new byte[buf.readableBytes()];
            buf.readBytes(out);
            return out;
        } finally {
            buf.release();
        }
    }

    private static boolean verifyDecodedPacketParity(byte[] wireA, byte[] wireB, RegistryAccess registries) {
        ByteBuf rawA = Unpooled.wrappedBuffer(wireA);
        ByteBuf rawB = Unpooled.wrappedBuffer(wireB);
        try {
            RegistryFriendlyByteBuf bufA = new RegistryFriendlyByteBuf(rawA, registries);
            RegistryFriendlyByteBuf bufB = new RegistryFriendlyByteBuf(rawB, registries);
            ClientboundLevelChunkWithLightPacket pktA = ClientboundLevelChunkWithLightPacket.STREAM_CODEC.decode(bufA);
            ClientboundLevelChunkWithLightPacket pktB = ClientboundLevelChunkWithLightPacket.STREAM_CODEC.decode(bufB);
            if (bufA.readableBytes() != 0 || bufB.readableBytes() != 0) {
                return false;
            }
            if (pktA.getX() != pktB.getX() || pktA.getZ() != pktB.getZ()) {
                return false;
            }
            byte[] secA = readAllBytesAndRelease(pktA.getChunkData().getReadBuffer());
            byte[] secB = readAllBytesAndRelease(pktB.getChunkData().getReadBuffer());
            if (!Arrays.equals(secA, secB)) {
                return false;
            }
            if (pktA.getChunkData().getHeightmaps().size() != pktB.getChunkData().getHeightmaps().size()) {
                return false;
            }
            for (var e : pktA.getChunkData().getHeightmaps().entrySet()) {
                long[] other = pktB.getChunkData().getHeightmaps().get(e.getKey());
                if (other == null || !Arrays.equals(e.getValue(), other)) {
                    return false;
                }
            }
            Map<BlockPos, CompoundTag> tagsA = new LinkedHashMap<>();
            Map<BlockPos, CompoundTag> tagsB = new LinkedHashMap<>();
            pktA.getChunkData().getBlockEntitiesTagsConsumer(pktA.getX(), pktA.getZ())
                .accept((pos, type, tag) -> tagsA.put(pos.immutable(), tag));
            pktB.getChunkData().getBlockEntitiesTagsConsumer(pktB.getX(), pktB.getZ())
                .accept((pos, type, tag) -> tagsB.put(pos.immutable(), tag));
            return tagsA.equals(tagsB)
                && pktA.getLightData().getSkyYMask().equals(pktB.getLightData().getSkyYMask())
                && pktA.getLightData().getBlockYMask().equals(pktB.getLightData().getBlockYMask());
        } finally {
            rawA.release();
            rawB.release();
        }
    }

    // =========================================================================
    // SUITE 1B: PER-SECTION WIRE BYTES & ABBA MICRO-BENCHMARK (copy vs write)
    // =========================================================================

    private record SectionCase(String id, String description, LevelChunkSection section, int uniqueStates, boolean multiBiome, boolean compactHash4Bit) {
    }

    private static JsonArray runSectionMicroAbba() throws Exception {
        BiomePaletteFixture biomes = new BiomePaletteFixture();
        List<BlockState> distinctStates = collectDistinctBlockStates(340);

        List<SectionCase> cases = new ArrayList<>();
        setCompactPalettes(false);
        cases.add(new SectionCase("empty_air", "Empty air (4096 AIR, 1 biome, 0-bit SingleValue)",
            buildEmptySection(biomes), 1, false, false));
        cases.add(new SectionCase("uniform_stone", "Uniform 1-block (4096 STONE, 1 biome, 0-bit SingleValue)",
            buildUniformSection(Blocks.STONE.defaultBlockState(), biomes, false), 1, false, false));
        cases.add(new SectionCase("uniform_deepslate_4biomes", "Uniform 1-block + 4 biomes (4096 DEEPSLATE, 2-bit biome LinearPalette)",
            buildUniformSection(Blocks.DEEPSLATE.defaultBlockState(), biomes, true), 1, true, false));
        cases.add(new SectionCase("terrain_2states_4bit_linear", "2 block states (STONE + IRON_ORE, 4-bit LinearPalette)",
            buildDiverseSection(distinctStates, 2, biomes, FIXED_SEED + 10, false), 2, false, false));
        cases.add(new SectionCase("terrain_8states_4bit_linear", "8 block states (compactPalettes=false -> 4-bit LinearPalette)",
            buildDiverseSection(distinctStates, 8, biomes, FIXED_SEED + 20, false), 8, false, false));

        setCompactPalettes(true);
        try {
            cases.add(new SectionCase("terrain_8states_4bit_hash", "8 block states (compactPalettes=true -> 4-bit HashMapPalette)",
                buildDiverseSection(distinctStates, 8, biomes, FIXED_SEED + 20, false), 8, false, true));
        } finally {
            setCompactPalettes(false);
        }

        cases.add(new SectionCase("terrain_40states_6bit_hash", "40 block states + 4 biomes (6-bit HashMapPalette)",
            buildDiverseSection(distinctStates, 40, biomes, FIXED_SEED + 40, true), 40, true, false));
        cases.add(new SectionCase("terrain_200states_8bit_hash", "200 block states + 4 biomes (8-bit HashMapPalette)",
            buildDiverseSection(distinctStates, 200, biomes, FIXED_SEED + 200, true), 200, true, false));
        cases.add(new SectionCase("terrain_300states_15bit_global", "300 block states + 4 biomes (15-bit GlobalPalette)",
            buildDiverseSection(distinctStates, 300, biomes, FIXED_SEED + 300, true), 300, true, false));

        final int warmupOps = 15_000;
        final int abbaRounds = 4;
        final int opsPerLeg = 5_000;

        JsonArray results = new JsonArray();
        ByteBuf rawScratch = Unpooled.buffer(16_384);
        FriendlyByteBuf scratchBuf = new FriendlyByteBuf(rawScratch);
        try {
            long tid = Thread.currentThread().threadId();

            for (SectionCase sc : cases) {
                LevelChunkSection sec = sc.section();
                int expectedSize = sec.getSerializedSize();
                scratchBuf.clear();
                sec.write(scratchBuf, null, 0);
                int actualWritten = scratchBuf.readableBytes();
                check(expectedSize == actualWritten,
                    "Section " + sc.id() + " getSerializedSize=" + expectedSize + " != written=" + actualWritten);

                int statesBytes = sec.getStates().getSerializedSize();
                int biomesBytes = sec.getBiomes().getSerializedSize();
                int bitsPerEntry = sec.getStates().bitsPerEntry();
                var dataObj = sec.getStates().data;
                Object paletteObj = dataObj.palette();
                int storageLongs = dataObj.storage().getRaw().length;

                // Warmup both A (serialize) and B (copy) + combined
                for (int i = 0; i < warmupOps; i++) {
                    scratchBuf.clear();
                    int sz = sec.getSerializedSize();
                    sec.write(scratchBuf, null, 0);
                    blackhole = sz ^ scratchBuf.readableBytes();

                    LevelChunkSection copied = sec.copy();
                    blackhole = copied;
                }

                double[] serializeNsSamples = new double[abbaRounds * 2];
                double[] serializeAllocSamples = new double[abbaRounds * 2];
                double[] copyNsSamples = new double[abbaRounds * 2];
                double[] copyAllocSamples = new double[abbaRounds * 2];
                double[] copyAndWriteNsSamples = new double[abbaRounds];

                int aIdx = 0;
                int bIdx = 0;
                for (int r = 0; r < abbaRounds; r++) {
                    // A1: direct serialize
                    Sample sA1 = measureSectionSerialize(sec, scratchBuf, opsPerLeg, tid);
                    serializeNsSamples[aIdx] = sA1.nsPerOp;
                    serializeAllocSamples[aIdx] = sA1.allocPerOp;
                    aIdx++;

                    // B1: section.copy()
                    Sample sB1 = measureSectionCopy(sec, opsPerLeg, tid);
                    copyNsSamples[bIdx] = sB1.nsPerOp;
                    copyAllocSamples[bIdx] = sB1.allocPerOp;
                    bIdx++;

                    // B2: section.copy()
                    Sample sB2 = measureSectionCopy(sec, opsPerLeg, tid);
                    copyNsSamples[bIdx] = sB2.nsPerOp;
                    copyAllocSamples[bIdx] = sB2.allocPerOp;
                    bIdx++;

                    // A2: direct serialize
                    Sample sA2 = measureSectionSerialize(sec, scratchBuf, opsPerLeg, tid);
                    serializeNsSamples[aIdx] = sA2.nsPerOp;
                    serializeAllocSamples[aIdx] = sA2.allocPerOp;
                    aIdx++;

                    // Reference: copy + write combined
                    long t0 = System.nanoTime();
                    for (int i = 0; i < opsPerLeg; i++) {
                        LevelChunkSection c = sec.copy();
                        scratchBuf.clear();
                        c.write(scratchBuf, null, 0);
                        blackhole = scratchBuf.readableBytes();
                    }
                    copyAndWriteNsSamples[r] = (System.nanoTime() - t0) / (double) opsPerLeg;
                }

                JsonObject entry = new JsonObject();
                entry.addProperty("id", sc.id());
                entry.addProperty("description", sc.description());
                entry.addProperty("has_only_air", sec.hasOnlyAir());
                entry.addProperty("unique_block_states", sc.uniqueStates());
                entry.addProperty("multi_biome", sc.multiBiome());
                entry.addProperty("compact_hash_4bit", sc.compactHash4Bit());
                entry.addProperty("palette_class", paletteObj.getClass().getSimpleName());
                entry.addProperty("bits_per_entry", bitsPerEntry);
                entry.addProperty("storage_long_count", storageLongs);
                entry.addProperty("storage_raw_bytes", storageLongs * 8);
                entry.addProperty("wire_bytes_total", actualWritten);
                entry.addProperty("wire_bytes_header_short", 2);
                entry.addProperty("wire_bytes_states", statesBytes);
                entry.addProperty("wire_bytes_biomes", biomesBytes);

                double serMean = mean(serializeNsSamples);
                double serP50 = percentile(serializeNsSamples, 50);
                double serAlloc = mean(serializeAllocSamples);
                double copyMean = mean(copyNsSamples);
                double copyP50 = percentile(copyNsSamples, 50);
                double copyAlloc = mean(copyAllocSamples);
                double copyWriteMean = mean(copyAndWriteNsSamples);

                entry.addProperty("serialize_ns_mean", round2(serMean));
                entry.addProperty("serialize_ns_p50", round2(serP50));
                entry.addProperty("serialize_alloc_bytes", round2(serAlloc));
                entry.addProperty("copy_ns_mean", round2(copyMean));
                entry.addProperty("copy_ns_p50", round2(copyP50));
                entry.addProperty("copy_alloc_bytes", round2(copyAlloc));
                entry.addProperty("copy_plus_serialize_ns_mean", round2(copyWriteMean));
                entry.addProperty("copy_vs_serialize_ns_ratio", serMean > 0 ? round2(copyMean / serMean) : 0.0);
                entry.addProperty("copy_alloc_vs_wire_bytes_ratio", actualWritten > 0 ? round2(copyAlloc / actualWritten) : 0.0);
                results.add(entry);
            }
        } finally {
            rawScratch.release();
        }
        return results;
    }

    private record Sample(double nsPerOp, double allocPerOp) {
    }

    private static Sample measureSectionSerialize(LevelChunkSection sec, FriendlyByteBuf reusedBuf, int ops, long tid) {
        long allocBefore = THREAD_MX.getThreadAllocatedBytes(tid);
        long t0 = System.nanoTime();
        int acc = 0;
        for (int i = 0; i < ops; i++) {
            reusedBuf.clear();
            int sz = sec.getSerializedSize();
            sec.write(reusedBuf, null, 0);
            acc ^= (sz + reusedBuf.readableBytes());
        }
        long dt = System.nanoTime() - t0;
        long dAlloc = THREAD_MX.getThreadAllocatedBytes(tid) - allocBefore;
        blackhole = acc;
        return new Sample(dt / (double) ops, dAlloc / (double) ops);
    }

    private static Sample measureSectionCopy(LevelChunkSection sec, int ops, long tid) {
        long allocBefore = THREAD_MX.getThreadAllocatedBytes(tid);
        long t0 = System.nanoTime();
        LevelChunkSection last = null;
        for (int i = 0; i < ops; i++) {
            last = sec.copy();
        }
        long dt = System.nanoTime() - t0;
        long dAlloc = THREAD_MX.getThreadAllocatedBytes(tid) - allocBefore;
        blackhole = last;
        return new Sample(dt / (double) ops, dAlloc / (double) ops);
    }

    // =========================================================================
    // SUITE 1C: FULL 24-SECTION OVERWORLD CHUNK ABBA + COMPONENT DECOMPOSITION
    // =========================================================================

    private record ChunkCase(String id, String description, SyntheticChunk fixture, int opsPerLeg) {
    }

    private static JsonObject runFullChunkAbba(RegistryAccess registries) throws Exception {
        BiomePaletteFixture biomes = new BiomePaletteFixture();
        List<BlockState> distinctStates = collectDistinctBlockStates(260);

        // Profile 1: 24 empty sections
        LevelChunkSection[] voidSections = new LevelChunkSection[OVERWORLD_SECTIONS];
        for (int i = 0; i < OVERWORLD_SECTIONS; i++) {
            voidSections[i] = buildEmptySection(biomes);
        }
        SyntheticChunk voidChunk = new SyntheticChunk(
            registries, new ChunkPos(0, 0), voidSections, List.of(), createLightPattern(false, false, 0, 0)
        );

        // Profile 2: Superflat (1 terrain section + 23 empty air sections, sky light)
        LevelChunkSection[] flatSections = new LevelChunkSection[OVERWORLD_SECTIONS];
        flatSections[0] = buildDiverseSection(distinctStates, 4, biomes, FIXED_SEED + 1, false);
        for (int i = 1; i < OVERWORLD_SECTIONS; i++) {
            flatSections[i] = buildEmptySection(biomes);
        }
        SyntheticChunk flatChunk = new SyntheticChunk(
            registries, new ChunkPos(1, 0), flatSections, List.of(), createLightPattern(true, false, 24, 0)
        );

        // Profile 3: Standard Overworld (2 uniform deepslate + 6 diverse 4/6-bit terrain + 16 empty sky sections, 18 sky + 4 block light, 4 BEs)
        LevelChunkSection[] owSections = new LevelChunkSection[OVERWORLD_SECTIONS];
        owSections[0] = buildUniformSection(Blocks.DEEPSLATE.defaultBlockState(), biomes, false);
        owSections[1] = buildUniformSection(Blocks.STONE.defaultBlockState(), biomes, false);
        for (int i = 2; i < 6; i++) {
            owSections[i] = buildDiverseSection(distinctStates, 10, biomes, FIXED_SEED + 100 + i, false);
        }
        owSections[6] = buildDiverseSection(distinctStates, 36, biomes, FIXED_SEED + 106, true);
        owSections[7] = buildDiverseSection(distinctStates, 24, biomes, FIXED_SEED + 107, true);
        for (int i = 8; i < OVERWORLD_SECTIONS; i++) {
            owSections[i] = buildEmptySection(biomes);
        }
        SyntheticChunk overworldChunk = new SyntheticChunk(
            registries, new ChunkPos(2, -3), owSections,
            createRichBlockEntities(4, 2, -3),
            createLightPattern(true, true, 18, 4)
        );

        // Profile 4: Duplicate repeated sections (8 identical farm sections + 16 empty sections)
        LevelChunkSection[] dupSections = new LevelChunkSection[OVERWORLD_SECTIONS];
        for (int i = 0; i < 8; i++) {
            dupSections[i] = buildDiverseSection(distinctStates, 8, biomes, FIXED_SEED + 777, false);
        }
        for (int i = 8; i < OVERWORLD_SECTIONS; i++) {
            dupSections[i] = buildEmptySection(biomes);
        }
        SyntheticChunk duplicateChunk = new SyntheticChunk(
            registries, new ChunkPos(3, 4), dupSections, List.of(), createLightPattern(true, true, 18, 8)
        );

        // Profile 5: Heavy NBT (Standard Overworld + 32 rich-NBT block entities)
        LevelChunkSection[] nbt32Sections = copySectionArray(owSections);
        SyntheticChunk nbt32Chunk = new SyntheticChunk(
            registries, new ChunkPos(5, 5), nbt32Sections,
            createRichBlockEntities(32, 5, 5),
            createLightPattern(true, true, 18, 4)
        );

        // Profile 6: Overflow Block Entities (>750 Paper.excessiveTELimit -> 760 rich-NBT block entities)
        LevelChunkSection[] nbt760Sections = copySectionArray(owSections);
        SyntheticChunk nbt760Chunk = new SyntheticChunk(
            registries, new ChunkPos(6, 6), nbt760Sections,
            createRichBlockEntities(760, 6, 6),
            createLightPattern(true, true, 18, 4)
        );

        List<ChunkCase> profiles = List.of(
            new ChunkCase("void_24_empty", "24 empty air sections, no light, 0 BE", voidChunk, 350),
            new ChunkCase("superflat_1solid_23empty", "1 terrain + 23 empty air sections, 24 sky light, 0 BE", flatChunk, 300),
            new ChunkCase("overworld_8terrain_16empty", "2 uniform + 6 diverse terrain + 16 empty air, 18 sky + 4 block light, 4 BE", overworldChunk, 250),
            new ChunkCase("duplicate_8identical_16empty", "8 identical farm layers + 16 empty air, 18 sky + 8 block light, 0 BE", duplicateChunk, 250),
            new ChunkCase("nbt_heavy_32be", "Standard Overworld + 32 rich-NBT block entities", nbt32Chunk, 200),
            new ChunkCase("nbt_overflow_760be", "Standard Overworld + 760 BEs (750 inline + 10 extraPackets)", nbt760Chunk, 60)
        );

        ExecutorService nettySimulator = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "bench-netty-encoder");
            t.setDaemon(true);
            return t;
        });

        JsonObject suiteOut = new JsonObject();
        try {
            long encoderTid = nettySimulator.submit(() -> Thread.currentThread().threadId()).get(5, TimeUnit.SECONDS);
            long tickTid = Thread.currentThread().threadId();

            JsonArray profileResults = new JsonArray();
            for (ChunkCase cc : profiles) {
                profileResults.add(runSingleChunkProfileAbba(cc, registries, nettySimulator, tickTid, encoderTid));
            }
            suiteOut.add("profiles", profileResults);
            suiteOut.add("component_breakdown", runComponentBreakdown(overworldChunk, registries, tickTid));
            suiteOut.add("multi_viewer_fanout", runMultiViewerFanoutAbba(overworldChunk, registries, nettySimulator, tickTid, encoderTid));
        } finally {
            nettySimulator.shutdownNow();
        }
        return suiteOut;
    }

    private record ChunkLegMetrics(
        double tickNsPerChunk,
        double tickAllocPerChunk,
        double encodeNsPerChunk,
        double encodeAllocPerChunk,
        int wireBytes,
        int extraPackets,
        long gcCount,
        long gcTimeMs
    ) {
    }

    private static JsonObject runSingleChunkProfileAbba(
        ChunkCase cc,
        RegistryAccess registries,
        ExecutorService encoderPool,
        long tickTid,
        long encoderTid
    ) throws Exception {
        SyntheticChunk fx = cc.fixture();
        int warmup = Math.max(80, cc.opsPerLeg() * 2);

        // Warmup A & B across both tick thread and encoder thread
        executeChunkLeg(fx, registries, encoderPool, tickTid, encoderTid, warmup, false);
        executeChunkLeg(fx, registries, encoderPool, tickTid, encoderTid, warmup, true);

        final int rounds = 4;
        List<ChunkLegMetrics> samplesA = new ArrayList<>(rounds * 2);
        List<ChunkLegMetrics> samplesB = new ArrayList<>(rounds * 2);

        for (int r = 0; r < rounds; r++) {
            samplesA.add(executeChunkLeg(fx, registries, encoderPool, tickTid, encoderTid, cc.opsPerLeg(), false));
            samplesB.add(executeChunkLeg(fx, registries, encoderPool, tickTid, encoderTid, cc.opsPerLeg(), true));
            samplesB.add(executeChunkLeg(fx, registries, encoderPool, tickTid, encoderTid, cc.opsPerLeg(), true));
            samplesA.add(executeChunkLeg(fx, registries, encoderPool, tickTid, encoderTid, cc.opsPerLeg(), false));
        }

        check(samplesA.getFirst().wireBytes() == samplesB.getFirst().wireBytes(),
            "Wire byte mismatch in profile " + cc.id());

        int emptyCount = 0;
        int sectionBytes = 0;
        for (LevelChunkSection sec : fx.chunk.getSections()) {
            if (sec.hasOnlyAir()) {
                emptyCount++;
            }
            sectionBytes += sec.getSerializedSize();
        }

        JsonObject obj = new JsonObject();
        obj.addProperty("id", cc.id());
        obj.addProperty("description", cc.description());
        obj.addProperty("total_sections", fx.chunk.getSectionsCount());
        obj.addProperty("empty_sections", emptyCount);
        obj.addProperty("non_empty_sections", fx.chunk.getSectionsCount() - emptyCount);
        obj.addProperty("block_entity_count", fx.chunk.getBlockEntities().size());
        obj.addProperty("extra_overflow_packets", samplesA.getFirst().extraPackets());
        obj.addProperty("wire_bytes_full_packet", samplesA.getFirst().wireBytes());
        obj.addProperty("wire_bytes_24_sections", sectionBytes);
        obj.add("A_eager_immediate", summarizeChunkLegs(samplesA));
        obj.add("B_deferred_snapshot", summarizeChunkLegs(samplesB));

        double aTickNs = samplesA.stream().mapToDouble(ChunkLegMetrics::tickNsPerChunk).average().orElse(0);
        double bTickNs = samplesB.stream().mapToDouble(ChunkLegMetrics::tickNsPerChunk).average().orElse(0);
        double aTotalNs = samplesA.stream().mapToDouble(m -> m.tickNsPerChunk() + m.encodeNsPerChunk()).average().orElse(0);
        double bTotalNs = samplesB.stream().mapToDouble(m -> m.tickNsPerChunk() + m.encodeNsPerChunk()).average().orElse(0);
        double aTotalAlloc = samplesA.stream().mapToDouble(m -> m.tickAllocPerChunk() + m.encodeAllocPerChunk()).average().orElse(0);
        double bTotalAlloc = samplesB.stream().mapToDouble(m -> m.tickAllocPerChunk() + m.encodeAllocPerChunk()).average().orElse(0);

        obj.addProperty("delta_tick_thread_ns_pct", pctChange(aTickNs, bTickNs));
        obj.addProperty("delta_total_cpu_ns_pct", pctChange(aTotalNs, bTotalNs));
        obj.addProperty("delta_total_alloc_pct", pctChange(aTotalAlloc, bTotalAlloc));
        return obj;
    }

    private static ChunkLegMetrics executeChunkLeg(
        SyntheticChunk fx,
        RegistryAccess registries,
        ExecutorService encoderPool,
        long tickTid,
        long encoderTid,
        int count,
        boolean deferred
    ) throws Exception {
        long gcCount0 = totalGcCount();
        long gcMs0 = totalGcTimeMs();

        ClientboundLevelChunkWithLightPacket[] batch = new ClientboundLevelChunkWithLightPacket[count];
        long tickAlloc0 = THREAD_MX.getThreadAllocatedBytes(tickTid);
        long t0 = System.nanoTime();
        for (int i = 0; i < count; i++) {
            batch[i] = deferred
                ? ClientboundLevelChunkWithLightPacket.withDeferredSections(fx.chunk, fx.lighting)
                : new ClientboundLevelChunkWithLightPacket(fx.chunk, fx.lighting, null, null, false);
        }
        long tickNs = System.nanoTime() - t0;
        long tickAlloc = THREAD_MX.getThreadAllocatedBytes(tickTid) - tickAlloc0;

        long[] encOut = encoderPool.submit((Callable<long[]>) () -> {
            ByteBuf raw = Unpooled.buffer(Math.max(4096, fx.chunk.getSectionsCount() * 2200));
            RegistryFriendlyByteBuf regBuf = new RegistryFriendlyByteBuf(raw, registries);
            try {
                long encAlloc0 = THREAD_MX.getThreadAllocatedBytes(encoderTid);
                long e0 = System.nanoTime();
                int lastSize = 0;
                int acc = 0;
                for (int i = 0; i < count; i++) {
                    regBuf.clear();
                    ClientboundLevelChunkWithLightPacket.STREAM_CODEC.encode(regBuf, batch[i]);
                    lastSize = regBuf.readableBytes();
                    acc ^= lastSize;
                }
                long encNs = System.nanoTime() - e0;
                long encAlloc = THREAD_MX.getThreadAllocatedBytes(encoderTid) - encAlloc0;
                blackhole = acc;
                return new long[]{encNs, encAlloc, lastSize};
            } finally {
                raw.release();
            }
        }).get(30, TimeUnit.SECONDS);

        long dGcCount = totalGcCount() - gcCount0;
        long dGcMs = totalGcTimeMs() - gcMs0;

        return new ChunkLegMetrics(
            tickNs / (double) count,
            tickAlloc / (double) count,
            encOut[0] / (double) count,
            encOut[1] / (double) count,
            (int) encOut[2],
            batch[0].getExtraPackets().size(),
            dGcCount,
            dGcMs
        );
    }

    private static JsonObject summarizeChunkLegs(List<ChunkLegMetrics> samples) {
        double[] tickNs = samples.stream().mapToDouble(ChunkLegMetrics::tickNsPerChunk).toArray();
        double[] tickAlloc = samples.stream().mapToDouble(ChunkLegMetrics::tickAllocPerChunk).toArray();
        double[] encNs = samples.stream().mapToDouble(ChunkLegMetrics::encodeNsPerChunk).toArray();
        double[] encAlloc = samples.stream().mapToDouble(ChunkLegMetrics::encodeAllocPerChunk).toArray();
        double[] totNs = samples.stream().mapToDouble(s -> s.tickNsPerChunk() + s.encodeNsPerChunk()).toArray();
        double[] totAlloc = samples.stream().mapToDouble(s -> s.tickAllocPerChunk() + s.encodeAllocPerChunk()).toArray();
        long gcCount = samples.stream().mapToLong(ChunkLegMetrics::gcCount).sum();
        long gcMs = samples.stream().mapToLong(ChunkLegMetrics::gcTimeMs).sum();

        JsonObject o = new JsonObject();
        o.addProperty("tick_ns_mean", round2(mean(tickNs)));
        o.addProperty("tick_ns_p50", round2(percentile(tickNs, 50)));
        o.addProperty("tick_alloc_bytes", round2(mean(tickAlloc)));
        o.addProperty("encoder_ns_mean", round2(mean(encNs)));
        o.addProperty("encoder_ns_p50", round2(percentile(encNs, 50)));
        o.addProperty("encoder_alloc_bytes", round2(mean(encAlloc)));
        o.addProperty("total_cpu_ns_mean", round2(mean(totNs)));
        o.addProperty("total_alloc_bytes", round2(mean(totAlloc)));
        o.addProperty("gc_count_total", gcCount);
        o.addProperty("gc_time_ms_total", gcMs);
        return o;
    }

    @SuppressWarnings("unchecked")
    private static Map<Heightmap.Types, long[]> invokeCopyHeightmaps(LevelChunk chunk) {
        try {
            return (Map<Heightmap.Types, long[]>) MH_COPY_HEIGHTMAPS.invokeExact(chunk);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    private static byte[] invokeSerializeSections(LevelChunkSection[] sections) {
        try {
            return (byte[]) MH_SERIALIZE_SECTIONS.invokeExact(sections, (ChunkPacketInfo<BlockState>) null);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    private static JsonObject runComponentBreakdown(SyntheticChunk ow, RegistryAccess registries, long tid) {
        JsonObject out = new JsonObject();
        LevelChunkSection[] allSections = ow.chunk.getSections();
        List<LevelChunkSection> emptyList = new ArrayList<>();
        List<LevelChunkSection> nonEmptyList = new ArrayList<>();
        for (LevelChunkSection s : allSections) {
            if (s.hasOnlyAir()) {
                emptyList.add(s);
            } else {
                nonEmptyList.add(s);
            }
        }
        LevelChunkSection[] emptyArr = emptyList.toArray(new LevelChunkSection[0]);
        LevelChunkSection[] terrainArr = nonEmptyList.toArray(new LevelChunkSection[0]);

        final int warmup = 1500;
        final int ops = 2500;

        // 1. Heightmap clone
        for (int i = 0; i < warmup; i++) {
            blackhole = invokeCopyHeightmaps(ow.chunk);
        }
        long a0 = THREAD_MX.getThreadAllocatedBytes(tid);
        long t0 = System.nanoTime();
        for (int i = 0; i < ops; i++) {
            blackhole = invokeCopyHeightmaps(ow.chunk);
        }
        JsonObject hmObj = new JsonObject();
        hmObj.addProperty("ns_per_chunk", round2((System.nanoTime() - t0) / (double) ops));
        hmObj.addProperty("alloc_bytes_per_chunk", round2((THREAD_MX.getThreadAllocatedBytes(tid) - a0) / (double) ops));
        hmObj.addProperty("client_heightmap_count", ow.chunk.getHeightmaps().size());
        out.add("copy_heightmaps", hmObj);

        // 2. Empty sections copy (16 sections) vs Terrain sections copy (8 sections) vs serializeSections(24)
        out.add("copy_16_empty_sections", measureSectionGroupCopy(emptyArr, warmup, ops, tid));
        out.add("copy_8_terrain_sections", measureSectionGroupCopy(terrainArr, warmup, ops, tid));
        out.add("copy_all_24_sections", measureSectionGroupCopy(allSections, warmup, ops, tid));

        for (int i = 0; i < warmup; i++) {
            blackhole = invokeSerializeSections(allSections);
        }
        a0 = THREAD_MX.getThreadAllocatedBytes(tid);
        t0 = System.nanoTime();
        byte[] lastBytes = null;
        for (int i = 0; i < ops; i++) {
            lastBytes = invokeSerializeSections(allSections);
        }
        JsonObject serObj = new JsonObject();
        serObj.addProperty("ns_per_chunk", round2((System.nanoTime() - t0) / (double) ops));
        serObj.addProperty("alloc_bytes_per_chunk", round2((THREAD_MX.getThreadAllocatedBytes(tid) - a0) / (double) ops));
        serObj.addProperty("wire_bytes", lastBytes != null ? lastBytes.length : 0);
        out.add("serialize_24_sections_direct", serObj);

        // 3. Light costs across 4 lighting patterns
        JsonArray lightCases = new JsonArray();
        lightCases.add(measureLightCase("no_light_0sky_0block", ow.chunk.getPos(), createLightPattern(false, false, 0, 0), tid));
        lightCases.add(measureLightCase("sky_only_18sky_0block", ow.chunk.getPos(), createLightPattern(true, false, 18, 0), tid));
        lightCases.add(measureLightCase("overworld_18sky_4block", ow.chunk.getPos(), createLightPattern(true, true, 18, 4), tid));
        lightCases.add(measureLightCase("full_26sky_26block", ow.chunk.getPos(), createLightPattern(true, true, 26, 26), tid));
        out.add("light_costs", lightCases);

        // 4. BlockEntity NBT costs (copyTag=false eager vs copyTag=true deferred)
        JsonArray nbtCases = new JsonArray();
        for (int beCount : new int[]{0, 4, 32, 128}) {
            nbtCases.add(measureNbtCase(beCount, ow.level, registries, tid));
        }
        out.add("nbt_block_entity_costs", nbtCases);
        return out;
    }

    private static JsonObject measureSectionGroupCopy(LevelChunkSection[] group, int warmup, int ops, long tid) {
        int wireBytes = 0;
        for (LevelChunkSection s : group) {
            wireBytes += s.getSerializedSize();
        }
        for (int i = 0; i < warmup; i++) {
            LevelChunkSection[] snap = new LevelChunkSection[group.length];
            for (int j = 0; j < group.length; j++) {
                snap[j] = group[j].copy();
            }
            blackhole = snap;
        }
        long a0 = THREAD_MX.getThreadAllocatedBytes(tid);
        long t0 = System.nanoTime();
        for (int i = 0; i < ops; i++) {
            LevelChunkSection[] snap = new LevelChunkSection[group.length];
            for (int j = 0; j < group.length; j++) {
                snap[j] = group[j].copy();
            }
            blackhole = snap;
        }
        long dt = System.nanoTime() - t0;
        long dAlloc = THREAD_MX.getThreadAllocatedBytes(tid) - a0;
        JsonObject o = new JsonObject();
        o.addProperty("section_count", group.length);
        o.addProperty("wire_bytes", wireBytes);
        o.addProperty("ns_per_chunk", round2(dt / (double) ops));
        o.addProperty("alloc_bytes_per_chunk", round2(dAlloc / (double) ops));
        return o;
    }

    private static JsonObject measureLightCase(String id, ChunkPos pos, LevelLightEngine engine, long tid) {
        final int warmup = 1000;
        final int ops = 1500;
        for (int i = 0; i < warmup; i++) {
            blackhole = new ClientboundLightUpdatePacketData(pos, engine, null, null);
        }
        long a0 = THREAD_MX.getThreadAllocatedBytes(tid);
        long t0 = System.nanoTime();
        ClientboundLightUpdatePacketData sample = null;
        for (int i = 0; i < ops; i++) {
            sample = new ClientboundLightUpdatePacketData(pos, engine, null, null);
        }
        long constructNs = System.nanoTime() - t0;
        long constructAlloc = THREAD_MX.getThreadAllocatedBytes(tid) - a0;

        ByteBuf raw = Unpooled.buffer(131072);
        FriendlyByteBuf buf = new FriendlyByteBuf(raw);
        long writeNs;
        int wireBytes;
        try {
            for (int i = 0; i < warmup; i++) {
                buf.clear();
                sample.write(buf);
                blackhole = buf.readableBytes();
            }
            long w0 = System.nanoTime();
            int last = 0;
            for (int i = 0; i < ops; i++) {
                buf.clear();
                sample.write(buf);
                last = buf.readableBytes();
            }
            writeNs = System.nanoTime() - w0;
            wireBytes = last;
        } finally {
            raw.release();
        }

        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("sky_NonEmpty_sections", sample.getSkyUpdates().size());
        o.addProperty("block_NonEmpty_sections", sample.getBlockUpdates().size());
        o.addProperty("wire_bytes", wireBytes);
        o.addProperty("construct_ns", round2(constructNs / (double) ops));
        o.addProperty("construct_alloc_bytes", round2(constructAlloc / (double) ops));
        o.addProperty("write_ns", round2(writeNs / (double) ops));
        return o;
    }

    private static JsonObject measureNbtCase(int count, ServerLevel level, RegistryAccess registries, long tid) {
        List<RichBlockEntity> entities = createRichBlockEntities(count, 0, 0);
        for (RichBlockEntity be : entities) {
            be.setLevel(level);
        }
        final int warmup = 1000;
        final int ops = 1500;

        // Warmup
        for (int i = 0; i < warmup; i++) {
            List<ClientboundLevelChunkPacketData.BlockEntityInfo> a = new ArrayList<>(count);
            List<ClientboundLevelChunkPacketData.BlockEntityInfo> b = new ArrayList<>(count);
            for (RichBlockEntity be : entities) {
                a.add(ClientboundLevelChunkPacketData.BlockEntityInfo.create(be, false));
                b.add(ClientboundLevelChunkPacketData.BlockEntityInfo.create(be, true));
            }
            blackhole = a.size() ^ b.size();
        }

        long aAlloc0 = THREAD_MX.getThreadAllocatedBytes(tid);
        long tA0 = System.nanoTime();
        List<ClientboundLevelChunkPacketData.BlockEntityInfo> lastList = null;
        for (int i = 0; i < ops; i++) {
            List<ClientboundLevelChunkPacketData.BlockEntityInfo> list = new ArrayList<>(count);
            for (RichBlockEntity be : entities) {
                list.add(ClientboundLevelChunkPacketData.BlockEntityInfo.create(be, false));
            }
            lastList = list;
        }
        long eagerNs = System.nanoTime() - tA0;
        long eagerAlloc = THREAD_MX.getThreadAllocatedBytes(tid) - aAlloc0;

        long bAlloc0 = THREAD_MX.getThreadAllocatedBytes(tid);
        long tB0 = System.nanoTime();
        for (int i = 0; i < ops; i++) {
            List<ClientboundLevelChunkPacketData.BlockEntityInfo> list = new ArrayList<>(count);
            for (RichBlockEntity be : entities) {
                list.add(ClientboundLevelChunkPacketData.BlockEntityInfo.create(be, true));
            }
            lastList = list;
        }
        long copyNs = System.nanoTime() - tB0;
        long copyAlloc = THREAD_MX.getThreadAllocatedBytes(tid) - bAlloc0;

        ByteBuf raw = Unpooled.buffer(65536);
        RegistryFriendlyByteBuf regBuf = new RegistryFriendlyByteBuf(raw, registries);
        int wireBytes;
        long encodeNs;
        try {
            for (int i = 0; i < 400; i++) {
                regBuf.clear();
                ClientboundLevelChunkPacketData.BlockEntityInfo.LIST_STREAM_CODEC.encode(regBuf, lastList);
            }
            long e0 = System.nanoTime();
            int sz = 0;
            for (int i = 0; i < ops; i++) {
                regBuf.clear();
                ClientboundLevelChunkPacketData.BlockEntityInfo.LIST_STREAM_CODEC.encode(regBuf, lastList);
                sz = regBuf.readableBytes();
            }
            encodeNs = System.nanoTime() - e0;
            wireBytes = sz;
        } finally {
            raw.release();
        }

        JsonObject o = new JsonObject();
        o.addProperty("block_entity_count", count);
        o.addProperty("wire_bytes", wireBytes);
        o.addProperty("eager_no_copy_ns", round2(eagerNs / (double) ops));
        o.addProperty("eager_no_copy_alloc_bytes", round2(eagerAlloc / (double) ops));
        o.addProperty("deferred_tag_copy_ns", round2(copyNs / (double) ops));
        o.addProperty("deferred_tag_copy_alloc_bytes", round2(copyAlloc / (double) ops));
        o.addProperty("encode_nbt_ns", round2(encodeNs / (double) ops));
        return o;
    }

    private static JsonArray runMultiViewerFanoutAbba(
        SyntheticChunk ow,
        RegistryAccess registries,
        ExecutorService encoderPool,
        long tickTid,
        long encoderTid
    ) throws Exception {
        JsonArray arr = new JsonArray();
        for (int viewers : new int[]{1, 4, 10}) {
            final int chunksPerLeg = Math.max(40, 240 / viewers);
            executeChunkLeg(ow, registries, encoderPool, tickTid, encoderTid, chunksPerLeg * viewers, false);
            executeChunkLeg(ow, registries, encoderPool, tickTid, encoderTid, chunksPerLeg * viewers, true);

            double[] aTickPerChunkEvent = new double[4];
            double[] bTickPerChunkEvent = new double[4];
            double[] aAllocPerChunkEvent = new double[4];
            double[] bAllocPerChunkEvent = new double[4];
            for (int r = 0; r < 2; r++) {
                ChunkLegMetrics a1 = executeChunkLeg(ow, registries, encoderPool, tickTid, encoderTid, chunksPerLeg * viewers, false);
                ChunkLegMetrics b1 = executeChunkLeg(ow, registries, encoderPool, tickTid, encoderTid, chunksPerLeg * viewers, true);
                ChunkLegMetrics b2 = executeChunkLeg(ow, registries, encoderPool, tickTid, encoderTid, chunksPerLeg * viewers, true);
                ChunkLegMetrics a2 = executeChunkLeg(ow, registries, encoderPool, tickTid, encoderTid, chunksPerLeg * viewers, false);
                aTickPerChunkEvent[r * 2] = a1.tickNsPerChunk() * viewers;
                aTickPerChunkEvent[r * 2 + 1] = a2.tickNsPerChunk() * viewers;
                bTickPerChunkEvent[r * 2] = b1.tickNsPerChunk() * viewers;
                bTickPerChunkEvent[r * 2 + 1] = b2.tickNsPerChunk() * viewers;
                aAllocPerChunkEvent[r * 2] = (a1.tickAllocPerChunk() + a1.encodeAllocPerChunk()) * viewers;
                aAllocPerChunkEvent[r * 2 + 1] = (a2.tickAllocPerChunk() + a2.encodeAllocPerChunk()) * viewers;
                bAllocPerChunkEvent[r * 2] = (b1.tickAllocPerChunk() + b1.encodeAllocPerChunk()) * viewers;
                bAllocPerChunkEvent[r * 2 + 1] = (b2.tickAllocPerChunk() + b2.encodeAllocPerChunk()) * viewers;
            }
            JsonObject o = new JsonObject();
            o.addProperty("viewers_same_chunk", viewers);
            o.addProperty("A_eager_tick_ns_for_all_viewers", round2(mean(aTickPerChunkEvent)));
            o.addProperty("B_deferred_tick_ns_for_all_viewers", round2(mean(bTickPerChunkEvent)));
            o.addProperty("A_eager_total_alloc_bytes_all_viewers", round2(mean(aAllocPerChunkEvent)));
            o.addProperty("B_deferred_total_alloc_bytes_all_viewers", round2(mean(bAllocPerChunkEvent)));
            arr.add(o);
        }
        return arr;
    }

    // =========================================================================
    // SUITE 2: DISPOSABLE LIVE SERVER ABBA IN /tmp (8 REAL TCP BOTS + ANTI-XRAY)
    // =========================================================================

    private static JsonObject runLiveDisposableServerSuite(Path repoRoot, RegistryAccess.Frozen registries) throws Exception {
        String version = Files.readString(repoRoot.resolve("VERSION"), StandardCharsets.UTF_8).trim();
        String mc = System.getProperty("ulyx.mcVersion", "1.21.11");
        Path serverJar = repoRoot.resolve("UlyxSpigot-" + mc + "-" + version + ".jar");
        if (!Files.isRegularFile(serverJar)) {
            serverJar = repoRoot.resolve("UlyxSpigot-" + version + ".jar");
        }
        if (!Files.isRegularFile(serverJar)) {
            throw new IllegalStateException("Built server JAR not found: " + serverJar);
        }

        // Discover Play packet IDs dynamically from 1.21.11 protocol codecs (zero magic numbers!)
        ProtocolInfo<ClientGamePacketListener> playClientbound = GameProtocols.CLIENTBOUND_TEMPLATE.bind(
            RegistryFriendlyByteBuf.decorator(registries)
        );
        ProtocolInfo<ServerGamePacketListener> playServerbound = GameProtocols.SERVERBOUND_TEMPLATE.bind(
            RegistryFriendlyByteBuf.decorator(registries), () -> false
        );
        BiomePaletteFixture biomes = new BiomePaletteFixture();
        LevelChunkSection[] dummySecs = new LevelChunkSection[OVERWORLD_SECTIONS];
        for (int i = 0; i < OVERWORLD_SECTIONS; i++) {
            dummySecs[i] = buildEmptySection(biomes);
        }
        SyntheticChunk dummyChunk = new SyntheticChunk(
            registries, new ChunkPos(0, 0), dummySecs, List.of(), createLightPattern(false, false, 0, 0)
        );
        int idKeepAliveCb = discoverPlayClientboundId(playClientbound, registries, new ClientboundKeepAlivePacket(0L));
        int idPlayerPosCb = discoverPlayClientboundId(playClientbound, registries,
            new ClientboundPlayerPositionPacket(1, new PositionMoveRotation(Vec3.ZERO, Vec3.ZERO, 0.0F, 0.0F), Set.of()));
        int idChunkWithLightCb = discoverPlayClientboundId(playClientbound, registries,
            new ClientboundLevelChunkWithLightPacket(dummyChunk.chunk, dummyChunk.lighting, null, null, false));
        int idForgetChunkCb = discoverPlayClientboundId(playClientbound, registries,
            new ClientboundForgetLevelChunkPacket(new ChunkPos(0, 0)));

        int port = findFreeLocalPort();
        Path liveDir = Files.createTempDirectory("ulyx-chunk-live-");
        Process serverProc = null;
        ExecutorService botPool = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "chunk-bench-tcp-bot");
            t.setDaemon(true);
            return t;
        });
        AtomicBoolean stopBots = new AtomicBoolean(false);
        List<TcpBotClient> bots = new ArrayList<>();

        try {
            // 1. Populate disposable /tmp server directory (eula=true confined strictly to /tmp)
            Files.writeString(liveDir.resolve("eula.txt"), "eula=true\n", StandardCharsets.UTF_8);
            Files.copy(serverJar, liveDir.resolve("server.jar"));
            copyDirectory(repoRoot.resolve("smoke/1.21.11/cache"), liveDir.resolve("cache"));

            String serverProps = String.join("\n",
                "server-ip=127.0.0.1",
                "server-port=" + port,
                "level-name=benchworld",
                "level-seed=" + FIXED_SEED,
                "level-type=minecraft\\:normal",
                "view-distance=5",
                "simulation-distance=4",
                "network-compression-threshold=256",
                "online-mode=false",
                "enforce-secure-profile=false",
                "pause-when-empty-seconds=-1",
                "spawn-protection=0",
                "max-players=32",
                "generate-structures=false",
                ""
            );
            Files.writeString(liveDir.resolve("server.properties"), serverProps, StandardCharsets.UTF_8);
            Files.writeString(liveDir.resolve("bukkit.yml"), "settings:\n  connection-throttle: -1\n", StandardCharsets.UTF_8);

            Path ulyxDir = Files.createDirectories(liveDir.resolve("ulyxspigot"));
            String shippedUlyx = Files.readString(
                repoRoot.resolve("1.21.11/src/main/resources/configurations/ulyxspigot.yml"),
                StandardCharsets.UTF_8
            );
            Files.writeString(ulyxDir.resolve("ulyxspigot.yml"), shippedUlyx, StandardCharsets.UTF_8);

            Path pluginsDir = Files.createDirectories(liveDir.resolve("plugins"));
            compileProbePlugin(repoRoot, liveDir, pluginsDir.resolve("chunk-bench-probe.jar"));

            // 2. Launch headless disposable server with fixed RAM & G1GC
            final int botCount = 8;
            List<String> cmd = List.of(
                ProcessHandle.current().info().command().orElse("java"),
                "-Xms1024m",
                "-Xmx1024m",
                "-XX:+UseG1GC",
                "-Dulyxspigot.metrics.test=true",
                "-Dulyx.chunkBenchDir=" + liveDir.toAbsolutePath(),
                "-Dulyx.chunkBenchBots=" + botCount,
                "-jar",
                "server.jar",
                "--nogui"
            );
            ProcessBuilder pb = new ProcessBuilder(cmd)
                .directory(liveDir.toFile())
                .redirectErrorStream(true);
            serverProc = pb.start();

            List<String> serverLogTail = new ArrayList<>();
            Process procRef = serverProc;
            Future<?> logReader = botPool.submit(() -> {
                try (var reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(procRef.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        synchronized (serverLogTail) {
                            serverLogTail.add(line);
                            if (serverLogTail.size() > 200) {
                                serverLogTail.removeFirst();
                            }
                        }
                        if (line.contains("[ChunkBenchProbe]") || line.contains("Done (") || line.contains("ERROR") || line.contains("Exception")) {
                            System.out.println("  [Server] " + line);
                        }
                    }
                } catch (IOException ignored) {
                }
            });

            // 3. Wait for pre-generation signal file bench-ready.txt
            Path readyFile = liveDir.resolve("bench-ready.txt");
            long deadline = System.currentTimeMillis() + 180_000L;
            while (!Files.isRegularFile(readyFile)) {
                if (!serverProc.isAlive()) {
                    throw new IllegalStateException("Server exited before bench-ready.txt; tail:\n" + dumpTail(serverLogTail));
                }
                if (System.currentTimeMillis() > deadline) {
                    throw new IllegalStateException("Timed out waiting for bench-ready.txt; tail:\n" + dumpTail(serverLogTail));
                }
                Thread.sleep(200L);
            }

            // 4. Connect 8 real TCP bot clients over 127.0.0.1:<port>
            CountDownLatch playLatch = new CountDownLatch(botCount);
            for (int i = 0; i < botCount; i++) {
                String botName = "BenchBot" + i;
                UUID botUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + botName).getBytes(StandardCharsets.UTF_8));
                TcpBotClient bot = new TcpBotClient(
                    botName, botUuid, port, registries, playServerbound,
                    idKeepAliveCb, idPlayerPosCb, idChunkWithLightCb, idForgetChunkCb,
                    playLatch, stopBots
                );
                bots.add(bot);
                botPool.submit(bot);
            }
            if (!playLatch.await(45, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Bots failed to enter PLAY state within 45s");
            }
            System.out.println("  [ChunkSnapshotBench] All " + botCount + " TCP bots entered PLAY state on 127.0.0.1:" + port);

            // 5. Wait for ChunkBenchPlugin to finish all ABBA windows + Anti-Xray suite and shut down server
            if (!serverProc.waitFor(360, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Live server benchmark timed out after 360s; tail:\n" + dumpTail(serverLogTail));
            }
            stopBots.set(true);
            for (TcpBotClient b : bots) {
                b.closeQuietly();
            }
            logReader.get(10, TimeUnit.SECONDS);

            int exitCode = serverProc.exitValue();
            Path resultFile = liveDir.resolve("live-server-results.json");
            if (exitCode != 0 || !Files.isRegularFile(resultFile)) {
                throw new IllegalStateException("Live server exited with code " + exitCode + " or missing results; tail:\n" + dumpTail(serverLogTail));
            }

            JsonObject liveJson = GSON.fromJson(Files.readString(resultFile, StandardCharsets.UTF_8), JsonObject.class);

            long totalCompressedBytes = 0;
            long totalUncompressedBytes = 0;
            long totalPlayPackets = 0;
            long totalClientChunks = 0;
            long totalClientForgets = 0;
            for (TcpBotClient b : bots) {
                if (b.failure != null && !stopBots.get()) {
                    throw new IllegalStateException("TCP bot " + b.name + " error: " + b.failure);
                }
                totalCompressedBytes += b.compressedBytes.get();
                totalUncompressedBytes += b.uncompressedBytes.get();
                totalPlayPackets += b.playPackets.get();
                totalClientChunks += b.chunkPackets.get();
                totalClientForgets += b.forgetPackets.get();
            }

            JsonObject clientStats = new JsonObject();
            clientStats.addProperty("connected_tcp_bots", botCount);
            clientStats.addProperty("play_packets_received", totalPlayPackets);
            clientStats.addProperty("chunk_with_light_packets_received", totalClientChunks);
            clientStats.addProperty("forget_chunk_packets_received", totalClientForgets);
            clientStats.addProperty("tcp_compressed_bytes_received", totalCompressedBytes);
            clientStats.addProperty("tcp_uncompressed_bytes_received", totalUncompressedBytes);
            clientStats.addProperty("network_compression_ratio",
                totalUncompressedBytes > 0 ? round2(totalCompressedBytes / (double) totalUncompressedBytes) : 1.0);
            liveJson.add("tcp_client_totals", clientStats);

            int violations = liveJson.get("total_packet_order_violations").getAsInt();
            check(violations == 0, "Detected " + violations + " chunk load/delta/unload ordering violations!");
            return liveJson;
        } finally {
            stopBots.set(true);
            for (TcpBotClient b : bots) {
                b.closeQuietly();
            }
            botPool.shutdownNow();
            if (serverProc != null && serverProc.isAlive()) {
                serverProc.destroyForcibly();
                serverProc.waitFor(15, TimeUnit.SECONDS);
            }
            deleteDirectoryRecursive(liveDir);
        }
    }

    private static int discoverPlayClientboundId(
        ProtocolInfo<ClientGamePacketListener> protocol,
        RegistryAccess registries,
        Packet<? super ClientGamePacketListener> sample
    ) {
        ByteBuf raw = Unpooled.buffer(256);
        try {
            protocol.codec().encode(raw, sample);
            return VarInt.read(raw);
        } finally {
            raw.release();
        }
    }

    private static int findFreeLocalPort() throws IOException {
        try (ServerSocket ss = new ServerSocket()) {
            ss.setReuseAddress(true);
            ss.bind(new InetSocketAddress("127.0.0.1", 0));
            return ss.getLocalPort();
        }
    }

    private static String dumpTail(List<String> lines) {
        synchronized (lines) {
            return String.join("\n", lines);
        }
    }

    /**
     * Lightweight real TCP bot speaking Minecraft 1.21.11 Handshake -> Login -> Compression -> Configuration -> Play.
     */
    private static final class TcpBotClient implements Runnable {
        private enum Phase { LOGIN, CONFIG, PLAY }

        final String name;
        final UUID uuid;
        final int port;
        final RegistryAccess registries;
        final ProtocolInfo<ServerGamePacketListener> playServerbound;
        final int idKeepAliveCb;
        final int idPlayerPosCb;
        final int idChunkWithLightCb;
        final int idForgetChunkCb;
        final CountDownLatch playLatch;
        final AtomicBoolean stopSignal;

        final AtomicLong compressedBytes = new AtomicLong();
        final AtomicLong uncompressedBytes = new AtomicLong();
        final AtomicLong playPackets = new AtomicLong();
        final AtomicLong chunkPackets = new AtomicLong();
        final AtomicLong forgetPackets = new AtomicLong();

        volatile Socket socket;
        volatile Throwable failure;
        private int compressionThreshold = -1;
        private final Inflater inflater = new Inflater();
        private final Deflater deflater = new Deflater();
        private byte[] inflateBuf = new byte[262_144];

        TcpBotClient(
            String name,
            UUID uuid,
            int port,
            RegistryAccess registries,
            ProtocolInfo<ServerGamePacketListener> playServerbound,
            int idKeepAliveCb,
            int idPlayerPosCb,
            int idChunkWithLightCb,
            int idForgetChunkCb,
            CountDownLatch playLatch,
            AtomicBoolean stopSignal
        ) {
            this.name = name;
            this.uuid = uuid;
            this.port = port;
            this.registries = registries;
            this.playServerbound = playServerbound;
            this.idKeepAliveCb = idKeepAliveCb;
            this.idPlayerPosCb = idPlayerPosCb;
            this.idChunkWithLightCb = idChunkWithLightCb;
            this.idForgetChunkCb = idForgetChunkCb;
            this.playLatch = playLatch;
            this.stopSignal = stopSignal;
        }

        @Override
        public void run() {
            try (Socket sock = new Socket()) {
                this.socket = sock;
                sock.setTcpNoDelay(true);
                sock.setReceiveBufferSize(1 << 20);
                sock.connect(new InetSocketAddress("127.0.0.1", this.port), 15_000);

                InputStream in = new BufferedInputStream(sock.getInputStream(), 131_072);
                OutputStream out = new BufferedOutputStream(sock.getOutputStream(), 16_384);

                // 1. Handshake -> LOGIN
                sendEncoded(out, HandshakeProtocols.SERVERBOUND,
                    new ClientIntentionPacket(SharedConstants.getProtocolVersion(), "127.0.0.1", this.port, ClientIntent.LOGIN));
                // 2. Login Hello
                sendEncoded(out, LoginProtocols.SERVERBOUND, new ServerboundHelloPacket(this.name, this.uuid));

                Phase phase = Phase.LOGIN;
                while (!this.stopSignal.get()) {
                    int frameLen = readStreamVarInt(in);
                    if (frameLen < 0) {
                        break; // clean EOF on server shutdown
                    }
                    byte[] frame = in.readNBytes(frameLen);
                    if (frame.length < frameLen) {
                        break;
                    }

                    byte[] payload;
                    int payloadOffset;
                    int payloadLen;

                    if (this.compressionThreshold < 0) {
                        payload = frame;
                        payloadOffset = 0;
                        payloadLen = frameLen;
                    } else {
                        int[] cursor = new int[]{0};
                        int uncompressedLen = readArrayVarInt(frame, cursor);
                        int remOffset = cursor[0];
                        int remLen = frameLen - remOffset;
                        if (uncompressedLen == 0) {
                            payload = frame;
                            payloadOffset = remOffset;
                            payloadLen = remLen;
                        } else {
                            if (this.inflateBuf.length < uncompressedLen) {
                                this.inflateBuf = new byte[Math.max(uncompressedLen, this.inflateBuf.length * 2)];
                            }
                            this.inflater.reset();
                            this.inflater.setInput(frame, remOffset, remLen);
                            int done = 0;
                            while (done < uncompressedLen) {
                                int n = this.inflater.inflate(this.inflateBuf, done, uncompressedLen - done);
                                if (n == 0 && this.inflater.finished()) {
                                    break;
                                }
                                done += n;
                            }
                            if (done != uncompressedLen) {
                                throw new IOException("Inflate length mismatch: " + done + " != " + uncompressedLen);
                            }
                            payload = this.inflateBuf;
                            payloadOffset = 0;
                            payloadLen = uncompressedLen;
                        }
                    }

                    if (phase == Phase.LOGIN) {
                        ByteBuf wrapped = Unpooled.wrappedBuffer(payload, payloadOffset, payloadLen);
                        try {
                            Packet<?> pkt = LoginProtocols.CLIENTBOUND.codec().decode(wrapped);
                            if (pkt instanceof ClientboundLoginCompressionPacket comp) {
                                this.compressionThreshold = comp.getCompressionThreshold();
                            } else if (pkt instanceof ClientboundLoginFinishedPacket) {
                                sendEncoded(out, LoginProtocols.SERVERBOUND, ServerboundLoginAcknowledgedPacket.INSTANCE);
                                phase = Phase.CONFIG;
                            }
                        } finally {
                            wrapped.release();
                        }
                    } else if (phase == Phase.CONFIG) {
                        ByteBuf wrapped = Unpooled.wrappedBuffer(payload, payloadOffset, payloadLen);
                        try {
                            Packet<?> pkt = ConfigurationProtocols.CLIENTBOUND.codec().decode(wrapped);
                            if (pkt instanceof ClientboundKeepAlivePacket ka) {
                                sendEncoded(out, ConfigurationProtocols.SERVERBOUND, new ServerboundKeepAlivePacket(ka.getId()));
                            } else if (pkt instanceof ClientboundSelectKnownPacks kp) {
                                sendEncoded(out, ConfigurationProtocols.SERVERBOUND, new ServerboundSelectKnownPacks(kp.knownPacks()));
                            } else if (pkt instanceof ClientboundFinishConfigurationPacket) {
                                sendEncoded(out, ConfigurationProtocols.SERVERBOUND, ServerboundFinishConfigurationPacket.INSTANCE);
                                phase = Phase.PLAY;
                                this.playLatch.countDown();
                            }
                        } finally {
                            wrapped.release();
                        }
                    } else {
                        this.playPackets.incrementAndGet();
                        this.compressedBytes.addAndGet(frameLen);
                        this.uncompressedBytes.addAndGet(payloadLen);

                        int[] cursor = new int[]{payloadOffset};
                        int packetId = readArrayVarInt(payload, cursor);
                        if (packetId == this.idChunkWithLightCb) {
                            this.chunkPackets.incrementAndGet();
                        } else if (packetId == this.idForgetChunkCb) {
                            this.forgetPackets.incrementAndGet();
                        } else if (packetId == this.idKeepAliveCb) {
                            ByteBuf wrapped = Unpooled.wrappedBuffer(payload, cursor[0], payloadLen - (cursor[0] - payloadOffset));
                            try {
                                ClientboundKeepAlivePacket ka = ClientboundKeepAlivePacket.STREAM_CODEC.decode(new FriendlyByteBuf(wrapped));
                                sendEncoded(out, this.playServerbound, new ServerboundKeepAlivePacket(ka.getId()));
                            } finally {
                                wrapped.release();
                            }
                        } else if (packetId == this.idPlayerPosCb) {
                            ByteBuf wrapped = Unpooled.wrappedBuffer(payload, cursor[0], payloadLen - (cursor[0] - payloadOffset));
                            try {
                                ClientboundPlayerPositionPacket pos = ClientboundPlayerPositionPacket.STREAM_CODEC.decode(new FriendlyByteBuf(wrapped));
                                sendEncoded(out, this.playServerbound, new ServerboundAcceptTeleportationPacket(pos.id()));
                            } finally {
                                wrapped.release();
                            }
                        }
                    }
                }
            } catch (Throwable t) {
                if (!this.stopSignal.get()) {
                    this.failure = t;
                }
            } finally {
                this.inflater.end();
                this.deflater.end();
            }
        }

        private <L extends net.minecraft.network.PacketListener> void sendEncoded(
            OutputStream out,
            ProtocolInfo<L> protocol,
            Packet<? super L> packet
        ) throws IOException {
            ByteBuf raw = Unpooled.buffer(128);
            byte[] plain;
            try {
                protocol.codec().encode(raw, packet);
                plain = new byte[raw.readableBytes()];
                raw.readBytes(plain);
            } finally {
                raw.release();
            }
            synchronized (out) {
                if (this.compressionThreshold < 0) {
                    writeStreamVarInt(out, plain.length);
                    out.write(plain);
                } else if (plain.length < this.compressionThreshold) {
                    int frameLen = VarInt.getByteSize(0) + plain.length;
                    writeStreamVarInt(out, frameLen);
                    writeStreamVarInt(out, 0);
                    out.write(plain);
                } else {
                    this.deflater.reset();
                    this.deflater.setInput(plain);
                    this.deflater.finish();
                    ByteArrayOutputStream compressed = new ByteArrayOutputStream(plain.length);
                    byte[] tmp = new byte[1024];
                    while (!this.deflater.finished()) {
                        int n = this.deflater.deflate(tmp);
                        if (n > 0) {
                            compressed.write(tmp, 0, n);
                        }
                    }
                    byte[] compBytes = compressed.toByteArray();
                    int frameLen = VarInt.getByteSize(plain.length) + compBytes.length;
                    writeStreamVarInt(out, frameLen);
                    writeStreamVarInt(out, plain.length);
                    out.write(compBytes);
                }
                out.flush();
            }
        }

        void closeQuietly() {
            Socket s = this.socket;
            if (s != null) {
                try {
                    s.close();
                } catch (IOException ignored) {
                }
            }
        }

        private static int readStreamVarInt(InputStream in) throws IOException {
            int value = 0;
            int position = 0;
            while (true) {
                int b = in.read();
                if (b == -1) {
                    if (position == 0) {
                        return -1;
                    }
                    throw new EOFException("Unexpected EOF inside VarInt");
                }
                value |= (b & 0x7F) << position;
                if ((b & 0x80) == 0) {
                    return value;
                }
                position += 7;
                if (position >= 32) {
                    throw new IOException("VarInt too big");
                }
            }
        }

        private static int readArrayVarInt(byte[] buf, int[] cursor) throws IOException {
            int value = 0;
            int position = 0;
            int idx = cursor[0];
            while (true) {
                if (idx >= buf.length) {
                    throw new EOFException("Array VarInt truncated");
                }
                byte b = buf[idx++];
                value |= (b & 0x7F) << position;
                if ((b & 0x80) == 0) {
                    cursor[0] = idx;
                    return value;
                }
                position += 7;
                if (position >= 32) {
                    throw new IOException("VarInt too big");
                }
            }
        }

        private static void writeStreamVarInt(OutputStream out, int value) throws IOException {
            while ((value & ~0x7F) != 0) {
                out.write((value & 0x7F) | 0x80);
                value >>>= 7;
            }
            out.write(value);
        }
    }

    // =========================================================================
    // EMBEDDED PROBE PLUGIN COMPILER FOR SUITE 2
    // =========================================================================

    private static void compileProbePlugin(Path repoRoot, Path liveDir, Path targetJar) throws IOException {
        Path srcDir = Files.createDirectories(liveDir.resolve("probe-src"));
        Path classesDir = Files.createDirectories(liveDir.resolve("probe-classes"));
        Path javaFile = srcDir.resolve("ChunkBenchPlugin.java");
        Files.writeString(javaFile, PROBE_PLUGIN_SOURCE, StandardCharsets.UTF_8);

        List<String> cpEntries = new ArrayList<>();
        cpEntries.add(repoRoot.resolve("work/1.21.11/source.jar").toString());
        cpEntries.add(repoRoot.resolve("work/1.21.11/new-api.jar").toString());
        try (Stream<Path> walk = Files.walk(repoRoot.resolve("smoke/1.21.11/libraries"))) {
            walk.filter(p -> p.toString().endsWith(".jar"))
                .sorted()
                .forEach(p -> cpEntries.add(p.toString()));
        }
        String cp = String.join(System.getProperty("path.separator"), cpEntries);

        JavaCompiler compiler = Objects.requireNonNull(ToolProvider.getSystemJavaCompiler(), "JDK JavaCompiler required");
        int rc = compiler.run(null, null, null,
            "-proc:none", "-nowarn", "-cp", cp, "-d", classesDir.toString(), javaFile.toString());
        if (rc != 0) {
            throw new IllegalStateException("Failed to compile ChunkBenchPlugin.java (rc=" + rc + ")");
        }

        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(targetJar))) {
            try (Stream<Path> walk = Files.walk(classesDir)) {
                List<Path> classFiles = walk.filter(Files::isRegularFile).sorted().toList();
                for (Path cf : classFiles) {
                    String entryName = classesDir.relativize(cf).toString().replace('\\', '/');
                    zos.putNextEntry(new ZipEntry(entryName));
                    zos.write(Files.readAllBytes(cf));
                    zos.closeEntry();
                }
            }
            zos.putNextEntry(new ZipEntry("plugin.yml"));
            zos.write(("name: ChunkBenchProbe\nmain: ChunkBenchPlugin\nversion: 1.0.0\napi-version: '1.21'\n")
                .getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("META-INF/MANIFEST.MF"));
            zos.write(("Manifest-Version: 1.0\npaperweight-mappings-namespace: mojang\n\n")
                .getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
    }

    private static final String PROBE_PLUGIN_SOURCE = """
        import ca.spottedleaf.moonrise.common.util.TickThread;
        import com.destroystokyo.paper.event.server.ServerTickEndEvent;
        import com.destroystokyo.paper.event.server.ServerTickStartEvent;
        import com.google.common.util.concurrent.MoreExecutors;
        import com.google.gson.Gson;
        import com.google.gson.GsonBuilder;
        import com.google.gson.JsonArray;
        import com.google.gson.JsonObject;
        import com.sun.management.ThreadMXBean;
        import io.netty.buffer.ByteBuf;
        import io.netty.buffer.Unpooled;
        import io.netty.channel.ChannelHandlerContext;
        import io.netty.channel.ChannelOutboundHandlerAdapter;
        import io.netty.channel.ChannelPromise;
        import io.papermc.paper.antixray.ChunkPacketBlockController;
        import io.papermc.paper.antixray.ChunkPacketBlockControllerAntiXray;
        import io.papermc.paper.configuration.WorldConfiguration;
        import io.papermc.paper.configuration.type.EngineMode;
        import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
        import java.io.File;
        import java.lang.management.GarbageCollectorMXBean;
        import java.lang.management.ManagementFactory;
        import java.lang.reflect.Field;
        import java.nio.charset.StandardCharsets;
        import java.nio.file.Files;
        import java.nio.file.Path;
        import java.util.ArrayList;
        import java.util.Arrays;
        import java.util.Comparator;
        import java.util.List;
        import java.util.Random;
        import java.util.concurrent.CompletableFuture;
        import java.util.concurrent.atomic.AtomicInteger;
        import java.util.concurrent.atomic.AtomicLong;
        import net.kyori.adventure.text.Component;
        import net.minecraft.core.BlockPos;
        import net.minecraft.core.Holder;
        import net.minecraft.core.SectionPos;
        import net.minecraft.core.registries.Registries;
        import net.minecraft.network.RegistryFriendlyByteBuf;
        import net.minecraft.network.protocol.BundlePacket;
        import net.minecraft.network.protocol.Packet;
        import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
        import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
        import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
        import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
        import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
        import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
        import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
        import net.minecraft.server.level.ServerLevel;
        import net.minecraft.server.level.ServerPlayer;
        import net.minecraft.world.level.ChunkPos;
        import net.minecraft.world.level.Level;
        import net.minecraft.world.level.biome.Biome;
        import net.minecraft.world.level.biome.Biomes;
        import net.minecraft.world.level.block.Block;
        import net.minecraft.world.level.block.Blocks;
        import net.minecraft.world.level.block.state.BlockState;
        import net.minecraft.world.level.chunk.ChunkAccess;
        import net.minecraft.world.level.chunk.LevelChunk;
        import net.minecraft.world.level.chunk.LevelChunkSection;
        import net.minecraft.world.level.chunk.PalettedContainer;
        import net.minecraft.world.level.chunk.Strategy;
        import org.bukkit.Bukkit;
        import org.bukkit.Chunk;
        import org.bukkit.GameMode;
        import org.bukkit.GameRules;
        import org.bukkit.Location;
        import org.bukkit.Material;
        import org.bukkit.World;
        import org.bukkit.block.Container;
        import org.bukkit.block.Sign;
        import org.bukkit.block.sign.Side;
        import org.bukkit.configuration.file.YamlConfiguration;
        import org.bukkit.craftbukkit.CraftWorld;
        import org.bukkit.craftbukkit.entity.CraftPlayer;
        import org.bukkit.entity.Player;
        import org.bukkit.event.EventHandler;
        import org.bukkit.event.Listener;
        import org.bukkit.event.player.PlayerJoinEvent;
        import org.bukkit.event.server.ServerLoadEvent;
        import org.bukkit.inventory.ItemStack;
        import org.bukkit.plugin.java.JavaPlugin;
        import org.ulyxspigot.ulyxspigot.UlyxConfig;

        public final class ChunkBenchPlugin extends JavaPlugin implements Listener {
            private static final double BENCH_Y = 160.0;
            private static final int SETTLE_TICKS = 45;
            private static final int WINDOW_TICKS = 120;
            private static final int WALK_SEGMENT_TICKS = 50;

            private final ThreadMXBean threadMx = (ThreadMXBean) ManagementFactory.getThreadMXBean();
            private final List<GarbageCollectorMXBean> gcBeans = ManagementFactory.getGarbageCollectorMXBeans();
            private final Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

            private Path benchDir;
            private int targetBots;
            private World world;
            private Field bufferField;
            private Field sectionPosField;

            private final AtomicLong chunksSentCounter = new AtomicLong();
            private final AtomicLong chunksUnloadedCounter = new AtomicLong();
            private final AtomicLong deferredPacketsCounter = new AtomicLong();
            private final AtomicLong eagerPacketsCounter = new AtomicLong();
            private final AtomicLong deltaPacketsCounter = new AtomicLong();
            private final AtomicInteger orderViolationsCounter = new AtomicInteger();

            private record WindowPlan(String id, String group, boolean asyncChunkSend, boolean sendBudget, int budgetMicros, boolean warmup) {}

            private final List<WindowPlan> schedule = List.of(
                new WindowPlan("WARMUP_A", "warmup", false, false, 1000, true),
                new WindowPlan("WARMUP_B", "warmup", true, false, 1000, true),
                // Primary 8-window ABBA: A = chunks-sending:false vs B = chunks-sending:true
                new WindowPlan("A1", "chunks_sending_abba", false, false, 1000, false),
                new WindowPlan("B1", "chunks_sending_abba", true, false, 1000, false),
                new WindowPlan("B2", "chunks_sending_abba", true, false, 1000, false),
                new WindowPlan("A2", "chunks_sending_abba", false, false, 1000, false),
                new WindowPlan("A3", "chunks_sending_abba", false, false, 1000, false),
                new WindowPlan("B3", "chunks_sending_abba", true, false, 1000, false),
                new WindowPlan("B4", "chunks_sending_abba", true, false, 1000, false),
                new WindowPlan("A4", "chunks_sending_abba", false, false, 1000, false),
                // Secondary 4-window ABBA: chunk-send-budget off vs on (500 us)
                new WindowPlan("NB1", "chunk_send_budget_abba", false, false, 500, false),
                new WindowPlan("BG1", "chunk_send_budget_abba", false, true, 500, false),
                new WindowPlan("BG2", "chunk_send_budget_abba", false, true, 500, false),
                new WindowPlan("NB2", "chunk_send_budget_abba", false, false, 500, false)
            );

            private enum State { PREGEN, WAITING_FOR_BOTS, SETTLING, RUNNING_WINDOW, FINISHING, DONE }
            private State state = State.PREGEN;
            private int planIndex = 0;
            private int phaseTick = 0;
            private long tickThreadId = -1L;

            // Per-window accumulators
            private final double[] windowTickMs = new double[WINDOW_TICKS];
            private long winAllocStart;
            private long winGcCountStart;
            private long winGcMsStart;
            private long winSentStart;
            private long winUnloadStart;
            private long winDeferredStart;
            private long winEagerStart;
            private int winViolationsStart;

            // Walk segment boundary snapshot at tick 50
            private long segAllocMid;
            private long segGcCountMid;
            private long segGcMsMid;
            private long segSentMid;
            private long segUnloadMid;

            private final JsonArray windowReports = new JsonArray();
            private int pregenTotalChunks = 0;
            private static volatile Object antiXrayBlackhole;

            @Override
            public void onEnable() {
                String dirProp = System.getProperty("ulyx.chunkBenchDir");
                if (dirProp == null || dirProp.isBlank()) {
                    throw new IllegalStateException("Missing -Dulyx.chunkBenchDir");
                }
                this.benchDir = Path.of(dirProp);
                this.targetBots = Integer.getInteger("ulyx.chunkBenchBots", 8);
                if (this.threadMx.isThreadAllocatedMemorySupported() && !this.threadMx.isThreadAllocatedMemoryEnabled()) {
                    this.threadMx.setThreadAllocatedMemoryEnabled(true);
                }
                try {
                    this.bufferField = ClientboundLevelChunkPacketData.class.getDeclaredField("buffer");
                    this.bufferField.setAccessible(true);
                    this.sectionPosField = ClientboundSectionBlocksUpdatePacket.class.getDeclaredField("sectionPos");
                    this.sectionPosField.setAccessible(true);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
                Bukkit.getPluginManager().registerEvents(this, this);
            }

            @EventHandler
            public void onServerLoad(ServerLoadEvent event) {
                if (event.getType() != ServerLoadEvent.LoadType.STARTUP) {
                    return;
                }
                this.world = Bukkit.getWorlds().getFirst();
                this.world.setGameRule(GameRules.SPAWN_MOBS, false);
                this.world.setGameRule(GameRules.ADVANCE_WEATHER, false);
                this.world.setGameRule(GameRules.ADVANCE_TIME, false);
                this.world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
                startArenaPregeneration();
            }

            private void startArenaPregeneration() {
                List<int[]> coords = new ArrayList<>();
                // Disjoint Arena West: cx in [-8..8], cz in [-6..6] (221 chunks)
                for (int cx = -8; cx <= 8; cx++) {
                    for (int cz = -6; cz <= 6; cz++) {
                        coords.add(new int[]{cx, cz});
                    }
                }
                // Disjoint Arena East: cx in [24..37], cz in [-6..7] (196 chunks)
                for (int cx = 24; cx <= 37; cx++) {
                    for (int cz = -6; cz <= 7; cz++) {
                        coords.add(new int[]{cx, cz});
                    }
                }
                this.pregenTotalChunks = coords.size();
                getLogger().info("[ChunkBenchProbe] Pre-generating " + coords.size() + " Overworld chunks across West & East arenas...");
                loadBatch(coords, 0);
            }

            private void loadBatch(List<int[]> coords, int startIdx) {
                if (startIdx >= coords.size()) {
                    Bukkit.getGlobalRegionScheduler().runDelayed(this, task -> {
                        try {
                            Files.writeString(this.benchDir.resolve("bench-ready.txt"),
                                "READY port=" + Bukkit.getPort() + System.lineSeparator(), StandardCharsets.UTF_8);
                            this.state = State.WAITING_FOR_BOTS;
                            getLogger().info("[ChunkBenchProbe] Arena pre-generation complete; waiting for " + this.targetBots + " TCP bots.");
                        } catch (Exception e) {
                            failAndShutdown("Failed writing bench-ready.txt", e);
                        }
                    }, 20L);
                    return;
                }
                int endIdx = Math.min(coords.size(), startIdx + 32);
                List<CompletableFuture<Chunk>> futures = new ArrayList<>(endIdx - startIdx);
                for (int i = startIdx; i < endIdx; i++) {
                    int cx = coords.get(i)[0];
                    int cz = coords.get(i)[1];
                    futures.add(this.world.getChunkAtAsync(cx, cz, true));
                }
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).whenComplete((unused, err) -> {
                    if (err != null) {
                        failAndShutdown("Chunk pre-generation failed", err);
                        return;
                    }
                    Bukkit.getGlobalRegionScheduler().execute(this, () -> {
                        for (int i = startIdx; i < endIdx; i++) {
                            int cx = coords.get(i)[0];
                            int cz = coords.get(i)[1];
                            this.world.addPluginChunkTicket(cx, cz, this);
                            if (((cx + cz) & 1) == 0) {
                                enrichChunkFixtures(cx, cz);
                            }
                        }
                        loadBatch(coords, endIdx);
                    });
                });
            }

            private void enrichChunkFixtures(int cx, int cz) {
                int bx = (cx << 4) + 8;
                int bz = (cz << 4) + 8;
                int y = Math.clamp(this.world.getHighestBlockYAt(bx, bz) + 1, -50, 280);

                var signBlock = this.world.getBlockAt(bx, y, bz);
                signBlock.setType(Material.OAK_SIGN, false);
                if (signBlock.getState() instanceof Sign sign) {
                    var front = sign.getSide(Side.FRONT);
                    front.line(0, Component.text("UlyxChunkBench"));
                    front.line(1, Component.text("Chunk " + cx + "," + cz));
                    front.line(2, Component.text("Seed 20261226"));
                    front.line(3, Component.text("NBT Snapshot"));
                    sign.update(true, false);
                }

                var chestBlock = this.world.getBlockAt(bx + 1, y, bz);
                chestBlock.setType(Material.CHEST, false);
                if (chestBlock.getState() instanceof Container container) {
                    container.getInventory().setItem(0, new ItemStack(Material.DIAMOND, 16));
                    container.getInventory().setItem(13, new ItemStack(Material.IRON_INGOT, 32));
                }

                this.world.getBlockAt(bx - 1, y, bz).setType(Material.CAMPFIRE, false);
                this.world.getBlockAt(bx, y + 2, bz).setType(Material.SEA_LANTERN, false);
            }

            @EventHandler
            public void onJoin(PlayerJoinEvent event) {
                Player p = event.getPlayer();
                p.setGameMode(GameMode.CREATIVE);
                p.setAllowFlight(true);
                p.setFlying(true);
                p.setInvulnerable(true);

                ServerPlayer sp = ((CraftPlayer) p).getHandle();
                var pipeline = sp.connection.connection.channel.pipeline();
                if (pipeline.context("packet_handler") != null && pipeline.context("ulyx_chunk_bench_audit") == null) {
                    pipeline.addBefore("packet_handler", "ulyx_chunk_bench_audit", new ChunkOrderAuditor());
                }
            }

            private final class ChunkOrderAuditor extends ChannelOutboundHandlerAdapter {
                private final LongOpenHashSet loaded = new LongOpenHashSet(512);

                @Override
                public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                    inspectPacket(msg);
                    super.write(ctx, msg, promise);
                }

                private void inspectPacket(Object msg) throws ReflectiveOperationException {
                    if (msg instanceof BundlePacket<?> bundle) {
                        for (Packet<?> sub : bundle.subPackets()) {
                            inspectPacket(sub);
                        }
                        return;
                    }
                    if (msg instanceof ClientboundLevelChunkWithLightPacket chunkPkt) {
                        long key = ChunkPos.asLong(chunkPkt.getX(), chunkPkt.getZ());
                        if (!this.loaded.add(key)) {
                            orderViolationsCounter.incrementAndGet();
                        }
                        chunksSentCounter.incrementAndGet();
                        Object buf = bufferField.get(chunkPkt.getChunkData());
                        if (buf == null) {
                            deferredPacketsCounter.incrementAndGet();
                        } else {
                            eagerPacketsCounter.incrementAndGet();
                        }
                    } else if (msg instanceof ClientboundForgetLevelChunkPacket forgetPkt) {
                        long key = forgetPkt.pos().toLong();
                        if (!this.loaded.remove(key)) {
                            orderViolationsCounter.incrementAndGet();
                        }
                        chunksUnloadedCounter.incrementAndGet();
                    } else if (msg instanceof ClientboundBlockUpdatePacket blkPkt) {
                        BlockPos pos = blkPkt.getPos();
                        long key = ChunkPos.asLong(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
                        if (!this.loaded.contains(key)) {
                            orderViolationsCounter.incrementAndGet();
                        }
                        deltaPacketsCounter.incrementAndGet();
                    } else if (msg instanceof ClientboundSectionBlocksUpdatePacket secPkt) {
                        SectionPos sp = (SectionPos) sectionPosField.get(secPkt);
                        long key = ChunkPos.asLong(sp.x(), sp.z());
                        if (!this.loaded.contains(key)) {
                            orderViolationsCounter.incrementAndGet();
                        }
                        deltaPacketsCounter.incrementAndGet();
                    } else if (msg instanceof ClientboundBlockEntityDataPacket bePkt) {
                        BlockPos pos = bePkt.getPos();
                        long key = ChunkPos.asLong(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
                        if (!this.loaded.contains(key)) {
                            orderViolationsCounter.incrementAndGet();
                        }
                        deltaPacketsCounter.incrementAndGet();
                    } else if (msg instanceof ClientboundLightUpdatePacket lightPkt) {
                        if (!hasLoadedOrLightBorder(lightPkt.getX(), lightPkt.getZ())) {
                            orderViolationsCounter.incrementAndGet();
                        }
                        deltaPacketsCounter.incrementAndGet();
                    }
                }

                private boolean hasLoadedOrLightBorder(int cx, int cz) {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (this.loaded.contains(ChunkPos.asLong(cx + dx, cz + dz))) {
                                return true;
                            }
                        }
                    }
                    return false;
                }
            }

            @EventHandler
            public void onTickStart(ServerTickStartEvent event) {
                if (this.tickThreadId < 0L) {
                    this.tickThreadId = Thread.currentThread().threadId();
                }
                try {
                    if (this.state == State.WAITING_FOR_BOTS) {
                        if (Bukkit.getOnlinePlayers().size() >= this.targetBots) {
                            beginPlanSettle(0);
                        }
                    } else if (this.state == State.SETTLING) {
                        this.phaseTick++;
                        if (this.phaseTick >= SETTLE_TICKS) {
                            startWindowMeasurement();
                        }
                    } else if (this.state == State.RUNNING_WINDOW) {
                        driveWindowWorkload(this.phaseTick);
                    }
                } catch (Throwable t) {
                    failAndShutdown("TickStart error", t);
                }
            }

            @EventHandler
            public void onTickEnd(ServerTickEndEvent event) {
                if (this.state != State.RUNNING_WINDOW) {
                    return;
                }
                try {
                    this.windowTickMs[this.phaseTick] = event.getTickDuration();
                    this.phaseTick++;
                    if (this.phaseTick == WALK_SEGMENT_TICKS) {
                        this.segAllocMid = this.threadMx.getThreadAllocatedBytes(this.tickThreadId);
                        this.segGcCountMid = gcCount();
                        this.segGcMsMid = gcMs();
                        this.segSentMid = this.chunksSentCounter.get();
                        this.segUnloadMid = this.chunksUnloadedCounter.get();
                    }
                    if (this.phaseTick >= WINDOW_TICKS) {
                        finishWindowMeasurement();
                        int next = this.planIndex + 1;
                        if (next < this.schedule.size()) {
                            beginPlanSettle(next);
                        } else {
                            this.state = State.FINISHING;
                            completeAndWriteResults();
                        }
                    }
                } catch (Throwable t) {
                    failAndShutdown("TickEnd error", t);
                }
            }

            private void beginPlanSettle(int idx) throws Exception {
                this.planIndex = idx;
                WindowPlan plan = this.schedule.get(idx);
                applyUlyxFlags(plan.asyncChunkSend(), plan.sendBudget(), plan.budgetMicros());
                if (UlyxConfig.isAsyncChunkSendingEnabled() != plan.asyncChunkSend()) {
                    throw new IllegalStateException("UlyxConfig.isAsyncChunkSendingEnabled mismatch after reload");
                }
                long expectedBudget = plan.sendBudget() ? plan.budgetMicros() * 1000L : 0L;
                if (UlyxConfig.chunkSendBudgetNanos != expectedBudget) {
                    throw new IllegalStateException("UlyxConfig.chunkSendBudgetNanos mismatch: " + UlyxConfig.chunkSendBudgetNanos);
                }
                teleportAllPlayers(-24.5, 8.5, false);
                this.phaseTick = 0;
                this.state = State.SETTLING;
            }

            private void startWindowMeasurement() {
                this.phaseTick = 0;
                this.winAllocStart = this.threadMx.getThreadAllocatedBytes(this.tickThreadId);
                this.winGcCountStart = gcCount();
                this.winGcMsStart = gcMs();
                this.winSentStart = this.chunksSentCounter.get();
                this.winUnloadStart = this.chunksUnloadedCounter.get();
                this.winDeferredStart = this.deferredPacketsCounter.get();
                this.winEagerStart = this.eagerPacketsCounter.get();
                this.winViolationsStart = this.orderViolationsCounter.get();
                this.state = State.RUNNING_WINDOW;
            }

            private void driveWindowWorkload(int tick) {
                // Segment 1 (ticks 0..49): cross 5 chunk boundaries in Arena West (-24.5 -> -8.5 -> 7.5 -> 23.5 -> 39.5 -> 55.5)
                if (tick == 8 || tick == 16 || tick == 24 || tick == 32 || tick == 40) {
                    int step = tick / 8;
                    teleportAllPlayers(-24.5 + (step * 16.0), 8.5, false);
                }
                // Segment 2 (ticks 50..119): long-range teleport to disjoint Arena East + diagonal half-roster shift
                if (tick == 50) {
                    teleportAllPlayers(488.5, 8.5, false);
                } else if (tick == 92) {
                    teleportAllPlayers(504.5, 24.5, true);
                }
            }

            private void teleportAllPlayers(double baseX, double baseZ, boolean halfOnly) {
                List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
                players.sort(Comparator.comparing(Player::getName));
                ServerLevel nmsLevel = ((CraftWorld) this.world).getHandle();
                int destCx = ((int) Math.floor(baseX)) >> 4;
                int destCz = ((int) Math.floor(baseZ)) >> 4;
                for (int i = 0; i < players.size(); i++) {
                    if (halfOnly && (i & 1) == 1) {
                        continue;
                    }
                    Player p = players.get(i);
                    Location dest = new Location(this.world, baseX + (i & 3) * 0.5, BENCH_Y, baseZ + (i >> 2) * 0.5);
                    if (TickThread.isTickThreadFor(nmsLevel, destCx, destCz)) {
                        p.teleport(dest);
                    } else {
                        p.teleportAsync(dest);
                    }
                }
            }

            private void finishWindowMeasurement() {
                WindowPlan plan = this.schedule.get(this.planIndex);
                long endAlloc = this.threadMx.getThreadAllocatedBytes(this.tickThreadId);
                long endGcCount = gcCount();
                long endGcMs = gcMs();
                long endSent = this.chunksSentCounter.get();
                long endUnload = this.chunksUnloadedCounter.get();
                long endDeferred = this.deferredPacketsCounter.get();
                long endEager = this.eagerPacketsCounter.get();
                int endViolations = this.orderViolationsCounter.get();

                double[] walkSlice = Arrays.copyOfRange(this.windowTickMs, 0, WALK_SEGMENT_TICKS);
                double[] tpSlice = Arrays.copyOfRange(this.windowTickMs, WALK_SEGMENT_TICKS, WINDOW_TICKS);

                JsonObject win = summarizeTicks(this.windowTickMs);
                win.addProperty("id", plan.id());
                win.addProperty("group", plan.group());
                win.addProperty("warmup", plan.warmup());
                win.addProperty("async_chunks_sending", plan.asyncChunkSend());
                win.addProperty("chunk_send_budget_enabled", plan.sendBudget());
                win.addProperty("chunk_send_budget_micros", plan.budgetMicros());
                win.addProperty("tick_thread_alloc_bytes", endAlloc - this.winAllocStart);
                win.addProperty("gc_count", endGcCount - this.winGcCountStart);
                win.addProperty("gc_time_ms", endGcMs - this.winGcMsStart);
                win.addProperty("chunks_sent", endSent - this.winSentStart);
                win.addProperty("chunks_unloaded", endUnload - this.winUnloadStart);
                win.addProperty("deferred_packets", endDeferred - this.winDeferredStart);
                win.addProperty("eager_packets", endEager - this.winEagerStart);
                win.addProperty("order_violations", endViolations - this.winViolationsStart);

                JsonObject walkObj = summarizeTicks(walkSlice);
                walkObj.addProperty("tick_thread_alloc_bytes", this.segAllocMid - this.winAllocStart);
                walkObj.addProperty("gc_count", this.segGcCountMid - this.winGcCountStart);
                walkObj.addProperty("gc_time_ms", this.segGcMsMid - this.winGcMsStart);
                walkObj.addProperty("chunks_sent", this.segSentMid - this.winSentStart);
                walkObj.addProperty("chunks_unloaded", this.segUnloadMid - this.winUnloadStart);
                win.add("segment_boundary_walk", walkObj);

                JsonObject tpObj = summarizeTicks(tpSlice);
                tpObj.addProperty("tick_thread_alloc_bytes", endAlloc - this.segAllocMid);
                tpObj.addProperty("gc_count", endGcCount - this.segGcCountMid);
                tpObj.addProperty("gc_time_ms", endGcMs - this.segGcMsMid);
                tpObj.addProperty("chunks_sent", endSent - this.segSentMid);
                tpObj.addProperty("chunks_unloaded", endUnload - this.segUnloadMid);
                win.add("segment_teleport_burst", tpObj);

                this.windowReports.add(win);
                getLogger().info("[ChunkBenchProbe] Finished window " + plan.id()
                    + " meanMSPT=" + win.get("mean_mspt").getAsDouble()
                    + " p95=" + win.get("p95_mspt").getAsDouble()
                    + " sent=" + win.get("chunks_sent").getAsLong()
                    + " deferred=" + win.get("deferred_packets").getAsLong()
                    + " eager=" + win.get("eager_packets").getAsLong());
            }

            private void completeAndWriteResults() throws Exception {
                // Restore shipped defaults before running in-server Anti-Xray benchmark
                applyUlyxFlags(false, false, 1000);

                getLogger().info("[ChunkBenchProbe] Running in-server Paper Anti-Xray per-player ABBA benchmark...");
                JsonArray antiXrayResults = runInServerAntiXrayAbba();

                JsonObject out = new JsonObject();
                out.addProperty("status", "PASS");
                out.addProperty("seed", this.world.getSeed());
                out.addProperty("pregenerated_chunks", this.pregenTotalChunks);
                out.addProperty("view_distance", this.world.getViewDistance());
                out.addProperty("simulation_distance", this.world.getSimulationDistance());
                out.addProperty("total_chunks_sent", this.chunksSentCounter.get());
                out.addProperty("total_chunks_unloaded", this.chunksUnloadedCounter.get());
                out.addProperty("total_deferred_packets", this.deferredPacketsCounter.get());
                out.addProperty("total_eager_packets", this.eagerPacketsCounter.get());
                out.addProperty("total_delta_packets_checked", this.deltaPacketsCounter.get());
                out.addProperty("total_packet_order_violations", this.orderViolationsCounter.get());
                out.add("windows", this.windowReports);
                out.add("antixray_per_player_abba", antiXrayResults);

                Files.writeString(this.benchDir.resolve("live-server-results.json"),
                    this.gson.toJson(out) + System.lineSeparator(), StandardCharsets.UTF_8);
                this.state = State.DONE;
                getLogger().info("[ChunkBenchProbe] All live server benchmarks PASS. Shutting down disposable server.");
                Bukkit.shutdown();
            }

            private JsonArray runInServerAntiXrayAbba() throws Exception {
                ServerLevel nmsLevel = ((CraftWorld) this.world).getHandle();
                ChunkPacketBlockController origController = nmsLevel.chunkPacketBlockController;
                WorldConfiguration.Anticheat.AntiXray axCfg = nmsLevel.paperConfig().anticheat.antiXray;
                boolean origEnabled = axCfg.enabled;
                EngineMode origMode = axCfg.engineMode;
                int origMaxY = axCfg.maxBlockHeight;
                boolean origUsePerm = axCfg.usePermission;

                Field controllerField = Level.class.getDeclaredField("chunkPacketBlockController");
                controllerField.setAccessible(true);
                Field sectionsField = ChunkAccess.class.getDeclaredField("sections");
                sectionsField.setAccessible(true);

                LevelChunk targetChunk = nmsLevel.getChunk(0, 0);
                LevelChunkSection[] originalSections = targetChunk.getSections().clone();

                try {
                    axCfg.enabled = true;
                    axCfg.maxBlockHeight = 64;
                    axCfg.updateRadius = 2;
                    axCfg.usePermission = true;
                    if (axCfg.hiddenBlocks == null || axCfg.hiddenBlocks.isEmpty()) {
                        axCfg.hiddenBlocks = List.of(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.GOLD_ORE,
                            Blocks.IRON_ORE, Blocks.COAL_ORE, Blocks.REDSTONE_ORE, Blocks.CHEST);
                    }
                    if (axCfg.replacementBlocks == null || axCfg.replacementBlocks.isEmpty()) {
                        axCfg.replacementBlocks = List.of(Blocks.STONE, Blocks.DEEPSLATE);
                    }

                    axCfg.engineMode = EngineMode.HIDE;
                    ChunkPacketBlockControllerAntiXray hideController =
                        new ChunkPacketBlockControllerAntiXray(nmsLevel, MoreExecutors.directExecutor());

                    axCfg.engineMode = EngineMode.OBFUSCATE;
                    ChunkPacketBlockControllerAntiXray obfController =
                        new ChunkPacketBlockControllerAntiXray(nmsLevel, MoreExecutors.directExecutor());

                    LevelChunkSection[] noOpSections = buildAntiXraySections(nmsLevel, targetChunk.getPos(), ChunkPacketBlockController.NO_OPERATION_INSTANCE);
                    LevelChunkSection[] hideSections = buildAntiXraySections(nmsLevel, targetChunk.getPos(), hideController);
                    LevelChunkSection[] obfSections = buildAntiXraySections(nmsLevel, targetChunk.getPos(), obfController);

                    JsonArray arr = new JsonArray();
                    arr.add(benchAntiXrayMode("no_op_eager", nmsLevel, targetChunk, controllerField, sectionsField,
                        ChunkPacketBlockController.NO_OPERATION_INSTANCE, noOpSections, false, false));
                    arr.add(benchAntiXrayMode("no_op_deferred", nmsLevel, targetChunk, controllerField, sectionsField,
                        ChunkPacketBlockController.NO_OPERATION_INSTANCE, noOpSections, true, false));
                    arr.add(benchAntiXrayMode("antixray_hide_mode1_bypass_player", nmsLevel, targetChunk, controllerField, sectionsField,
                        hideController, hideSections, false, false));
                    arr.add(benchAntiXrayMode("antixray_hide_mode1_obfuscated_player", nmsLevel, targetChunk, controllerField, sectionsField,
                        hideController, hideSections, false, true));
                    arr.add(benchAntiXrayMode("antixray_obfuscate_mode2_bypass_player", nmsLevel, targetChunk, controllerField, sectionsField,
                        obfController, obfSections, false, false));
                    arr.add(benchAntiXrayMode("antixray_obfuscate_mode2_obfuscated_player", nmsLevel, targetChunk, controllerField, sectionsField,
                        obfController, obfSections, false, true));
                    return arr;
                } finally {
                    sectionsField.set(targetChunk, originalSections);
                    controllerField.set(nmsLevel, origController);
                    axCfg.enabled = origEnabled;
                    axCfg.engineMode = origMode;
                    axCfg.maxBlockHeight = origMaxY;
                    axCfg.usePermission = origUsePerm;
                }
            }

            private LevelChunkSection[] buildAntiXraySections(
                ServerLevel level,
                ChunkPos pos,
                ChunkPacketBlockController controller
            ) {
                Holder<Biome> plains = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS);
                Strategy<BlockState> blockStrat = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
                Strategy<Holder<Biome>> biomeStrat = Strategy.createForBiomes(level.registryAccess().lookupOrThrow(Registries.BIOME).asHolderIdMap());
                BlockState[] paletteSample = new BlockState[]{
                    Blocks.STONE.defaultBlockState(),
                    Blocks.DEEPSLATE.defaultBlockState(),
                    Blocks.GRANITE.defaultBlockState(),
                    Blocks.COAL_ORE.defaultBlockState(),
                    Blocks.IRON_ORE.defaultBlockState(),
                    Blocks.GOLD_ORE.defaultBlockState(),
                    Blocks.DIAMOND_ORE.defaultBlockState(),
                    Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState()
                };
                Random rng = new Random(20261226L);
                LevelChunkSection[] arr = new LevelChunkSection[level.getSectionsCount()];
                int minSecY = level.getMinSectionY();
                for (int idx = 0; idx < arr.length; idx++) {
                    int secY = minSecY + idx;
                    BlockState[] presets = controller.getPresetBlockStates(level, pos, secY);
                    var states = new PalettedContainer<>(Blocks.AIR.defaultBlockState(), blockStrat, presets);
                    var biomes = new PalettedContainer<>(plains, biomeStrat);
                    LevelChunkSection sec = new LevelChunkSection(states, biomes);
                    if (idx < 2) {
                        BlockState fill = Blocks.DEEPSLATE.defaultBlockState();
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                for (int x = 0; x < 16; x++) {
                                    sec.setBlockState(x, y, z, fill, false);
                                }
                            }
                        }
                    } else if (idx < 8) {
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                for (int x = 0; x < 16; x++) {
                                    // Mix solid stone/ores with small air pockets so anti-xray scans both solid & transparent faces
                                    BlockState st = (rng.nextInt(16) == 0)
                                        ? Blocks.CAVE_AIR.defaultBlockState()
                                        : paletteSample[rng.nextInt(paletteSample.length)];
                                    sec.setBlockState(x, y, z, st, false);
                                }
                            }
                        }
                    }
                    arr[idx] = sec;
                }
                return arr;
            }

            private JsonObject benchAntiXrayMode(
                String id,
                ServerLevel level,
                LevelChunk chunk,
                Field controllerField,
                Field sectionsField,
                ChunkPacketBlockController controller,
                LevelChunkSection[] sections,
                boolean useDeferredFactory,
                boolean shouldModify
            ) throws Exception {
                controllerField.set(level, controller);
                sectionsField.set(chunk, sections);

                final int warmup = 250;
                final int rounds = 4;
                final int ops = 150;
                ByteBuf raw = Unpooled.buffer(98304);
                RegistryFriendlyByteBuf regBuf = new RegistryFriendlyByteBuf(raw, level.registryAccess());
                try {
                    for (int i = 0; i < warmup; i++) {
                        ClientboundLevelChunkWithLightPacket pkt = useDeferredFactory
                            ? ClientboundLevelChunkWithLightPacket.withDeferredSections(chunk, level.getLightEngine())
                            : new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null, shouldModify);
                        regBuf.clear();
                        ClientboundLevelChunkWithLightPacket.STREAM_CODEC.encode(regBuf, pkt);
                        antiXrayBlackhole = regBuf.readableBytes();
                    }

                    double[] createNs = new double[rounds];
                    double[] encodeNs = new double[rounds];
                    double[] allocBytes = new double[rounds];
                    int wireBytes = 0;
                    int sectionBytes = 0;
                    for (LevelChunkSection s : sections) {
                        sectionBytes += s.getSerializedSize();
                    }

                    for (int r = 0; r < rounds; r++) {
                        ClientboundLevelChunkWithLightPacket[] batch = new ClientboundLevelChunkWithLightPacket[ops];
                        long a0 = this.threadMx.getThreadAllocatedBytes(this.tickThreadId);
                        long t0 = System.nanoTime();
                        for (int i = 0; i < ops; i++) {
                            batch[i] = useDeferredFactory
                                ? ClientboundLevelChunkWithLightPacket.withDeferredSections(chunk, level.getLightEngine())
                                : new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null, shouldModify);
                            if (!batch[i].isReady()) {
                                throw new IllegalStateException("Packet not ready after directExecutor anti-xray modifyBlocks");
                            }
                        }
                        long dtCreate = System.nanoTime() - t0;

                        long e0 = System.nanoTime();
                        for (int i = 0; i < ops; i++) {
                            regBuf.clear();
                            ClientboundLevelChunkWithLightPacket.STREAM_CODEC.encode(regBuf, batch[i]);
                            wireBytes = regBuf.readableBytes();
                        }
                        long dtEnc = System.nanoTime() - e0;
                        long dAlloc = this.threadMx.getThreadAllocatedBytes(this.tickThreadId) - a0;

                        createNs[r] = dtCreate / (double) ops;
                        encodeNs[r] = dtEnc / (double) ops;
                        allocBytes[r] = dAlloc / (double) ops;
                    }

                    JsonObject o = new JsonObject();
                    o.addProperty("id", id);
                    o.addProperty("should_modify", shouldModify);
                    o.addProperty("deferred_sections", useDeferredFactory);
                    o.addProperty("wire_bytes_24_sections", sectionBytes);
                    o.addProperty("wire_bytes_full_packet", wireBytes);
                    o.addProperty("create_and_obfuscate_ns_mean", r2(avg(createNs)));
                    o.addProperty("encode_ns_mean", r2(avg(encodeNs)));
                    o.addProperty("total_ns_mean", r2(avg(createNs) + avg(encodeNs)));
                    o.addProperty("total_alloc_bytes_mean", r2(avg(allocBytes)));
                    return o;
                } finally {
                    raw.release();
                }
            }

            private void applyUlyxFlags(boolean asyncChunkSending, boolean sendBudgetEnabled, int budgetMicros) throws Exception {
                File cfgFile = new File("ulyxspigot", "ulyxspigot.yml");
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(cfgFile);
                yaml.set("metrics.enabled", false);
                yaml.set("asynchronous.chunks-sending.enabled", asyncChunkSending);
                yaml.set("performance.chunk-send-budget.enabled", sendBudgetEnabled);
                yaml.set("performance.chunk-send-budget.microseconds", budgetMicros);
                yaml.save(cfgFile);
                UlyxConfig.reload();
            }

            private JsonObject summarizeTicks(double[] ms) {
                double[] sorted = ms.clone();
                Arrays.sort(sorted);
                double sum = 0.0;
                int over50 = 0;
                for (double v : sorted) {
                    sum += v;
                    if (v > 50.0) {
                        over50++;
                    }
                }
                JsonObject o = new JsonObject();
                o.addProperty("tick_count", sorted.length);
                o.addProperty("mean_mspt", r3(sum / sorted.length));
                o.addProperty("p50_mspt", r3(pct(sorted, 50)));
                o.addProperty("p95_mspt", r3(pct(sorted, 95)));
                o.addProperty("p99_mspt", r3(pct(sorted, 99)));
                o.addProperty("max_mspt", r3(sorted[sorted.length - 1]));
                o.addProperty("ticks_over_50ms", over50);
                return o;
            }

            private long gcCount() {
                long c = 0;
                for (GarbageCollectorMXBean b : this.gcBeans) {
                    long v = b.getCollectionCount();
                    if (v > 0) c += v;
                }
                return c;
            }

            private long gcMs() {
                long t = 0;
                for (GarbageCollectorMXBean b : this.gcBeans) {
                    long v = b.getCollectionTime();
                    if (v > 0) t += v;
                }
                return t;
            }

            private static double avg(double[] a) {
                double s = 0;
                for (double v : a) s += v;
                return s / a.length;
            }

            private static double pct(double[] sorted, int p) {
                if (sorted.length == 0) return 0;
                double idx = (p / 100.0) * (sorted.length - 1);
                int lo = (int) Math.floor(idx);
                int hi = (int) Math.ceil(idx);
                if (lo == hi) return sorted[lo];
                return sorted[lo] + (idx - lo) * (sorted[hi] - sorted[lo]);
            }

            private static double r2(double v) {
                return Math.round(v * 100.0) / 100.0;
            }

            private static double r3(double v) {
                return Math.round(v * 1000.0) / 1000.0;
            }

            private void failAndShutdown(String msg, Throwable t) {
                getLogger().severe("FAIL " + msg + ": " + t);
                t.printStackTrace();
                this.state = State.DONE;
                Bukkit.shutdown();
            }
        }
        """;

    // =========================================================================
    // MARKDOWN SUMMARY RENDERER
    // =========================================================================

    private static String renderMarkdownSummary(JsonObject root) {
        StringBuilder sb = new StringBuilder(8192);
        JsonObject env = root.getAsJsonObject("environment");
        sb.append("# ChunkSnapshotBench — Raw ABBA Measurement Summary\n\n");
        sb.append("> **Runner caveat:** Measured on shared GitHub-hosted runner (`")
            .append(env.has("cpu_model") ? env.get("cpu_model").getAsString() : env.get("os_arch").getAsString())
            .append("`, ").append(env.get("available_processors").getAsInt()).append(" vCPUs, JDK ")
            .append(env.get("java_version").getAsString())
            .append("). Use exclusively for relative interleaved ABBA comparisons within the same run; do NOT compare raw MSPT directly against KingHost.\n\n");

        JsonObject proto = root.getAsJsonObject("protocol_verification");
        sb.append("## 1. Vanilla 1.21.11 Protocol & Client Section-Index Verification\n\n");
        sb.append("- **Protocol:** ").append(root.get("minecraft_version").getAsString())
            .append(" (protocol ").append(root.get("protocol_version").getAsInt()).append(")\n");
        sb.append("- **Eager vs Deferred exact 24-section stream parity:** `")
            .append(proto.get("eager_and_deferred_exact_section_stream_parity").getAsBoolean())
            .append("` | **Wire length parity:** `")
            .append(proto.get("eager_and_deferred_exact_wire_length_parity").getAsBoolean())
            .append("` | **Decoded semantic parity:** `")
            .append(proto.get("eager_and_deferred_decoded_semantic_parity").getAsBoolean())
            .append("` (`CompoundTag.copy()` bucket rehash permutes multi-key NBT order: `")
            .append(proto.get("nbt_copy_rehashes_map_buckets").getAsBoolean()).append("`)\n");
        sb.append("- **Full 24-section stream bytes:** `").append(proto.get("full_24_section_stream_bytes").getAsInt())
            .append("` B (omitting 15 empty sections would leave `").append(proto.get("omitted_empty_9_section_stream_bytes").getAsInt())
            .append("` B, saving only `").append(proto.get("bytes_per_empty_section").getAsInt()).append("` B/empty section)\n");
        sb.append("- **Client consequence of omitting 15 empty sections:** sky block at `Y=306` shifted by `")
            .append(proto.get("omit_empty_sections_client_y_shift_blocks").getAsInt())
            .append("` blocks to `Y=66` (`").append(proto.get("omit_empty_sections_sky_y306_corrupted_to_y66").getAsBoolean())
            .append("`) followed by `").append(proto.get("omit_empty_sections_client_exception").getAsString()).append("`\n\n");

        sb.append("## 2. Per-Section Wire Bytes & `section.copy()` vs `section.write()` (ABBA)\n\n");
        sb.append("| Section Profile | Palette (bpe) | Wire (B) | `write` (ns) | `write` Alloc (B) | `copy` (ns) | `copy` Alloc (B) | `copy/write` ns | `copyAlloc/wire` |\n");
        sb.append("|---|---|---:|---:|---:|---:|---:|---:|---:|\n");
        for (var el : root.getAsJsonArray("section_micro_abba")) {
            JsonObject s = el.getAsJsonObject();
            sb.append("| `").append(s.get("id").getAsString()).append("` | ")
                .append(s.get("palette_class").getAsString()).append(" (").append(s.get("bits_per_entry").getAsInt()).append("b) | ")
                .append(s.get("wire_bytes_total").getAsInt()).append(" | ")
                .append(s.get("serialize_ns_mean").getAsDouble()).append(" | ")
                .append(s.get("serialize_alloc_bytes").getAsDouble()).append(" | ")
                .append(s.get("copy_ns_mean").getAsDouble()).append(" | ")
                .append(s.get("copy_alloc_bytes").getAsDouble()).append(" | ")
                .append(s.get("copy_vs_serialize_ns_ratio").getAsDouble()).append("x | ")
                .append(s.get("copy_alloc_vs_wire_bytes_ratio").getAsDouble()).append("x |\n");
        }
        sb.append("\n");

        sb.append("## 3. Full 24-Section Overworld Chunk Packet ABBA (Eager A vs Deferred B)\n\n");
        sb.append("| Chunk Profile | Wire (B) | A Tick (ns) | B Tick (ns) | Δ Tick | A Total (ns) | B Total (ns) | A Alloc (B) | B Alloc (B) |\n");
        sb.append("|---|---:|---:|---:|---:|---:|---:|---:|---:|\n");
        JsonObject cm = root.getAsJsonObject("chunk_micro_abba");
        for (var el : cm.getAsJsonArray("profiles")) {
            JsonObject p = el.getAsJsonObject();
            JsonObject a = p.getAsJsonObject("A_eager_immediate");
            JsonObject b = p.getAsJsonObject("B_deferred_snapshot");
            sb.append("| `").append(p.get("id").getAsString()).append("` | ")
                .append(p.get("wire_bytes_full_packet").getAsInt()).append(" | ")
                .append(a.get("tick_ns_mean").getAsDouble()).append(" | ")
                .append(b.get("tick_ns_mean").getAsDouble()).append(" | ")
                .append(p.get("delta_tick_thread_ns_pct").getAsDouble()).append("% | ")
                .append(a.get("total_cpu_ns_mean").getAsDouble()).append(" | ")
                .append(b.get("total_cpu_ns_mean").getAsDouble()).append(" | ")
                .append(a.get("total_alloc_bytes").getAsDouble()).append(" | ")
                .append(b.get("total_alloc_bytes").getAsDouble()).append(" |\n");
        }
        sb.append("\n");

        if (root.has("live_server_abba")) {
            JsonObject live = root.getAsJsonObject("live_server_abba");
            sb.append("## 4. Live Disposable-World Server ABBA (`/tmp`, Seed `20261226`, 8 Real TCP Bots)\n\n");
            sb.append("- **Total Chunks Sent:** `").append(live.get("total_chunks_sent").getAsLong())
                .append("` | **Total Unloaded:** `").append(live.get("total_chunks_unloaded").getAsLong())
                .append("` | **Packet Ordering Violations:** `").append(live.get("total_packet_order_violations").getAsInt()).append("`\n\n");
            sb.append("| Window | Mode | Mean MSPT | p95 MSPT | p99 MSPT | >50ms | Walk MSPT | Teleport MSPT | Tick Alloc (MB) | GC (cnt/ms) | Sent (Def/Eag) |\n");
            sb.append("|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|\n");
            for (var el : live.getAsJsonArray("windows")) {
                JsonObject w = el.getAsJsonObject();
                if (w.get("warmup").getAsBoolean()) {
                    continue;
                }
                String mode = w.get("async_chunks_sending").getAsBoolean()
                    ? "B (defer)"
                    : (w.get("chunk_send_budget_enabled").getAsBoolean() ? "Budget 500µs" : "A (eager)");
                double allocMb = Math.round((w.get("tick_thread_alloc_bytes").getAsLong() / (1024.0 * 1024.0)) * 100.0) / 100.0;
                sb.append("| `").append(w.get("id").getAsString()).append("` | ").append(mode).append(" | ")
                    .append(w.get("mean_mspt").getAsDouble()).append(" | ")
                    .append(w.get("p95_mspt").getAsDouble()).append(" | ")
                    .append(w.get("p99_mspt").getAsDouble()).append(" | ")
                    .append(w.get("ticks_over_50ms").getAsInt()).append(" | ")
                    .append(w.getAsJsonObject("segment_boundary_walk").get("mean_mspt").getAsDouble()).append(" | ")
                    .append(w.getAsJsonObject("segment_teleport_burst").get("mean_mspt").getAsDouble()).append(" | ")
                    .append(allocMb).append(" | ")
                    .append(w.get("gc_count").getAsLong()).append("/").append(w.get("gc_time_ms").getAsLong()).append("ms | ")
                    .append(w.get("chunks_sent").getAsLong()).append(" (")
                    .append(w.get("deferred_packets").getAsLong()).append("/").append(w.get("eager_packets").getAsLong()).append(") |\n");
            }
            sb.append("\n");

            sb.append("## 5. In-Server Paper Anti-Xray Per-Player ABBA\n\n");
            sb.append("| Mode | Wire 24-Sec (B) | Full Packet (B) | Create+Obfuscate (ns) | Encode (ns) | Total (ns) | Total Alloc (B) |\n");
            sb.append("|---|---:|---:|---:|---:|---:|---:|\n");
            for (var el : live.getAsJsonArray("antixray_per_player_abba")) {
                JsonObject ax = el.getAsJsonObject();
                sb.append("| `").append(ax.get("id").getAsString()).append("` | ")
                    .append(ax.get("wire_bytes_24_sections").getAsInt()).append(" | ")
                    .append(ax.get("wire_bytes_full_packet").getAsInt()).append(" | ")
                    .append(ax.get("create_and_obfuscate_ns_mean").getAsDouble()).append(" | ")
                    .append(ax.get("encode_ns_mean").getAsDouble()).append(" | ")
                    .append(ax.get("total_ns_mean").getAsDouble()).append(" | ")
                    .append(ax.get("total_alloc_bytes_mean").getAsDouble()).append(" |\n");
            }
        }
        return sb.toString();
    }

    // =========================================================================
    // FIXTURE BUILDERS & HELPERS
    // =========================================================================

    private static final class BiomePaletteFixture {
        final IdMapper<Holder<Biome>> biomeIds = new IdMapper<>();
        final Holder<Biome> b0 = biome(0x3F76E4);
        final Holder<Biome> b1 = biome(0x44AFF5);
        final Holder<Biome> b2 = biome(0x3D57D6);
        final Holder<Biome> b3 = biome(0x3938C9);
        final Strategy<Holder<Biome>> strategy;

        BiomePaletteFixture() {
            this.biomeIds.add(this.b0);
            this.biomeIds.add(this.b1);
            this.biomeIds.add(this.b2);
            this.biomeIds.add(this.b3);
            this.strategy = Strategy.createForBiomes(this.biomeIds);
        }

        PalettedContainer<Holder<Biome>> createContainer(boolean multiBiome) {
            PalettedContainer<Holder<Biome>> c = new PalettedContainer<>(this.b0, this.strategy);
            if (multiBiome) {
                c.set(1, 0, 0, this.b1);
                c.set(2, 1, 1, this.b2);
                c.set(3, 2, 3, this.b3);
            }
            return c;
        }

        private static Holder<Biome> biome(int waterColor) {
            return Holder.direct(new Biome.BiomeBuilder()
                .temperature(0.7F)
                .downfall(0.4F)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(waterColor).build())
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .mobSpawnSettings(MobSpawnSettings.EMPTY)
                .build());
        }
    }

    private static List<BlockState> collectDistinctBlockStates(int desired) {
        List<BlockState> list = new ArrayList<>(desired);
        int total = Block.BLOCK_STATE_REGISTRY.size();
        for (int i = 0; i < total && list.size() < desired; i++) {
            BlockState st = Block.BLOCK_STATE_REGISTRY.byId(i);
            if (st != null && !st.isAir()) {
                list.add(st);
            }
        }
        check(list.size() >= desired, "Insufficient distinct non-air block states: " + list.size());
        return list;
    }

    private static LevelChunkSection buildEmptySection(BiomePaletteFixture biomes) {
        PalettedContainer<BlockState> states = new PalettedContainer<>(
            Blocks.AIR.defaultBlockState(),
            Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY)
        );
        return new LevelChunkSection(states, biomes.createContainer(false));
    }

    private static LevelChunkSection buildUniformSection(BlockState fill, BiomePaletteFixture biomes, boolean multiBiome) {
        PalettedContainer<BlockState> states = new PalettedContainer<>(
            fill,
            Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY)
        );
        return new LevelChunkSection(states, biomes.createContainer(multiBiome));
    }

    private static LevelChunkSection buildDiverseSection(
        List<BlockState> pool,
        int uniqueNonAirOrTotal,
        BiomePaletteFixture biomes,
        long seed,
        boolean multiBiome
    ) {
        Strategy<BlockState> strat = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
        BlockState initial = pool.getFirst();
        PalettedContainer<BlockState> states = new PalettedContainer<>(initial, strat);
        LevelChunkSection sec = new LevelChunkSection(states, biomes.createContainer(multiBiome));
        Random rng = new Random(seed);
        for (int idx = 0; idx < 4096; idx++) {
            int x = idx & 15;
            int z = (idx >> 4) & 15;
            int y = (idx >> 8) & 15;
            BlockState chosen = (idx < uniqueNonAirOrTotal)
                ? pool.get(idx)
                : pool.get(rng.nextInt(uniqueNonAirOrTotal));
            sec.setBlockState(x, y, z, chosen, false);
        }
        return sec;
    }

    private static LevelChunkSection[] copySectionArray(LevelChunkSection[] src) {
        LevelChunkSection[] dst = new LevelChunkSection[src.length];
        for (int i = 0; i < src.length; i++) {
            dst[i] = src[i].copy();
        }
        return dst;
    }

    private static void setCompactPalettes(boolean value) throws ReflectiveOperationException {
        Field f = field(UlyxConfig.class, "experimentalCompactPalettes");
        f.setBoolean(null, value);
        check(UlyxConfig.isExperimentalCompactPalettes() == value, "Failed to toggle experimentalCompactPalettes");
    }

    private static LevelLightEngine createLightPattern(boolean hasSky, boolean hasBlock, int activeSkySections, int activeBlockSections) {
        DataLayer[] skyLayers = new DataLayer[OVERWORLD_LIGHT_SECTIONS];
        DataLayer[] blockLayers = new DataLayer[OVERWORLD_LIGHT_SECTIONS];
        Random rng = new Random(FIXED_SEED ^ 0x55AA55AAL);
        if (hasSky) {
            for (int i = 0; i < OVERWORLD_LIGHT_SECTIONS; i++) {
                if (i >= OVERWORLD_LIGHT_SECTIONS - activeSkySections) {
                    byte[] bytes = new byte[2048];
                    rng.nextBytes(bytes);
                    skyLayers[i] = new DataLayer(bytes);
                } else {
                    skyLayers[i] = new DataLayer(); // empty layer -> sets bit in emptySkyYMask
                }
            }
        }
        if (hasBlock) {
            for (int i = 0; i < OVERWORLD_LIGHT_SECTIONS; i++) {
                if (i >= 2 && i < 2 + activeBlockSections) {
                    byte[] bytes = new byte[2048];
                    rng.nextBytes(bytes);
                    blockLayers[i] = new DataLayer(bytes);
                } else if (i < 10) {
                    blockLayers[i] = new DataLayer();
                }
            }
        }

        LevelHeightAccessor heightAccessor = LevelHeightAccessor.create(OVERWORLD_MIN_Y, OVERWORLD_HEIGHT);
        BlockGetter tallEmptyGetter = new BlockGetter() {
            @Override
            public BlockEntity getBlockEntity(BlockPos pos) {
                return EmptyBlockGetter.INSTANCE.getBlockEntity(pos);
            }

            @Override
            public BlockState getBlockState(BlockPos pos) {
                return EmptyBlockGetter.INSTANCE.getBlockState(pos);
            }

            @Override
            public BlockState getBlockStateIfLoaded(BlockPos pos) {
                return EmptyBlockGetter.INSTANCE.getBlockStateIfLoaded(pos);
            }

            @Override
            public FluidState getFluidIfLoaded(BlockPos pos) {
                return EmptyBlockGetter.INSTANCE.getFluidIfLoaded(pos);
            }

            @Override
            public FluidState getFluidState(BlockPos pos) {
                return EmptyBlockGetter.INSTANCE.getFluidState(pos);
            }

            @Override
            public int getHeight() {
                return heightAccessor.getHeight();
            }

            @Override
            public int getMinY() {
                return heightAccessor.getMinY();
            }
        };

        LightChunkGetter getter = new LightChunkGetter() {
            @Override
            public LightChunk getChunkForLighting(int x, int z) {
                return null;
            }

            @Override
            public BlockGetter getLevel() {
                return tallEmptyGetter;
            }
        };

        LayerLightEventListener skyListener = hasSky
            ? createLayerListenerProxy(skyLayers, heightAccessor.getMinSectionY() - 1)
            : LayerLightEventListener.DummyLightLayerEventListener.INSTANCE;
        LayerLightEventListener blockListener = hasBlock
            ? createLayerListenerProxy(blockLayers, heightAccessor.getMinSectionY() - 1)
            : LayerLightEventListener.DummyLightLayerEventListener.INSTANCE;

        return new LevelLightEngine(getter, hasSky, hasBlock) {
            @Override
            public LayerLightEventListener getLayerListener(LightLayer layer) {
                return layer == LightLayer.SKY ? skyListener : blockListener;
            }
        };
    }

    private static LayerLightEventListener createLayerListenerProxy(DataLayer[] layers, int minLightSectionY) {
        return (LayerLightEventListener) Proxy.newProxyInstance(
            LayerLightEventListener.class.getClassLoader(),
            new Class<?>[]{LayerLightEventListener.class},
            (proxy, method, args) -> {
                if ("getDataLayerData".equals(method.getName())) {
                    int y = ((SectionPos) args[0]).y();
                    int idx = y - minLightSectionY;
                    return (idx >= 0 && idx < layers.length) ? layers[idx] : null;
                }
                return null;
            }
        );
    }

    private static List<RichBlockEntity> createRichBlockEntities(int count, int chunkX, int chunkZ) {
        List<RichBlockEntity> list = new ArrayList<>(count);
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        for (int i = 0; i < count; i++) {
            int lx = i & 15;
            int lz = (i >> 4) & 15;
            int y = OVERWORLD_MIN_Y + ((i >> 8) & 255);
            list.add(new RichBlockEntity(new BlockPos(baseX + lx, y, baseZ + lz), i));
        }
        return list;
    }

    private static final class RichBlockEntity extends BlockEntity {
        final CompoundTag tag = new CompoundTag();

        RichBlockEntity(BlockPos pos, int index) {
            super(BlockEntityType.SIGN, pos, Blocks.OAK_SIGN.defaultBlockState());
            this.tag.putBoolean("is_waxed", (index & 1) == 0);
            CompoundTag front = new CompoundTag();
            front.putString("color", "yellow");
            front.putBoolean("has_glowing_text", true);
            ListTag messages = new ListTag();
            messages.add(StringTag.valueOf("\"UlyxSpigot ChunkBench #" + index + "\""));
            messages.add(StringTag.valueOf("\"Pos " + pos.getX() + "," + pos.getY() + "," + pos.getZ() + "\""));
            messages.add(StringTag.valueOf("\"Measure before touching code\""));
            messages.add(StringTag.valueOf("\"Seed 20261226 ABBA\""));
            front.put("messages", messages);
            this.tag.put("front_text", front);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return this.tag;
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return new ClientboundBlockEntityDataPacket(this.getBlockPos(), this.getType(), this.tag.copy());
        }
    }

    private static final class SyntheticChunk {
        final ServerLevel level;
        final LevelChunk chunk;
        final LevelLightEngine lighting;

        SyntheticChunk(
            RegistryAccess registries,
            ChunkPos pos,
            LevelChunkSection[] sections,
            List<RichBlockEntity> blockEntities,
            LevelLightEngine lighting
        ) throws ReflectiveOperationException {
            Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
            this.level = (ServerLevel) unsafe.allocateInstance(ServerLevel.class);
            field(Level.class, "registryAccess").set(this.level, registries);
            field(Level.class, "chunkPacketBlockController").set(this.level, ChunkPacketBlockController.NO_OPERATION_INSTANCE);
            field(Level.class, "capturedTileEntities").set(this.level, new LinkedHashMap<>());

            this.chunk = (LevelChunk) unsafe.allocateInstance(LevelChunk.class);
            field(LevelChunk.class, "level").set(this.chunk, this.level);
            field(LevelChunk.class, "tickersInLevel").set(this.chunk, new LinkedHashMap<>());
            field(ChunkAccess.class, "chunkPos").set(this.chunk, pos);
            field(ChunkAccess.class, "levelHeightAccessor").set(this.chunk,
                LevelHeightAccessor.create(OVERWORLD_MIN_Y, OVERWORLD_HEIGHT));
            field(ChunkAccess.class, "sections").set(this.chunk, sections);
            field(ChunkAccess.class, "pendingBlockEntities").set(this.chunk, new LinkedHashMap<>());

            var heightmaps = new EnumMap<Heightmap.Types, Heightmap>(Heightmap.Types.class);
            for (Heightmap.Types type : Heightmap.Types.values()) {
                if (type.sendToClient()) {
                    Heightmap hm = new Heightmap(this.chunk, type);
                    long[] raw = hm.getRawData();
                    for (int i = 0; i < raw.length; i++) {
                        raw[i] = 0x0102030405060708L ^ (i * 31L);
                    }
                    heightmaps.put(type, hm);
                }
            }
            field(ChunkAccess.class, "heightmaps").set(this.chunk, heightmaps);

            var beMap = new LinkedHashMap<BlockPos, BlockEntity>(blockEntities.size());
            for (RichBlockEntity be : blockEntities) {
                be.setLevel(this.level);
                beMap.put(be.getBlockPos(), be);
            }
            field(ChunkAccess.class, "blockEntities").set(this.chunk, beMap);
            this.lighting = lighting;
        }
    }

    private static byte[] encodeFullChunkPacket(ClientboundLevelChunkWithLightPacket packet, RegistryAccess registries) {
        ByteBuf raw = Unpooled.buffer(65536);
        try {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(raw, registries);
            ClientboundLevelChunkWithLightPacket.STREAM_CODEC.encode(buf, packet);
            byte[] out = new byte[buf.readableBytes()];
            buf.readBytes(out);
            return out;
        } finally {
            raw.release();
        }
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void check(boolean condition, String msg) {
        if (!condition) {
            throw new AssertionError(msg);
        }
    }

    private static long totalGcCount() {
        long c = 0;
        for (GarbageCollectorMXBean b : GC_BEANS) {
            long v = b.getCollectionCount();
            if (v > 0) {
                c += v;
            }
        }
        return c;
    }

    private static long totalGcTimeMs() {
        long t = 0;
        for (GarbageCollectorMXBean b : GC_BEANS) {
            long v = b.getCollectionTime();
            if (v > 0) {
                t += v;
            }
        }
        return t;
    }

    private static double mean(double[] arr) {
        if (arr.length == 0) {
            return 0.0;
        }
        double s = 0.0;
        for (double v : arr) {
            s += v;
        }
        return s / arr.length;
    }

    private static double percentile(double[] arr, int pct) {
        if (arr.length == 0) {
            return 0.0;
        }
        double[] sorted = arr.clone();
        Arrays.sort(sorted);
        double idx = (pct / 100.0) * (sorted.length - 1);
        int lo = (int) Math.floor(idx);
        int hi = (int) Math.ceil(idx);
        if (lo == hi) {
            return sorted[lo];
        }
        return sorted[lo] + (idx - lo) * (sorted[hi] - sorted[lo]);
    }

    private static double pctChange(double baseline, double candidate) {
        if (baseline == 0.0) {
            return 0.0;
        }
        return round2(((candidate - baseline) / baseline) * 100.0);
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static void copyDirectory(Path src, Path dst) throws IOException {
        try (Stream<Path> walk = Files.walk(src)) {
            for (Path p : walk.toList()) {
                Path target = dst.resolve(src.relativize(p));
                if (Files.isDirectory(p)) {
                    Files.createDirectories(target);
                } else {
                    Files.createDirectories(target.getParent());
                    Files.copy(p, target);
                }
            }
        }
    }

    private static void deleteDirectoryRecursive(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }
}
