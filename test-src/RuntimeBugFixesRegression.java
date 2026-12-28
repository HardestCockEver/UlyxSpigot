import ca.spottedleaf.moonrise.common.map.SynchronisedLong2ObjectMap;
import ca.spottedleaf.moonrise.common.util.CoordinateUtils;
import io.papermc.paper.antixray.ChunkPacketBlockController;
import io.papermc.paper.configuration.ConfigurationPart;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.configuration.WorldConfiguration;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.logging.Logger;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.IdMapper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.PistonType;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.LevelTicks;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.Warning;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.Event;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.SimplePluginManager;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spigotmc.SpigotWorldConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.limiters.UlyxRedstoneLimiter;
import org.ulyxspigot.ulyxspigot.rails.UlyxRailOptimizations;
import sun.misc.Unsafe;

/**
 * Regression suite covering RT-04a/b/c, RT-06 disconnect hook, and S6 runtime bug fixes:
 * 1. Piston retraction (id == 1 and id == 2) never blocked when maxPistonPerTick == 0, while id == 0 extension is gated.
 * 2. Observer falling-edge turn-off (POWERED: true -> false) never blocked when maxObserverPerTick == 0, while rising edge is gated.
 * 3. Redstone limiter -1 ("unlimited") config values are preserved (Math.max(-1, ...)) instead of clamping to 0 blackout.
 * 4. UlyxRailOptimizations cache hit on Boolean.TRUE / Boolean.FALSE returns immediately without redundant recursion or signal re-queries.
 * 5. Bytecode guards on ServerGamePacketListenerImpl#tickPlayer (isChunkSent before aboveGround*TickCount),
 *    RegionizedPlayerChunkLoader center-chunk budget priority, and PlayerList#remove LineOfSightHider disconnect cleanup.
 */
public final class RuntimeBugFixesRegression {
    private static final Unsafe UNSAFE = lookupUnsafe();
    private static final File CONFIG_FILE = new File("ulyxspigot", "ulyxspigot.yml");
    private static RegistryAccess REGISTRIES;

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

        boolean hadConfigFile = CONFIG_FILE.isFile();
        byte[] previousConfigBytes = hadConfigFile ? Files.readAllBytes(CONFIG_FILE.toPath()) : null;
        Field bukkitServerField = findField(Bukkit.class, "server");
        Field gcInstanceField = findField(GlobalConfiguration.class, "instance");
        Object previousBukkitServer = bukkitServerField != null ? bukkitServerField.get(null) : null;
        Object previousGcInstance = gcInstanceField != null ? gcInstanceField.get(null) : null;

        try {
            CraftServer stubCraftServer = installBukkitStubs();
            resetShippedConfig();

            MiniServerLevel level = MiniServerLevel.create("runtime_bugfixes", stubCraftServer);
            verifyPistonRetractionNeverDroppedByLimiter(level);
            verifyObserverTurnOffNeverBrickedByLimiter(level);
            verifyLimiterMinusOneUnlimitedNotClampedToZero(level);
            verifyRailOptimizationsCacheHitNoRedundantRecursion(level);
            verifyChunkSentFlyingGuardCenterPriorityAndDisconnectBytecode();
        } finally {
            if (bukkitServerField != null) {
                bukkitServerField.set(null, previousBukkitServer);
            }
            if (gcInstanceField != null) {
                gcInstanceField.set(null, previousGcInstance);
            }
            if (hadConfigFile && previousConfigBytes != null) {
                CONFIG_FILE.getParentFile().mkdirs();
                Files.write(CONFIG_FILE.toPath(), previousConfigBytes);
            } else {
                writeShippedConfigBytes();
            }
            UlyxConfig.reload();
        }

