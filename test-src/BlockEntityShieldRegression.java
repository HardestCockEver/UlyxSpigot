package net.minecraft.network.protocol.game;

import io.netty.buffer.Unpooled;
import io.papermc.paper.antixray.ChunkPacketBlockController;
import io.papermc.paper.antixray.ChunkPacketInfo;
import io.papermc.paper.configuration.WorldConfiguration;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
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
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.bukkit.configuration.file.YamlConfiguration;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.antixray.BlockEntityShield;
import sun.misc.Unsafe;

/**
 * Wire-level regression tests for BlockEntityShield:
 * - Default disabled state and all 12 1.21.11 BlockEntityType registry keys
 * - Raw wire-stream parsing of ClientboundLevelChunkPacketData (packedXZ, y, type, tag)
 * - Preservation of exposed/room/glass/non-listed/above-maxBlockHeight/bypassed BlockEntities
 * - Filtering of 6-face solid-enclosed BlockEntities from both blockEntitiesData and extraPackets
 * - Strict packet ordering on adjacent block break reveal (BlockState update first, BlockEntityData second)
 */
public final class BlockEntityShieldRegression {
    private static final File CONFIG_FILE = new File("ulyxspigot/ulyxspigot.yml");

    public static void main(String[] args) throws Exception {
        PrintStream rawOut = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        // Set before ClientboundLevelChunkPacketData class initialization so overflow extraPackets are exercised cleanly.
        System.setProperty("Paper.excessiveTELimit", "7");
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // 26.2 binds built-in item DataComponentMaps via DATA_COMPONENT_INITIALIZERS after Bootstrap.
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(net.minecraft.data.registries.VanillaRegistries.createLookup())
            .forEach(net.minecraft.core.component.DataComponentInitializers.PendingComponents::apply);

        RegistryAccess registries = new RegistryAccess.ImmutableRegistryAccess(List.of(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BuiltInRegistries.BLOCK,
            BuiltInRegistries.ITEM,
            BuiltInRegistries.ENTITY_TYPE
        ));

        try {
            verifyConfigDefaultsAndRegistryTypes();
            verifyWireLevelChunkFilteringAndBypass(registries);
            verifyOverflowExtraPacketsFiltering(registries);
            verifyRevealPacketOrderOnAdjacentBlockBreak(registries);
        } finally {
            resetConfigToShippedDefaults();
        }

        rawOut.println("PASS: BlockEntityShield config defaults, wire-level chunk filtering, overflow extraPackets, bypass, and reveal packet order");
        rawOut.flush();
    }

