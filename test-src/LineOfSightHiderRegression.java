package org.ulyxspigot.ulyxspigot.antixray;

import io.netty.buffer.Unpooled;
import java.io.File;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

/**
 * Comprehensive regression and microbenchmark suite for experimental
 * {@code anti-xray.line-of-sight} ({@link LineOfSightHider}, {@link VoxelRayCaster},
 * and {@link ImmutableOcclusionVolume}).
 */
public final class LineOfSightHiderRegression {
    private static List<Block> defaultHiddenBlocks() {
        return List.of(
            Blocks.DIAMOND_ORE,
            Blocks.DEEPSLATE_DIAMOND_ORE,
            Blocks.GOLD_ORE,
            Blocks.DEEPSLATE_GOLD_ORE,
            Blocks.IRON_ORE,
            Blocks.DEEPSLATE_IRON_ORE,
            Blocks.EMERALD_ORE,
            Blocks.DEEPSLATE_EMERALD_ORE,
            Blocks.REDSTONE_ORE,
            Blocks.DEEPSLATE_REDSTONE_ORE,
            Blocks.NETHER_GOLD_ORE,
            Blocks.NETHER_QUARTZ_ORE,
            Blocks.ANCIENT_DEBRIS,
            Blocks.CHEST,
            Blocks.ENDER_CHEST
        );
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        try {
            verifyZeroWorldReferencesInSnapshots();
            verifyConfigDefaultsAndLiveReload();
            verifyBlockOcclusionClassification();
            verifyCoordinatePackingBijection();
            verify3dDdaGeometryAndCornerRays();
            verifySectionSnapshotParityAndHeightBounds();
            verifyWireLevelBlockUpdatePackets();
            verifyRaceConditionsWallBrokenAndOreChanged();
            verifyFailOpenBudgetTimeoutDriftPermissionAndDimension();
            runMultiBotMicrobenchmark();
        } finally {
            LineOfSightHider.shutdown();
        }
        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8)
            .println("PASS: LineOfSightHider 3D DDA geometry, wire packets, race safety, fail-open and 1/10/30-bot benchmark");
    }

    private static void verifyZeroWorldReferencesInSnapshots() {
        for (Class<?> snapshotType : List.of(ImmutableOcclusionVolume.class, VoxelRayCaster.RayCastResult.class)) {
            for (Field field : snapshotType.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                Class<?> type = field.getType();
                boolean safe = type.isPrimitive() || (type.isArray() && type.getComponentType().isPrimitive());
                check(safe, snapshotType.getSimpleName() + "." + field.getName() + " leaked non-primitive reference type: " + type.getName());
            }
        }
        System.out.println("PASS: ImmutableOcclusionVolume and RayCastResult hold strictly primitive data (zero chunk/world refs)");
    }

    private static void verifyConfigDefaultsAndLiveReload() throws Exception {
        YamlConfiguration shipped;
        try (var in = Objects.requireNonNull(UlyxConfig.class.getResourceAsStream("/configurations/ulyxspigot.yml"))) {
            shipped = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        check(!shipped.getBoolean("anti-xray.line-of-sight.enabled", true), "shipped anti-xray.line-of-sight.enabled must default to false");
        check(shipped.getInt("anti-xray.line-of-sight.radius", -1) == 48, "shipped radius must default to 48");
        check(shipped.getInt("anti-xray.line-of-sight.max-micros-per-tick", -1) == 250, "shipped max-micros-per-tick must default to 250");
        check(shipped.getInt("anti-xray.line-of-sight.rays-per-block", -1) == 4, "shipped rays-per-block must default to 4");

        Path ulyxFile = Path.of("ulyxspigot/ulyxspigot.yml");
        Files.createDirectories(ulyxFile.getParent());
        if (Files.isRegularFile(ulyxFile)) {
            YamlConfiguration existing = YamlConfiguration.loadConfiguration(ulyxFile.toFile());
            existing.set("anti-xray", null);
            existing.save(ulyxFile.toFile());
        }
        UlyxConfig.reload();
        check(!UlyxConfig.isAntiXrayLineOfSightEnabled(), "default runtime enabled must be false");
        check(UlyxConfig.getAntiXrayLineOfSightRadius() == 48, "default runtime radius must be 48");
        check(UlyxConfig.getAntiXrayLineOfSightMaxMicrosPerTick() == 250, "default runtime max-micros-per-tick must be 250");
        check(UlyxConfig.getAntiXrayLineOfSightRaysPerBlock() == 4, "default runtime rays-per-block must be 4");
        check(!LineOfSightHider.isWorkerRunning(), "worker must not run when disabled");

        File file = ulyxFile.toFile();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        yaml.set("anti-xray.line-of-sight.enabled", true);
        yaml.set("anti-xray.line-of-sight.radius", 120); // clamped to 64
        yaml.set("anti-xray.line-of-sight.max-micros-per-tick", 300);
        yaml.set("anti-xray.line-of-sight.rays-per-block", 99); // clamped to 14
        yaml.save(file);
        UlyxConfig.reload();
        check(UlyxConfig.isAntiXrayLineOfSightEnabled(), "reload enabled=true");
        check(UlyxConfig.getAntiXrayLineOfSightRadius() == 64, "radius must clamp to max 64");
        check(UlyxConfig.getAntiXrayLineOfSightMaxMicrosPerTick() == 300, "reload max-micros-per-tick=300");
        check(UlyxConfig.getAntiXrayLineOfSightRaysPerBlock() == 14, "rays-per-block must clamp to max 14");
        check(LineOfSightHider.isWorkerRunning(), "worker pool must start when enabled");

        yaml.set("anti-xray.line-of-sight.enabled", false);
        yaml.set("anti-xray.line-of-sight.radius", 48);
        yaml.set("anti-xray.line-of-sight.max-micros-per-tick", 250);
        yaml.set("anti-xray.line-of-sight.rays-per-block", 4);
        yaml.save(file);
        UlyxConfig.reload();
        check(!UlyxConfig.isAntiXrayLineOfSightEnabled() && !LineOfSightHider.isWorkerRunning(), "reload enabled=false stops worker");
        System.out.println("PASS: ulyxspigot.yml anti-xray.line-of-sight defaults, bounds clamping and live reload");
    }

    private static void verifyBlockOcclusionClassification() {
        // Opaque full-cube blocks MUST occlude rays.
        List<BlockState> mustOcclude = List.of(
            Blocks.STONE.defaultBlockState(),
            Blocks.DEEPSLATE.defaultBlockState(),
            Blocks.COBBLESTONE.defaultBlockState(),
            Blocks.NETHERRACK.defaultBlockState(),
            Blocks.END_STONE.defaultBlockState(),
            Blocks.OBSIDIAN.defaultBlockState(),
            Blocks.DIAMOND_ORE.defaultBlockState(),
            Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState(),
            Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE)
        );
        for (BlockState state : mustOcclude) {
            check(LineOfSightHider.isFullOpaqueOccluder(state), "Expected full-cube occluder: " + state);
        }

        // Transparent, translucent, fluid, partial-shape, and gap blocks MUST NEVER occlude rays.
        List<BlockState> mustNotOcclude = List.of(
            Blocks.AIR.defaultBlockState(),
            Blocks.CAVE_AIR.defaultBlockState(),
            Blocks.GLASS.defaultBlockState(),
            Blocks.STAINED_GLASS.white().defaultBlockState(),
            Blocks.TINTED_GLASS.defaultBlockState(),
            Blocks.ICE.defaultBlockState(),
            Blocks.OAK_LEAVES.defaultBlockState(),
            Blocks.CHERRY_LEAVES.defaultBlockState(),
            Blocks.MANGROVE_ROOTS.defaultBlockState(),
            Blocks.WATER.defaultBlockState(),
            Blocks.LAVA.defaultBlockState(),
            Blocks.OAK_FENCE.defaultBlockState(),
            Blocks.COBBLESTONE_WALL.defaultBlockState(),
            Blocks.IRON_BARS.defaultBlockState(),
            Blocks.GLASS_PANE.defaultBlockState(),
            Blocks.TORCH.defaultBlockState(),
            Blocks.LANTERN.defaultBlockState(),
            Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM),
            Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP),
            Blocks.STONE_STAIRS.defaultBlockState(),
            Blocks.CHEST.defaultBlockState(),
            Blocks.ENDER_CHEST.defaultBlockState(),
            Blocks.SHULKER_BOX.defaultBlockState(),
            Blocks.SPAWNER.defaultBlockState(),
            Blocks.BARRIER.defaultBlockState(),
            Blocks.FARMLAND.defaultBlockState(),
            Blocks.DIRT_PATH.defaultBlockState(),
            Blocks.SLIME_BLOCK.defaultBlockState(),
            Blocks.HONEY_BLOCK.defaultBlockState()
        );
        for (BlockState state : mustNotOcclude) {
            check(!LineOfSightHider.isFullOpaqueOccluder(state), "Block with sight gaps must NEVER occlude: " + state);
        }
        System.out.println("PASS: 1.21.11 BlockState occlusion table (opaque full cubes vs glass/leaves/water/fences/torches/slabs/stairs)");
    }

    private static void verifyCoordinatePackingBijection() {
        int[][] worldSamples = {
            {0, 0, 0},
            {1, -64, -1},
            {-29_999_984, -64, 29_999_984},
            {29_999_984, 319, -29_999_984},
            {-12345, -17, 54321}
        };
        for (int[] c : worldSamples) {
            long packed = ImmutableOcclusionVolume.packWorldPos(c[0], c[1], c[2]);
            check(ImmutableOcclusionVolume.unpackWorldX(packed) == c[0]
                && ImmutableOcclusionVolume.unpackWorldY(packed) == c[1]
                && ImmutableOcclusionVolume.unpackWorldZ(packed) == c[2],
                "World coordinate pack/unpack mismatch for " + Arrays.toString(c));
        }
        int[][] localSamples = {{0, 0, 0}, {130, 383, 130}, {65, 192, 99}};
        for (int[] c : localSamples) {
            int packed = ImmutableOcclusionVolume.packLocal(c[0], c[1], c[2]);
            check(ImmutableOcclusionVolume.unpackLocalX(packed) == c[0]
                && ImmutableOcclusionVolume.unpackLocalY(packed) == c[1]
                && ImmutableOcclusionVolume.unpackLocalZ(packed) == c[2],
                "Local coordinate pack/unpack mismatch for " + Arrays.toString(c));
        }
    }

    private static void verify3dDdaGeometryAndCornerRays() {
        int diamondId = Block.getId(Blocks.DIAMOND_ORE.defaultBlockState());

        // 1. Solid stone wall between eye (0.5, 10.62, 0.5) and ore (6, 10, 0) -> OCCLUDED.
        var solidWall = new ImmutableOcclusionVolume.Builder(1L, -4, 6, -4, 16, 10, 10, 0.5, 10.62, 0.5, 16);
        for (int y = 8; y <= 13; y++) {
            for (int z = -2; z <= 2; z++) {
                solidWall.setOccluderWorld(3, y, z);
            }
        }
        solidWall.setOccluderWorld(6, 10, 0);
        solidWall.addCandidateWorld(6, 10, 0, diamondId);
        ImmutableOcclusionVolume solidVol = solidWall.build(true);
        check(solidVol.candidateCount() == 1, "Air-exposed ore behind wall must be a candidate");
        check(!VoxelRayCaster.hasLineOfSight(solidVol, 0.5, 10.62, 0.5, 6, 10, 0, 4),
            "Solid stone wall must occlude ore");
        VoxelRayCaster.RayCastResult solidRes = VoxelRayCaster.evaluate(solidVol, 4);
        check(solidRes.isOccluded(0), "evaluate() must mark ore behind solid wall as occluded");
        check(solidRes.blockerOffsetEnd(0) > solidRes.blockerOffsetStart(0), "occluded ore must record blocking wall voxels");

        // 2. Open tunnel (including narrow 1x1 poke-hole framed by stone walls) -> VISIBLE.
        var pinhole = new ImmutableOcclusionVolume.Builder(2L, -4, 6, -4, 16, 10, 10, 0.5, 10.5, 0.5, 16);
        for (int x = 1; x <= 5; x++) {
            for (int y = 9; y <= 11; y++) {
                for (int z = -1; z <= 1; z++) {
                    if (y == 10 && z == 0) {
                        continue; // 1x1 open shaft straight to (6, 10, 0)
                    }
                    pinhole.setOccluderWorld(x, y, z);
                }
            }
        }
        pinhole.setOccluderWorld(6, 10, 0);
        pinhole.addCandidateWorld(6, 10, 0, diamondId);
        ImmutableOcclusionVolume pinholeVol = pinhole.build(true);
        check(VoxelRayCaster.hasLineOfSight(pinholeVol, 0.5, 10.5, 0.5, 6, 10, 0, 4),
            "1x1 open tunnel must reveal ore at end of shaft");

        // 3. Glass / slab / water / leaves / fence / torch between eye and ore -> VISIBLE.
        TestSectionWorld gapWorld = new TestSectionWorld(-2, 2, -2, 2, -64, 127);
        // Carve tunnel x=0..8, y=10..11, z=-1..1 inside solid stone
        gapWorld.fillBox(-4, 7, -4, 12, 14, 4, Blocks.STONE.defaultBlockState());
        gapWorld.fillBox(0, 10, -1, 8, 11, 1, Blocks.CAVE_AIR.defaultBlockState());
        gapWorld.setBlock(8, 10, 0, Blocks.DIAMOND_ORE.defaultBlockState());

        List<BlockState> nonBlockingBarriers = List.of(
            Blocks.GLASS.defaultBlockState(),
            Blocks.TINTED_GLASS.defaultBlockState(),
            Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM),
            Blocks.STONE_STAIRS.defaultBlockState(),
            Blocks.WATER.defaultBlockState(),
            Blocks.OAK_LEAVES.defaultBlockState(),
            Blocks.OAK_FENCE.defaultBlockState(),
            Blocks.TORCH.defaultBlockState()
        );
        LineOfSightHider.HiddenBlocksTable hiddenTable = LineOfSightHider.hiddenBlocksTableFor(defaultHiddenBlocks());
        for (BlockState barrier : nonBlockingBarriers) {
            gapWorld.fillBox(4, 10, -1, 4, 11, 1, barrier);
            boolean[] exceeded = new boolean[1];
            ImmutableOcclusionVolume vol = gapWorld.capture(3L, 0.5, 10.62, 0.5, 24, 64, hiddenTable, 50_000_000L, System::nanoTime, exceeded);
            check(!exceeded[0] && vol != null, "Snapshot must succeed");
            check(VoxelRayCaster.hasLineOfSight(vol, 0.5, 10.62, 0.5, 8, 10, 0, 4),
                "Ore behind non-occluding block " + barrier + " MUST remain visible");
        }

        // Replace barrier with opaque DOUBLE stone slab -> now OCCLUDED!
        gapWorld.fillBox(4, 10, -1, 4, 11, 1, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE));
        boolean[] exceeded = new boolean[1];
        ImmutableOcclusionVolume doubleSlabVol = gapWorld.capture(4L, 0.5, 10.62, 0.5, 24, 64, hiddenTable, 50_000_000L, System::nanoTime, exceeded);
        check(!exceeded[0] && doubleSlabVol != null, "Double-slab snapshot must succeed");
        check(!VoxelRayCaster.hasLineOfSight(doubleSlabVol, 0.5, 10.62, 0.5, 8, 10, 0, 4),
            "Full opaque double stone slab wall MUST occlude ore");

        // 4. Diagonal cave corner peeking: wall z=2 spans x=-2..1 (opening at x>=2), ore recessed at (1, 10, 3).
        //    From (2.3, 10.62, 1.5), single face-center ray (rays=1) hits corner pillar (1, 10, 2),
        //    whereas 4-ray silhouette check sees the exposed +X face of (1, 10, 3) through the doorway!
        var cornerBuilder = new ImmutableOcclusionVolume.Builder(5L, -4, 8, -4, 14, 8, 14, 2.3, 10.62, 1.5, 16);
        for (int y = 9; y <= 12; y++) {
            for (int wx = -2; wx <= 1; wx++) {
                cornerBuilder.setOccluderWorld(wx, y, 2);
            }
        }
        cornerBuilder.setOccluderWorld(1, 10, 3);
        cornerBuilder.addCandidateWorld(1, 10, 3, diamondId);
        ImmutableOcclusionVolume cornerVol = cornerBuilder.build(true);
        check(!VoxelRayCaster.hasLineOfSight(cornerVol, 2.3, 10.62, 1.5, 1, 10, 3, 1),
            "Single face-center ray from (2.3, 10.62, 1.5) should hit corner wall (1, 10, 2)");
        check(VoxelRayCaster.hasLineOfSight(cornerVol, 2.3, 10.62, 1.5, 1, 10, 3, 4),
            "4-ray silhouette check MUST reveal ore peeking past diagonal cave corner");
        check(!VoxelRayCaster.hasLineOfSight(cornerVol, -0.5, 10.62, 0.5, 1, 10, 3, 4),
            "Stepping behind the wall (-0.5, 10.62, 0.5) must fully occlude all 4 rays");

        // 5. Closed diagonal 2-pillar stone seam [(1, y, 0) + (0, y, 1)] must NOT leak diagonal rays!
        var closedSeam = new ImmutableOcclusionVolume.Builder(6L, -2, 8, -2, 10, 8, 10, 0.2, 10.5, 0.2, 12);
        for (int y = 8; y <= 13; y++) {
            closedSeam.setOccluderWorld(1, y, 0);
            closedSeam.setOccluderWorld(0, y, 1);
            closedSeam.setOccluderWorld(2, y, -1);
            closedSeam.setOccluderWorld(-1, y, 2);
        }
        closedSeam.setOccluderWorld(3, 10, 3);
        closedSeam.addCandidateWorld(3, 10, 3, diamondId);
        ImmutableOcclusionVolume seamVol = closedSeam.build(true);
        check(!VoxelRayCaster.hasLineOfSight(seamVol, 0.2, 10.5, 0.2, 3, 10, 3, 8),
            "Closed diagonal stone wall seam [(1,0)+(0,1)] must never leak diagonal rays");

        System.out.println("PASS: 3D Amanatides-Woo DDA geometry (solid wall, 1x1 tunnel, glass/slab/water, diagonal corner rays, closed seam)");
    }

    private static void verifySectionSnapshotParityAndHeightBounds() {
        TestSectionWorld world = new TestSectionWorld(-3, 3, -3, 3, -64, 127);
        // Solid underground from Y=-64..63 so multiple sections are 100% ALL_OCCLUDERS
        world.fillBox(-40, -48, -40, 40, 63, 40, Blocks.STONE.defaultBlockState());
        world.fillBox(-40, -48, -40, 40, -1, 40, Blocks.DEEPSLATE.defaultBlockState());

        // Buried ores completely surrounded by 6 solid blocks (must NOT be in candidates)
        world.setBlock(10, -20, 10, Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());
        world.setBlock(-12, 20, 8, Blocks.DIAMOND_ORE.defaultBlockState());

        // Carve a cave chamber at (5..12, -10..-6, 5..12) and place exposed ores on walls and across section boundary Y=0/-1
        world.fillBox(5, -10, 5, 12, -6, 12, Blocks.CAVE_AIR.defaultBlockState());
        world.setBlock(4, -8, 8, Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState()); // exposed on -X section face!
        world.setBlock(13, -8, 8, Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState());

        // Carve a vertical shaft across section boundary Y=-1..2 and place ore at Y=-1 and Y=0
        world.fillBox(-3, -2, -3, -1, 3, -1, Blocks.CAVE_AIR.defaultBlockState());
        world.setBlock(-4, -1, -2, Blocks.DEEPSLATE_IRON_ORE.defaultBlockState());
        world.setBlock(-4, 0, -2, Blocks.IRON_ORE.defaultBlockState());

        // Ore exposed ONLY to a GLASS block (must STILL be treated as exposed candidate!)
        world.setBlock(18, 12, 18, Blocks.GLASS.defaultBlockState());
        world.setBlock(19, 12, 18, Blocks.EMERALD_ORE.defaultBlockState());

        // Exposed ore ABOVE maxBlockHeight (Y = 64 >= 64 -> must be ignored!)
        world.setBlock(2, 64, 2, Blocks.DIAMOND_ORE.defaultBlockState());
        // Exposed ore OUTSIDE radius (distance > 32 -> must be ignored!)
        world.fillBox(35, 10, 0, 36, 11, 1, Blocks.CAVE_AIR.defaultBlockState());
        world.setBlock(37, 10, 0, Blocks.DIAMOND_ORE.defaultBlockState());

        LineOfSightHider.HiddenBlocksTable hiddenTable = LineOfSightHider.hiddenBlocksTableFor(defaultHiddenBlocks());
        boolean[] exceeded = new boolean[1];
        double eyeX = 0.5;
        double eyeY = 1.62;
        double eyeZ = 0.5;
        int radius = 32;
        ImmutableOcclusionVolume volume = world.capture(10L, eyeX, eyeY, eyeZ, radius, 64, hiddenTable, 100_000_000L, System::nanoTime, exceeded);
        check(!exceeded[0] && volume != null, "Section snapshot capture failed");

        // Brute-force voxel-by-voxel verification of EVERY voxel inside the active ray sphere (radius + 4)!
        int eyeBx = (int) Math.floor(eyeX);
        int eyeBy = (int) Math.floor(eyeY);
        int eyeBz = (int) Math.floor(eyeZ);
        int activeSphereSq = (radius + 4) * (radius + 4);
        for (int wz = volume.originZ(); wz < volume.originZ() + volume.sizeZ(); wz++) {
            for (int wy = volume.originY(); wy < volume.originY() + volume.sizeY(); wy++) {
                for (int wx = volume.originX(); wx < volume.originX() + volume.sizeX(); wx++) {
                    int dx = wx - eyeBx;
                    int dy = wy - eyeBy;
                    int dz = wz - eyeBz;
                    if (dx * dx + dy * dy + dz * dz > activeSphereSq) {
                        continue;
                    }
                    BlockState expectedState = world.getBlock(wx, wy, wz);
                    boolean expectedOccluder = LineOfSightHider.isFullOpaqueOccluder(expectedState);
                    boolean actualOccluder = volume.isOccluderWorld(wx, wy, wz);
                    if (expectedOccluder != actualOccluder) {
                        throw new AssertionError("Occluder bit mismatch at (" + wx + "," + wy + "," + wz + "): expected "
                            + expectedOccluder + " for " + expectedState + ", got " + actualOccluder);
                    }
                }
            }
        }

        // Verify exact candidate set
        Map<Long, Integer> foundCandidates = new HashMap<>();
        for (int i = 0; i < volume.candidateCount(); i++) {
            long pos = ImmutableOcclusionVolume.packWorldPos(
                volume.candidateWorldX(i), volume.candidateWorldY(i), volume.candidateWorldZ(i)
            );
            foundCandidates.put(pos, volume.candidateExpectedStateId(i));
        }

        check(foundCandidates.containsKey(ImmutableOcclusionVolume.packWorldPos(4, -8, 8)), "Missing section-face cave ore (4,-8,8)");
        check(foundCandidates.containsKey(ImmutableOcclusionVolume.packWorldPos(13, -8, 8)), "Missing cave ore (13,-8,8)");
        check(foundCandidates.containsKey(ImmutableOcclusionVolume.packWorldPos(-4, -1, -2)), "Missing Y=-1 shaft ore");
        check(foundCandidates.containsKey(ImmutableOcclusionVolume.packWorldPos(-4, 0, -2)), "Missing Y=0 shaft ore");
        check(foundCandidates.containsKey(ImmutableOcclusionVolume.packWorldPos(19, 12, 18)), "Missing glass-adjacent ore (19,12,18)");
        check(!foundCandidates.containsKey(ImmutableOcclusionVolume.packWorldPos(10, -20, 10)), "Buried ore (10,-20,10) must be excluded");
        check(!foundCandidates.containsKey(ImmutableOcclusionVolume.packWorldPos(-12, 20, 8)), "Buried ore (-12,20,8) must be excluded");
        check(!foundCandidates.containsKey(ImmutableOcclusionVolume.packWorldPos(2, 64, 2)), "Ore at Y=64 >= maxBlockHeight must be excluded");
        check(!foundCandidates.containsKey(ImmutableOcclusionVolume.packWorldPos(37, 10, 0)), "Ore beyond radius=32 must be excluded");
        check(foundCandidates.size() == 5, "Expected exactly 5 exposed candidates, got " + foundCandidates.size());

        System.out.println("PASS: Bit-for-bit section snapshot parity with brute-force voxel scan, maxBlockHeight and buried-ore pruning");
    }

    private static void verifyWireLevelBlockUpdatePackets() {
        RegistryAccess emptyRegistries = new RegistryAccess.ImmutableRegistryAccess(List.of());

        // Test Overworld Y>=0 (STONE), Overworld Y<0 (DEEPSLATE), and Nether (NETHERRACK) disguise + reveal packets
        check(LineOfSightHider.disguiseBlockState(World.Environment.NORMAL, 12) == Blocks.STONE.defaultBlockState(), "Overworld Y>=0 disguise must be STONE");
        check(LineOfSightHider.disguiseBlockState(World.Environment.NORMAL, 0) == Blocks.STONE.defaultBlockState(), "Overworld Y=0 disguise must be STONE");
        check(LineOfSightHider.disguiseBlockState(World.Environment.NORMAL, -1) == Blocks.DEEPSLATE.defaultBlockState(), "Overworld Y<0 disguise must be DEEPSLATE");
        check(LineOfSightHider.disguiseBlockState(World.Environment.NETHER, 40) == Blocks.NETHERRACK.defaultBlockState(), "Nether disguise must be NETHERRACK");
        check(LineOfSightHider.disguiseBlockState(World.Environment.THE_END, 20) == Blocks.END_STONE.defaultBlockState(), "End disguise must be END_STONE");

        TestPlayerHarness harness = new TestPlayerHarness(World.Environment.NORMAL, 64);
        // Carve player room at (0,0,0) and hidden cave behind stone wall x=3 with two ores: one at Y=5, one at Y=-5
        harness.world.fillBox(-6, -12, -6, 12, 12, 6, Blocks.STONE.defaultBlockState());
        harness.world.fillBox(-6, -12, -6, 12, -1, 6, Blocks.DEEPSLATE.defaultBlockState());
        harness.world.fillBox(-1, -6, -1, 2, 7, 1, Blocks.CAVE_AIR.defaultBlockState()); // player chamber
        harness.world.fillBox(5, -6, -1, 8, 7, 1, Blocks.CAVE_AIR.defaultBlockState());  // occluded cave behind x=3..4 wall
        BlockPos highOrePos = new BlockPos(8, 5, 0);
        BlockPos deepOrePos = new BlockPos(8, -5, 0);
        harness.world.setBlock(highOrePos.getX(), highOrePos.getY(), highOrePos.getZ(), Blocks.DIAMOND_ORE.defaultBlockState());
        harness.world.setBlock(deepOrePos.getX(), deepOrePos.getY(), deepOrePos.getZ(), Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());

        Executor directWorker = Runnable::run;
        // Tick 1 captures & submits; Tick 2 applies completed worker result
        harness.tick(0.5, 5.62, 0.5, 1, directWorker);
        harness.tick(0.5, 5.62, 0.5, 2, directWorker);

        check(harness.packets.size() == 2, "Expected 2 disguise ClientboundBlockUpdatePackets, got " + harness.packets.size());
        Map<BlockPos, ClientboundBlockUpdatePacket> byPos = new HashMap<>();
        for (ClientboundBlockUpdatePacket pkt : harness.packets) {
            // Wire-level roundtrip verification via ClientboundBlockUpdatePacket.STREAM_CODEC
            var raw = Unpooled.buffer();
            try {
                var regBuf = new RegistryFriendlyByteBuf(raw, emptyRegistries);
                ClientboundBlockUpdatePacket.STREAM_CODEC.encode(regBuf, pkt);
                int wireBytes = regBuf.readableBytes();
                check(wireBytes >= 9 && wireBytes <= 12, "Unexpected wire size for ClientboundBlockUpdatePacket: " + wireBytes);
                ClientboundBlockUpdatePacket decoded = ClientboundBlockUpdatePacket.STREAM_CODEC.decode(regBuf);
                check(regBuf.readableBytes() == 0, "Unread trailing bytes in ClientboundBlockUpdatePacket");
                check(decoded.getPos().equals(pkt.getPos()), "Wire decoded BlockPos mismatch");
                check(decoded.getBlockState() == pkt.getBlockState(), "Wire decoded BlockState mismatch");
                byPos.put(decoded.getPos(), decoded);
            } finally {
                raw.release();
            }
        }
        check(byPos.get(highOrePos).getBlockState() == Blocks.STONE.defaultBlockState(), "Y=5 ore must be disguised as STONE");
        check(byPos.get(deepOrePos).getBlockState() == Blocks.DEEPSLATE.defaultBlockState(), "Y=-5 ore must be disguised as DEEPSLATE");

        // Break the wall between player and Y=5 ore -> next capture + apply MUST reveal real DIAMOND_ORE while keeping Y=-5 masked!
        harness.packets.clear();
        harness.world.fillBox(3, 4, -1, 4, 6, 1, Blocks.CAVE_AIR.defaultBlockState());
        harness.tick(0.6, 5.62, 0.5, 3, directWorker); // captures opened wall
        harness.tick(0.6, 5.62, 0.5, 4, directWorker); // applies reveal

        check(harness.packets.size() == 1, "Expected exactly 1 delta reveal packet for Y=5 ore, got " + harness.packets.size());
        check(harness.packets.get(0).getPos().equals(highOrePos)
            && harness.packets.get(0).getBlockState() == Blocks.DIAMOND_ORE.defaultBlockState(),
            "Opened sightline must restore exact real BlockState DIAMOND_ORE");
        check(!harness.session.isMasked(8, 5, 0) && harness.session.isMasked(8, -5, 0),
            "Y=5 must be unmasked while Y=-5 remains masked");

        // Verify Nether disguise uses NETHERRACK
        TestPlayerHarness netherHarness = new TestPlayerHarness(World.Environment.NETHER, 128);
        netherHarness.world.fillBox(-4, 30, -4, 10, 40, 4, Blocks.NETHERRACK.defaultBlockState());
        netherHarness.world.fillBox(-1, 32, -1, 1, 35, 1, Blocks.CAVE_AIR.defaultBlockState());
        netherHarness.world.fillBox(4, 32, -1, 7, 35, 1, Blocks.CAVE_AIR.defaultBlockState());
        netherHarness.world.setBlock(7, 33, 0, Blocks.ANCIENT_DEBRIS.defaultBlockState());
        netherHarness.tick(0.5, 33.62, 0.5, 1, directWorker);
        netherHarness.tick(0.5, 33.62, 0.5, 2, directWorker);
        check(netherHarness.packets.size() == 1
            && netherHarness.packets.get(0).getBlockState() == Blocks.NETHERRACK.defaultBlockState(),
            "Nether occluded ore must be disguised as NETHERRACK");

        System.out.println("PASS: Wire-level ClientboundBlockUpdatePacket STREAM_CODEC encoding, STONE/DEEPSLATE/NETHERRACK disguise and delta reveal");
    }

    private static void verifyRaceConditionsWallBrokenAndOreChanged() {
        Executor directWorker = Runnable::run;

        // Race A: Wall is intact at snapshot capture (T=1), worker marks ore (7, 10, 0) as OCCLUDED,
        //         AND BEFORE apply tick (T=2), the blocking stone wall at (3, 10, 0) is broken to AIR!
        //         Result: stale OCCLUDED decision MUST be rejected so visible ore is NEVER turned into fake STONE!
        TestPlayerHarness wallRace = new TestPlayerHarness(World.Environment.NORMAL, 64);
        wallRace.world.fillBox(-4, 6, -4, 12, 15, 4, Blocks.STONE.defaultBlockState());
        wallRace.world.fillBox(0, 10, 0, 2, 11, 0, Blocks.CAVE_AIR.defaultBlockState());
        wallRace.world.fillBox(4, 10, 0, 6, 11, 0, Blocks.CAVE_AIR.defaultBlockState()); // only x=3 is blocking!
        wallRace.world.setBlock(7, 10, 0, Blocks.DIAMOND_ORE.defaultBlockState());

        // Tick 1: snapshot captures wall at x=3, worker runs and queues OCCLUDED result with blocker (3,10,0)
        wallRace.tick(0.5, 10.5, 0.5, 1, directWorker);
        check(wallRace.packets.isEmpty(), "No packets sent before apply tick");

        // Mutate live world BEFORE Tick 2 applies the queued worker result: break the wall at x=3!
        wallRace.world.fillBox(3, 10, 0, 3, 11, 0, Blocks.AIR.defaultBlockState());
        wallRace.tick(0.5, 10.5, 0.5, 2, directWorker);

        check(wallRace.packets.isEmpty() && !wallRace.session.isMasked(7, 10, 0),
            "Race A failed: broken wall between snapshot and apply must reject stale fake STONE mask");

        // Also test Race A2: Ore WAS already masked on Tick 2; on Tick 7 snapshot still saw wall intact,
        // then wall breaks before Tick 8 apply -> Tick 8 MUST immediately reveal DIAMOND_ORE!
        wallRace.world.fillBox(3, 10, 0, 3, 11, 0, Blocks.STONE.defaultBlockState());
        wallRace.tick(0.6, 10.5, 0.5, 7, directWorker);
        wallRace.tick(0.6, 10.5, 0.5, 8, directWorker);
        check(wallRace.session.isMasked(7, 10, 0), "Setup: ore must be masked when wall is restored");
        wallRace.packets.clear();
        wallRace.tick(0.7, 10.5, 0.5, 9, directWorker); // snapshot sees wall intact
        wallRace.world.fillBox(3, 10, 0, 3, 11, 0, Blocks.AIR.defaultBlockState()); // wall broken before apply!
        wallRace.tick(0.7, 10.5, 0.5, 10, directWorker); // apply detects broken blocker -> reveals immediately!
        check(wallRace.packets.size() == 1
            && wallRace.packets.get(0).getBlockState() == Blocks.DIAMOND_ORE.defaultBlockState()
            && !wallRace.session.isMasked(7, 10, 0),
            "Race A2 failed: already-masked ore must reveal immediately when blocking wall breaks before apply");

        // Race B: Candidate ore itself is mined to AIR (or replaced with COBBLESTONE) between snapshot (T=1) and apply (T=2)!
        //         Result: stale fake STONE packet MUST be rejected so AIR / COBBLESTONE is NEVER overwritten!
        TestPlayerHarness oreRace = new TestPlayerHarness(World.Environment.NORMAL, 64);
        oreRace.world.fillBox(-4, 6, -4, 12, 15, 4, Blocks.STONE.defaultBlockState());
        oreRace.world.fillBox(0, 10, -1, 1, 11, 1, Blocks.CAVE_AIR.defaultBlockState());
        oreRace.world.fillBox(5, 10, -1, 7, 11, 1, Blocks.CAVE_AIR.defaultBlockState());
        oreRace.world.setBlock(8, 10, 0, Blocks.DIAMOND_ORE.defaultBlockState());
        oreRace.world.setBlock(8, 11, 0, Blocks.GOLD_ORE.defaultBlockState());

        oreRace.tick(0.5, 10.62, 0.5, 1, directWorker); // snapshot captures DIAMOND_ORE & GOLD_ORE, worker queues OCCLUDED
        // Mutate BOTH ores in live world before Tick 2 applies the result!
        oreRace.world.setBlock(8, 10, 0, Blocks.AIR.defaultBlockState());
        oreRace.world.setBlock(8, 11, 0, Blocks.COBBLESTONE.defaultBlockState());
        oreRace.tick(0.5, 10.62, 0.5, 2, directWorker);

        check(oreRace.packets.isEmpty() && oreRace.session.maskedCount() == 0,
            "Race B failed: mined/replaced ore must never be overwritten with stale disguise state");

        System.out.println("PASS: Race condition protection (wall broken & ore mined/changed between snapshot and apply)");
    }

    private static void verifyFailOpenBudgetTimeoutDriftPermissionAndDimension() throws Exception {
        Executor directWorker = Runnable::run;
        TestPlayerHarness harness = new TestPlayerHarness(World.Environment.NORMAL, 64);
        harness.world.fillBox(-4, 6, -4, 12, 15, 4, Blocks.STONE.defaultBlockState());
        harness.world.fillBox(0, 10, -1, 1, 11, 1, Blocks.CAVE_AIR.defaultBlockState());
        harness.world.fillBox(5, 10, -1, 7, 11, 1, Blocks.CAVE_AIR.defaultBlockState());
        BlockPos orePos = new BlockPos(8, 10, 0);
        harness.world.setBlock(orePos.getX(), orePos.getY(), orePos.getZ(), Blocks.DIAMOND_ORE.defaultBlockState());

        // Mask the ore first
        harness.tick(0.5, 10.62, 0.5, 1, directWorker);
        harness.tick(0.5, 10.62, 0.5, 2, directWorker);
        check(harness.session.isMasked(8, 10, 0), "Ore must initially be masked");

        // 1. Fail-open when max-micros-per-tick budget is exceeded!
        harness.packets.clear();
        AtomicLong fakeClock = new AtomicLong(0L);
        // Each clock read advances by 100us -> exceeds a 250us budget mid-scan!
        LongSupplier steppingClock = () -> fakeClock.addAndGet(100_000L);
        harness.session.tick(harness.view, 0.7, 10.62, 0.5, 3, true, 48, 250_000L, 4, 4, directWorker, steppingClock);
        check(!harness.session.isMasked(8, 10, 0)
            && harness.packets.size() == 1
            && harness.packets.get(0).getBlockState() == Blocks.DIAMOND_ORE.defaultBlockState(),
            "Exceeding max-micros-per-tick budget MUST immediately fail-open and restore real BlockState");

        // Re-mask the ore after the 20-tick overload cooldown (3 + 20 = 23)
        harness.packets.clear();
        long epochDuringCooldown = harness.session.currentEpoch();
        harness.tick(0.5, 10.62, 0.5, 10, directWorker);
        check(!harness.session.isMasked(8, 10, 0) && harness.session.currentEpoch() == epochDuringCooldown,
            "20-tick cooldown after budget fail-open must suppress immediate rescan");
        harness.tick(0.5, 10.62, 0.5, 23, directWorker);
        harness.tick(0.5, 10.62, 0.5, 24, directWorker);
        check(harness.session.isMasked(8, 10, 0), "Ore must re-mask after budget recovers post-cooldown");

        // 2. Fail-open when worker stalls / times out (> maxWorkerDelayTicks), and discard late worker result!
        harness.packets.clear();
        CountDownLatch workerEntered = new CountDownLatch(1);
        CountDownLatch releaseStalledWorker = new CountDownLatch(1);
        ExecutorService singleBg = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "Test-Stalled-LoS-Worker");
            t.setDaemon(true);
            return t;
        });
        try {
            Executor stallingExecutor = task -> singleBg.execute(() -> {
                workerEntered.countDown();
                try {
                    releaseStalledWorker.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                task.run();
            });
            // Tick 25 submits snapshot; worker blocks on latch
            harness.tick(0.8, 10.62, 0.5, 25, stallingExecutor);
            check(workerEntered.await(5, TimeUnit.SECONDS), "Background worker did not start");

            // Ticks 26..29 (delay <= 4) still waiting; Tick 30 (30 - 25 = 5 > 4) triggers timeout fail-open!
            harness.tick(0.8, 10.62, 0.5, 30, stallingExecutor);
            check(!harness.session.isMasked(8, 10, 0)
                && harness.packets.size() == 1
                && harness.packets.get(0).getBlockState() == Blocks.DIAMOND_ORE.defaultBlockState(),
                "Stalled worker beyond timeout ticks MUST fail-open and restore real BlockState");

            // Release stalled worker; its stale epoch result must be discarded!
            harness.packets.clear();
            long epochAfterTimeout = harness.session.currentEpoch();
            releaseStalledWorker.countDown();
            singleBg.submit(() -> {}).get(5, TimeUnit.SECONDS);
            // Next tick inside 20-tick timeout cooldown (30 + 20 = 50): stale result ignored and rescan suppressed
            harness.tick(0.8, 10.62, 0.5, 31, directWorker);
            check(harness.packets.isEmpty() && harness.session.currentEpoch() == epochAfterTimeout,
                "Cooldown after timeout fail-open must suppress immediate rescan and discard stale result");
            // After 20-tick cooldown expires (tick 50), fresh capture starts cleanly and self-heals on tick 51
            harness.tick(0.8, 10.62, 0.5, 50, directWorker);
            check(harness.packets.isEmpty() && harness.session.currentEpoch() > epochAfterTimeout,
                "Late result from timed-out epoch must be ignored when fresh capture starts");
            harness.tick(0.8, 10.62, 0.5, 51, directWorker);
            check(harness.session.isMasked(8, 10, 0), "Session must self-heal after worker recovers");
        } finally {
            releaseStalledWorker.countDown();
            singleBg.shutdownNow();
        }

        // 3. Fail-open when player moves too fast (> MAX_SNAPSHOT_APPLY_DRIFT_BLOCKS / MAX_ACTIVE_MASK_DRIFT_BLOCKS)!
        harness.packets.clear();
        harness.tick(6.0, 10.62, 0.5, 55, directWorker); // teleported/dashed 5.2 blocks in 1 tick!
        check(!harness.session.isMasked(8, 10, 0)
            && harness.packets.stream().anyMatch(p -> p.getPos().equals(orePos) && p.getBlockState() == Blocks.DIAMOND_ORE.defaultBlockState()),
            "Rapid player movement beyond drift threshold MUST immediately fail-open");

        // Re-mask at original position, then test bypass permission & dimension change & feature disable
        harness.tick(0.5, 10.62, 0.5, 60, directWorker);
        harness.tick(0.5, 10.62, 0.5, 61, directWorker);
        check(harness.session.isMasked(8, 10, 0), "Ore re-masked at (0.5, 10.62, 0.5)");

        // 4. Bypass permission granted -> immediate fail-open!
        harness.packets.clear();
        harness.bypassPermission = true;
        harness.tick(0.5, 10.62, 0.5, 62, directWorker);
        check(!harness.session.isMasked(8, 10, 0)
            && harness.packets.size() == 1
            && harness.packets.get(0).getBlockState() == Blocks.DIAMOND_ORE.defaultBlockState(),
            "Granting paper.antixray.bypass MUST immediately fail-open");
        harness.bypassPermission = false;

        // Re-mask, then test dimension change (client respawn wipes chunks, session drops old dimension masks cleanly)
        harness.tick(0.5, 10.62, 0.5, 65, directWorker);
        harness.tick(0.5, 10.62, 0.5, 66, directWorker);
        check(harness.session.isMasked(8, 10, 0), "Ore re-masked before dimension change");
        harness.packets.clear();
        harness.dimensionToken = "minecraft:the_nether";
        harness.session.tick(harness.view, 100.5, 64.62, 100.5, 67, false, 48, 250_000L, 4, 4, directWorker, System::nanoTime);
        check(harness.session.maskedCount() == 0 && harness.packets.isEmpty(),
            "Dimension change must clear old dimension masks without sending old-world coordinates into new dimension");

        System.out.println("PASS: Fail-open on microsecond budget exceed, worker timeout, fast movement, bypass permission and dimension switch");
    }

    private static void runMultiBotMicrobenchmark() throws Exception {
        // Build a shared 9x9-chunk (-72..71, Y=-64..63, -72..71) underground world with realistic caves and exposed ores
        TestSectionWorld benchWorld = new TestSectionWorld(-5, 4, -5, 4, -64, 127);
        benchWorld.fillBox(-80, -64, -80, 79, 63, 79, Blocks.STONE.defaultBlockState());
        benchWorld.fillBox(-80, -64, -80, 79, -1, 79, Blocks.DEEPSLATE.defaultBlockState());

        Random rng = new Random(20261226L);
        // Carve 18 cave chambers & tunnels and populate ~220 air-exposed ores + ~300 buried ores
        for (int i = 0; i < 300; i++) {
            int bx = rng.nextInt(130) - 65;
            int by = rng.nextInt(110) - 56;
            int bz = rng.nextInt(130) - 65;
            benchWorld.setBlock(bx, by, bz, by < 0 ? Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState() : Blocks.IRON_ORE.defaultBlockState());
        }
        for (int c = 0; c < 18; c++) {
            int cx = (c % 6) * 20 - 50;
            int cy = (c / 6) * 26 - 44;
            int cz = ((c * 7) % 6) * 20 - 50;
            benchWorld.fillBox(cx - 3, cy - 2, cz - 3, cx + 3, cy + 2, cz + 3, Blocks.CAVE_AIR.defaultBlockState());
            // Place 12 exposed ores on the walls of each cave chamber
            for (int k = 0; k < 4; k++) {
                BlockState ore = cy < 0 ? Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState() : Blocks.DIAMOND_ORE.defaultBlockState();
                benchWorld.setBlock(cx - 4, cy + (k % 3) - 1, cz + k - 2, ore);
                benchWorld.setBlock(cx + 4, cy + (k % 3) - 1, cz - k + 1, ore);
                benchWorld.setBlock(cx + k - 2, cy - 3, cz + (k % 3) - 1, ore);
            }
        }

        LineOfSightHider.HiddenBlocksTable hiddenTable = LineOfSightHider.hiddenBlocksTableFor(defaultHiddenBlocks());
        double[][] botEyes = new double[30][3];
        for (int b = 0; b < 30; b++) {
            int chamber = b % 18;
            botEyes[b][0] = (chamber % 6) * 20 - 50 + 0.5 + (b / 18) * 0.4;
            botEyes[b][1] = (chamber / 6) * 26 - 44 + 0.62;
            botEyes[b][2] = ((chamber * 7) % 6) * 20 - 50 + 0.5;
        }

        // Warmup JVM C2 compiler (use generous 5s wall-clock ceiling so cold-JIT / SerialGC / VM hypervisor pauses never trip fail-open)
        boolean[] exceeded = new boolean[1];
        for (int w = 0; w < 25; w++) {
            double[] eye = botEyes[w % 30];
            ImmutableOcclusionVolume vol = benchWorld.capture(w + 1L, eye[0], eye[1], eye[2], 48, 64, hiddenTable, 5_000_000_000L, System::nanoTime, exceeded);
            check(vol != null && vol.candidateCount() > 0, "Warmup cave fixture must yield exposed candidates");
            VoxelRayCaster.evaluate(vol, 4);
        }

        int workers = Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 4);
        ExecutorService pool = Executors.newFixedThreadPool(workers, r -> {
            Thread t = new Thread(r, "Bench-LoS-Worker");
            t.setDaemon(true);
            return t;
        });
        try {
            int rounds = 15;
            for (int botCount : new int[]{1, 10, 30}) {
                long[] snapTotalMicros = new long[rounds];
                long[] snapPerBotMicros = new long[rounds * botCount];
                long[] rayWallMicros = new long[rounds];
                long[] rayPerBotMicros = new long[rounds * botCount];
                int totalCandidates = 0;
                int totalOccluded = 0;

                for (int r = 0; r < rounds; r++) {
                    ImmutableOcclusionVolume[] volumes = new ImmutableOcclusionVolume[botCount];
                    long snapBatchStart = System.nanoTime();
                    for (int b = 0; b < botCount; b++) {
                        double[] eye = botEyes[b];
                        long t0 = System.nanoTime();
                        ImmutableOcclusionVolume vol = benchWorld.capture(
                            (long) r * 100 + b + 1, eye[0], eye[1], eye[2], 48, 64, hiddenTable, 5_000_000_000L, System::nanoTime, exceeded
                        );
                        long elapsed = System.nanoTime() - t0;
                        check(vol != null && !exceeded[0], "Benchmark snapshot failed");
                        volumes[b] = vol;
                        snapPerBotMicros[r * botCount + b] = elapsed / 1_000L;
                    }
                    snapTotalMicros[r] = (System.nanoTime() - snapBatchStart) / 1_000L;

                    CountDownLatch latch = new CountDownLatch(botCount);
                    VoxelRayCaster.RayCastResult[] results = new VoxelRayCaster.RayCastResult[botCount];
                    long rayBatchStart = System.nanoTime();
                    int roundOffset = r * botCount;
                    for (int b = 0; b < botCount; b++) {
                        final int idx = b;
                        pool.execute(() -> {
                            long rt0 = System.nanoTime();
                            results[idx] = VoxelRayCaster.evaluate(volumes[idx], 4);
                            rayPerBotMicros[roundOffset + idx] = (System.nanoTime() - rt0) / 1_000L;
                            latch.countDown();
                        });
                    }
                    check(latch.await(10, TimeUnit.SECONDS), "Benchmark worker timeout");
                    rayWallMicros[r] = (System.nanoTime() - rayBatchStart) / 1_000L;

                    if (r == rounds - 1) {
                        for (int b = 0; b < botCount; b++) {
                            VoxelRayCaster.RayCastResult res = results[b];
                            totalCandidates += res.candidateCount();
                            for (int c = 0; c < res.candidateCount(); c++) {
                                if (res.isOccluded(c)) {
                                    totalOccluded++;
                                }
                            }
                        }
                    }
                }

                Arrays.sort(snapTotalMicros);
                Arrays.sort(snapPerBotMicros);
                Arrays.sort(rayWallMicros);
                Arrays.sort(rayPerBotMicros);
                long medianSnapTotal = snapTotalMicros[rounds / 2];
                long medianSnapBot = snapPerBotMicros[snapPerBotMicros.length / 2];
                long p95SnapBot = snapPerBotMicros[(int) (snapPerBotMicros.length * 0.95)];
                long medianRayBot = rayPerBotMicros[rayPerBotMicros.length / 2];
                long p95RayBot = rayPerBotMicros[(int) (rayPerBotMicros.length * 0.95)];
                long medianRayWall = rayWallMicros[rounds / 2];
                int avgCand = totalCandidates / botCount;
                int avgOcc = totalOccluded / botCount;

                System.out.printf(
                    Locale.ROOT,
                    "BENCH bots=%d radius=48 rays=4 workers=%d candidates/bot=%d occluded/bot=%d snap_bot_med=%dus snap_bot_p95=%dus snap_tick_total_med=%dus worker_bot_med=%dus worker_bot_p95=%dus worker_wall_med=%dus%n",
                    botCount, workers, avgCand, avgOcc, medianSnapBot, p95SnapBot, medianSnapTotal, medianRayBot, p95RayBot, medianRayWall
                );
                // Sanity ceiling even on shared virtualized CI runners (< 50ms per bot)
                check(medianSnapBot < 50_000L && medianRayWall < 150_000L, "Unexpected benchmark regression");
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    /**
     * Multi-chunk world backed by real {@link LevelChunkSection} and {@link PalettedContainer} instances.
     */
    private static final class TestSectionWorld {
        private final int minChunkX;
        private final int maxChunkX;
        private final int minChunkZ;
        private final int maxChunkZ;
        private final int minY;
        private final int maxY;
        private final int minSecY;
        private final int sectionsPerChunk;
        private final int gridWidthX;
        private final LevelChunkSection[][] chunks;
        private final PalettedContainer<Holder<Biome>> defaultBiomes;

        TestSectionWorld(int minChunkX, int maxChunkX, int minChunkZ, int maxChunkZ, int minY, int maxY) {
            this.minChunkX = minChunkX;
            this.maxChunkX = maxChunkX;
            this.minChunkZ = minChunkZ;
            this.maxChunkZ = maxChunkZ;
            this.minY = minY;
            this.maxY = maxY;
            this.minSecY = minY >> 4;
            this.sectionsPerChunk = ((maxY >> 4) - this.minSecY) + 1;
            this.gridWidthX = maxChunkX - minChunkX + 1;
            int totalChunks = this.gridWidthX * (maxChunkZ - minChunkZ + 1);
            this.chunks = new LevelChunkSection[totalChunks][this.sectionsPerChunk];

            var biomeIds = new IdMapper<Holder<Biome>>();
            Holder<Biome> biome = Holder.direct(new Biome.BiomeBuilder()
                .temperature(0.8F)
                .downfall(0.4F)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3F76E4).build())
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .mobSpawnSettings(MobSpawnSettings.EMPTY)
                .build());
            biomeIds.add(biome);
            this.defaultBiomes = new PalettedContainer<>(biome, Strategy.createForBiomes(biomeIds));
        }

        void setBlock(int wx, int wy, int wz, BlockState state) {
            int cx = wx >> 4;
            int cz = wz >> 4;
            if (cx < this.minChunkX || cx > this.maxChunkX || cz < this.minChunkZ || cz > this.maxChunkZ || wy < this.minY || wy > this.maxY) {
                return;
            }
            int chunkIdx = (cz - this.minChunkZ) * this.gridWidthX + (cx - this.minChunkX);
            int secIdx = (wy >> 4) - this.minSecY;
            LevelChunkSection sec = this.chunks[chunkIdx][secIdx];
            if (sec == null) {
                if (state.isAir()) {
                    return;
                }
                sec = new LevelChunkSection(
                    new PalettedContainer<>(Blocks.AIR.defaultBlockState(), Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY)),
                    this.defaultBiomes
                );
                this.chunks[chunkIdx][secIdx] = sec;
            }
            sec.setBlockState(wx & 15, wy & 15, wz & 15, state);
        }

        void fillBox(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    for (int x = x1; x <= x2; x++) {
                        this.setBlock(x, y, z, state);
                    }
                }
            }
        }

        @Nullable BlockState getBlock(int wx, int wy, int wz) {
            int cx = wx >> 4;
            int cz = wz >> 4;
            if (cx < this.minChunkX || cx > this.maxChunkX || cz < this.minChunkZ || cz > this.maxChunkZ || wy < this.minY || wy > this.maxY) {
                return null;
            }
            int chunkIdx = (cz - this.minChunkZ) * this.gridWidthX + (cx - this.minChunkX);
            int secIdx = (wy >> 4) - this.minSecY;
            LevelChunkSection sec = this.chunks[chunkIdx][secIdx];
            if (sec == null || sec.hasOnlyAir()) {
                return Blocks.AIR.defaultBlockState();
            }
            return sec.getStates().get(((wy & 15) << 8) | ((wz & 15) << 4) | (wx & 15));
        }

        LevelChunkSection @Nullable [] getChunkSections(int cx, int cz) {
            if (cx < this.minChunkX || cx > this.maxChunkX || cz < this.minChunkZ || cz > this.maxChunkZ) {
                return null;
            }
            return this.chunks[(cz - this.minChunkZ) * this.gridWidthX + (cx - this.minChunkX)];
        }

        @Nullable ImmutableOcclusionVolume capture(
            long epoch,
            double eyeX,
            double eyeY,
            double eyeZ,
            int radius,
            int maxBlockHeight,
            LineOfSightHider.HiddenBlocksTable hiddenTable,
            long budgetNanos,
            LongSupplier clock,
            boolean[] budgetExceededOut
        ) {
            return LineOfSightHider.captureFromSections(
                epoch,
                eyeX,
                eyeY,
                eyeZ,
                radius,
                this.minY,
                this.maxY,
                maxBlockHeight,
                hiddenTable,
                this::getChunkSections,
                budgetNanos,
                clock,
                budgetExceededOut
            );
        }
    }

    /**
     * Deterministic player session harness emitting real {@link ClientboundBlockUpdatePacket}s.
     */
    private static final class TestPlayerHarness {
        final TestSectionWorld world = new TestSectionWorld(-3, 3, -3, 3, -64, 127);
        final LineOfSightHider.PlayerSession session = new LineOfSightHider.PlayerSession();
        final List<ClientboundBlockUpdatePacket> packets = new ArrayList<>();
        final LineOfSightHider.HiddenBlocksTable hiddenTable = LineOfSightHider.hiddenBlocksTableFor(defaultHiddenBlocks());
        final LineOfSightHider.WorldView view;
        final World.Environment environment;
        final int maxBlockHeight;
        Object dimensionToken = "minecraft:overworld";
        boolean worldAntiXrayEnabled = true;
        boolean bypassPermission = false;

        TestPlayerHarness(World.Environment environment, int maxBlockHeight) {
            this.environment = environment;
            this.maxBlockHeight = maxBlockHeight;
            this.view = new LineOfSightHider.WorldView() {
                @Override
                public Object dimensionToken() {
                    return TestPlayerHarness.this.dimensionToken;
                }

                @Override
                public boolean isWorldAntiXrayEnabled() {
                    return TestPlayerHarness.this.worldAntiXrayEnabled;
                }

                @Override
                public int maxBlockHeight() {
                    return TestPlayerHarness.this.maxBlockHeight;
                }

                @Override
                public boolean shouldBypassPlayer() {
                    return TestPlayerHarness.this.bypassPermission;
                }

                @Override
                public BlockState disguiseFor(int y) {
                    return LineOfSightHider.disguiseBlockState(TestPlayerHarness.this.environment, y);
                }

                @Override
                public boolean isChunkAccessibleAndSent(int chunkX, int chunkZ) {
                    return TestPlayerHarness.this.world.getChunkSections(chunkX, chunkZ) != null;
                }

                @Override
                public @Nullable BlockState getLoadedBlockState(int x, int y, int z) {
                    return TestPlayerHarness.this.world.getBlock(x, y, z);
                }

                @Override
                public @Nullable ImmutableOcclusionVolume captureVolume(
                    long epoch,
                    double eyeX,
                    double eyeY,
                    double eyeZ,
                    int radius,
                    long budgetNanos,
                    LongSupplier nanoClock,
                    boolean[] budgetExceededOut
                ) {
                    return TestPlayerHarness.this.world.capture(
                        epoch,
                        eyeX,
                        eyeY,
                        eyeZ,
                        radius,
                        TestPlayerHarness.this.maxBlockHeight,
                        TestPlayerHarness.this.hiddenTable,
                        budgetNanos,
                        nanoClock,
                        budgetExceededOut
                    );
                }

                @Override
                public void sendBlockUpdate(int x, int y, int z, BlockState state, boolean includeBlockEntityData) {
                    TestPlayerHarness.this.packets.add(new ClientboundBlockUpdatePacket(new BlockPos(x, y, z), state));
                }
            };
        }

        void tick(double eyeX, double eyeY, double eyeZ, int tick, Executor worker) {
            this.session.tick(this.view, eyeX, eyeY, eyeZ, tick, true, 48, 50_000_000L, 4, 4, worker, System::nanoTime);
        }
    }
}