        new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8).println(
            "PASS: Piston retraction (id=1,2), Observer turn-off, Limiter -1 unlimited, UlyxRailOptimizations cache hit, and chunk-sent flying guard"
        );
    }

    private static void verifyPistonRetractionNeverDroppedByLimiter(MiniServerLevel level) throws Exception {
        resetShippedConfig();
        level.currentTick = 100L;
        int eastParam = Direction.EAST.get3DDataValue();

        // Rig 1 (normal sticky retraction id=1): extend cleanly while limiter is off
        BlockPos p1 = new BlockPos(10, 70, 10);
        level.putBlock(p1.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.putBlock(p1, Blocks.STICKY_PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
        level.putBlock(p1.east(), Blocks.GOLD_BLOCK.defaultBlockState());
        check(level.getBlockState(p1).triggerEvent(level, p1, 0, eastParam), "Initial p1 extension must succeed");
        level.finalizeAllMovingPistons();
        check(level.getBlockState(p1).getValue(PistonBaseBlock.EXTENDED), "p1 must be EXTENDED=true");
        check(level.getBlockState(p1.east(2)).is(Blocks.GOLD_BLOCK), "GOLD_BLOCK must be pushed to +2");

        // Rig 2 (short-pulse retraction id=2): extend cleanly while limiter is off
        BlockPos p2 = new BlockPos(10, 70, 14);
        level.putBlock(p2.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.putBlock(p2, Blocks.STICKY_PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
        level.putBlock(p2.east(), Blocks.IRON_BLOCK.defaultBlockState());
        check(level.getBlockState(p2).triggerEvent(level, p2, 0, eastParam), "Initial p2 extension must succeed");
        level.finalizeAllMovingPistons();
        check(level.getBlockState(p2).getValue(PistonBaseBlock.EXTENDED), "p2 must be EXTENDED=true");
        check(level.getBlockState(p2.east(2)).is(Blocks.IRON_BLOCK), "IRON_BLOCK must be pushed to +2");

        // Rig 3 (unextended piston attempting id=0 extension under exhausted budget)
        BlockPos p3 = new BlockPos(10, 70, 18);
        level.putBlock(p3.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.putBlock(p3, Blocks.STICKY_PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
        level.putBlock(p3.east(), Blocks.DIAMOND_BLOCK.defaultBlockState());

        // Exhaust piston limiter completely: maxPistonPerTick = 0!
        YamlConfiguration yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxPistonPerTick", 0);
        applyConfig(yaml);
        level.currentTick = 105L;

        // 1) id == 0 (extension) MUST still be blocked when maxPistonPerTick == 0
        boolean extendAllowedAtZero = level.getBlockState(p3).triggerEvent(level, p3, 0, eastParam);
        check(!extendAllowedAtZero && !level.getBlockState(p3).getValue(PistonBaseBlock.EXTENDED),
            "Piston extension (id=0) must be blocked when maxPistonPerTick=0");

        // 2) id == 1 (retraction) MUST succeed and pull GOLD_BLOCK back to +1 even when maxPistonPerTick == 0!
        level.putBlock(p1.west(), Blocks.AIR.defaultBlockState());
        boolean retract1Allowed = level.getBlockState(p1).triggerEvent(level, p1, 1, eastParam);
        level.finalizeAllMovingPistons();
        check(retract1Allowed, "Piston retraction (id=1) must NEVER be blocked when maxPistonPerTick=0");
        check(!level.getBlockState(p1).getValue(PistonBaseBlock.EXTENDED), "p1 must retract to EXTENDED=false");
        check(level.getBlockState(p1.east(1)).is(Blocks.GOLD_BLOCK) && level.getBlockState(p1.east(2)).isAir(),
            "Sticky piston retraction (id=1) must pull GOLD_BLOCK back to +1 without stranding at +2");

        // 3) id == 2 (pulse drop retraction) MUST also succeed and retract head cleanly even when maxPistonPerTick == 0!
        level.putBlock(p2.west(), Blocks.AIR.defaultBlockState());
        boolean retract2Allowed = level.getBlockState(p2).triggerEvent(level, p2, 2, eastParam);
        level.finalizeAllMovingPistons();
        check(retract2Allowed, "Piston retraction (id=2) must NEVER be blocked when maxPistonPerTick=0");
        check(!level.getBlockState(p2).getValue(PistonBaseBlock.EXTENDED), "p2 must retract to EXTENDED=false");
        check(level.getBlockState(p2.east(1)).isAir() && level.getBlockState(p2.east(2)).is(Blocks.IRON_BLOCK),
            "Sticky piston pulse-drop (id=2) must retract head cleanly and leave IRON_BLOCK at +2");

        resetShippedConfig();
    }

    private static void verifyObserverTurnOffNeverBrickedByLimiter(MiniServerLevel level) throws Exception {
        YamlConfiguration yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxObserverPerTick", 0);
        yaml.set("limiters.redstone.block-threshold.OBSERVER", 0);
        applyConfig(yaml);
        level.currentTick = 200L;

        // Observer facing WEST emits signal to EAST (FACING.getOpposite())
        BlockPos obsPowered = new BlockPos(14, 75, 10);
        BlockPos lampPowered = obsPowered.east();
        level.putBlock(
            obsPowered,
            Blocks.OBSERVER.defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.WEST)
                .setValue(ObserverBlock.POWERED, true)
        );
        level.putBlock(lampPowered, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true));

        BlockPos obsUnpowered = new BlockPos(14, 75, 14);
        BlockPos lampUnpowered = obsUnpowered.east();
        level.putBlock(
            obsUnpowered,
            Blocks.OBSERVER.defaultBlockState()
                .setValue(DirectionalBlock.FACING, Direction.WEST)
                .setValue(ObserverBlock.POWERED, false)
        );
        level.putBlock(lampUnpowered, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, false));

        // 1) Rising edge (POWERED=false -> true) MUST be blocked when maxObserverPerTick == 0
        level.getBlockState(obsUnpowered).tick(level, obsUnpowered, level.getRandom());
        check(!level.getBlockState(obsUnpowered).getValue(ObserverBlock.POWERED),
            "Observer rising edge (0 -> 15) must be gated when maxObserverPerTick=0");
        check(!level.getBlockState(lampUnpowered).getValue(RedstoneLampBlock.LIT),
            "Output lamp for gated rising-edge observer must remain unlit");

        // 2) Falling edge (POWERED=true -> false) MUST turn off and update neighbors even when maxObserverPerTick == 0!
        level.getBlockState(obsPowered).tick(level, obsPowered, level.getRandom());
        // Drain any scheduled lamp turn-off tick (RedstoneLampBlock schedules 4gt turn-off tick on neighbor update)
        level.currentTick = 205L;
        level.runScheduledBlockTicks(64);
        check(!level.getBlockState(obsPowered).getValue(ObserverBlock.POWERED),
            "Observer falling edge (15 -> 0) must NEVER be blocked or permanently bricked at POWERED=true");
        check(!level.getBlockState(lampPowered).getValue(RedstoneLampBlock.LIT),
            "Observer falling edge must notify front neighbor so powered lamp turns off");

        resetShippedConfig();
    }

    private static void verifyLimiterMinusOneUnlimitedNotClampedToZero(MiniServerLevel level) throws Exception {
        YamlConfiguration yaml = loadConfigYaml();
        yaml.set("limiters.redstone.enabled", true);
        yaml.set("limiters.redstone.maxRedstonePerTick", -1);
        yaml.set("limiters.redstone.maxPistonPerTick", -1);
        yaml.set("limiters.redstone.maxHopperPerTick", -1);
        yaml.set("limiters.redstone.maxDispenserPerTick", -1);
        yaml.set("limiters.redstone.maxDropperPerTick", -1);
        yaml.set("limiters.redstone.maxObserverPerTick", -1);
        yaml.set("limiters.redstone.maxPistonPush", -5);
        applyConfig(yaml);

        check(UlyxConfig.getLimitersRedstoneMaxRedstonePerTick() == -1, "maxRedstonePerTick=-1 must not clamp to 0");
        check(UlyxConfig.getLimitersRedstoneMaxPistonPerTick() == -1, "maxPistonPerTick=-1 must not clamp to 0");
        check(UlyxConfig.getLimitersRedstoneMaxHopperPerTick() == -1, "maxHopperPerTick=-1 must not clamp to 0");
        check(UlyxConfig.getLimitersRedstoneMaxDispenserPerTick() == -1, "maxDispenserPerTick=-1 must not clamp to 0");
        check(UlyxConfig.getLimitersRedstoneMaxDropperPerTick() == -1, "maxDropperPerTick=-1 must not clamp to 0");
        check(UlyxConfig.getLimitersRedstoneMaxObserverPerTick() == -1, "maxObserverPerTick=-1 must not clamp to 0");
        check(UlyxConfig.getLimitersRedstoneMaxPistonPush() == 0, "maxPistonPush negative must still clamp >= 0");

        level.currentTick = 300L;
        for (int i = 0; i < 32; i++) {
            check(UlyxRedstoneLimiter.tryAcquireRedstone(level, Blocks.REDSTONE_WIRE.defaultBlockState(), Blocks.REDSTONE_WIRE),
                "maxRedstonePerTick=-1 must allow unlimited redstone updates");
            check(UlyxRedstoneLimiter.tryAcquirePiston(level), "maxPistonPerTick=-1 must allow unlimited piston updates");
            check(UlyxRedstoneLimiter.tryAcquireObserver(level), "maxObserverPerTick=-1 must allow unlimited observer updates");
            check(UlyxRedstoneLimiter.tryAcquireHopper(level), "maxHopperPerTick=-1 must allow unlimited hopper updates");
            check(UlyxRedstoneLimiter.tryAcquireDispenser(level), "maxDispenserPerTick=-1 must allow unlimited dispenser updates");
            check(UlyxRedstoneLimiter.tryAcquireDropper(level), "maxDropperPerTick=-1 must allow unlimited dropper updates");
        }

        resetShippedConfig();
    }

    private static void verifyRailOptimizationsCacheHitNoRedundantRecursion(MiniServerLevel level) throws Exception {
        PoweredRailBlock railBlock = (PoweredRailBlock) Blocks.POWERED_RAIL;
        BlockPos origin = new BlockPos(20, 80, 10);
        level.putBlock(origin.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        for (int d = 0; d < 10; d++) {
            BlockState railState = railBlock.defaultBlockState()
                .setValue(PoweredRailBlock.SHAPE, RailShape.NORTH_SOUTH)
                .setValue(PoweredRailBlock.POWERED, d < 9);
            level.putBlock(origin.south(d), railState);
        }

        // End-to-end range parity: rails 0..8 (within 8 steps of powered source) are powered, rail 9 is not
        for (int d = 0; d < 9; d++) {
            BlockPos pos = origin.south(d);
            check(UlyxRailOptimizations.computePoweredState(railBlock, level, pos, level.getBlockState(pos)),
                "Powered rail at distance " + d + " must compute powered=true");
        }
        BlockPos rail9 = origin.south(9);
        check(!UlyxRailOptimizations.computePoweredState(railBlock, level, rail9, level.getBlockState(rail9)),
            "Powered rail at distance 9 (> 8 limit) must compute powered=false");

        // Direct cache-hit verification: Boolean.TRUE and Boolean.FALSE in checkedPos must return immediately
        // with 0 calls to level.hasNeighborSignal(pos) and 0 recursive re-traversals!
        Method fasterHelper = UlyxRailOptimizations.class.getDeclaredMethod(
            "findPoweredRailSignalFaster",
            PoweredRailBlock.class,
            Level.class,
            BlockPos.class,
            boolean.class,
            int.class,
            RailShape.class,
            Map.class
        );
        fasterHelper.setAccessible(true);

        BlockPos cachedRailPos = origin.south(3);
        Map<BlockPos, Boolean> trueCache = new HashMap<>();
        trueCache.put(cachedRailPos, Boolean.TRUE);
        level.neighborSignalQueries = 0;
        boolean cachedTrueResult = (Boolean) fasterHelper.invoke(
            null, railBlock, level, cachedRailPos, false, 1, RailShape.NORTH_SOUTH, trueCache
        );
        check(cachedTrueResult, "Cache hit for Boolean.TRUE must return true");
        check(level.neighborSignalQueries == 0,
            "Cache hit for Boolean.TRUE must NOT re-query hasNeighborSignal or recurse (queries=" + level.neighborSignalQueries + ")");

        Map<BlockPos, Boolean> falseCache = new HashMap<>();
        falseCache.put(cachedRailPos, Boolean.FALSE);
        level.neighborSignalQueries = 0;
        boolean cachedFalseResult = (Boolean) fasterHelper.invoke(
            null, railBlock, level, cachedRailPos, false, 1, RailShape.NORTH_SOUTH, falseCache
        );
        check(!cachedFalseResult && level.neighborSignalQueries == 0,
            "Cache hit for Boolean.FALSE must return false with 0 signal queries");
    }

    private static void verifyChunkSentFlyingGuardCenterPriorityAndDisconnectBytecode() throws Exception {
        // 1. ServerGamePacketListenerImpl#tickPlayer must guard BOTH aboveGroundTickCount and aboveGroundVehicleTickCount with isChunkSent
        ClassNode listenerNode = readClassNode(ServerGamePacketListenerImpl.class);
        MethodNode tickPlayer = findMethod(listenerNode, "tickPlayer", "()Z");
        check(tickPlayer != null, "Missing ServerGamePacketListenerImpl#tickPlayer()Z");

        int isChunkSentCalls = 0;
        boolean sawPlayerFlyingPut = false;
        boolean sawVehicleFlyingPut = false;
        boolean seenChunkSentBeforeCurrentPut = false;
        for (AbstractInsnNode insn = tickPlayer.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof MethodInsnNode mi
                && "isChunkSent".equals(mi.name)
                && "(Lnet/minecraft/server/level/ServerPlayer;II)Z".equals(mi.desc)) {
                isChunkSentCalls++;
                seenChunkSentBeforeCurrentPut = true;
            } else if (insn instanceof FieldInsnNode fi && fi.getOpcode() == Opcodes.PUTFIELD) {
                if ("aboveGroundTickCount".equals(fi.name) && seenChunkSentBeforeCurrentPut) {
                    sawPlayerFlyingPut = true;
                    seenChunkSentBeforeCurrentPut = false;
                } else if ("aboveGroundVehicleTickCount".equals(fi.name) && seenChunkSentBeforeCurrentPut) {
                    sawVehicleFlyingPut = true;
                    seenChunkSentBeforeCurrentPut = false;
                }
            }
        }
        check(isChunkSentCalls >= 2 && sawPlayerFlyingPut && sawVehicleFlyingPut,
            "ServerGamePacketListenerImpl#tickPlayer must guard both aboveGroundTickCount and aboveGroundVehicleTickCount with isChunkSent (calls="
                + isChunkSentCalls + ", player=" + sawPlayerFlyingPut + ", vehicle=" + sawVehicleFlyingPut + ")");

        // 2. RegionizedPlayerChunkLoader$PlayerChunkLoaderData must exempt player's center chunk (player.chunkPosition()) from chunkSendBudgetNanos break
        Class<?> loaderDataClass = Class.forName(
            "ca.spottedleaf.moonrise.patches.chunk_system.player.RegionizedPlayerChunkLoader$PlayerChunkLoaderData"
        );
        ClassNode loaderDataNode = readClassNode(loaderDataClass);
        boolean foundBudgetWithCenterChunkCheck = false;
        for (MethodNode m : loaderDataNode.methods) {
            boolean readsBudget = false;
            boolean readsChunkPos = false;
            boolean callsNanoTime = false;
            for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof FieldInsnNode fi
                    && "org/ulyxspigot/ulyxspigot/UlyxConfig".equals(fi.owner)
                    && "chunkSendBudgetNanos".equals(fi.name)) {
                    readsBudget = true;
                } else if (insn instanceof MethodInsnNode mi
                    && "chunkPosition".equals(mi.name)
                    && "()Lnet/minecraft/world/level/ChunkPos;".equals(mi.desc)) {
                    readsChunkPos = true;
                } else if (insn instanceof MethodInsnNode mi
                    && "java/lang/System".equals(mi.owner)
                    && "nanoTime".equals(mi.name)) {
                    callsNanoTime = true;
                }
            }
            if (readsBudget && readsChunkPos && callsNanoTime) {
                foundBudgetWithCenterChunkCheck = true;
                break;
            }
        }
        check(foundBudgetWithCenterChunkCheck,
            "RegionizedPlayerChunkLoader$PlayerChunkLoaderData must prioritize player.chunkPosition() over chunkSendBudgetNanos break");

        // 3. PlayerList#remove must invoke both MiningPatternAlerts.onPlayerQuit and LineOfSightHider.onPlayerDisconnect
        ClassNode playerListNode = readClassNode(PlayerList.class);
        boolean hasMiningQuitHook = false;
        boolean hasLoSDisconnectHook = false;
        for (MethodNode m : playerListNode.methods) {
            if (!"remove".equals(m.name)) continue;
            for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode mi && mi.getOpcode() == Opcodes.INVOKESTATIC) {
                    if ("org/ulyxspigot/ulyxspigot/antixray/MiningPatternAlerts".equals(mi.owner)
                        && "onPlayerQuit".equals(mi.name)) {
                        hasMiningQuitHook = true;
                    } else if ("org/ulyxspigot/ulyxspigot/antixray/LineOfSightHider".equals(mi.owner)
                        && "onPlayerDisconnect".equals(mi.name)) {
                        hasLoSDisconnectHook = true;
                    }
                }
            }
        }
        check(hasMiningQuitHook && hasLoSDisconnectHook,
            "PlayerList#remove must invoke both MiningPatternAlerts.onPlayerQuit and LineOfSightHider.onPlayerDisconnect");
    }

    private static ClassNode readClassNode(Class<?> targetClass) throws Exception {
        String resource = "/" + targetClass.getName().replace('.', '/') + ".class";
        try (InputStream in = Objects.requireNonNull(targetClass.getResourceAsStream(resource), "Missing class resource " + resource)) {
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode m : node.methods) {
            if (name.equals(m.name) && desc.equals(m.desc)) {
                return m;
            }
        }
        return null;
    }

    // =========================================================================
    // Isolated Headless ServerLevel & Bukkit Stubs
    // =========================================================================
    private record QueuedBlockEvent(BlockPos pos, Block block, int id, int param) {}

    private static final class MiniServerLevel extends ServerLevel {
        long currentTick;
        Map<BlockPos, BlockState> blocks;
        Map<BlockPos, BlockEntity> tileEntities;
        Map<Long, LevelChunk> chunks;
        Set<QueuedBlockEvent> queuedBlockEvents;
        LevelTicks<Block> blockTicks;
        WorldBorder border;
        Object moonriseFullChunks;
        Method moonriseFullChunksPut;
        int neighborSignalQueries;

        private MiniServerLevel() {
            super(null, null, null, null, null, null, false, 0L, List.of(), false, null, null, null, null, null, null);
            throw new AssertionError("Allocated via Unsafe only");
        }

        static MiniServerLevel create(String worldName, CraftServer craftServer) throws Exception {
            MiniServerLevel level = (MiniServerLevel) UNSAFE.allocateInstance(MiniServerLevel.class);
            level.currentTick = 1L;
            level.blocks = new HashMap<>();
            level.tileEntities = new HashMap<>();
            level.chunks = new HashMap<>();
            level.queuedBlockEvents = new LinkedHashSet<>();
            level.border = new WorldBorder();
            level.blockTicks = new LevelTicks<>(chunkPos -> true);
            for (int cx = -1; cx <= 3; cx++) {
                for (int cz = -1; cz <= 3; cz++) {
                    level.blockTicks.addContainer(new ChunkPos(cx, cz), new LevelChunkTicks<>());
                }
            }

            setIfPresent(Level.class, level, "random", RandomSource.create(42L));
            setIfPresent(Level.class, level, "thread", Thread.currentThread());
            setIfPresent(Level.class, level, "isClientSide", false);
            setIfPresent(Level.class, level, "registryAccess", REGISTRIES);
            setIfPresent(Level.class, level, "chunkPacketBlockController", ChunkPacketBlockController.NO_OPERATION_INSTANCE);
            setIfPresent(Level.class, level, "neighborUpdater", new CollectingNeighborUpdater(level, 1_000_000));
            setIfPresent(Level.class, level, "capturedTileEntities", new HashMap<>());
            setIfPresent(Level.class, level, "capturedBlockStates", new LinkedHashMap<>());
            setIfPresent(Level.class, level, "blockEntityTickers", new ArrayList<>());
            setIfPresent(ServerLevel.class, level, "dragonParts", new Int2ObjectOpenHashMap<>());
            setIfPresent(Level.class, level, "dimension",
                ResourceKey.create(Registries.DIMENSION, Identifier.parse("ulyx:" + worldName)));
            setIfPresent(Level.class, level, "minY", -64);
            setIfPresent(Level.class, level, "height", 384);
            setIfPresent(Level.class, level, "maxY", 319);
            setIfPresent(Level.class, level, "minSectionY", -4);
            setIfPresent(Level.class, level, "maxSectionY", 19);
            setIfPresent(Level.class, level, "sectionsCount", 24);

            SpigotWorldConfig swc = (SpigotWorldConfig) UNSAFE.allocateInstance(SpigotWorldConfig.class);
            swc.hopperTransfer = 8;
            swc.hopperCheck = 1;
            swc.hopperAmount = 1;
            setIfPresent(Level.class, level, "spigotConfig", swc);

            WorldConfiguration wc = (WorldConfiguration) UNSAFE.allocateInstance(WorldConfiguration.class);
            setIfPresent(WorldConfiguration.class, wc, "spigotConfig", swc);
            populateConfigurationParts(wc);
            setIfPresent(Level.class, level, "paperConfig", wc);
            org.purpurmc.purpur.PurpurWorldConfig pwc = (org.purpurmc.purpur.PurpurWorldConfig) UNSAFE.allocateInstance(org.purpurmc.purpur.PurpurWorldConfig.class);
            pwc.pistonBlockPushLimit = 12;
            pwc.entitiesCanUsePortals = true;
            pwc.tickFluids = true;
            pwc.dispenserApplyCursedArmor = true;
            pwc.dragonEggTeleport = true;
            pwc.piglinPortalSpawnModifier = 2000;
            pwc.doorRequiresRedstone = new ArrayList<>();
            pwc.itemImmuneToCactus = new ArrayList<>();
            pwc.itemImmuneToExplosion = new ArrayList<>();
            pwc.itemImmuneToFire = new ArrayList<>();
            pwc.itemImmuneToLightning = new ArrayList<>();
            setIfPresent(Level.class, level, "purpurConfig", pwc);

            ServerLevelData levelData = (ServerLevelData) Proxy.newProxyInstance(
                ServerLevelData.class.getClassLoader(),
                new Class<?>[]{ServerLevelData.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getGameTime", "getDayTime" -> level.currentTick;
                    case "isRaining", "isThundering", "isHardcore", "isInitialized" -> false;
                    default -> defaultPrimitive(method.getReturnType());
                }
            );
            for (Field f : Level.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && f.getType().isAssignableFrom(levelData.getClass())) {
                    f.setAccessible(true);
                    f.set(level, levelData);
                }
            }
            for (Field f : ServerLevel.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers())) {
                    if (f.getType().isAssignableFrom(levelData.getClass())) {
                        f.setAccessible(true);
                        f.set(level, levelData);
                    } else if (LevelData.class.isAssignableFrom(f.getType()) && !f.getType().isInterface()) {
                        f.setAccessible(true);
                        f.set(level, UNSAFE.allocateInstance(f.getType()));
                    }
                }
            }

            for (Field f : Level.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && f.getType() == CraftServer.class) {
                    f.setAccessible(true);
                    f.set(level, craftServer);
                }
            }
            CraftWorld craftWorld = (CraftWorld) UNSAFE.allocateInstance(CraftWorld.class);
            setIfPresent(CraftWorld.class, craftWorld, "world", level);
            for (Field f : Level.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && f.getType() == CraftWorld.class) {
                    f.setAccessible(true);
                    f.set(level, craftWorld);
                }
            }

            ServerChunkCache chunkCache = (ServerChunkCache) UNSAFE.allocateInstance(ServerChunkCache.class);
            setIfPresent(ServerChunkCache.class, chunkCache, "level", level);
            Field fullChunksField = findField(ServerChunkCache.class, "fullChunks");
            if (fullChunksField != null) {
                Constructor<?> tableCtor = fullChunksField.getType().getDeclaredConstructor();
                tableCtor.setAccessible(true);
                Object table = tableCtor.newInstance();
                fullChunksField.set(chunkCache, table);
                level.moonriseFullChunks = table;
                for (Method m : table.getClass().getMethods()) {
                    if (m.getName().equals("put") && m.getParameterCount() == 2 && m.getParameterTypes()[0] == long.class) {
                        level.moonriseFullChunksPut = m;
                        break;
                    }
                }
            }
            for (Field f : ServerLevel.class.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && f.getType().isAssignableFrom(ServerChunkCache.class)) {
                    f.setAccessible(true);
                    f.set(level, chunkCache);
                }
            }

            initEmptyEntityLookup(level);
            for (int cx = 0; cx <= 2; cx++) {
                for (int cz = 0; cz <= 2; cz++) {
                    level.ensureChunk(cx, cz);
                }
            }
            return level;
        }

        private static void initEmptyEntityLookup(ServerLevel level) throws Exception {
            for (Method m : Level.class.getMethods()) {
                if (m.getName().equals("moonrise$setEntityLookup") && m.getParameterCount() == 1) {
                    Object lookup = null;
                    try {
                        Class<?> serverLookupClass = Class.forName(
                            "ca.spottedleaf.moonrise.patches.chunk_system.level.entity.server.ServerEntityLookup"
                        );
                        Class<?> callbacksClass = null;
                        for (Class<?> inner : ServerLevel.class.getDeclaredClasses()) {
                            if (inner.getSimpleName().equals("EntityCallbacks")) {
                                callbacksClass = inner;
                                break;
                            }
                        }
                        if (callbacksClass != null) {
                            Constructor<?> cbCtor = callbacksClass.getDeclaredConstructor(ServerLevel.class);
                            cbCtor.setAccessible(true);
                            Object callbacks = cbCtor.newInstance(level);
                            for (Constructor<?> lCtor : serverLookupClass.getDeclaredConstructors()) {
                                if (lCtor.getParameterCount() == 2) {
                                    lCtor.setAccessible(true);
                                    lookup = lCtor.newInstance(level, callbacks);
                                    break;
                                }
                            }
                        }
                        if (lookup == null) {
                            lookup = UNSAFE.allocateInstance(serverLookupClass);
                            for (Class<?> c = serverLookupClass; c != null && c != Object.class; c = c.getSuperclass()) {
                                for (Field f : c.getDeclaredFields()) {
                                    if (Modifier.isStatic(f.getModifiers())) continue;
                                    f.setAccessible(true);
                                    Class<?> ft = f.getType();
                                    if (ft == SynchronisedLong2ObjectMap.class) {
                                        f.set(lookup, new SynchronisedLong2ObjectMap<>(64));
                                    } else if (ft == Level.class || ft == ServerLevel.class) {
                                        f.set(lookup, level);
                                    } else if (ft == Map.class || ft == HashMap.class) {
                                        f.set(lookup, new HashMap<>());
                                    } else if (ft.isArray()) {
                                        f.set(lookup, Array.newInstance(ft.getComponentType(), 0));
                                    } else if (!ft.isPrimitive() && !ft.isInterface() && !Modifier.isAbstract(ft.getModifiers()) && f.get(lookup) == null) {
                                        try {
                                            Constructor<?> ctor = ft.getDeclaredConstructor();
                                            ctor.setAccessible(true);
                                            f.set(lookup, ctor.newInstance());
                                        } catch (NoSuchMethodException ignored) {
                                        }
                                    }
                                }
                            }
                        }
                    } catch (ClassNotFoundException ignored) {
                    }
                    if (lookup != null) {
                        m.invoke(level, lookup);
                    }
                    break;
                }
            }
        }

        private LevelChunk ensureChunk(int cx, int cz) throws Exception {
            long key = CoordinateUtils.getChunkKey(cx, cz);
            LevelChunk existing = this.chunks.get(key);
            if (existing != null) return existing;

            LevelChunk chunk = (LevelChunk) UNSAFE.allocateInstance(LevelChunk.class);
            setIfPresent(LevelChunk.class, chunk, "level", this);
            setIfPresent(ChunkAccess.class, chunk, "chunkPos", new ChunkPos(cx, cz));
            LevelHeightAccessor heightAccessor = LevelHeightAccessor.create(-64, 384);
            setIfPresent(ChunkAccess.class, chunk, "levelHeightAccessor", heightAccessor);
            setIfPresent(LevelChunk.class, chunk, "minSection", -4);
            setIfPresent(ChunkAccess.class, chunk, "minY", -64);
            setIfPresent(ChunkAccess.class, chunk, "height", 384);

            IdMapper<Holder<Biome>> biomeIds = new IdMapper<>();
            Holder<Biome> biome = Holder.direct(new Biome.BiomeBuilder()
                .temperature(0.8F).downfall(0.4F)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3F76E4).build())
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .mobSpawnSettings(MobSpawnSettings.EMPTY)
                .build());
            biomeIds.add(biome);

            LevelChunkSection[] sections = new LevelChunkSection[24];
            for (int s = 0; s < sections.length; s++) {
                sections[s] = new LevelChunkSection(
                    new PalettedContainer<>(Blocks.AIR.defaultBlockState(), Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY)),
                    new PalettedContainer<>(biome, Strategy.createForBiomes(biomeIds))
                );
            }
            setIfPresent(ChunkAccess.class, chunk, "sections", sections);
            setIfPresent(ChunkAccess.class, chunk, "heightmaps", new EnumMap<>(Heightmap.Types.class));
            setIfPresent(ChunkAccess.class, chunk, "blockEntities", new LinkedHashMap<BlockPos, BlockEntity>());

            this.chunks.put(key, chunk);
            if (this.moonriseFullChunks != null && this.moonriseFullChunksPut != null) {
                this.moonriseFullChunksPut.invoke(this.moonriseFullChunks, key, chunk);
            }
            return chunk;
        }

        void putBlock(BlockPos pos, BlockState state) {
            BlockPos imm = pos.immutable();
            if (state.isAir()) {
                this.blocks.remove(imm);
                this.tileEntities.remove(imm);
            } else {
                this.blocks.put(imm, state);
            }
            try {
                int cx = imm.getX() >> 4;
                int cz = imm.getZ() >> 4;
                LevelChunk chunk = ensureChunk(cx, cz);
                int sectionIndex = (imm.getY() - (-64)) >> 4;
                if (sectionIndex >= 0 && sectionIndex < chunk.getSections().length) {
                    chunk.getSections()[sectionIndex].setBlockState(imm.getX() & 15, imm.getY() & 15, imm.getZ() & 15, state);
                }
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        }

        void runScheduledBlockTicks(int maxTicks) {
            this.blockTicks.tick(this.currentTick, maxTicks, (pos, block) -> {
                BlockState state = this.getBlockState(pos);
                if (state.is(block)) {
                    state.tick(this, pos, this.getRandom());
                }
            });
        }

        void finalizeAllMovingPistons() {
            for (int tickStep = 0; tickStep < 6; tickStep++) {
                List<BlockEntity> current = new ArrayList<>(this.tileEntities.values());
                boolean any = false;
                for (BlockEntity be : current) {
                    if (be instanceof PistonMovingBlockEntity pmbe && !pmbe.isRemoved()) {
                        any = true;
                        BlockPos pos = pmbe.getBlockPos();
                        PistonMovingBlockEntity.tick(this, pos, this.getBlockState(pos), pmbe);
                    }
                }
                if (!any) break;
            }
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return this.blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return this.getBlockState(pos).getFluidState();
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return this.tileEntities.get(pos);
        }

        @Override
        public void setBlockEntity(BlockEntity blockEntity) {
            BlockPos imm = blockEntity.getBlockPos().immutable();
            blockEntity.setLevel(this);
            this.tileEntities.put(imm, blockEntity);
            LevelChunk chunk = this.chunks.get(CoordinateUtils.getChunkKey(imm));
            if (chunk != null) {
                chunk.getBlockEntities().put(imm, blockEntity);
            }
        }

        @Override
        public void removeBlockEntity(BlockPos pos) {
            BlockPos imm = pos.immutable();
            BlockEntity removed = this.tileEntities.remove(imm);
            if (removed != null) {
                removed.setRemoved();
            }
            LevelChunk chunk = this.chunks.get(CoordinateUtils.getChunkKey(imm));
            if (chunk != null) {
                chunk.getBlockEntities().remove(imm);
            }
        }

        @Override
        public boolean setBlock(BlockPos pos, BlockState state, int flags, int recursionLeft) {
            BlockState old = this.getBlockState(pos);
            if (old == state) {
                return false;
            }
            if (!old.is(state.getBlock())) {
                this.removeBlockEntity(pos);
            }
            this.putBlock(pos, state);
            if ((flags & 16) == 0 && recursionLeft > 0) {
                int shapeFlags = flags & -34;
                old.updateIndirectNeighbourShapes(this, pos, shapeFlags, recursionLeft - 1);
                state.updateNeighbourShapes(this, pos, shapeFlags, recursionLeft - 1);
                state.updateIndirectNeighbourShapes(this, pos, shapeFlags, recursionLeft - 1);
            }
            if ((flags & 1) != 0) {
                this.updateNeighborsAt(pos, old.getBlock());
            }
            return true;
        }

        @Override
        public boolean removeBlock(BlockPos pos, boolean isMoving) {
            return this.setBlock(pos, Blocks.AIR.defaultBlockState(), 3 | (isMoving ? 64 : 0), 512);
        }

        @Override
        public LevelTicks<Block> getBlockTicks() {
            return this.blockTicks;
        }

        @Override
        public void blockEvent(BlockPos pos, Block block, int id, int param) {
            this.queuedBlockEvents.add(new QueuedBlockEvent(pos.immutable(), block, id, param));
        }

        @Override
        public boolean hasNeighborSignal(BlockPos pos) {
            this.neighborSignalQueries++;
            return super.hasNeighborSignal(pos);
        }

        @Override
        public void playSound(Entity entity, BlockPos pos, SoundEvent sound, SoundSource category, float volume, float pitch) {
        }

        @Override
        public void gameEvent(Holder<GameEvent> event, Vec3 emitterPos, GameEvent.Context emitter) {
        }

        @Override
        public void levelEvent(Entity entity, int type, BlockPos pos, int data) {
        }

        @Override
        public void sendBlockUpdated(BlockPos pos, BlockState oldState, BlockState newState, int flags) {
        }

        @Override
        public void blockEntityChanged(BlockPos pos) {
        }

        @Override
        public WorldBorder getWorldBorder() {
            return this.border;
        }

        @Override
        public FeatureFlagSet enabledFeatures() {
            return FeatureFlags.DEFAULT_FLAGS;
        }

        @Override
        public RegistryAccess registryAccess() {
            return REGISTRIES;
        }

        @Override
        public List<Entity> getEntities(Entity except, AABB box, Predicate<? super Entity> predicate) {
            return Collections.emptyList();
        }

        @Override
        public <T extends Entity> void getEntities(
            EntityTypeTest<Entity, T> entityTypeTest, AABB boundingBox, Predicate<? super T> predicate, List<? super T> into, int maxCount
        ) {
        }
    }

    private static CraftServer installBukkitStubs() throws Exception {
        GlobalConfiguration gc = new GlobalConfiguration();
        populateConfigurationParts(gc);
        Field gcInstance = findField(GlobalConfiguration.class, "instance");
        if (gcInstance != null) {
            gcInstance.set(null, gc);
        }

        Logger logger = Logger.getLogger("RuntimeBugFixesRegression");
        PluginManager pmProxy = (PluginManager) Proxy.newProxyInstance(
            PluginManager.class.getClassLoader(),
            new Class<?>[]{PluginManager.class},
            (proxy, method, args) -> {
                if ("callEvent".equals(method.getName()) && args != null && args.length == 1) {
                    Event ev = (Event) args[0];
                    for (RegisteredListener registration : ev.getHandlers().getRegisteredListeners()) {
                        registration.callEvent(ev);
                    }
                    return null;
                }
                return defaultPrimitive(method.getReturnType());
            }
        );

        SimplePluginManager spm = (SimplePluginManager) UNSAFE.allocateInstance(SimplePluginManager.class);
        spm.paperPluginManager = pmProxy;

        CraftServer craftServer = (CraftServer) UNSAFE.allocateInstance(CraftServer.class);
        setIfPresent(CraftServer.class, craftServer, "pluginManager", spm);
        setIfPresent(CraftServer.class, craftServer, "logger", logger);
        setIfPresent(CraftServer.class, craftServer, "serverName", "UlyxSpigot");
        setIfPresent(CraftServer.class, craftServer, "warningState", Warning.WarningState.DEFAULT);

        Field bukkitServer = findField(Bukkit.class, "server");
        if (bukkitServer != null) {
            bukkitServer.set(null, craftServer);
        }
        return craftServer;
    }

    private static void populateConfigurationParts(Object root) throws Exception {
        populateConfigurationParts(root, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private static void populateConfigurationParts(Object parent, Set<Object> visited) throws Exception {
        if (parent == null || !visited.add(parent)) return;
        Class<?> parentClass = parent.getClass();
        for (Field f : parentClass.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || f.isSynthetic()) continue;
            Class<?> ft = f.getType();
            if (!ConfigurationPart.class.isAssignableFrom(ft) || ft.isInterface() || Modifier.isAbstract(ft.getModifiers())) {
                continue;
            }
            f.setAccessible(true);
            Object child = f.get(parent);
            if (child == null) {
                try {
                    Constructor<?> innerCtor = ft.getDeclaredConstructor(parentClass);
                    innerCtor.setAccessible(true);
                    child = innerCtor.newInstance(parent);
                } catch (ReflectiveOperationException e1) {
                    try {
                        Constructor<?> noArgCtor = ft.getDeclaredConstructor();
                        noArgCtor.setAccessible(true);
                        child = noArgCtor.newInstance();
                    } catch (ReflectiveOperationException e2) {
                        child = UNSAFE.allocateInstance(ft);
                    }
                }
                f.set(parent, child);
            }
            if (child != null) {
                populateConfigurationParts(child, visited);
            }
        }
    }

    private static void writeShippedConfigBytes() throws Exception {
        CONFIG_FILE.getParentFile().mkdirs();
        try (InputStream in = Objects.requireNonNull(
            UlyxConfig.class.getResourceAsStream("/configurations/ulyxspigot.yml"), "Missing bundled ulyxspigot.yml")) {
            Files.write(CONFIG_FILE.toPath(), in.readAllBytes());
        }
    }

    private static void resetShippedConfig() throws Exception {
        writeShippedConfigBytes();
        UlyxConfig.reload();
    }

    private static YamlConfiguration loadConfigYaml() {
        return YamlConfiguration.loadConfiguration(CONFIG_FILE);
    }

    private static void applyConfig(YamlConfiguration yaml) throws Exception {
        yaml.save(CONFIG_FILE);
        UlyxConfig.reload();
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static Unsafe lookupUnsafe() {
        try {
            Field f = Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (Unsafe) f.get(null);
        } catch (ReflectiveOperationException ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static Field findField(Class<?> owner, String name) {
        for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }

    private static void setIfPresent(Class<?> owner, Object target, String fieldName, Object value) throws IllegalAccessException {
        Field f = findField(owner, fieldName);
        if (f != null && (value == null || f.getType().isPrimitive() || f.getType().isInstance(value))) {
            f.set(target, value);
        }
    }

    private static Object defaultPrimitive(Class<?> returnType) {
        if (returnType == boolean.class) return false;
        if (returnType == byte.class) return (byte) 0;
        if (returnType == short.class) return (short) 0;
        if (returnType == int.class) return 0;
        if (returnType == long.class) return 0L;
        if (returnType == float.class) return 0.0F;
        if (returnType == double.class) return 0.0D;
        if (returnType == char.class) return '\0';
        return null;
    }
}
