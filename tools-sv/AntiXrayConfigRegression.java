import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.papermc.paper.antixray.BitStorageReader;
import io.papermc.paper.antixray.ChunkPacketBlockControllerAntiXray;
import io.papermc.paper.antixray.ChunkPacketInfoAntiXray;
import io.papermc.paper.configuration.Configurations;
import io.papermc.paper.configuration.PaperConfigurations;
import io.papermc.paper.configuration.WorldConfiguration;
import io.papermc.paper.configuration.type.EngineMode;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.gamerules.GameRules;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.CraftWorld;
import org.spigotmc.SpigotConfig;
import sun.misc.Unsafe;

/**
 * Regression suite for WorldConfiguration.Anticheat.AntiXray 1.21.11 defaults,
 * block registry & lighting safety, ChunkPacketBlockControllerAntiXray wire obfuscation,
 * and non-destructive YAML configuration loading via PaperConfigurations.
 */
public final class AntiXrayConfigRegression {

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        Unsafe unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
        YamlConfiguration previousSpigotConfig = SpigotConfig.config;
        Object previousServer = field(MinecraftServer.class, "SERVER").get(null);
        Object previousBukkitServer = field(Bukkit.class, "server").get(null);

        LayeredRegistryAccess<RegistryLayer> layers = loadVanillaRegistries();
        RegistryAccess.Frozen registryAccess = layers.compositeAccess().freeze();

        DedicatedServer dummyServer = (DedicatedServer) unsafe.allocateInstance(DedicatedServer.class);
        field(MinecraftServer.class, "registries").set(dummyServer, layers);
        field(MinecraftServer.class, "SERVER").set(null, dummyServer);

        Server stubBukkitServer = (Server) Proxy.newProxyInstance(
            Server.class.getClassLoader(),
            new Class<?>[]{Server.class},
            (proxy, method, methodArgs) -> switch (method.getName()) {
                case "getViewDistance", "getSimulationDistance" -> 10;
                case "getLogger" -> Logger.getGlobal();
                case "isPrimaryThread" -> true;
                case "getName", "getVersion", "getBukkitVersion" -> "UlyxSpigot-Test";
                default -> defaultReturnValue(method.getReturnType());
            }
        );
        field(Bukkit.class, "server").set(null, stubBukkitServer);

        SpigotConfig.config = new YamlConfiguration() {
            @Override
            public void save(File file) {
                // No-op for isolated configuration regression tests.
            }
        };