    private static void verifyConfigDefaultsAndRegistryTypes() throws Exception {
        resetConfigToShippedDefaults();
        check(!UlyxConfig.isAntiXrayBlockEntitiesEnabled(), "anti-xray.block-entities.enabled must default to false");

        List<String> expectedDefaults = List.of(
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
        check(expectedDefaults.equals(UlyxConfig.getAntiXrayBlockEntitiesTypes()),
            "unexpected default anti-xray.block-entities.types: " + UlyxConfig.getAntiXrayBlockEntitiesTypes());

        for (String name : expectedDefaults) {
            Identifier id = Identifier.withDefaultNamespace(name);
            check(BuiltInRegistries.BLOCK_ENTITY_TYPE.containsKey(id), "missing 1.21.11 BlockEntityType key: " + id);
            BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(id);
            check(BlockEntityShield.isShieldedType(type), "default type was not recognized as shielded: " + id);
        }

        check(!BlockEntityShield.isShieldedType(BlockEntityTypes.SIGN), "SIGN must never be shielded by default");
        check(!BlockEntityShield.isShieldedType(BlockEntityTypes.HANGING_SIGN), "HANGING_SIGN must never be shielded by default");
        check(!BlockEntityShield.isShieldedType(BlockEntityTypes.BANNER), "BANNER must never be shielded by default");
        check(!BlockEntityShield.isShieldedType(BlockEntityTypes.SKULL), "SKULL must never be shielded by default");
    }

    private static void verifyWireLevelChunkFilteringAndBypass(RegistryAccess registries) throws Exception {
        Fixture fixture = new Fixture(registries, 64);

        // 1. Buried Chest at local (3, 20, 7) -> packedXZ = 0x37, surrounded by 6 solid STONE blocks (y=20 < 64)
        BlockPos buriedChestPos = fixture.posInMainChunk(3, 20, 7);
        fixture.encloseWith(buriedChestPos, Blocks.STONE.defaultBlockState());
        ChestBlockEntity buriedChest = new ChestBlockEntity(buriedChestPos, Blocks.CHEST.defaultBlockState());
        fixture.placeBlockEntity(buriedChest);

        // 2. Buried Spawner at negative Y: local (11, -32, 4) -> packedXZ = 0xB4, surrounded by 6 DEEPSLATE blocks (y=-32 < 64)
        BlockPos buriedSpawnerPos = fixture.posInMainChunk(11, -32, 4);
        fixture.encloseWith(buriedSpawnerPos, Blocks.DEEPSLATE.defaultBlockState());
        SpawnerBlockEntity buriedSpawner = createZombieSpawner(fixture.level, buriedSpawnerPos);
        buriedSpawner.persistentDataContainer.put("secret", net.minecraft.nbt.StringTag.valueOf("strip-me"));
        fixture.placeBlockEntity(buriedSpawner);

        // 3. Chunk-border buried Vault at local (0, 16, 8) -> packedXZ = 0x08 (west neighbor is in chunkX - 1 at localX = 15)
        BlockPos borderVaultPos = fixture.posInMainChunk(0, 16, 8);
        fixture.encloseWith(borderVaultPos, Blocks.STONE.defaultBlockState());
        VaultBlockEntity borderVault = new VaultBlockEntity(borderVaultPos, Blocks.VAULT.defaultBlockState());
        fixture.placeBlockEntity(borderVault);

        // 4. Room-exposed Chest at local (5, 20, 5) -> packedXZ = 0x55 (5 STONE faces, UP face = AIR)
        BlockPos roomChestPos = fixture.posInMainChunk(5, 20, 5);
        fixture.encloseWith(roomChestPos, Blocks.STONE.defaultBlockState());
        fixture.setWorldBlock(roomChestPos.above(), Blocks.AIR.defaultBlockState());
        ChestBlockEntity roomChest = new ChestBlockEntity(roomChestPos, Blocks.CHEST.defaultBlockState());
        fixture.placeBlockEntity(roomChest);

        // 5. Glass-exposed Barrel at local (7, 20, 7) -> packedXZ = 0x77 (5 STONE faces, NORTH face = GLASS)
        BlockPos glassBarrelPos = fixture.posInMainChunk(7, 20, 7);
        fixture.encloseWith(glassBarrelPos, Blocks.STONE.defaultBlockState());
        fixture.setWorldBlock(glassBarrelPos.north(), Blocks.GLASS.defaultBlockState());
        BarrelBlockEntity glassBarrel = new BarrelBlockEntity(glassBarrelPos, Blocks.BARREL.defaultBlockState());
        fixture.placeBlockEntity(glassBarrel);

        // 6. Non-shielded type (Sign) at local (2, 20, 2) -> packedXZ = 0x22, even when surrounded by 6 STONE blocks
        BlockPos signPos = fixture.posInMainChunk(2, 20, 2);
        fixture.encloseWith(signPos, Blocks.STONE.defaultBlockState());
        SignBlockEntity sign = new SignBlockEntity(signPos, Blocks.OAK_SIGN.defaultBlockState());
        fixture.placeBlockEntity(sign);

        // 7. Above-maxBlockHeight buried Furnace at local (14, 72, 1) -> packedXZ = 0xE1 (y=72 >= maxBlockHeight 64)
        BlockPos highFurnacePos = fixture.posInMainChunk(14, 72, 1);
        fixture.encloseWith(highFurnacePos, Blocks.STONE.defaultBlockState());
        FurnaceBlockEntity highFurnace = new FurnaceBlockEntity(highFurnacePos, Blocks.FURNACE.defaultBlockState());
        fixture.placeBlockEntity(highFurnace);

        // Case A: Feature disabled (enabled: false) -> all 7 BlockEntities serialized on wire
        setShieldEnabled(false);
        ClientboundLevelChunkWithLightPacket disabledPacket = new ClientboundLevelChunkWithLightPacket(
            fixture.mainChunk, fixture.lighting, null, null, true
        );
        check(disabledPacket.getExtraPackets().isEmpty(), "expected 0 extraPackets within limit=7 when disabled");
        List<WireBlockEntity> wireDisabled = decodeWireBlockEntities(disabledPacket.getChunkData(), registries);
        check(wireDisabled.size() == 7, "expected all 7 block entities on wire when disabled, got " + wireDisabled.size());
        assertWireEntry(wireDisabled.get(0), 0x37, 20, BlockEntityTypes.CHEST, false);
        assertWireEntry(wireDisabled.get(1), 0xB4, -32, BlockEntityTypes.MOB_SPAWNER, true);
        check(!wireDisabled.get(1).tag().contains("PublicBukkitValues"), "PublicBukkitValues must be sanitized on wire");
        check(wireDisabled.get(1).tag().toString().contains("minecraft:zombie"), "spawner wire tag missing entity id");
        assertWireEntry(wireDisabled.get(2), 0x08, 16, BlockEntityTypes.VAULT, true);
        assertWireEntry(wireDisabled.get(3), 0x55, 20, BlockEntityTypes.CHEST, false);
        assertWireEntry(wireDisabled.get(4), 0x77, 20, BlockEntityTypes.BARREL, false);
        assertWireEntry(wireDisabled.get(5), 0x22, 20, BlockEntityTypes.SIGN, true);
        assertWireEntry(wireDisabled.get(6), 0xE1, 72, BlockEntityTypes.FURNACE, false);

        // Case B: Feature enabled (enabled: true) + obfuscated recipient (modifyBlocks: true)
        setShieldEnabled(true);
        ClientboundLevelChunkWithLightPacket shieldedPacket = new ClientboundLevelChunkWithLightPacket(
            fixture.mainChunk, fixture.lighting, null, null, true
        );
        check(shieldedPacket.getExtraPackets().isEmpty(), "expected 0 extraPackets when shielded");
        List<WireBlockEntity> wireShielded = decodeWireBlockEntities(shieldedPacket.getChunkData(), registries);
        check(wireShielded.size() == 4, "expected exactly 4 unshielded block entities on wire, got " + wireShielded);
        assertWireEntry(wireShielded.get(0), 0x55, 20, BlockEntityTypes.CHEST, false);
        assertWireEntry(wireShielded.get(1), 0x77, 20, BlockEntityTypes.BARREL, false);
        assertWireEntry(wireShielded.get(2), 0x22, 20, BlockEntityTypes.SIGN, true);
        assertWireEntry(wireShielded.get(3), 0xE1, 72, BlockEntityTypes.FURNACE, false);

        // Case C: Feature enabled (enabled: true) + bypass recipient (modifyBlocks: false -> chunkPacketInfo == null)
        ClientboundLevelChunkWithLightPacket bypassPacket = new ClientboundLevelChunkWithLightPacket(
            fixture.mainChunk, fixture.lighting, null, null, false
        );
        List<WireBlockEntity> wireBypass = decodeWireBlockEntities(bypassPacket.getChunkData(), registries);
        check(wireBypass.size() == 7, "bypassed recipient must receive 100% (7) of block entities, got " + wireBypass.size());
        assertWireEntry(wireBypass.get(0), 0x37, 20, BlockEntityTypes.CHEST, false);
        assertWireEntry(wireBypass.get(1), 0xB4, -32, BlockEntityTypes.MOB_SPAWNER, true);
        assertWireEntry(wireBypass.get(2), 0x08, 16, BlockEntityTypes.VAULT, true);

        // Case D: Unloaded neighbor chunk on border must conservatively preserve border BlockEntity
        LevelChunk removedWest = fixture.level.chunks.remove(ChunkPos.pack(fixture.mainChunk.getPos().x() - 1, fixture.mainChunk.getPos().z()));
        try {
            ClientboundLevelChunkWithLightPacket unloadedBorderPacket = new ClientboundLevelChunkWithLightPacket(
                fixture.mainChunk, fixture.lighting, null, null, true
            );
            List<WireBlockEntity> wireUnloadedBorder = decodeWireBlockEntities(unloadedBorderPacket.getChunkData(), registries);
            check(wireUnloadedBorder.size() == 5, "border vault with unloaded neighbor chunk must be preserved, got " + wireUnloadedBorder);
            assertWireEntry(wireUnloadedBorder.get(0), 0x08, 16, BlockEntityTypes.VAULT, true);
        } finally {
            fixture.level.chunks.put(removedWest.getPos().pack(), removedWest);
        }
    }

    private static void verifyOverflowExtraPacketsFiltering(RegistryAccess registries) throws Exception {
        Fixture fixture = new Fixture(registries, 64);

        // Place 7 exposed chests so inline BLOCK_ENTITY_LIMIT (7) is completely filled by visible block entities.
        for (int i = 0; i < 7; i++) {
            BlockPos pos = fixture.posInMainChunk(1 + i * 2, 20, 2);
            fixture.setWorldBlock(pos.above(), Blocks.AIR.defaultBlockState());
            fixture.placeBlockEntity(new ChestBlockEntity(pos, Blocks.CHEST.defaultBlockState()));
        }

        // 8th BlockEntity (overflow > 7): buried Spawner enclosed by 6 STONE blocks -> must be absent from BOTH lists!
        BlockPos buriedOverflowPos = fixture.posInMainChunk(4, 10, 10);
        fixture.encloseWith(buriedOverflowPos, Blocks.STONE.defaultBlockState());
        SpawnerBlockEntity buriedOverflowSpawner = createZombieSpawner(fixture.level, buriedOverflowPos);
        fixture.placeBlockEntity(buriedOverflowSpawner);

        // 9th BlockEntity (overflow > 7): room-exposed Vault (UP = AIR) -> must remain in extraPackets!
        BlockPos exposedOverflowPos = fixture.posInMainChunk(10, 10, 10);
        fixture.encloseWith(exposedOverflowPos, Blocks.STONE.defaultBlockState());
        fixture.setWorldBlock(exposedOverflowPos.above(), Blocks.AIR.defaultBlockState());
        VaultBlockEntity exposedOverflowVault = new VaultBlockEntity(exposedOverflowPos, Blocks.VAULT.defaultBlockState());
        fixture.placeBlockEntity(exposedOverflowVault);

        // Disabled -> extraPackets has BOTH overflow packets (2 packets)
        setShieldEnabled(false);
        ClientboundLevelChunkWithLightPacket disabled = new ClientboundLevelChunkWithLightPacket(
            fixture.mainChunk, fixture.lighting, null, null, true
        );
        check(decodeWireBlockEntities(disabled.getChunkData(), registries).size() == 7, "expected 7 inline block entities when disabled");
        check(disabled.getExtraPackets().size() == 2, "expected 2 overflow extraPackets when disabled, got " + disabled.getExtraPackets().size());

        // Enabled + obfuscated -> buried overflow Spawner filtered from BOTH blockEntitiesData and extraPackets!
        setShieldEnabled(true);
        ClientboundLevelChunkWithLightPacket enabled = new ClientboundLevelChunkWithLightPacket(
            fixture.mainChunk, fixture.lighting, null, null, true
        );
        List<WireBlockEntity> inlineWire = decodeWireBlockEntities(enabled.getChunkData(), registries);
        check(inlineWire.size() == 7, "expected 7 visible inline block entities when enabled, got " + inlineWire.size());
        for (WireBlockEntity entry : inlineWire) {
            check(entry.type() == BlockEntityTypes.CHEST, "buried overflow spawner leaked into inline blockEntitiesData");
        }
        check(enabled.getExtraPackets().size() == 1, "buried overflow spawner must be filtered from extraPackets, got " + enabled.getExtraPackets());
        Packet<?> remainingExtra = enabled.getExtraPackets().getFirst();
        check(remainingExtra instanceof ClientboundBlockEntityDataPacket, "expected ClientboundBlockEntityDataPacket in extraPackets");
        ClientboundBlockEntityDataPacket wireExtra = roundTripCodec(
            ClientboundBlockEntityDataPacket.STREAM_CODEC, (ClientboundBlockEntityDataPacket) remainingExtra, registries
        );
        check(exposedOverflowPos.equals(wireExtra.getPos()), "unexpected extraPacket position: " + wireExtra.getPos());
        check(wireExtra.getType() == BlockEntityTypes.VAULT, "unexpected extraPacket type: " + wireExtra.getType());
    }

    private static void verifyRevealPacketOrderOnAdjacentBlockBreak(RegistryAccess registries) throws Exception {
        Fixture fixture = new Fixture(registries, 64);
        setShieldEnabled(true);

        // Place a buried Spawner at local (6, 24, 6), fully enclosed by 6 STONE blocks.
        BlockPos spawnerPos = fixture.posInMainChunk(6, 24, 6);
        fixture.encloseWith(spawnerPos, Blocks.STONE.defaultBlockState());
        SpawnerBlockEntity buriedSpawner = createZombieSpawner(fixture.level, spawnerPos);
        fixture.placeBlockEntity(buriedSpawner);

        // Confirm it is omitted from the initial obfuscated chunk packet.
        ClientboundLevelChunkWithLightPacket initialChunk = new ClientboundLevelChunkWithLightPacket(
            fixture.mainChunk, fixture.lighting, null, null, true
        );
        check(decodeWireBlockEntities(initialChunk.getChunkData(), registries).isEmpty(), "buried spawner must be hidden initially");

        // Subcase A: Same-section block break (east neighbor at (7, 24, 6) breaks STONE -> AIR).
        // Both (7, 24, 6) and (6, 24, 6) are in section Y=1 -> ChunkHolder emits ClientboundSectionBlocksUpdatePacket FIRST,
        // then ClientboundBlockEntityDataPacket SECOND.
        BlockPos eastWall = spawnerPos.east();
        fixture.recordedPackets.clear();
        fixture.simulateClientNotifiedBlockChange(eastWall, Blocks.STONE.defaultBlockState(), Blocks.AIR.defaultBlockState());
        fixture.chunkHolder.broadcastChanges(fixture.mainChunk);

        check(fixture.recordedPackets.size() == 2,
            "expected exactly 2 packets (section block update then BlockEntityData), got " + fixture.recordedPackets);
        check(fixture.recordedPackets.get(0) instanceof ClientboundSectionBlocksUpdatePacket,
            "first packet on same-section reveal must be ClientboundSectionBlocksUpdatePacket, got " + fixture.recordedPackets.get(0));
        check(fixture.recordedPackets.get(1) instanceof ClientboundBlockEntityDataPacket,
            "second packet on reveal must be ClientboundBlockEntityDataPacket, got " + fixture.recordedPackets.get(1));

        ClientboundSectionBlocksUpdatePacket wireMultiBlock = roundTripFriendlyCodec(
            ClientboundSectionBlocksUpdatePacket.STREAM_CODEC,
            (ClientboundSectionBlocksUpdatePacket) fixture.recordedPackets.get(0)
        );
        Map<BlockPos, BlockState> multiUpdates = new LinkedHashMap<>();
        wireMultiBlock.runUpdates((pos, state) -> multiUpdates.put(pos.immutable(), state));
        check(Blocks.AIR.defaultBlockState().equals(multiUpdates.get(eastWall)), "broken wall block missing from wire section update");
        check(Blocks.SPAWNER.defaultBlockState().equals(multiUpdates.get(spawnerPos)), "revealed spawner BlockState missing from wire section update");

        ClientboundBlockEntityDataPacket wireSpawnerData = roundTripCodec(
            ClientboundBlockEntityDataPacket.STREAM_CODEC,
            (ClientboundBlockEntityDataPacket) fixture.recordedPackets.get(1),
            registries
        );
        check(spawnerPos.equals(wireSpawnerData.getPos()), "revealed BlockEntityData pos mismatch: " + wireSpawnerData.getPos());
        check(wireSpawnerData.getType() == BlockEntityTypes.MOB_SPAWNER, "revealed BlockEntityData type mismatch: " + wireSpawnerData.getType());
        check(wireSpawnerData.getTag() != null && wireSpawnerData.getTag().toString().contains("minecraft:zombie"),
            "revealed BlockEntityData wire NBT missing zombie SpawnData: " + wireSpawnerData.getTag());

        // Subcase B: Cross-section single-block reveal in spawner's section (spawner at Y=16, broken stone below at Y=15 in section Y=0).
        // Spawner's section Y=1 has 1 changed block -> ChunkHolder emits ClientboundBlockUpdatePacket FIRST,
        // then ClientboundBlockEntityDataPacket SECOND.
        BlockPos boundarySpawnerPos = fixture.posInMainChunk(10, 16, 10);
        fixture.encloseWith(boundarySpawnerPos, Blocks.STONE.defaultBlockState());
        SpawnerBlockEntity boundarySpawner = createZombieSpawner(fixture.level, boundarySpawnerPos);
        fixture.placeBlockEntity(boundarySpawner);

        BlockPos belowWallInLowerSection = boundarySpawnerPos.below(); // Y=15 (section 0), spawner is Y=16 (section 1)
        fixture.recordedPackets.clear();
        fixture.simulateClientNotifiedBlockChange(belowWallInLowerSection, Blocks.STONE.defaultBlockState(), Blocks.AIR.defaultBlockState());
        fixture.chunkHolder.broadcastChanges(fixture.mainChunk);

        // Section 0 emits ClientboundBlockUpdatePacket(Y=15 -> AIR); Section 1 emits ClientboundBlockUpdatePacket(Y=16 -> SPAWNER)
        // immediately followed by ClientboundBlockEntityDataPacket(Y=16, MOB_SPAWNER).
        int spawnerBlockUpdateIdx = -1;
        int spawnerDataIdx = -1;
        for (int i = 0; i < fixture.recordedPackets.size(); i++) {
            Packet<?> pkt = fixture.recordedPackets.get(i);
            if (pkt instanceof ClientboundBlockUpdatePacket blockPkt) {
                ClientboundBlockUpdatePacket decoded = roundTripCodec(ClientboundBlockUpdatePacket.STREAM_CODEC, blockPkt, registries);
                if (boundarySpawnerPos.equals(decoded.getPos())) {
                    check(Blocks.SPAWNER.defaultBlockState().equals(decoded.getBlockState()), "unexpected revealed BlockState: " + decoded.getBlockState());
                    spawnerBlockUpdateIdx = i;
                }
            } else if (pkt instanceof ClientboundBlockEntityDataPacket dataPkt) {
                ClientboundBlockEntityDataPacket decoded = roundTripCodec(ClientboundBlockEntityDataPacket.STREAM_CODEC, dataPkt, registries);
                if (boundarySpawnerPos.equals(decoded.getPos())) {
                    check(decoded.getType() == BlockEntityTypes.MOB_SPAWNER, "unexpected revealed type: " + decoded.getType());
                    check(decoded.getTag() != null && decoded.getTag().toString().contains("minecraft:zombie"), "missing revealed NBT");
                    spawnerDataIdx = i;
                }
            }
        }
        check(spawnerBlockUpdateIdx >= 0 && spawnerDataIdx == spawnerBlockUpdateIdx + 1,
            "ClientboundBlockUpdatePacket must immediately precede ClientboundBlockEntityDataPacket, packets=" + fixture.recordedPackets);

        // Subcase C: Solid-to-solid replacement (STONE -> COBBLESTONE) must NOT reveal buried BlockEntity.
        BlockPos westWall = boundarySpawnerPos.west();
        fixture.recordedPackets.clear();
        BlockEntityShield.onBlockChange(fixture.level, westWall, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        fixture.chunkHolder.broadcastChanges(fixture.mainChunk);
        check(fixture.recordedPackets.isEmpty(), "solid-to-solid change must not emit reveal packets: " + fixture.recordedPackets);
    }

    private static SpawnerBlockEntity createZombieSpawner(ServerLevel level, BlockPos pos) {
        SpawnerBlockEntity spawner = new SpawnerBlockEntity(pos, Blocks.SPAWNER.defaultBlockState());
        spawner.setLevel(level);
        spawner.getSpawner().setEntityId(EntityTypes.ZOMBIE, null, RandomSource.create(12345L), pos);
        return spawner;
    }

    private static List<WireBlockEntity> decodeWireBlockEntities(ClientboundLevelChunkPacketData packetData, RegistryAccess registries) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            packetData.write(buf);

            // 1. Skip heightmaps map (VarInt size -> [VarInt enumId, VarInt longArrayLen, long * len])
            int heightmapCount = buf.readVarInt();
            for (int i = 0; i < heightmapCount; i++) {
                buf.readVarInt();
                int longs = buf.readVarInt();
                buf.skipBytes(longs * Long.BYTES);
            }

            // 2. Skip raw section bytes
            int sectionBytes = buf.readVarInt();
            check(sectionBytes > 0, "expected non-empty serialized section byte array");
            buf.skipBytes(sectionBytes);

            // 3. Read wire BlockEntityInfo list: VarInt count -> [byte packedXZ, short y, VarInt typeId, NBT tag]
            int count = buf.readVarInt();
            List<WireBlockEntity> list = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                int packedXZ = buf.readUnsignedByte();
                int y = buf.readShort();
                int typeId = buf.readVarInt();
                BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.byId(typeId);
                check(type != null, "unknown wire BlockEntityType id: " + typeId);
                CompoundTag tag = buf.readNbt();
                list.add(new WireBlockEntity(packedXZ, y, typeId, type, tag));
            }

            check(buf.readableBytes() == 0, "unread trailing bytes in ClientboundLevelChunkPacketData wire buffer: " + buf.readableBytes());
            return list;
        } finally {
            buf.release();
        }
    }

    private static void assertWireEntry(WireBlockEntity actual, int expectedPackedXZ, int expectedY, BlockEntityType<?> expectedType, boolean expectNonNullTag) {
        check(actual.packedXZ() == expectedPackedXZ,
            "packedXZ mismatch: expected 0x" + Integer.toHexString(expectedPackedXZ) + " got 0x" + Integer.toHexString(actual.packedXZ()));
        check(actual.y() == expectedY, "y mismatch: expected " + expectedY + " got " + actual.y());
        check(actual.type() == expectedType, "type mismatch: expected " + expectedType + " got " + actual.type());
        int expectedTypeId = BuiltInRegistries.BLOCK_ENTITY_TYPE.getId(expectedType);
        check(actual.rawTypeId() == expectedTypeId, "rawTypeId mismatch: expected " + expectedTypeId + " got " + actual.rawTypeId());
        if (expectNonNullTag) {
            check(actual.tag() != null && !actual.tag().isEmpty(), "expected non-empty wire NBT tag for " + actual);
        } else {
            check(actual.tag() == null, "expected null wire NBT tag for empty update tag, got " + actual.tag());
        }
    }

    private static <T> T roundTripCodec(
        net.minecraft.network.codec.StreamCodec<? super RegistryFriendlyByteBuf, T> codec, T packet, RegistryAccess registries
    ) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            codec.encode(buf, packet);
            T decoded = codec.decode(buf);
            check(buf.readableBytes() == 0, "trailing bytes after packet decode: " + buf.readableBytes());
            return decoded;
        } finally {
            buf.release();
        }
    }

    private static <T> T roundTripFriendlyCodec(
        net.minecraft.network.codec.StreamCodec<? super FriendlyByteBuf, T> codec, T packet
    ) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            codec.encode(buf, packet);
            T decoded = codec.decode(buf);
            check(buf.readableBytes() == 0, "trailing bytes after friendly packet decode: " + buf.readableBytes());
            return decoded;
        } finally {
            buf.release();
        }
    }

    private static void resetConfigToShippedDefaults() throws Exception {
        Files.createDirectories(CONFIG_FILE.toPath().getParent());
        try (var in = UlyxConfig.class.getResourceAsStream("/configurations/ulyxspigot.yml")) {
            Files.copy(Objects.requireNonNull(in, "missing bundled ulyxspigot.yml"), CONFIG_FILE.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        UlyxConfig.reload();
    }

    private static void setShieldEnabled(boolean enabled) throws Exception {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(CONFIG_FILE);
        yaml.set("anti-xray.block-entities.enabled", enabled);
        yaml.save(CONFIG_FILE);
        UlyxConfig.reload();
        check(UlyxConfig.isAntiXrayBlockEntitiesEnabled() == enabled, "failed to toggle anti-xray.block-entities.enabled");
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

    private record WireBlockEntity(int packedXZ, int y, int rawTypeId, BlockEntityType<?> type, CompoundTag tag) {}

    private static final class Fixture {
        final Unsafe unsafe;
        final TestServerLevel level;
        final LevelChunk mainChunk;
        final TestChunkHolder chunkHolder;
        final LevelLightEngine lighting;
        final List<Packet<?>> recordedPackets = new ArrayList<>();
        final Holder<Biome> defaultBiome;
        final IdMapper<Holder<Biome>> biomeIds;

        Fixture(RegistryAccess registries, int maxBlockHeight) throws ReflectiveOperationException {
            this.unsafe = (Unsafe) field(Unsafe.class, "theUnsafe").get(null);
            this.biomeIds = new IdMapper<>();
            this.defaultBiome = Holder.direct(new Biome.BiomeBuilder()
                .temperature(0.5F)
                .downfall(0.5F)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3F76E4).build())
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .mobSpawnSettings(MobSpawnSettings.EMPTY)
                .build());
            this.biomeIds.add(this.defaultBiome);

            this.level = (TestServerLevel) this.unsafe.allocateInstance(TestServerLevel.class);
            this.level.chunks = new Long2ObjectOpenHashMap<>();
            field(Level.class, "registryAccess").set(this.level, registries);
            field(Level.class, "minY").setInt(this.level, -64);
            field(Level.class, "height").setInt(this.level, 384);
            field(Level.class, "maxY").setInt(this.level, 319);
            field(Level.class, "minSectionY").setInt(this.level, -4);
            field(Level.class, "maxSectionY").setInt(this.level, 19);
            field(Level.class, "sectionsCount").setInt(this.level, 24);

            // Configure Paper WorldConfiguration.anticheat.antiXray.maxBlockHeight and active controller
            WorldConfiguration worldConfig = (WorldConfiguration) this.unsafe.allocateInstance(WorldConfiguration.class);
            WorldConfiguration.Anticheat anticheat = (WorldConfiguration.Anticheat) this.unsafe.allocateInstance(WorldConfiguration.Anticheat.class);
            WorldConfiguration.Anticheat.AntiXray antiXray =
                (WorldConfiguration.Anticheat.AntiXray) this.unsafe.allocateInstance(WorldConfiguration.Anticheat.AntiXray.class);
            antiXray.enabled = true;
            antiXray.maxBlockHeight = maxBlockHeight;
            antiXray.lavaObscures = false;
            anticheat.antiXray = antiXray;
            worldConfig.anticheat = anticheat;
            field(Level.class, "paperConfig").set(this.level, worldConfig);
            field(Level.class, "chunkPacketBlockController").set(this.level, new ActiveAntiXrayController());

            this.lighting = new LevelLightEngine(new LightChunkGetter() {
                @Override
                public LightChunk getChunkForLighting(int x, int z) {
                    return null;
                }

                @Override
                public EmptyBlockGetter getLevel() {
                    return EmptyBlockGetter.INSTANCE;
                }
            }, false, false) {
                @Override
                public LayerLightEventListener getLayerListener(LightLayer layer) {
                    return LayerLightEventListener.DummyLightLayerEventListener.INSTANCE;
                }
            };

            ChunkPos mainPos = new ChunkPos(2, -3);
            this.mainChunk = createChunk(mainPos);
            // Populate all 4 immediate neighbor chunks so border enclosure checks run realistically.
            createChunk(new ChunkPos(mainPos.x() - 1, mainPos.z()));
            createChunk(new ChunkPos(mainPos.x() + 1, mainPos.z()));
            createChunk(new ChunkPos(mainPos.x(), mainPos.z() - 1));
            createChunk(new ChunkPos(mainPos.x(), mainPos.z() + 1));

            this.chunkHolder = new TestChunkHolder(mainPos, LevelHeightAccessor.create(-64, 384), this.lighting, this.mainChunk);
            TestServerChunkCache chunkCache = (TestServerChunkCache) this.unsafe.allocateInstance(TestServerChunkCache.class);
            chunkCache.holder = this.chunkHolder;
            this.level.testChunkCache = chunkCache;

            ServerPlayer watcher = (ServerPlayer) this.unsafe.allocateInstance(ServerPlayer.class);
            RecordingPacketListener listener = (RecordingPacketListener) this.unsafe.allocateInstance(RecordingPacketListener.class);
            listener.sink = this.recordedPackets;
            watcher.connection = listener;
            this.chunkHolder.moonrise$addReceivedChunk(watcher);
        }

        private LevelChunk createChunk(ChunkPos pos) throws ReflectiveOperationException {
            LevelChunk chunk = (LevelChunk) this.unsafe.allocateInstance(LevelChunk.class);
            field(LevelChunk.class, "level").set(chunk, this.level);
            field(ChunkAccess.class, "chunkPos").set(chunk, pos);
            field(ChunkAccess.class, "levelHeightAccessor").set(chunk, LevelHeightAccessor.create(-64, 384));
            field(LevelChunk.class, "minSection").setInt(chunk, -4);

            LevelChunkSection[] sections = new LevelChunkSection[24];
            for (int i = 0; i < sections.length; i++) {
                sections[i] = new LevelChunkSection(
                    new PalettedContainer<>(Blocks.AIR.defaultBlockState(), Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY)),
                    new PalettedContainer<>(this.defaultBiome, Strategy.createForBiomes(this.biomeIds))
                );
            }
            field(ChunkAccess.class, "sections").set(chunk, sections);

            Heightmap hm = new Heightmap(chunk, Heightmap.Types.MOTION_BLOCKING);
            EnumMap<Heightmap.Types, Heightmap> heightmaps = new EnumMap<>(Heightmap.Types.class);
            heightmaps.put(Heightmap.Types.MOTION_BLOCKING, hm);
            field(ChunkAccess.class, "heightmaps").set(chunk, heightmaps);
            field(ChunkAccess.class, "blockEntities").set(chunk, new LinkedHashMap<BlockPos, BlockEntity>());

            this.level.chunks.put(pos.pack(), chunk);
            return chunk;
        }

        BlockPos posInMainChunk(int localX, int y, int localZ) {
            return new BlockPos(this.mainChunk.getPos().getMinBlockX() + localX, y, this.mainChunk.getPos().getMinBlockZ() + localZ);
        }

        void setWorldBlock(BlockPos pos, BlockState state) {
            LevelChunk chunk = Objects.requireNonNull(this.level.getChunkIfLoaded(pos.getX() >> 4, pos.getZ() >> 4),
                "missing chunk for " + pos);
            LevelChunkSection section = chunk.getSections()[chunk.getSectionIndex(pos.getY())];
            section.setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state);
        }

        void encloseWith(BlockPos center, BlockState wallState) {
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                setWorldBlock(center.relative(dir), wallState);
            }
        }

        void placeBlockEntity(BlockEntity blockEntity) {
            BlockPos pos = blockEntity.getBlockPos();
            setWorldBlock(pos, blockEntity.getBlockState());
            blockEntity.setLevel(this.level);
            LevelChunk chunk = Objects.requireNonNull(this.level.getChunkIfLoaded(pos.getX() >> 4, pos.getZ() >> 4));
            chunk.getBlockEntities().put(pos, blockEntity);
        }

        void simulateClientNotifiedBlockChange(BlockPos pos, BlockState oldState, BlockState newState) {
            setWorldBlock(pos, newState);
            this.level.getChunkSource().blockChanged(pos);
            BlockEntityShield.onBlockChange(this.level, pos, oldState, newState);
        }
    }

    private static final class ActiveAntiXrayController extends ChunkPacketBlockController {
        @Override
        public boolean shouldModify(ServerPlayer player, LevelChunk chunk) {
            return true;
        }

        @Override
        public ChunkPacketInfo<BlockState> getChunkPacketInfo(ClientboundLevelChunkWithLightPacket chunkPacket, LevelChunk chunk) {
            return new ChunkPacketInfo<>(chunkPacket, chunk);
        }
    }

    private static final class TestServerLevel extends ServerLevel {
        Long2ObjectOpenHashMap<LevelChunk> chunks;
        TestServerChunkCache testChunkCache;

        private TestServerLevel() {
            super(null, null, null, null, null, null, false, 0L, List.of(), false, null, null, null, null, null, null);
        }

        @Override
        public LevelChunk getChunkIfLoaded(int x, int z) {
            return this.chunks.get(ChunkPos.pack(x, z));
        }

        @Override
        public ServerChunkCache getChunkSource() {
            return this.testChunkCache;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            LevelChunk chunk = getChunkIfLoaded(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null || chunk.isOutsideBuildHeight(pos.getY())) {
                return Blocks.AIR.defaultBlockState();
            }
            return chunk.getSections()[chunk.getSectionIndex(pos.getY())].getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            LevelChunk chunk = getChunkIfLoaded(pos.getX() >> 4, pos.getZ() >> 4);
            return chunk == null ? null : chunk.getBlockEntities().get(pos);
        }
    }

    private static final class TestServerChunkCache extends ServerChunkCache {
        TestChunkHolder holder;

        private TestServerChunkCache() {
            super(null, null, null, null, null, null, 0, 0, false, null, null, null);
        }

        @Override
        public void blockChanged(BlockPos pos) {
            if ((pos.getX() >> 4) == this.holder.getPos().x() && (pos.getZ() >> 4) == this.holder.getPos().z()) {
                this.holder.blockChanged(pos);
            }
        }
    }

    private static final class TestChunkHolder extends ChunkHolder {
        private final LevelChunk chunk;

        TestChunkHolder(ChunkPos pos, LevelHeightAccessor heightAccessor, LevelLightEngine lightEngine, LevelChunk chunk) {
            super(pos, 0, heightAccessor, lightEngine, (p, l, t, c) -> {}, (p, edge) -> List.of());
            this.chunk = chunk;
        }

        @Override
        public LevelChunk getChunkToSend() {
            return this.chunk;
        }
    }

    private static final class RecordingPacketListener extends ServerGamePacketListenerImpl {
        List<Packet<?>> sink;

        private RecordingPacketListener() {
            super(null, null, null, null);
        }

        @Override
        public void send(Packet<?> packet) {
            this.sink.add(packet);
        }
    }
}