        try {
            WorldConfiguration.Anticheat.AntiXray defaults = newAntiXrayDefaults();
            verifyDefaultFieldsAndRegistryIntegrity(defaults);
            verifyControllerAndWireObfuscation(unsafe, registryAccess);
            verifyYamlGenerationAndExistingConfigPreservation(registryAccess, defaults);
            new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
                .println("PASS: AntiXray 1.21.11 defaults (enabled=false), registry & lighting safety, controller wire obfuscation, and YAML preservation");
        } finally {
            field(Bukkit.class, "server").set(null, previousBukkitServer);
            field(MinecraftServer.class, "SERVER").set(null, previousServer);
            SpigotConfig.config = previousSpigotConfig;
        }
    }

    private static LayeredRegistryAccess<RegistryLayer> loadVanillaRegistries() {
        FeatureFlagSet flags = FeatureFlags.DEFAULT_FLAGS;
        PackRepository packRepo = ServerPacksSource.createVanillaTrustedRepository();
        MinecraftServer.configurePackRepository(
            packRepo,
            new WorldDataConfiguration(
                new DataPackConfig(FeatureFlags.REGISTRY.toNames(flags).stream().map(Identifier::getPath).toList(), List.of()),
                flags
            ),
            true,
            false
        );
        try (MultiPackResourceManager rm = new MultiPackResourceManager(PackType.SERVER_DATA, packRepo.openAllSelected())) {
            LayeredRegistryAccess<RegistryLayer> layers = RegistryLayer.createRegistryAccess();
            List<Registry.PendingTags<?>> pendingTags = TagLoader.loadTagsForExistingRegistries(rm, layers.getLayer(RegistryLayer.STATIC));
            List<HolderLookup.RegistryLookup<?>> lookups = TagLoader.buildUpdatedLookups(layers.getAccessForLoading(RegistryLayer.WORLDGEN), pendingTags);
            RegistryAccess.Frozen worldGen = RegistryDataLoader.load(rm, lookups, RegistryDataLoader.WORLDGEN_REGISTRIES);
            layers = layers.replaceFrom(RegistryLayer.WORLDGEN, worldGen);
            List<HolderLookup.RegistryLookup<?>> staticAndWg = Stream.concat(lookups.stream(), worldGen.listRegistries()).toList();
            RegistryAccess.Frozen dims = RegistryDataLoader.load(rm, staticAndWg, RegistryDataLoader.DIMENSION_REGISTRIES);
            return layers.replaceFrom(RegistryLayer.DIMENSIONS, dims);
        }
    }

    private static WorldConfiguration newWorldConfiguration() throws Exception {
        Constructor<WorldConfiguration> ctor = WorldConfiguration.class.getDeclaredConstructor(
            org.spigotmc.SpigotWorldConfig.class, Identifier.class
        );
        ctor.setAccessible(true);
        return ctor.newInstance(PaperConfigurations.SPIGOT_WORLD_DEFAULTS.get(), Configurations.WORLD_DEFAULTS_KEY);
    }

    private static WorldConfiguration.Anticheat.AntiXray newAntiXrayDefaults() throws Exception {
        WorldConfiguration wc = newWorldConfiguration();
        WorldConfiguration.Anticheat anticheat = wc.new Anticheat();
        WorldConfiguration.Anticheat.AntiXray antiXray = anticheat.new AntiXray();
        anticheat.antiXray = antiXray;
        wc.anticheat = anticheat;
        return antiXray;
    }

    private static void verifyDefaultFieldsAndRegistryIntegrity(WorldConfiguration.Anticheat.AntiXray ax) {
        check(!ax.enabled, "AntiXray must remain disabled by default (enabled == false)");
        check(ax.engineMode == EngineMode.HIDE, "Default engineMode must be EngineMode.HIDE");
        check(ax.maxBlockHeight == 64, "Default maxBlockHeight must remain 64");
        check(ax.updateRadius == 2, "Default updateRadius must remain 2");
        check(!ax.lavaObscures, "Default lavaObscures must remain false to prevent lava-shoreline ghost ores");
        check(!ax.usePermission, "Default usePermission must remain false");

        List<Block> expectedHidden = List.of(
            Blocks.COPPER_ORE,
            Blocks.DEEPSLATE_COPPER_ORE,
            Blocks.RAW_COPPER_BLOCK,
            Blocks.GOLD_ORE,
            Blocks.DEEPSLATE_GOLD_ORE,
            Blocks.RAW_GOLD_BLOCK,
            Blocks.IRON_ORE,
            Blocks.DEEPSLATE_IRON_ORE,
            Blocks.RAW_IRON_BLOCK,
            Blocks.COAL_ORE,
            Blocks.DEEPSLATE_COAL_ORE,
            Blocks.LAPIS_ORE,
            Blocks.DEEPSLATE_LAPIS_ORE,
            Blocks.MOSSY_COBBLESTONE,
            Blocks.OBSIDIAN,
            Blocks.CHEST,
            Blocks.TRAPPED_CHEST,
            Blocks.DIAMOND_ORE,
            Blocks.DEEPSLATE_DIAMOND_ORE,
            Blocks.REDSTONE_ORE,
            Blocks.DEEPSLATE_REDSTONE_ORE,
            Blocks.CLAY,
            Blocks.EMERALD_ORE,
            Blocks.DEEPSLATE_EMERALD_ORE,
            Blocks.ENDER_CHEST,
            Blocks.AMETHYST_BLOCK,
            Blocks.BUDDING_AMETHYST,
            Blocks.SPAWNER,
            Blocks.ANCIENT_DEBRIS,
            Blocks.NETHER_GOLD_ORE,
            Blocks.NETHER_QUARTZ_ORE,
            Blocks.GILDED_BLACKSTONE
        );

        List<Block> expectedReplacement = List.of(
            Blocks.STONE,
            Blocks.OAK_PLANKS,
            Blocks.DEEPSLATE,
            Blocks.TUFF,
            Blocks.ANDESITE,
            Blocks.DIORITE,
            Blocks.GRANITE,
            Blocks.CALCITE,
            Blocks.SMOOTH_BASALT,
            Blocks.NETHERRACK,
            Blocks.BLACKSTONE,
            Blocks.BASALT
        );

        check(ax.hiddenBlocks.equals(expectedHidden), "Unexpected hiddenBlocks preset: " + ax.hiddenBlocks);
        check(ax.replacementBlocks.equals(expectedReplacement), "Unexpected replacementBlocks preset: " + ax.replacementBlocks);

        assertRegisteredUniqueNonAir(ax.hiddenBlocks, "hiddenBlocks");
        assertRegisteredUniqueNonAir(ax.replacementBlocks, "replacementBlocks");

        // Every non-EntityBlock in hiddenBlocks becomes a fake block in EngineMode.OBFUSCATE / OBFUSCATE_LAYER;
        // verify each one is a full opaque 0-light cube so OBFUSCATE never induces client lighting glitches.
        for (Block block : ax.hiddenBlocks) {
            if (!(block instanceof EntityBlock)) {
                BlockState state = block.defaultBlockState();
                Identifier id = BuiltInRegistries.BLOCK.getKey(block);
                check(state.getLightEmission() == 0, "Non-EntityBlock in hiddenBlocks emits light in default state: " + id);
                check(state.canOcclude(), "Non-EntityBlock in hiddenBlocks does not occlude light: " + id);
                check(state.isRedstoneConductor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO),
                    "Non-EntityBlock in hiddenBlocks is non-full-cube conductor: " + id);
            }
        }
    }

    private static void assertRegisteredUniqueNonAir(List<Block> blocks, String label) {
        check(blocks != null && !blocks.isEmpty(), label + " must not be empty");
        Set<Block> seen = new HashSet<>();
        for (Block block : blocks) {
            check(block != null, label + " contains null block");
            check(!block.defaultBlockState().isAir(), label + " must not contain air");
            check(seen.add(block), label + " contains duplicate block: " + block);
            check(BuiltInRegistries.BLOCK.getResourceKey(block).isPresent(), label + " contains unregistered block: " + block);
            Identifier key = BuiltInRegistries.BLOCK.getKey(block);
            check(BuiltInRegistries.BLOCK.containsKey(key) && BuiltInRegistries.BLOCK.getValue(key) == block,
                label + " registry lookup mismatch for " + key);
        }
    }

    private static void verifyControllerAndWireObfuscation(Unsafe unsafe, RegistryAccess registryAccess) throws Exception {
        for (EngineMode mode : EngineMode.values()) {
            ServerLevel ow = createTestLevel(unsafe, registryAccess, World.Environment.NORMAL, -64, 384, mode);
            ChunkPacketBlockControllerAntiXray owCtrl = (ChunkPacketBlockControllerAntiXray) ow.chunkPacketBlockController;
            ChunkPos pos = new ChunkPos(0, 0);

            BlockState[] deepPresets = owCtrl.getPresetBlockStates(ow, pos, -1);
            BlockState[] stonePresets = owCtrl.getPresetBlockStates(ow, pos, 0);
            BlockState[] skyPresets = owCtrl.getPresetBlockStates(ow, pos, 4); // bottomBlockY = 64 >= maxBlockHeight
            check(skyPresets == null, "Sections at or above maxBlockHeight must have null presetBlockStates");

            if (mode == EngineMode.HIDE) {
                check(Arrays.equals(deepPresets, new BlockState[]{Blocks.DEEPSLATE.defaultBlockState()}), "Overworld Y<0 must hide with DEEPSLATE");
                check(Arrays.equals(stonePresets, new BlockState[]{Blocks.STONE.defaultBlockState()}), "Overworld Y>=0 must hide with STONE");
            } else {
                check(deepPresets != null && deepPresets.length == 28, "OBFUSCATE must include all 28 non-EntityBlock hiddenBlocks");
                for (BlockState st : deepPresets) {
                    check(!(st.getBlock() instanceof EntityBlock), "OBFUSCATE presetBlockStates leaked an EntityBlock: " + st);
                }
            }

            // Wire-level round-trip on an Overworld Deepslate section (sectionY = -2, Y = -32..-17)
            LevelChunk owChunk = buildSingleActiveSectionChunk(unsafe, ow, -64, 384, 2, true);
            byte[] owWire = obfuscateChunkWire(unsafe, ow, owChunk, mode);
            check(owWire.length > 0, "Overworld chunk wire buffer empty");

            // Nether controller & wire-level round-trip (sectionY = 1, Y = 16..31)
            ServerLevel nether = createTestLevel(unsafe, registryAccess, World.Environment.NETHER, 0, 128, mode);
            ChunkPacketBlockControllerAntiXray netherCtrl = (ChunkPacketBlockControllerAntiXray) nether.chunkPacketBlockController;
            if (mode == EngineMode.HIDE) {
                check(Arrays.equals(netherCtrl.getPresetBlockStates(nether, pos, 1),
                    new BlockState[]{Blocks.NETHERRACK.defaultBlockState()}), "Nether HIDE must replace with NETHERRACK");
            }
            LevelChunk netherChunk = buildSingleActiveSectionChunk(unsafe, nether, 0, 128, 1, false);
            byte[] netherWire = obfuscateChunkWire(unsafe, nether, netherChunk, mode);
            check(netherWire.length > 0, "Nether chunk wire buffer empty");
        }
    }

    private static ServerLevel createTestLevel(
        Unsafe unsafe,
        RegistryAccess registryAccess,
        World.Environment env,
        int minY,
        int height,
        EngineMode mode
    ) throws Exception {
        WorldConfiguration wc = newWorldConfiguration();
        WorldConfiguration.Anticheat anticheat = wc.new Anticheat();
        WorldConfiguration.Anticheat.AntiXray ax = anticheat.new AntiXray();
        ax.enabled = true;
        ax.engineMode = mode;
        anticheat.antiXray = ax;
        wc.anticheat = anticheat;

        ServerLevel level = (ServerLevel) unsafe.allocateInstance(ServerLevel.class);
        int maxY = minY + height - 1;
        int minSec = minY >> 4;
        int maxSec = maxY >> 4;
        field(Level.class, "minY").setInt(level, minY);
        field(Level.class, "height").setInt(level, height);
        field(Level.class, "maxY").setInt(level, maxY);
        field(Level.class, "minSectionY").setInt(level, minSec);
        field(Level.class, "maxSectionY").setInt(level, maxSec);
        field(Level.class, "sectionsCount").setInt(level, maxSec - minSec + 1);
        field(Level.class, "registryAccess").set(level, registryAccess);
        field(Level.class, "palettedContainerFactory").set(level, PalettedContainerFactory.create(registryAccess));
        field(Level.class, "paperConfig").set(level, wc);
        field(Level.class, "thread").set(level, Thread.currentThread());

        CraftWorld cw = (CraftWorld) unsafe.allocateInstance(CraftWorld.class);
        field(CraftWorld.class, "environment").set(cw, env);
        field(Level.class, "world").set(level, cw);

        ChunkPacketBlockControllerAntiXray controller = new ChunkPacketBlockControllerAntiXray(level, Runnable::run);
        field(Level.class, "chunkPacketBlockController").set(level, controller);
        return level;
    }

    private static LevelChunk buildSingleActiveSectionChunk(
        Unsafe unsafe,
        ServerLevel level,
        int minY,
        int height,
        int targetSectionIndex,
        boolean overworld
    ) throws Exception {
        PalettedContainerFactory factory = level.palettedContainerFactory();
        Codec<PalettedContainer<BlockState>> rawCodec = factory.blockStatesContainerCodec();
        int sectionsCount = level.getSectionsCount();
        int minSec = minY >> 4;
        ChunkPos pos = new ChunkPos(0, 0);
        LevelChunkSection[] sections = new LevelChunkSection[sectionsCount];

        for (int s = 0; s < sectionsCount; s++) {
            PalettedContainer<BlockState> tmp = factory.createForBlockStates();
            if (s == targetSectionIndex || s == targetSectionIndex - 1 || s == targetSectionIndex + 1) {
                BlockState host = overworld ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.NETHERRACK.defaultBlockState();
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            tmp.getAndSetUnchecked(x, y, z, host);
                        }
                    }
                }
                if (s == targetSectionIndex) {
                    if (overworld) {
                        tmp.getAndSetUnchecked(4, 4, 4, Blocks.RAW_GOLD_BLOCK.defaultBlockState());
                        tmp.getAndSetUnchecked(6, 4, 4, Blocks.BUDDING_AMETHYST.defaultBlockState());
                        tmp.getAndSetUnchecked(8, 4, 4, Blocks.SPAWNER.defaultBlockState());
                        tmp.getAndSetUnchecked(10, 4, 4, Blocks.TUFF.defaultBlockState());
                        // Air-exposed ore at (12, 8, 8) next to CAVE_AIR at (12, 9, 8)
                        tmp.getAndSetUnchecked(12, 8, 8, Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());
                        tmp.getAndSetUnchecked(12, 9, 8, Blocks.CAVE_AIR.defaultBlockState());
                    } else {
                        tmp.getAndSetUnchecked(4, 4, 4, Blocks.ANCIENT_DEBRIS.defaultBlockState());
                        tmp.getAndSetUnchecked(6, 4, 4, Blocks.NETHER_GOLD_ORE.defaultBlockState());
                        tmp.getAndSetUnchecked(8, 4, 4, Blocks.NETHER_QUARTZ_ORE.defaultBlockState());
                        tmp.getAndSetUnchecked(10, 4, 4, Blocks.GILDED_BLACKSTONE.defaultBlockState());
                        tmp.getAndSetUnchecked(12, 8, 8, Blocks.ANCIENT_DEBRIS.defaultBlockState());
                        tmp.getAndSetUnchecked(12, 9, 8, Blocks.AIR.defaultBlockState());
                    }
                }
            }
            BlockState[] presets = level.chunkPacketBlockController.getPresetBlockStates(level, pos, minSec + s);
            Codec<PalettedContainer<BlockState>> targetCodec = presets == null
                ? rawCodec
                : PalettedContainer.codecRW(BlockState.CODEC, factory.blockStatesStrategy(), Blocks.AIR.defaultBlockState(), presets);
            Tag encoded = rawCodec.encodeStart(NbtOps.INSTANCE, tmp).getOrThrow();
            PalettedContainer<BlockState> hydrated = targetCodec.parse(NbtOps.INSTANCE, encoded).getOrThrow();
            sections[s] = new LevelChunkSection(hydrated, factory.createForBiomes());
        }

        LevelChunk chunk = (LevelChunk) unsafe.allocateInstance(LevelChunk.class);
        field(LevelChunk.class, "level").set(chunk, level);
        field(ChunkAccess.class, "chunkPos").set(chunk, pos);
        field(ChunkAccess.class, "levelHeightAccessor").set(chunk, LevelHeightAccessor.create(minY, height));
            field(LevelChunk.class, "minSection").setInt(chunk, minY >> 4);
        field(ChunkAccess.class, "sections").set(chunk, sections);
        field(ChunkAccess.class, "blockEntities").set(chunk, new LinkedHashMap<>());
        return chunk;
    }

    private static byte[] obfuscateChunkWire(
        Unsafe unsafe,
        ServerLevel level,
        LevelChunk chunk,
        EngineMode mode
    ) throws Exception {
        ChunkPacketBlockControllerAntiXray ctrl = (ChunkPacketBlockControllerAntiXray) level.chunkPacketBlockController;
        ClientboundLevelChunkWithLightPacket pkt = (ClientboundLevelChunkWithLightPacket) unsafe.allocateInstance(ClientboundLevelChunkWithLightPacket.class);
        ChunkPacketInfoAntiXray info = ctrl.getChunkPacketInfo(pkt, chunk);
        int size = 0;
        for (LevelChunkSection sec : chunk.getSections()) {
            size += sec.getSerializedSize();
        }
        byte[] buf = new byte[size];
        info.setBuffer(buf);
        ByteBuf nettyBuf = Unpooled.wrappedBuffer(buf);
        nettyBuf.writerIndex(0);
        ClientboundLevelChunkPacketData.extractChunkData(new FriendlyByteBuf(nettyBuf), chunk, info);
        info.setNearbyChunks(chunk, chunk, chunk, chunk);
        ctrl.obfuscate(info);
        check(pkt.isReady(), "ChunkPacketBlockControllerAntiXray did not mark packet ready");

        boolean overworld = level.getWorld().getEnvironment() == World.Environment.NORMAL;
        int secIdx = overworld ? 2 : 1;
        check(info.isWritten(secIdx), "Target section must be written to wire");

        BitStorageReader reader = new BitStorageReader();
        reader.setBuffer(buf);
        reader.setBits(info.getBits(secIdx));
        reader.setIndex(info.getIndex(secIdx));
        Palette<BlockState> palette = info.getPalette(secIdx);
        BlockState[][][] sent = new BlockState[16][16][16];
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    sent[y][z][x] = palette.valueFor(reader.read());
                }
            }
        }

        if (mode == EngineMode.HIDE) {
            BlockState expectedMask = overworld ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.NETHERRACK.defaultBlockState();
            check(sent[4][4][4] == expectedMask, "Buried valuable at (4,4,4) was not hidden in HIDE mode: " + sent[4][4][4]);
            check(sent[4][4][6] == expectedMask, "Buried valuable at (6,4,4) was not hidden in HIDE mode: " + sent[4][4][6]);
            check(sent[4][4][8] == expectedMask, "Buried valuable at (8,4,4) was not hidden in HIDE mode: " + sent[4][4][8]);
            if (!overworld) {
                check(sent[4][4][10] == expectedMask, "Buried GILDED_BLACKSTONE at (10,4,4) was not hidden in HIDE mode");
            }
        } else {
            if (overworld) {
                check(!sent[4][4][10].is(Blocks.TUFF), "Buried TUFF at (10,4,4) was not obfuscated in " + mode);
            } else {
                check(!sent[4][4][2].is(Blocks.NETHERRACK), "Buried NETHERRACK at (2,4,4) was not obfuscated in " + mode);
            }
        }
        // Air-exposed ore at (x=12, y=8, z=8) must NEVER be modified in any EngineMode!
        BlockState expectedExposed = overworld ? Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState() : Blocks.ANCIENT_DEBRIS.defaultBlockState();
        check(sent[8][8][12] == expectedExposed, "Air-exposed ore was falsely obfuscated into ghost block: " + sent[8][8][12]);
        return buf;
    }

    private static void verifyYamlGenerationAndExistingConfigPreservation(
        RegistryAccess registryAccess,
        WorldConfiguration.Anticheat.AntiXray expectedDefaults
    ) throws Exception {
        Path tempRoot = Files.createTempDirectory("ulyx-ax-config-test");
        try {
            // 1. Fresh server directory: generates paper-world-defaults.yml with enabled=false and new presets
            Path freshConfigDir = tempRoot.resolve("fresh-config");
            Files.createDirectories(freshConfigDir);
            PaperConfigurations freshConfigs = new PaperConfigurations(freshConfigDir);
            freshConfigs.initializeWorldDefaultsConfiguration(registryAccess);

            Path freshDefaultsFile = freshConfigDir.resolve("paper-world-defaults.yml");
            check(Files.isRegularFile(freshDefaultsFile), "paper-world-defaults.yml was not created");
            WorldConfiguration loadedFresh = freshConfigs.createWorldConfig(
                PaperConfigurations.createWorldContextMap(
                    tempRoot.resolve("fresh-world"),
                    "fresh_world",
                    Identifier.withDefaultNamespace("overworld"),
                    PaperConfigurations.SPIGOT_WORLD_DEFAULTS.get(),
                    registryAccess,
                    new GameRules(FeatureFlags.DEFAULT_FLAGS)
                )
            );
            check(!loadedFresh.anticheat.antiXray.enabled, "Fresh YAML loaded enabled != false");
            check(loadedFresh.anticheat.antiXray.hiddenBlocks.equals(expectedDefaults.hiddenBlocks),
                "Fresh YAML round-trip did not match expected hiddenBlocks");
            check(loadedFresh.anticheat.antiXray.replacementBlocks.equals(expectedDefaults.replacementBlocks),
                "Fresh YAML round-trip did not match expected replacementBlocks");

            // 2. Existing server directory: pre-existing custom paper-world-defaults.yml and paper-world.yml MUST NOT be overwritten!
            Path existingConfigDir = tempRoot.resolve("existing-config");
            Files.createDirectories(existingConfigDir);
            Path existingDefaultsFile = existingConfigDir.resolve("paper-world-defaults.yml");
            String customDefaultsYaml = """
                _version: 31
                anticheat:
                  anti-xray:
                    enabled: true
                    engine-mode: 2
                    hidden-blocks:
                    - diamond_ore
                    - ancient_debris
                    lava-obscures: true
                    max-block-height: 96
                    replacement-blocks:
                    - stone
                    - deepslate
                    update-radius: 1
                    use-permission: true
                """;
            Files.writeString(existingDefaultsFile, customDefaultsYaml);

            Path existingNetherDir = tempRoot.resolve("existing-nether");
            Files.createDirectories(existingNetherDir);
            Files.writeString(existingNetherDir.resolve("paper-world.yml"), """
                _version: 31
                anticheat:
                  anti-xray:
                    max-block-height: 128
                """);

            PaperConfigurations existingConfigs = new PaperConfigurations(existingConfigDir);
            existingConfigs.initializeWorldDefaultsConfiguration(registryAccess);

            WorldConfiguration loadedExistingOw = existingConfigs.createWorldConfig(
                PaperConfigurations.createWorldContextMap(
                    tempRoot.resolve("existing-ow"),
                    "existing_ow",
                    Identifier.withDefaultNamespace("overworld"),
                    PaperConfigurations.SPIGOT_WORLD_DEFAULTS.get(),
                    registryAccess,
                    new GameRules(FeatureFlags.DEFAULT_FLAGS)
                )
            );
            WorldConfiguration.Anticheat.AntiXray customAx = loadedExistingOw.anticheat.antiXray;
            check(customAx.enabled, "Existing paper-world-defaults.yml enabled:true was overwritten");
            check(customAx.engineMode == EngineMode.OBFUSCATE, "Existing engine-mode:2 was overwritten");
            check(customAx.maxBlockHeight == 96, "Existing max-block-height:96 was overwritten");
            check(customAx.updateRadius == 1, "Existing update-radius:1 was overwritten");
            check(customAx.lavaObscures, "Existing lava-obscures:true was overwritten");
            check(customAx.usePermission, "Existing use-permission:true was overwritten");
            check(customAx.hiddenBlocks.equals(List.of(Blocks.DIAMOND_ORE, Blocks.ANCIENT_DEBRIS)),
                "Existing custom hidden-blocks list was overwritten: " + customAx.hiddenBlocks);
            check(customAx.replacementBlocks.equals(List.of(Blocks.STONE, Blocks.DEEPSLATE)),
                "Existing custom replacement-blocks list was overwritten: " + customAx.replacementBlocks);

            YamlConfiguration savedDiskDefaults = YamlConfiguration.loadConfiguration(existingDefaultsFile.toFile());
            check(savedDiskDefaults.getBoolean("anticheat.anti-xray.enabled"), "Saved paper-world-defaults.yml lost enabled:true");
            check(Objects.equals(savedDiskDefaults.getStringList("anticheat.anti-xray.hidden-blocks"), List.of("diamond_ore", "ancient_debris")),
                "Saved paper-world-defaults.yml overwrote custom hidden-blocks on disk");
            check(Objects.equals(savedDiskDefaults.getStringList("anticheat.anti-xray.replacement-blocks"), List.of("stone", "deepslate")),
                "Saved paper-world-defaults.yml overwrote custom replacement-blocks on disk");

            WorldConfiguration loadedExistingNether = existingConfigs.createWorldConfig(
                PaperConfigurations.createWorldContextMap(
                    existingNetherDir,
                    "existing_nether",
                    Identifier.withDefaultNamespace("the_nether"),
                    PaperConfigurations.SPIGOT_WORLD_DEFAULTS.get(),
                    registryAccess,
                    new GameRules(FeatureFlags.DEFAULT_FLAGS)
                )
            );
            check(loadedExistingNether.anticheat.antiXray.maxBlockHeight == 128,
                "Per-world paper-world.yml override max-block-height:128 was lost");
            check(loadedExistingNether.anticheat.antiXray.hiddenBlocks.equals(List.of(Blocks.DIAMOND_ORE, Blocks.ANCIENT_DEBRIS)),
                "Per-world config did not inherit custom defaults hidden-blocks");
        } finally {
            try (var walk = Files.walk(tempRoot)) {
                for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(p);
                }
            }
        }
    }

    private static Object defaultReturnValue(Class<?> returnType) {
        if (!returnType.isPrimitive()) return null;
        if (returnType == boolean.class) return false;
        if (returnType == int.class) return 0;
        if (returnType == long.class) return 0L;
        if (returnType == double.class) return 0.0D;
        if (returnType == float.class) return 0.0F;
        if (returnType == byte.class) return (byte) 0;
        if (returnType == short.class) return (short) 0;
        if (returnType == char.class) return '\0';
        return null;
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
}
