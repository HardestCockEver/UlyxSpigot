package org.ulyxspigot.bench.hopper;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import io.papermc.paper.ServerBuildInfo;
import java.io.File;
import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.data.type.Chest;
import org.bukkit.block.data.type.Hopper;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.HopperInventorySearchEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.limiters.UlyxRedstoneLimiter;

/**
 * Disposable-world hopper matrix benchmark and conservation verifier for UlyxSpigot (S18).
 *
 * Modes (-Dulyx.hopperMode):
 *  - verifyLive    : Verifies 8-tick transfer cooldown invariance under mid-cooldown drop-ins,
 *                    full-target throttle vs independent input polling, Bukkit inventory events,
 *                    HopperInventorySearchEvent bypass, and creates an in-flight mid-transfer
 *                    multi-hopper snapshot before saving & shutting down.
 *  - verifyRestart : Verifies 100% post-restart item conservation immediately on tick 1 and
 *                    after complete draining of in-flight hoppers.
 *  - benchmark     : Runs warmed ABCD-DCBA interleaved measurements across all 4 hopper flag
 *                    combinations (M0_both_off, M1_throttle_only, M2_idle_backoff_only, M3_both_on)
 *                    on idle-open, idle-capped, full-target, and mixed hopper arrays, plus exact
 *                    probe-count and boundary parameter audits.
 */
public final class HopperMatrixPlugin extends JavaPlugin implements Listener {
    private static final int RIG4_IRON = 24;
    private static final int RIG4_REDSTONE = 12;
    private static final int RIG3_LAPIS = 8;
    private static final int RIG3_GOLD = 12;
    private static final int RIG1_EMERALD_BATCH1 = 6;
    private static final int RIG1_EMERALD_BATCH2 = 4;
    private static final int RIG2_INITIAL_DIAMOND = 1;
    private static final int RIG2_ADDED_DIAMOND = 4;
    private static final int RIG2_REMAINING_COBBLE = 26 * 64;
    private static final int EXPECTED_TOTAL_ITEMS =
        (RIG1_EMERALD_BATCH1 + RIG1_EMERALD_BATCH2)
            + (RIG2_INITIAL_DIAMOND + RIG2_ADDED_DIAMOND)
            + RIG2_REMAINING_COBBLE
            + RIG3_LAPIS
            + RIG3_GOLD
            + RIG4_IRON
            + RIG4_REDSTONE;

    private World world;
    private ServerLevel serverLevel;
    private String mode;
    private String configId;
    private Path resultFile;

    private Field idleProbeDelayField;
    private Field lastIdleProbeField;
    private Field fullTargetField;
    private Field lastFullTargetProbeField;
    private Field disableBlockEntityTickingField;
    private Field limiterStatesField;
    private Field limiterTickField;
    private Field limiterHopperField;

    private VerifyLiveDriver liveDriver;
    private VerifyRestartDriver restartDriver;
    private BenchmarkDriver benchmarkDriver;

    @Override
    public void onEnable() {
        try {
            if (!Boolean.getBoolean("ulyx.disposableProbe")) {
                throw new IllegalStateException("HopperMatrixPlugin may only run on a disposable server");
            }
            verifyBranding();
            initReflection();

            this.mode = System.getProperty("ulyx.hopperMode", "").trim();
            this.configId = System.getProperty("ulyx.hopperConfigId", "M0_both_off").trim();
            String outPath = System.getProperty("ulyx.hopperResultFile", "").trim();
            if (outPath.isEmpty()) {
                throw new IllegalStateException("Missing -Dulyx.hopperResultFile");
            }
            this.resultFile = Path.of(outPath);

            this.world = Bukkit.getWorlds().getFirst();
            this.serverLevel = ((CraftWorld) this.world).getHandle();
            configureDeterministicWorld(this.world);

            Bukkit.getScheduler().runTaskLater(this, () -> {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "version");
            }, 1L);

            Bukkit.getPluginManager().registerEvents(this, this);

            switch (this.mode) {
                case "verifyLive" -> {
                    this.liveDriver = new VerifyLiveDriver();
                    this.liveDriver.setup();
                }
                case "verifyRestart" -> {
                    this.restartDriver = new VerifyRestartDriver();
                    this.restartDriver.setup();
                }
                case "benchmark" -> {
                    this.benchmarkDriver = new BenchmarkDriver();
                    this.benchmarkDriver.setup();
                }
                default -> throw new IllegalArgumentException("Unknown ulyx.hopperMode: " + this.mode);
            }
        } catch (Throwable t) {
            failAndShutdown("Initialization failure", t);
        }
    }

    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
        try {
            if (this.liveDriver != null) {
                this.liveDriver.onTickEnd(event);
            } else if (this.restartDriver != null) {
                this.restartDriver.onTickEnd(event);
            } else if (this.benchmarkDriver != null) {
                this.benchmarkDriver.onTickEnd(event);
            }
        } catch (Throwable t) {
            failAndShutdown("Tick failure at tick " + event.getTickNumber(), t);
        }
    }

    private void verifyBranding() {
        if (!Bukkit.getName().equals("UlyxSpigot") || Bukkit.getVersionMessage().contains("Paper")) {
            throw new IllegalStateException("Unexpected Bukkit brand/version: " + Bukkit.getName() + " / " + Bukkit.getVersionMessage());
        }
        ServerBuildInfo build = ServerBuildInfo.buildInfo();
        if (!build.isBrandCompatible(ServerBuildInfo.BRAND_PAPER_ID)
            || !build.brandId().asString().equals("ulyxspigot:ulyxspigot")) {
            throw new IllegalStateException("Unexpected ServerBuildInfo: " + build.brandId());
        }
    }

    private void initReflection() throws ReflectiveOperationException {
        this.idleProbeDelayField = HopperBlockEntity.class.getDeclaredField("idleProbeDelay");
        this.idleProbeDelayField.setAccessible(true);
        this.lastIdleProbeField = HopperBlockEntity.class.getDeclaredField("lastIdleProbe");
        this.lastIdleProbeField.setAccessible(true);
        this.fullTargetField = HopperBlockEntity.class.getDeclaredField("fullTarget");
        this.fullTargetField.setAccessible(true);
        this.lastFullTargetProbeField = HopperBlockEntity.class.getDeclaredField("lastFullTargetProbe");
        this.lastFullTargetProbeField.setAccessible(true);

        this.disableBlockEntityTickingField = UlyxConfig.class.getDeclaredField("performanceDisableBlockEntityTicking");
        this.disableBlockEntityTickingField.setAccessible(true);

        this.limiterStatesField = UlyxRedstoneLimiter.class.getDeclaredField("STATES");
        this.limiterStatesField.setAccessible(true);
        Class<?> tickStateClass = null;
        for (Class<?> inner : UlyxRedstoneLimiter.class.getDeclaredClasses()) {
            if (inner.getSimpleName().equals("TickState")) {
                tickStateClass = inner;
                break;
            }
        }
        if (tickStateClass == null) {
            throw new IllegalStateException("Missing UlyxRedstoneLimiter$TickState");
        }
        this.limiterTickField = tickStateClass.getDeclaredField("tick");
        this.limiterTickField.setAccessible(true);
        this.limiterHopperField = tickStateClass.getDeclaredField("hopper");
        this.limiterHopperField.setAccessible(true);
    }

    private static void configureDeterministicWorld(World w) {
        w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        w.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
        for (Entity e : w.getEntities()) {
            if (!(e instanceof org.bukkit.entity.Player)) {
                e.remove();
            }
        }
    }

    private void failAndShutdown(String context, Throwable failure) {
        getLogger().severe("FAIL [" + context + "]: " + failure);
        failure.printStackTrace();
        try {
            if (this.disableBlockEntityTickingField != null) {
                this.disableBlockEntityTickingField.setBoolean(null, false);
            }
        } catch (Throwable ignored) {
        }
        Bukkit.shutdown();
    }

    private HopperBlockEntity getNmsHopper(int x, int y, int z) {
        BlockEntity be = this.serverLevel.getBlockEntity(new BlockPos(x, y, z));
        if (!(be instanceof HopperBlockEntity hopper)) {
            throw new IllegalStateException("Expected HopperBlockEntity at " + x + "," + y + "," + z + " got " + be);
        }
        return hopper;
    }

    private void placeHopper(int x, int y, int z, BlockFace facing) {
        Block block = this.world.getBlockAt(x, y, z);
        Hopper data = (Hopper) Material.HOPPER.createBlockData();
        data.setFacing(facing);
        data.setEnabled(true);
        block.setBlockData(data, false);
    }

    private void placeDoubleChest(int xWest, int y, int z) {
        Block b1 = this.world.getBlockAt(xWest, y, z);
        Block b2 = this.world.getBlockAt(xWest + 1, y, z);
        Chest c1 = (Chest) Material.CHEST.createBlockData();
        c1.setFacing(BlockFace.NORTH);
        c1.setType(Chest.Type.LEFT);
        Chest c2 = (Chest) Material.CHEST.createBlockData();
        c2.setFacing(BlockFace.NORTH);
        c2.setType(Chest.Type.RIGHT);
        b1.setBlockData(c1, false);
        b2.setBlockData(c2, false);
        if (((Container) b1.getState()).getInventory().getSize() != 54) {
            c1.setType(Chest.Type.RIGHT);
            c2.setType(Chest.Type.LEFT);
            b1.setBlockData(c1, false);
            b2.setBlockData(c2, false);
        }
        if (((Container) b1.getState()).getInventory().getSize() != 54) {
            throw new AssertionError("Failed to form 54-slot double chest at " + xWest + "," + y + "," + z);
        }
    }

    private Inventory inv(int x, int y, int z) {
        return ((Container) this.world.getBlockAt(x, y, z).getState()).getInventory();
    }

    private int countMat(int x, int y, int z, Material mat) {
        int sum = 0;
        for (ItemStack item : inv(x, y, z)) {
            if (item != null && item.getType() == mat) {
                sum += item.getAmount();
            }
        }
        return sum;
    }

    private Map<String, Integer> snapshotAllVerifyRigs() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        int emeralds = countMat(8, 100, 8, Material.EMERALD) + countMat(8, 101, 8, Material.EMERALD);
        int diamonds = countMat(40, 100, 8, Material.DIAMOND)
            + countMat(40, 101, 8, Material.DIAMOND)
            + countMat(40, 102, 8, Material.DIAMOND);
        int cobble = countMat(40, 100, 8, Material.COBBLESTONE)
            + countMat(40, 101, 8, Material.COBBLESTONE)
            + countMat(40, 102, 8, Material.COBBLESTONE);
        int lapis = countMat(72, 100, 8, Material.LAPIS_LAZULI)
            + countMat(72, 101, 8, Material.LAPIS_LAZULI)
            + countMat(72, 102, 8, Material.LAPIS_LAZULI);
        int gold = countMat(76, 98, 8, Material.GOLD_INGOT)
            + countMat(76, 99, 8, Material.GOLD_INGOT)
            + countMat(76, 100, 8, Material.GOLD_INGOT);
        int iron = countMat(104, 100, 8, Material.IRON_INGOT)
            + countMat(104, 101, 8, Material.IRON_INGOT)
            + countMat(104, 102, 8, Material.IRON_INGOT)
            + countMat(104, 103, 8, Material.IRON_INGOT);
        int redstone = countMat(104, 100, 8, Material.REDSTONE)
            + countMat(104, 101, 8, Material.REDSTONE)
            + countMat(104, 102, 8, Material.REDSTONE)
            + countMat(104, 103, 8, Material.REDSTONE);

        counts.put("EMERALD", emeralds);
        counts.put("DIAMOND", diamonds);
        counts.put("COBBLESTONE", cobble);
        counts.put("LAPIS_LAZULI", lapis);
        counts.put("GOLD_INGOT", gold);
        counts.put("IRON_INGOT", iron);
        counts.put("REDSTONE", redstone);
        int total = emeralds + diamonds + cobble + lapis + gold + iron + redstone;
        counts.put("TOTAL", total);
        return counts;
    }

    private Map<String, Integer> snapshotRig4Stages() {
        Map<String, Integer> stages = new LinkedHashMap<>();
        int src = countMat(104, 103, 8, Material.IRON_INGOT) + countMat(104, 103, 8, Material.REDSTONE);
        int hopA = countMat(104, 102, 8, Material.IRON_INGOT) + countMat(104, 102, 8, Material.REDSTONE);
        int hopB = countMat(104, 101, 8, Material.IRON_INGOT) + countMat(104, 101, 8, Material.REDSTONE);
        int dst = countMat(104, 100, 8, Material.IRON_INGOT) + countMat(104, 100, 8, Material.REDSTONE);
        stages.put("source_barrel", src);
        stages.put("hopper_a", hopA);
        stages.put("hopper_b", hopB);
        stages.put("dest_barrel", dst);
        stages.put("hopper_a_cooldown", getNmsHopper(104, 102, 8).cooldownTime);
        stages.put("hopper_b_cooldown", getNmsHopper(104, 101, 8).cooldownTime);
        stages.put("sum", src + hopA + hopB + dst);
        return stages;
    }

    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    private static List<Integer> diffs(List<Integer> ticks) {
        List<Integer> out = new ArrayList<>(Math.max(0, ticks.size() - 1));
        for (int i = 1; i < ticks.size(); i++) {
            out.add(ticks.get(i) - ticks.get(i - 1));
        }
        return out;
    }

    private void writeJsonResult(Map<String, Object> root) throws IOException {
        if (this.resultFile.getParent() != null) {
            Files.createDirectories(this.resultFile.getParent());
        }
        Files.writeString(this.resultFile, toJson(root, 0), StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    private static String toJson(Object val, int indent) {
        String pad = "  ".repeat(indent);
        String nextPad = "  ".repeat(indent + 1);
        if (val == null) {
            return "null";
        }
        if (val instanceof Boolean || val instanceof Integer || val instanceof Long) {
            return val.toString();
        }
        if (val instanceof Number num) {
            double d = num.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                return "null";
            }
            return String.format(Locale.ROOT, "%.4f", d);
        }
        if (val instanceof String s) {
            StringBuilder sb = new StringBuilder("\"");
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '"' -> sb.append("\\\"");
                    case '\\' -> sb.append("\\\\");
                    case '\n' -> sb.append("\\n");
                    case '\r' -> sb.append("\\r");
                    case '\t' -> sb.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                        } else {
                            sb.append(c);
                        }
                    }
                }
            }
            sb.append('"');
            return sb.toString();
        }
        if (val instanceof Map<?, ?> map) {
            if (map.isEmpty()) {
                return "{}";
            }
            StringBuilder sb = new StringBuilder("{\n");
            int idx = 0;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                sb.append(nextPad).append(toJson(String.valueOf(entry.getKey()), indent + 1)).append(": ");
                sb.append(toJson(entry.getValue(), indent + 1));
                if (++idx < map.size()) {
                    sb.append(',');
                }
                sb.append('\n');
            }
            sb.append(pad).append('}');
            return sb.toString();
        }
        if (val instanceof List<?> list) {
            if (list.isEmpty()) {
                return "[]";
            }
            boolean simple = list.stream().allMatch(x -> x == null || x instanceof Number || x instanceof Boolean || x instanceof String);
            if (simple && list.size() <= 24) {
                StringBuilder sb = new StringBuilder("[");
                for (int i = 0; i < list.size(); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(toJson(list.get(i), 0));
                }
                sb.append(']');
                return sb.toString();
            }
            StringBuilder sb = new StringBuilder("[\n");
            for (int i = 0; i < list.size(); i++) {
                sb.append(nextPad).append(toJson(list.get(i), indent + 1));
                if (i + 1 < list.size()) {
                    sb.append(',');
                }
                sb.append('\n');
            }
            sb.append(pad).append(']');
            return sb.toString();
        }
        return toJson(String.valueOf(val), indent);
    }

    // =========================================================================
    // MODE 1: verifyLive
    // =========================================================================
    private final class VerifyLiveDriver implements Listener {
        private boolean expectThrottle;
        private boolean expectIdle;
        private int localTick;

        // Rig 1: 8-tick cooldown & mid-cooldown drop-in
        private HopperBlockEntity rig1Hopper;
        private int rig1IdleDelayBeforeWake;
        private Item rig1Item1;
        private Item rig1Item2;
        private int rig1Drop1Tick;
        private int rig1Pickup1Tick = -1;
        private int rig1Drop2Tick = -1;
        private int rig1CooldownBeforeDrop2 = -1;
        private int rig1CooldownTickAfterDrop2 = -1;
        private int rig1PrevDstCount;
        private final List<Integer> rig1TransferTicks = new ArrayList<>();
        private boolean rig1Done;

        // Rig 2: Full target throttling & independent input polling
        private HopperBlockEntity rig2Hopper;
        private int rig2Stage; // 0=wait throttle window, 1=pulling diamonds, 2=wait settle, 3=unblocked pushing, 4=done
        private int rig2PutTick;
        private int rig2PrevHopperDiamonds = RIG2_INITIAL_DIAMOND;
        private final List<Integer> rig2PullTicks = new ArrayList<>();
        private int rig2SettleStartTick;
        private int rig2UnblockTick;
        private int rig2PrevDstDiamonds;
        private final List<Integer> rig2PushTicks = new ArrayList<>();

        // Rig 3: Events verification
        private boolean cancelMove = true;
        private boolean cancelPickup = true;
        private int cancelledMoves;
        private int acceptedLapisMoves;
        private int cancelledPickups;
        private int acceptedGoldPickups;
        private Item rig3GoldItem;
        private int rig3Stage; // 0=wait idle, 1=cancelling, 2=draining, 3=search listener check, 4=done
        private int rig3StageTick;
        private Listener tempSearchListener;
        private int searchEventsObserved;

        // Rig 4: In-flight restart conservation rig
        private boolean rig4Started;
        private int rig4StartTick;

        void setup() {
            this.expectThrottle = configId.equals("M1_throttle_only") || configId.equals("M3_both_on");
            this.expectIdle = configId.equals("M2_idle_backoff_only") || configId.equals("M3_both_on");

            check(UlyxConfig.isHopperOptimizationEnabled(), "Expected hoppers.enabled=true");
            int expectedThrottleVal = expectThrottle ? 8 : -1;
            int expectedIdleVal = expectIdle ? 8 : 0;
            check(UlyxConfig.getThrottleFullTargetContainer() == expectedThrottleVal,
                "Unexpected throttle config: " + UlyxConfig.getThrottleFullTargetContainer());
            check(UlyxConfig.idleHopperMaxTicks() == expectedIdleVal,
                "Unexpected idleHopperMaxTicks: " + UlyxConfig.idleHopperMaxTicks());

            // Force-load isolated chunks so entity slices do not cross between Rig 1 and Rig 3
            for (int cx = -1; cx <= 7; cx++) {
                for (int cz = -1; cz <= 1; cz++) {
                    world.setChunkForceLoaded(cx, cz, true);
                }
            }

            Bukkit.getPluginManager().registerEvents(this, HopperMatrixPlugin.this);

            // Rig 1 at (8, 100..102, 8) in chunk (0, 0)
            world.getBlockAt(8, 100, 8).setType(Material.BARREL, false);
            placeHopper(8, 101, 8, BlockFace.DOWN);
            world.getBlockAt(8, 102, 8).setType(Material.AIR, false);
            this.rig1Hopper = getNmsHopper(8, 101, 8);

            // Rig 2 at (40, 100..102, 8) in chunk (2, 0)
            world.getBlockAt(40, 100, 8).setType(Material.BARREL, false);
            Inventory fullTargetInv = inv(40, 100, 8);
            for (int s = 0; s < fullTargetInv.getSize(); s++) {
                fullTargetInv.setItem(s, new ItemStack(Material.COBBLESTONE, 64));
            }
            placeHopper(40, 101, 8, BlockFace.DOWN);
            inv(40, 101, 8).setItem(0, new ItemStack(Material.DIAMOND, RIG2_INITIAL_DIAMOND));
            world.getBlockAt(40, 102, 8).setType(Material.BARREL, false);
            this.rig2Hopper = getNmsHopper(40, 101, 8);

            // Rig 3a (InventoryMoveItemEvent) at (72, 100..102, 8) in chunk (4, 0)
            world.getBlockAt(72, 100, 8).setType(Material.BARREL, false);
            placeHopper(72, 101, 8, BlockFace.DOWN);
            world.getBlockAt(72, 102, 8).setType(Material.BARREL, false);

            // Rig 3b (InventoryPickupItemEvent) at (76, 98..100, 8) in chunk (4, 0)
            world.getBlockAt(76, 98, 8).setType(Material.BARREL, false);
            placeHopper(76, 99, 8, BlockFace.DOWN);
            placeHopper(76, 100, 8, BlockFace.DOWN);
            world.getBlockAt(76, 101, 8).setType(Material.AIR, false);

            // Rig 4 (Multi-hopper in-flight restart conservation) at (104, 100..103, 8) in chunk (6, 0)
            world.getBlockAt(104, 100, 8).setType(Material.BARREL, false);
            placeHopper(104, 101, 8, BlockFace.DOWN);
            placeHopper(104, 102, 8, BlockFace.DOWN);
            world.getBlockAt(104, 103, 8).setType(Material.BARREL, false);
        }

        @EventHandler
        public void onMove(InventoryMoveItemEvent event) {
            Material type = event.getItem().getType();
            if (type == Material.LAPIS_LAZULI) {
                if (this.cancelMove) {
                    this.cancelledMoves++;
                    event.setCancelled(true);
                } else {
                    this.acceptedLapisMoves++;
                }
            }
        }

        @EventHandler
        public void onPickup(InventoryPickupItemEvent event) {
            Material type = event.getItem().getItemStack().getType();
            if (type == Material.GOLD_INGOT) {
                if (this.cancelPickup) {
                    this.cancelledPickups++;
                    event.setCancelled(true);
                } else {
                    this.acceptedGoldPickups++;
                }
            }
        }

        void onTickEnd(ServerTickEndEvent event) throws Exception {
            this.localTick++;
            stepRig1();
            stepRig2();
            stepRig3();

            if (this.rig1Done && this.rig2Stage == 4 && this.rig3Stage == 4) {
                if (!this.rig4Started) {
                    this.rig4Started = true;
                    this.rig4StartTick = this.localTick;
                    inv(104, 103, 8).setItem(0, new ItemStack(Material.IRON_INGOT, RIG4_IRON));
                    inv(104, 103, 8).setItem(1, new ItemStack(Material.REDSTONE, RIG4_REDSTONE));
                    return;
                }
                Map<String, Integer> rig4Stages = snapshotRig4Stages();
                int inHoppers = rig4Stages.get("hopper_a") + rig4Stages.get("hopper_b");
                if (this.localTick - this.rig4StartTick >= 40
                    && inHoppers > 0
                    && rig4Stages.get("dest_barrel") > 0
                    && rig4Stages.get("source_barrel") > 0) {
                    check(rig4Stages.get("sum") == RIG4_IRON + RIG4_REDSTONE, "Rig 4 pre-save count mismatch: " + rig4Stages);

                    Map<String, Integer> totals = snapshotAllVerifyRigs();
                    check(totals.get("TOTAL") == EXPECTED_TOTAL_ITEMS,
                        "Pre-restart total item mismatch: expected " + EXPECTED_TOTAL_ITEMS + " got " + totals);

                    List<Integer> rig1Diffs = diffs(this.rig1TransferTicks);
                    List<Integer> rig2PullDiffs = diffs(this.rig2PullTicks);
                    List<Integer> rig2PushDiffs = diffs(this.rig2PushTicks);

                    Map<String, Object> report = new LinkedHashMap<>();
                    report.put("config_id", configId);
                    report.put("phase", "verifyLive");
                    report.put("status", "PASS");
                    report.put("throttle_config", UlyxConfig.getThrottleFullTargetContainer());
                    report.put("idle_max_ticks_config", UlyxConfig.idleHopperMaxTicks());

                    Map<String, Object> r1 = new LinkedHashMap<>();
                    r1.put("idle_delay_before_wake", this.rig1IdleDelayBeforeWake);
                    r1.put("wake_pickup_latency_ticks", this.rig1Pickup1Tick - this.rig1Drop1Tick);
                    r1.put("first_push_after_pickup_ticks", this.rig1TransferTicks.getFirst() - this.rig1Pickup1Tick);
                    r1.put("cooldown_before_mid_drop", this.rig1CooldownBeforeDrop2);
                    r1.put("cooldown_tick_after_mid_drop", this.rig1CooldownTickAfterDrop2);
                    r1.put("transfer_intervals_ticks", rig1Diffs);
                    r1.put("all_intervals_exact_8", rig1Diffs.stream().allMatch(d -> d == 8));
                    report.put("rig1_cooldown_8tick", r1);

                    Map<String, Object> r2 = new LinkedHashMap<>();
                    r2.put("input_pull_latency_while_target_full_ticks", this.rig2PullTicks.getFirst() - this.rig2PutTick);
                    r2.put("input_pull_intervals_ticks", rig2PullDiffs);
                    r2.put("unblock_first_push_latency_ticks", this.rig2PushTicks.getFirst() - this.rig2UnblockTick);
                    r2.put("post_unblock_push_intervals_ticks", rig2PushDiffs);
                    report.put("rig2_full_target_and_input_polling", r2);

                    Map<String, Object> r3 = new LinkedHashMap<>();
                    r3.put("cancelled_move_events", this.cancelledMoves);
                    r3.put("accepted_lapis_move_events", this.acceptedLapisMoves);
                    r3.put("cancelled_pickup_events", this.cancelledPickups);
                    r3.put("accepted_gold_pickup_events", this.acceptedGoldPickups);
                    r3.put("search_listener_events_observed", this.searchEventsObserved);
                    report.put("rig3_events", r3);

                    report.put("rig4_inflight_pre_restart", rig4Stages);
                    report.put("pre_restart_item_totals", totals);

                    writeJsonResult(report);
                    world.save();
                    getLogger().info("PASS verifyLive [" + configId + "] cooldownDiffs=" + rig1Diffs
                        + " pullDiffs=" + rig2PullDiffs + " pushDiffs=" + rig2PushDiffs + " totalItems=" + totals.get("TOTAL"));
                    Bukkit.shutdown();
                }
            }

            if (this.localTick > 900) {
                throw new AssertionError("verifyLive timed out at tick " + this.localTick
                    + " (rig1Done=" + this.rig1Done + ", rig2Stage=" + this.rig2Stage + ", rig3Stage=" + this.rig3Stage + ")");
            }
        }

        private void stepRig1() throws ReflectiveOperationException {
            if (this.rig1Done) {
                return;
            }
            if (this.localTick == 50) {
                this.rig1IdleDelayBeforeWake = idleProbeDelayField.getInt(this.rig1Hopper);
                if (this.expectIdle) {
                    check(this.rig1IdleDelayBeforeWake == 8,
                        "Expected Rig 1 hopper idleProbeDelay=8 at tick 50, got " + this.rig1IdleDelayBeforeWake);
                } else {
                    check(this.rig1IdleDelayBeforeWake == 0,
                        "Expected Rig 1 hopper idleProbeDelay=0 when idle-backoff off, got " + this.rig1IdleDelayBeforeWake);
                }
                this.rig1Drop1Tick = this.localTick;
                this.rig1Item1 = world.dropItem(
                    new Location(world, 8.5, 102.1, 8.5),
                    new ItemStack(Material.EMERALD, RIG1_EMERALD_BATCH1),
                    dropped -> {
                        dropped.setGravity(false);
                        dropped.setVelocity(new Vector(0, 0, 0));
                        dropped.setPickupDelay(0);
                    }
                );
                return;
            }
            if (this.localTick > 50) {
                if (this.rig1Pickup1Tick < 0 && !this.rig1Item1.isValid()) {
                    this.rig1Pickup1Tick = this.localTick;
                    check(this.rig1Pickup1Tick - this.rig1Drop1Tick == 1,
                        "Expected immediate next-tick wake & suction pickup, took " + (this.rig1Pickup1Tick - this.rig1Drop1Tick));
                    check(this.rig1Hopper.cooldownTime == 8,
                        "Expected hopperTransfer cooldown=8 after initial suction, got " + this.rig1Hopper.cooldownTime);
                }
                int dst = countMat(8, 100, 8, Material.EMERALD);
                if (dst > this.rig1PrevDstCount) {
                    check(dst == this.rig1PrevDstCount + 1, "Unexpected emerald jump: " + this.rig1PrevDstCount + " -> " + dst);
                    this.rig1PrevDstCount = dst;
                    this.rig1TransferTicks.add(this.localTick);
                }
                // Drop 2nd stack inside hopper bowl mid-cooldown (3 ticks after 2nd push, cooldownTime == 5)
                if (this.rig1TransferTicks.size() == 2 && this.rig1Drop2Tick < 0
                    && this.localTick == this.rig1TransferTicks.get(1) + 3) {
                    this.rig1CooldownBeforeDrop2 = this.rig1Hopper.cooldownTime;
                    check(this.rig1CooldownBeforeDrop2 == 5,
                        "Expected cooldownTime=5 at t2+3, got " + this.rig1CooldownBeforeDrop2);
                    this.rig1Drop2Tick = this.localTick;
                    this.rig1Item2 = world.dropItem(
                        new Location(world, 8.5, 101.75, 8.5),
                        new ItemStack(Material.EMERALD, RIG1_EMERALD_BATCH2),
                        dropped -> {
                            dropped.setGravity(false);
                            dropped.setVelocity(new Vector(0, 0, 0));
                            dropped.setPickupDelay(0);
                        }
                    );
                } else if (this.rig1Drop2Tick > 0 && this.localTick == this.rig1Drop2Tick + 1) {
                    this.rig1CooldownTickAfterDrop2 = this.rig1Hopper.cooldownTime;
                    check(this.rig1CooldownTickAfterDrop2 == 4,
                        "Mid-cooldown item entity drop altered hopper cooldown! Expected 4, got " + this.rig1CooldownTickAfterDrop2);
                    check(this.rig1Item2.isValid(), "Item dropped mid-cooldown was picked up while hopper was on cooldown");
                }

                if (dst == RIG1_EMERALD_BATCH1 + RIG1_EMERALD_BATCH2) {
                    check(!this.rig1Item2.isValid(), "Second emerald item entity should be collected");
                    check(countMat(8, 101, 8, Material.EMERALD) == 0, "Rig 1 hopper not empty after 10 emeralds");
                    check(this.rig1TransferTicks.size() == 10, "Expected 10 recorded emerald transfers");
                    check(this.rig1TransferTicks.getFirst() - this.rig1Pickup1Tick == 8,
                        "Expected 8 ticks between pickup and first push, got "
                            + (this.rig1TransferTicks.getFirst() - this.rig1Pickup1Tick));
                    List<Integer> intervals = diffs(this.rig1TransferTicks);
                    for (int idx = 0; idx < intervals.size(); idx++) {
                        check(intervals.get(idx) == 8,
                            "Transfer interval #" + idx + " drifted from 8 ticks: " + intervals + " (ticks=" + this.rig1TransferTicks + ")");
                    }
                    this.rig1Done = true;
                }
            }
        }

        private void stepRig2() throws ReflectiveOperationException {
            if (this.rig2Stage == 0 && this.localTick >= 26) {
                Object tracked = fullTargetField.get(this.rig2Hopper);
                if (this.expectThrottle) {
                    check(tracked != null, "Expected fullTarget to be tracked when throttleFullTargetContainer=8");
                    long elapsed = serverLevel.getGameTime() - lastFullTargetProbeField.getLong(this.rig2Hopper);
                    if (elapsed != 2) {
                        return; // Wait up to 7 ticks for exact mid-throttle offset elapsed == 2
                    }
                } else {
                    check(tracked == null, "Expected fullTarget==null when throttleFullTargetContainer=-1");
                }
                inv(40, 102, 8).setItem(0, new ItemStack(Material.DIAMOND, RIG2_ADDED_DIAMOND));
                this.rig2PutTick = this.localTick;
                this.rig2Stage = 1;
                return;
            }
            if (this.rig2Stage == 1) {
                int hopDiamonds = countMat(40, 101, 8, Material.DIAMOND);
                if (hopDiamonds > this.rig2PrevHopperDiamonds) {
                    check(hopDiamonds == this.rig2PrevHopperDiamonds + 1, "Unexpected pull step in Rig 2");
                    this.rig2PrevHopperDiamonds = hopDiamonds;
                    this.rig2PullTicks.add(this.localTick);
                }
                if (hopDiamonds == RIG2_INITIAL_DIAMOND + RIG2_ADDED_DIAMOND) {
                    check(countMat(40, 102, 8, Material.DIAMOND) == 0, "Source barrel should have 0 diamonds");
                    check(this.rig2PullTicks.getFirst() - this.rig2PutTick == 1,
                        "Full-target throttle delayed input pull! Expected 1 tick, got " + (this.rig2PullTicks.getFirst() - this.rig2PutTick));
                    List<Integer> pullDiffs = diffs(this.rig2PullTicks);
                    for (int d : pullDiffs) {
                        check(d == 8, "Input pull cooldown drifted while target full: " + pullDiffs);
                    }
                    this.rig2SettleStartTick = this.localTick;
                    this.rig2Stage = 2;
                }
                return;
            }
            if (this.rig2Stage == 2 && this.localTick >= this.rig2SettleStartTick + 14) {
                check(this.rig2Hopper.cooldownTime <= 0, "Expected Rig 2 hopper off transfer cooldown before unblock");
                inv(40, 100, 8).clear(0); // Free 1 slot (64 cobblestone removed -> 26*64 remaining)
                this.rig2UnblockTick = this.localTick;
                this.rig2Stage = 3;
                return;
            }
            if (this.rig2Stage == 3) {
                int dstDiamonds = countMat(40, 100, 8, Material.DIAMOND);
                if (dstDiamonds > this.rig2PrevDstDiamonds) {
                    check(dstDiamonds == this.rig2PrevDstDiamonds + 1, "Unexpected push step in Rig 2");
                    this.rig2PrevDstDiamonds = dstDiamonds;
                    this.rig2PushTicks.add(this.localTick);
                }
                if (dstDiamonds == RIG2_INITIAL_DIAMOND + RIG2_ADDED_DIAMOND) {
                    check(countMat(40, 101, 8, Material.DIAMOND) == 0, "Rig 2 hopper should have drained all 5 diamonds");
                    int unblockLatency = this.rig2PushTicks.getFirst() - this.rig2UnblockTick;
                    int maxAllowed = this.expectThrottle ? 8 : 1;
                    check(unblockLatency >= 1 && unblockLatency <= maxAllowed,
                        "Unexpected unblock push latency: " + unblockLatency + " (maxAllowed=" + maxAllowed + ")");
                    List<Integer> pushDiffs = diffs(this.rig2PushTicks);
                    for (int d : pushDiffs) {
                        check(d == 8, "Post-unblock push cooldown drifted: " + pushDiffs);
                    }
                    this.rig2Stage = 4;
                }
            }
        }

        private void stepRig3() {
            if (this.rig3Stage == 0 && this.localTick == 45) {
                inv(72, 102, 8).setItem(0, new ItemStack(Material.LAPIS_LAZULI, RIG3_LAPIS));
                this.rig3GoldItem = world.dropItem(
                    new Location(world, 76.5, 101.1, 8.5),
                    new ItemStack(Material.GOLD_INGOT, RIG3_GOLD),
                    dropped -> {
                        dropped.setGravity(false);
                        dropped.setVelocity(new Vector(0, 0, 0));
                        dropped.setPickupDelay(0);
                    }
                );
                this.rig3Stage = 1;
                this.rig3StageTick = this.localTick;
                return;
            }
            if (this.rig3Stage == 1 && this.localTick == this.rig3StageTick + 26) {
                check(this.cancelledMoves >= 2, "Expected cancelled InventoryMoveItemEvent >= 2, got " + this.cancelledMoves);
                check(countMat(72, 102, 8, Material.LAPIS_LAZULI) == RIG3_LAPIS
                    && countMat(72, 101, 8, Material.LAPIS_LAZULI) == 0
                    && countMat(72, 100, 8, Material.LAPIS_LAZULI) == 0,
                    "Cancelled InventoryMoveItemEvent mutated source/hopper/dest");

                check(this.cancelledPickups >= 2, "Expected cancelled InventoryPickupItemEvent >= 2, got " + this.cancelledPickups);
                check(this.rig3GoldItem.isValid() && this.rig3GoldItem.getItemStack().getAmount() == RIG3_GOLD,
                    "Cancelled InventoryPickupItemEvent lost or invalidated dropped item");
                check(countMat(76, 100, 8, Material.GOLD_INGOT) == 0
                    && countMat(76, 99, 8, Material.GOLD_INGOT) == 0
                    && countMat(76, 98, 8, Material.GOLD_INGOT) == 0,
                    "Cancelled InventoryPickupItemEvent leaked gold into hopper chain");

                this.cancelMove = false;
                this.cancelPickup = false;
                this.rig3Stage = 2;
                this.rig3StageTick = this.localTick;
                return;
            }
            if (this.rig3Stage == 2) {
                int dstLapis = countMat(72, 100, 8, Material.LAPIS_LAZULI);
                int dstGold = countMat(76, 98, 8, Material.GOLD_INGOT);
                if (dstLapis == RIG3_LAPIS && dstGold == RIG3_GOLD) {
                    check(countMat(72, 102, 8, Material.LAPIS_LAZULI) == 0 && countMat(72, 101, 8, Material.LAPIS_LAZULI) == 0,
                        "Lapis leftover in Rig 3a");
                    check(countMat(76, 100, 8, Material.GOLD_INGOT) == 0 && countMat(76, 99, 8, Material.GOLD_INGOT) == 0,
                        "Gold leftover in Rig 3b");
                    check(!this.rig3GoldItem.isValid(), "Gold item entity should be removed after pickup");
                    // 8 pull events + 8 push events = 16 InventoryMoveItemEvents
                    check(this.acceptedLapisMoves == RIG3_LAPIS * 2,
                        "Expected " + (RIG3_LAPIS * 2) + " InventoryMoveItemEvents (pull+push), got " + this.acceptedLapisMoves);
                    check(this.acceptedGoldPickups == 1,
                        "Expected 1 accepted InventoryPickupItemEvent, got " + this.acceptedGoldPickups);

                    // Verify HopperInventorySearchEvent listener bypasses idle-backoff & throttle cleanly
                    this.tempSearchListener = new Listener() {
                        @EventHandler
                        public void onSearch(HopperInventorySearchEvent ev) {
                            searchEventsObserved++;
                        }
                    };
                    Bukkit.getPluginManager().registerEvents(this.tempSearchListener, HopperMatrixPlugin.this);
                    this.rig3Stage = 3;
                    this.rig3StageTick = this.localTick;
                }
                return;
            }
            if (this.rig3Stage == 3 && this.localTick == this.rig3StageTick + 4) {
                HandlerList.unregisterAll(this.tempSearchListener);
                this.tempSearchListener = null;
                check(HopperInventorySearchEvent.getHandlerList().getRegisteredListeners().length == 0,
                    "Search listener was not cleanly unregistered");
                check(this.searchEventsObserved > 0,
                    "Registering HopperInventorySearchEvent listener did not wake/bypass idle or throttled hoppers");
                this.rig3Stage = 4;
            }
        }
    }

    // =========================================================================
    // MODE 2: verifyRestart
    // =========================================================================
    private final class VerifyRestartDriver {
        private int localTick;
        private Map<String, Integer> immediateTotals;
        private Map<String, Integer> immediateRig4;

        void setup() {
            for (int cx = -1; cx <= 7; cx++) {
                for (int cz = -1; cz <= 1; cz++) {
                    world.setChunkForceLoaded(cx, cz, true);
                }
            }
        }

        void onTickEnd(ServerTickEndEvent event) throws Exception {
            this.localTick++;
            if (this.localTick == 1) {
                this.immediateTotals = snapshotAllVerifyRigs();
                this.immediateRig4 = snapshotRig4Stages();
                check(this.immediateTotals.get("TOTAL") == EXPECTED_TOTAL_ITEMS,
                    "Immediate post-restart conservation FAILED! Expected " + EXPECTED_TOTAL_ITEMS + " got " + this.immediateTotals);
                check(this.immediateRig4.get("sum") == RIG4_IRON + RIG4_REDSTONE,
                    "Immediate post-restart Rig 4 conservation FAILED: " + this.immediateRig4);
                return;
            }

            Map<String, Integer> rig4Now = snapshotRig4Stages();
            if (rig4Now.get("dest_barrel") == RIG4_IRON + RIG4_REDSTONE
                && rig4Now.get("source_barrel") == 0
                && rig4Now.get("hopper_a") == 0
                && rig4Now.get("hopper_b") == 0) {
                Map<String, Integer> finalTotals = snapshotAllVerifyRigs();
                check(finalTotals.get("TOTAL") == EXPECTED_TOTAL_ITEMS,
                    "Post-drain restart conservation FAILED! Expected " + EXPECTED_TOTAL_ITEMS + " got " + finalTotals);
                check(finalTotals.equals(this.immediateTotals),
                    "Item totals changed during post-restart drain: before=" + this.immediateTotals + " after=" + finalTotals);
                check(countMat(104, 100, 8, Material.IRON_INGOT) == RIG4_IRON
                    && countMat(104, 100, 8, Material.REDSTONE) == RIG4_REDSTONE,
                    "Rig 4 destination material breakdown mismatch");

                Map<String, Object> report = new LinkedHashMap<>();
                report.put("config_id", configId);
                report.put("phase", "verifyRestart");
                report.put("status", "PASS");
                report.put("drain_completed_at_tick", this.localTick);
                report.put("expected_total_items", EXPECTED_TOTAL_ITEMS);
                report.put("immediate_post_restart_totals", this.immediateTotals);
                report.put("immediate_post_restart_rig4", this.immediateRig4);
                report.put("final_post_drain_totals", finalTotals);
                report.put("final_post_drain_rig4", rig4Now);
                report.put("conservation_rate_pct", 100.0);

                writeJsonResult(report);
                getLogger().info("PASS restart conservation [" + configId + "] conserved="
                    + finalTotals.get("TOTAL") + "/" + EXPECTED_TOTAL_ITEMS + " (100.0%)");
                Bukkit.shutdown();
                return;
            }

            if (this.localTick > 500) {
                throw new AssertionError("verifyRestart drain timed out at tick " + this.localTick + ": " + rig4Now);
            }
        }
    }

    // =========================================================================
    // MODE 3: benchmark (ABCD-DCBA Interleaved + Exact Probe Count Audit)
    // =========================================================================
    private record HopperRef(BlockPos pos, BlockState state, HopperBlockEntity hopper) {}

    private record MatrixSpec(String id, int throttle, boolean idleBackoff, int idleMaxTicks) {}

    private final class BenchmarkDriver {
        private static final List<MatrixSpec> MATRIX = List.of(
            new MatrixSpec("M0_both_off", -1, false, 8),
            new MatrixSpec("M1_throttle_only", 8, false, 8),
            new MatrixSpec("M2_idle_backoff_only", -1, true, 8),
            new MatrixSpec("M3_both_on", 8, true, 8)
        );
        // ABCD-DCBA interleaved schedule (2 passes per cell per workload)
        private static final int[] ABCD_DCBA = {0, 1, 2, 3, 3, 2, 1, 0};

        private static final int SETTLE_TICKS = 16;
        private static final int LIVE_MEASURE_TICKS = 40;
        private static final int ISOLATED_MEASURE_TICKS = 40;
        private static final int PASS_TICKS = SETTLE_TICKS + LIVE_MEASURE_TICKS + ISOLATED_MEASURE_TICKS;

        private final File ulyxConfigFile = new File("ulyxspigot", "ulyxspigot.yml");
        private YamlConfiguration baseYaml;

        private final List<HopperRef> idleOpen512 = new ArrayList<>(512);
        private final List<HopperRef> idleCapped512 = new ArrayList<>(512);
        private final List<HopperRef> fullSaturated512 = new ArrayList<>(512);
        private final List<HopperRef> fullPolling512 = new ArrayList<>(512);

        private final List<Double> baselineLiveMs = new ArrayList<>();

        // workload -> configId -> samples
        private final Map<String, Map<String, List<Double>>> liveMsSamples = new LinkedHashMap<>();
        private final Map<String, Map<String, List<Long>>> probeNsSamples = new LinkedHashMap<>();
        private final Map<String, Map<String, Long>> gcCountDelta = new LinkedHashMap<>();
        private final Map<String, Map<String, Long>> gcTimeMsDelta = new LinkedHashMap<>();

        private long passGcStartCount;
        private long passGcStartTimeMs;

        private int phase; // 0=baseline, 1=idle_1024, 2=full_1024, 3=mixed_2048, 4=exact_counts, 5=done
        private int phaseTick;

        // Stage 4 exact counter fields
        private final Map<String, Object> exactAudit = new LinkedHashMap<>();
        private int auditStep;
        private int auditTick;
        private int auditAccumulatorA;
        private int auditAccumulatorB;
        private long[] auditPrevLastProbe;
        private ArmorStand tempStandOpen;
        private ArmorStand tempStandCapped;

        void setup() throws Exception {
            this.baseYaml = YamlConfiguration.loadConfiguration(this.ulyxConfigFile);
            for (String workload : List.of("idle_1024", "full_target_1024", "mixed_2048")) {
                this.liveMsSamples.put(workload, initDoubleMap());
                this.gcCountDelta.put(workload, initLongScalarMap());
                this.gcTimeMsDelta.put(workload, initLongScalarMap());
            }
            for (String sub : List.of(
                "idle_open_512", "idle_capped_512", "idle_combined_1024",
                "full_saturated_512", "full_polling_512", "full_combined_1024",
                "mixed_all_2048"
            )) {
                this.probeNsSamples.put(sub, initLongListMap());
            }

            // Force-load all 4 bank regions up front so chunk loading never occurs mid-benchmark:
            // Bank A (idle_open_512): chunks cx=10..13, cz=10..13 (with 1-chunk entity-free margin 9..14, 9..14)
            // Bank B (idle_capped_512): chunks cx=20..23, cz=10..13
            // Bank C (full_saturated_512): chunks cx=30..33, cz=10..13
            // Bank D (full_polling_512): chunks cx=40..43, cz=10..13
            for (int baseCx : new int[]{10, 20, 30, 40}) {
                for (int cx = baseCx - 1; cx <= baseCx + 4; cx++) {
                    for (int cz = 9; cz <= 14; cz++) {
                        world.setChunkForceLoaded(cx, cz, true);
                    }
                }
            }
            applyMatrixSpec(MATRIX.getFirst(), false, false);
        }

        private Map<String, List<Double>> initDoubleMap() {
            Map<String, List<Double>> m = new LinkedHashMap<>();
            for (MatrixSpec s : MATRIX) m.put(s.id(), new ArrayList<>());
            return m;
        }

        private Map<String, List<Long>> initLongListMap() {
            Map<String, List<Long>> m = new LinkedHashMap<>();
            for (MatrixSpec s : MATRIX) m.put(s.id(), new ArrayList<>());
            return m;
        }

        private Map<String, Long> initLongScalarMap() {
            Map<String, Long> m = new LinkedHashMap<>();
            for (MatrixSpec s : MATRIX) m.put(s.id(), 0L);
            return m;
        }

        private void applyMatrixSpec(MatrixSpec spec, boolean enableLimiterCounter, boolean customIdle40) throws Exception {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.ulyxConfigFile);
            for (String k : this.baseYaml.getKeys(true)) {
                if (!this.baseYaml.isConfigurationSection(k)) {
                    yaml.set(k, this.baseYaml.get(k));
                }
            }
            yaml.set("performance.hoppers.enabled", true);
            yaml.set("performance.hoppers.throttleFullTargetContainer", spec.throttle());
            yaml.set("performance.hoppers.idle-backoff.enabled", spec.idleBackoff());
            yaml.set("performance.hoppers.idle-backoff.max-ticks", customIdle40 ? 40 : spec.idleMaxTicks());
            yaml.set("limiters.redstone.enabled", enableLimiterCounter);
            yaml.set("limiters.redstone.maxHopperPerTick", 1000000);
            yaml.save(this.ulyxConfigFile);
            UlyxConfig.reload();

            int expectedIdle = spec.idleBackoff() ? (customIdle40 ? 40 : spec.idleMaxTicks()) : 0;
            check(UlyxConfig.getThrottleFullTargetContainer() == spec.throttle(), "Reload failed for throttle");
            check(UlyxConfig.idleHopperMaxTicks() == expectedIdle, "Reload failed for idleHopperMaxTicks");
            check(UlyxConfig.isLimitersRedstoneEnabled() == enableLimiterCounter, "Reload failed for limiter");
        }

        private void buildIdleBanks() {
            this.idleOpen512.clear();
            this.idleCapped512.clear();
            // 16 chunks (cx=10..13, cz=10..13), 32 hoppers per chunk (xOff=0..7, zOff=0..3) = 512 open-top idle hoppers
            for (int cx = 10; cx < 14; cx++) {
                for (int cz = 10; cz < 14; cz++) {
                    int bx = cx << 4;
                    int bz = cz << 4;
                    for (int row = 0; row < 4; row++) {
                        for (int col = 0; col < 8; col++) {
                            int x = bx + col * 2;
                            int z = bz + row * 3;
                            world.getBlockAt(x, 69, z).setType(Material.STONE, false);
                            placeHopper(x, 70, z, BlockFace.DOWN);
                            world.getBlockAt(x, 71, z).setType(Material.AIR, false);
                            BlockPos pos = new BlockPos(x, 70, z);
                            this.idleOpen512.add(new HopperRef(pos, serverLevel.getBlockState(pos), getNmsHopper(x, 70, z)));
                        }
                    }
                }
            }
            // 16 chunks (cx=20..23, cz=10..13), 16 empty 54-slot Double Chests per chunk feeding 32 empty hoppers = 512 capped idle hoppers
            for (int cx = 20; cx < 24; cx++) {
                for (int cz = 10; cz < 14; cz++) {
                    int bx = cx << 4;
                    int bz = cz << 4;
                    for (int row = 0; row < 4; row++) {
                        for (int pair = 0; pair < 4; pair++) {
                            int xWest = bx + pair * 4;
                            int z = bz + row * 3;
                            world.getBlockAt(xWest, 69, z).setType(Material.STONE, false);
                            world.getBlockAt(xWest + 1, 69, z).setType(Material.STONE, false);
                            placeHopper(xWest, 70, z, BlockFace.DOWN);
                            placeHopper(xWest + 1, 70, z, BlockFace.DOWN);
                            placeDoubleChest(xWest, 71, z);
                            BlockPos p1 = new BlockPos(xWest, 70, z);
                            BlockPos p2 = new BlockPos(xWest + 1, 70, z);
                            this.idleCapped512.add(new HopperRef(p1, serverLevel.getBlockState(p1), getNmsHopper(xWest, 70, z)));
                            this.idleCapped512.add(new HopperRef(p2, serverLevel.getBlockState(p2), getNmsHopper(xWest + 1, 70, z)));
                        }
                    }
                }
            }
            check(this.idleOpen512.size() == 512 && this.idleCapped512.size() == 512, "Idle bank size mismatch");
        }

        private void clearIdleBanks() {
            for (HopperRef ref : this.idleOpen512) {
                BlockPos p = ref.pos();
                world.getBlockAt(p.getX(), p.getY(), p.getZ()).setType(Material.AIR, false);
            }
            for (HopperRef ref : this.idleCapped512) {
                BlockPos p = ref.pos();
                world.getBlockAt(p.getX(), p.getY() + 1, p.getZ()).setType(Material.AIR, false);
                world.getBlockAt(p.getX(), p.getY(), p.getZ()).setType(Material.AIR, false);
            }
            this.idleOpen512.clear();
            this.idleCapped512.clear();
        }

        private void buildFullTargetBanks() {
            this.fullSaturated512.clear();
            this.fullPolling512.clear();
            ItemStack fullCobble = new ItemStack(Material.COBBLESTONE, 64);

            // Bank C (cx=30..33, cz=10..13): 512 saturated hoppers (5x64 items) -> 256 full 54-slot Double Chests
            for (int cx = 30; cx < 34; cx++) {
                for (int cz = 10; cz < 14; cz++) {
                    int bx = cx << 4;
                    int bz = cz << 4;
                    for (int row = 0; row < 4; row++) {
                        for (int pair = 0; pair < 4; pair++) {
                            int xWest = bx + pair * 4;
                            int z = bz + row * 3;
                            placeDoubleChest(xWest, 70, z);
                            Inventory chestInv = inv(xWest, 70, z);
                            for (int s = 0; s < 54; s++) {
                                chestInv.setItem(s, fullCobble.clone());
                            }
                            for (int dx = 0; dx < 2; dx++) {
                                int x = xWest + dx;
                                placeHopper(x, 71, z, BlockFace.DOWN);
                                Inventory hInv = inv(x, 71, z);
                                for (int s = 0; s < 5; s++) {
                                    hInv.setItem(s, fullCobble.clone());
                                }
                                world.getBlockAt(x, 72, z).setType(Material.STONE, false);
                                BlockPos pos = new BlockPos(x, 71, z);
                                this.fullSaturated512.add(new HopperRef(pos, serverLevel.getBlockState(pos), getNmsHopper(x, 71, z)));
                            }
                        }
                    }
                }
            }

            // Bank D (cx=40..43, cz=10..13): 512 polling hoppers (1x64 in slot 0, empty Barrel above) -> 256 full Double Chests
            for (int cx = 40; cx < 44; cx++) {
                for (int cz = 10; cz < 14; cz++) {
                    int bx = cx << 4;
                    int bz = cz << 4;
                    for (int row = 0; row < 4; row++) {
                        for (int pair = 0; pair < 4; pair++) {
                            int xWest = bx + pair * 4;
                            int z = bz + row * 3;
                            placeDoubleChest(xWest, 70, z);
                            Inventory chestInv = inv(xWest, 70, z);
                            for (int s = 0; s < 54; s++) {
                                chestInv.setItem(s, fullCobble.clone());
                            }
                            for (int dx = 0; dx < 2; dx++) {
                                int x = xWest + dx;
                                placeHopper(x, 71, z, BlockFace.DOWN);
                                inv(x, 71, z).setItem(0, fullCobble.clone());
                                world.getBlockAt(x, 72, z).setType(Material.BARREL, false);
                                BlockPos pos = new BlockPos(x, 71, z);
                                this.fullPolling512.add(new HopperRef(pos, serverLevel.getBlockState(pos), getNmsHopper(x, 71, z)));
                            }
                        }
                    }
                }
            }
            check(this.fullSaturated512.size() == 512 && this.fullPolling512.size() == 512, "Full bank size mismatch");
        }

        private long[] readGcTotals() {
            long count = 0;
            long time = 0;
            for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
                long c = bean.getCollectionCount();
                long t = bean.getCollectionTime();
                if (c > 0) count += c;
                if (t > 0) time += t;
            }
            return new long[]{count, time};
        }

        private long timeBankNs(List<HopperRef> refs) {
            ServerLevel lvl = serverLevel;
            long t0 = System.nanoTime();
            for (int i = 0, n = refs.size(); i < n; i++) {
                HopperRef r = refs.get(i);
                HopperBlockEntity.pushItemsTick(lvl, r.pos(), r.state(), r.hopper());
            }
            return System.nanoTime() - t0;
        }

        private int readLimiterHopperCountForCurrentTick() throws ReflectiveOperationException {
            Map<?, ?> states = (Map<?, ?>) limiterStatesField.get(null);
            Object tickState;
            synchronized (states) {
                tickState = states.get(serverLevel);
            }
            if (tickState == null) {
                return 0;
            }
            synchronized (tickState) {
                long recordedTick = limiterTickField.getLong(tickState);
                if (recordedTick != serverLevel.getGameTime()) {
                    return 0;
                }
                return limiterHopperField.getInt(tickState);
            }
        }

        void onTickEnd(ServerTickEndEvent event) throws Exception {
            this.phaseTick++;

            // Phase 0: Empty world baseline (40 warmup + 60 measured)
            if (this.phase == 0) {
                if (this.phaseTick > 40 && this.phaseTick <= 100) {
                    this.baselineLiveMs.add(event.getTickDuration());
                }
                if (this.phaseTick == 100) {
                    buildIdleBanks();
                    this.phase = 1;
                    this.phaseTick = 0;
                    applyMatrixSpec(MATRIX.get(0), false, false);
                }
                return;
            }

            // Phase 1 (idle_1024), Phase 2 (full_target_1024), Phase 3 (mixed_2048)
            if (this.phase >= 1 && this.phase <= 3) {
                String workload = switch (this.phase) {
                    case 1 -> "idle_1024";
                    case 2 -> "full_target_1024";
                    case 3 -> "mixed_2048";
                    default -> throw new IllegalStateException();
                };
                int warmupTicks = 80;
                if (this.phaseTick <= warmupTicks) {
                    if (this.phaseTick == 1) {
                        applyMatrixSpec(MATRIX.get(0), false, false);
                    } else if (this.phaseTick == 41) {
                        applyMatrixSpec(MATRIX.get(3), false, false);
                    }
                    return;
                }

                int benchTick = this.phaseTick - warmupTicks - 1; // 0 .. (8 * PASS_TICKS - 1)
                int passIdx = benchTick / PASS_TICKS;
                int inPass = benchTick % PASS_TICKS;

                if (passIdx < ABCD_DCBA.length) {
                    MatrixSpec spec = MATRIX.get(ABCD_DCBA[passIdx]);
                    if (inPass == 0) {
                        disableBlockEntityTickingField.setBoolean(null, false);
                        applyMatrixSpec(spec, false, false);
                    }
                    if (inPass == SETTLE_TICKS) {
                        long[] gc = readGcTotals();
                        this.passGcStartCount = gc[0];
                        this.passGcStartTimeMs = gc[1];
                    }
                    if (inPass >= SETTLE_TICKS && inPass < SETTLE_TICKS + LIVE_MEASURE_TICKS) {
                        this.liveMsSamples.get(workload).get(spec.id()).add(event.getTickDuration());
                        if (inPass == SETTLE_TICKS + LIVE_MEASURE_TICKS - 1) {
                            long[] gc = readGcTotals();
                            this.gcCountDelta.get(workload).merge(spec.id(), gc[0] - this.passGcStartCount, Long::sum);
                            this.gcTimeMsDelta.get(workload).merge(spec.id(), gc[1] - this.passGcStartTimeMs, Long::sum);
                            // Switch to isolated direct pushItemsTick timing for the next ISOLATED_MEASURE_TICKS ticks
                            disableBlockEntityTickingField.setBoolean(null, true);
                        }
                    } else if (inPass >= SETTLE_TICKS + LIVE_MEASURE_TICKS) {
                        boolean even = (inPass & 1) == 0;
                        if (this.phase == 1) {
                            long nsOpen;
                            long nsCapped;
                            if (even) {
                                nsOpen = timeBankNs(this.idleOpen512);
                                nsCapped = timeBankNs(this.idleCapped512);
                            } else {
                                nsCapped = timeBankNs(this.idleCapped512);
                                nsOpen = timeBankNs(this.idleOpen512);
                            }
                            this.probeNsSamples.get("idle_open_512").get(spec.id()).add(nsOpen);
                            this.probeNsSamples.get("idle_capped_512").get(spec.id()).add(nsCapped);
                            this.probeNsSamples.get("idle_combined_1024").get(spec.id()).add(nsOpen + nsCapped);
                        } else if (this.phase == 2) {
                            long nsSat;
                            long nsPoll;
                            if (even) {
                                nsSat = timeBankNs(this.fullSaturated512);
                                nsPoll = timeBankNs(this.fullPolling512);
                            } else {
                                nsPoll = timeBankNs(this.fullPolling512);
                                nsSat = timeBankNs(this.fullSaturated512);
                            }
                            this.probeNsSamples.get("full_saturated_512").get(spec.id()).add(nsSat);
                            this.probeNsSamples.get("full_polling_512").get(spec.id()).add(nsPoll);
                            this.probeNsSamples.get("full_combined_1024").get(spec.id()).add(nsSat + nsPoll);
                        } else {
                            long nsTotal;
                            if (even) {
                                nsTotal = timeBankNs(this.idleOpen512)
                                    + timeBankNs(this.idleCapped512)
                                    + timeBankNs(this.fullSaturated512)
                                    + timeBankNs(this.fullPolling512);
                            } else {
                                nsTotal = timeBankNs(this.fullPolling512)
                                    + timeBankNs(this.fullSaturated512)
                                    + timeBankNs(this.idleCapped512)
                                    + timeBankNs(this.idleOpen512);
                            }
                            this.probeNsSamples.get("mixed_all_2048").get(spec.id()).add(nsTotal);
                        }

                        if (inPass == PASS_TICKS - 1) {
                            disableBlockEntityTickingField.setBoolean(null, false);
                        }
                    }
                    return;
                }

                // Transition to next phase
                disableBlockEntityTickingField.setBoolean(null, false);
                if (this.phase == 1) {
                    getLogger().info("Completed Stage 1 (idle_1024) ABCD-DCBA benchmark");
                    clearIdleBanks();
                    buildFullTargetBanks();
                    this.phase = 2;
                    this.phaseTick = 0;
                } else if (this.phase == 2) {
                    getLogger().info("Completed Stage 2 (full_target_1024) ABCD-DCBA benchmark");
                    buildIdleBanks(); // Keep full_target_1024 and add idle_1024 -> 2,048 hoppers!
                    this.phase = 3;
                    this.phaseTick = 0;
                } else {
                    getLogger().info("Completed Stage 3 (mixed_2048) ABCD-DCBA benchmark");
                    this.phase = 4;
                    this.phaseTick = 0;
                    this.auditStep = 0;
                    this.auditTick = 0;
                    disableBlockEntityTickingField.setBoolean(null, true);
                }
                return;
            }

            // Phase 4: Exact deterministic probe-count & boundary parameter audit (64-hopper samples)
            if (this.phase == 4) {
                stepExactAudit();
            }
        }

        private void stepExactAudit() throws Exception {
            List<HopperRef> sampleFull64 = this.fullSaturated512.subList(0, 64);
            List<HopperRef> sampleOpen64 = this.idleOpen512.subList(0, 64);
            List<HopperRef> sampleCapped64 = this.idleCapped512.subList(0, 64);

            // Steps 0..3: throttleFullTargetContainer = [-1, 1, 2, 8] over 40 steady-state ticks on 64 full-target hoppers
            int[] throttleValues = {-1, 1, 2, 8};
            if (this.auditStep < 4) {
                int th = throttleValues[this.auditStep];
                if (this.auditTick == 0) {
                    applyMatrixSpec(new MatrixSpec("audit_th_" + th, th, false, 8), false, false);
                    disableBlockEntityTickingField.setBoolean(null, true);
                    this.auditAccumulatorA = 0;
                    this.auditPrevLastProbe = new long[64];
                }
                this.auditTick++;
                for (int i = 0; i < 64; i++) {
                    HopperRef r = sampleFull64.get(i);
                    HopperBlockEntity.pushItemsTick(serverLevel, r.pos(), r.state(), r.hopper());
                    if (this.auditTick == 16) {
                        this.auditPrevLastProbe[i] = lastFullTargetProbeField.getLong(r.hopper());
                    } else if (this.auditTick > 16 && this.auditTick <= 56) {
                        Object tracked = fullTargetField.get(r.hopper());
                        if (th <= 1) {
                            check(tracked == null, "Expected fullTarget==null when throttle=" + th);
                            this.auditAccumulatorA++; // Unthrottled: scans target every tick
                        } else {
                            long lp = lastFullTargetProbeField.getLong(r.hopper());
                            if (lp != this.auditPrevLastProbe[i]) {
                                this.auditPrevLastProbe[i] = lp;
                                this.auditAccumulatorA++;
                            }
                        }
                    }
                }
                if (this.auditTick == 56) {
                    int totalPossible = 64 * 40; // 2560
                    int expectedScans = switch (th) {
                        case -1, 1 -> 2560;
                        case 2 -> 1280;
                        case 8 -> 320;
                        default -> throw new IllegalStateException();
                    };
                    check(this.auditAccumulatorA == expectedScans,
                        "Full-target scan count mismatch for throttle=" + th + ": expected " + expectedScans + " got " + this.auditAccumulatorA);
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("throttle_setting", th);
                    row.put("hoppers", 64);
                    row.put("ticks", 40);
                    row.put("target_slot_scans", this.auditAccumulatorA);
                    row.put("double_chest_slot_reads", this.auditAccumulatorA * 54);
                    row.put("reduction_pct", 100.0 * (1.0 - (this.auditAccumulatorA / (double) totalPossible)));
                    this.exactAudit.put("throttle_" + th, row);

                    this.auditStep++;
                    this.auditTick = 0;
                }
                return;
            }

            // Steps 4..7: idle-backoff probe count audit over 80 steady-state ticks on 64 open-top & 64 capped hoppers
            //   Step 4: idle-backoff OFF
            //   Step 5: idle-backoff ON (max-ticks = 8), entity-free chunks
            //   Step 6: idle-backoff ON (max-ticks = 40), entity-free chunks
            //   Step 7: idle-backoff ON (max-ticks = 8), WITH 1 ArmorStand in chunk (10,10) [open] and (20,10) [capped]
            if (this.auditStep >= 4 && this.auditStep <= 7) {
                boolean idleOn = this.auditStep >= 5;
                boolean cap40 = this.auditStep == 6;
                boolean withEntity = this.auditStep == 7;
                if (this.auditTick == 0) {
                    applyMatrixSpec(new MatrixSpec("audit_idle_" + this.auditStep, -1, idleOn, 8), true, cap40);
                    disableBlockEntityTickingField.setBoolean(null, true);
                    this.auditAccumulatorA = 0;
                    this.auditAccumulatorB = 0;
                    if (withEntity) {
                        // Chunk (10, 10) holds first 32 of sampleOpen64; place ArmorStand in chunk (10, 10) AND chunk (10, 11) so all 64 open hoppers have an entity in their chunk!
                        this.tempStandOpen = world.spawn(new Location(world, (10 << 4) + 1.5, 75, (10 << 4) + 1.5), ArmorStand.class, as -> as.setGravity(false));
                        ArmorStand standOpen2 = world.spawn(new Location(world, (10 << 4) + 1.5, 75, (11 << 4) + 1.5), ArmorStand.class, as -> as.setGravity(false));
                        this.tempStandCapped = world.spawn(new Location(world, (20 << 4) + 1.5, 75, (10 << 4) + 1.5), ArmorStand.class, as -> as.setGravity(false));
                        ArmorStand standCapped2 = world.spawn(new Location(world, (20 << 4) + 1.5, 75, (11 << 4) + 1.5), ArmorStand.class, as -> as.setGravity(false));
                        this.tempStandOpen.addScoreboardTag("hopper_bench_tmp");
                        standOpen2.addScoreboardTag("hopper_bench_tmp");
                        this.tempStandCapped.addScoreboardTag("hopper_bench_tmp");
                        standCapped2.addScoreboardTag("hopper_bench_tmp");
                    }
                }
                this.auditTick++;
                int settle = cap40 ? 80 : 20;
                // Alternate odd/even ticks or measure open64 on ticks 1..(settle+80) and capped64 on ticks (settle+81)..(2*(settle+80))
                // Measuring sequentially guarantees each tick's UlyxRedstoneLimiter counter belongs 100% to one bank!
                int window = settle + 80;
                if (this.auditTick <= window) {
                    for (HopperRef r : sampleOpen64) {
                        HopperBlockEntity.pushItemsTick(serverLevel, r.pos(), r.state(), r.hopper());
                    }
                    if (this.auditTick > settle) {
                        this.auditAccumulatorA += readLimiterHopperCountForCurrentTick();
                    }
                } else if (this.auditTick <= window * 2) {
                    for (HopperRef r : sampleCapped64) {
                        HopperBlockEntity.pushItemsTick(serverLevel, r.pos(), r.state(), r.hopper());
                    }
                    if (this.auditTick > window + settle) {
                        this.auditAccumulatorB += readLimiterHopperCountForCurrentTick();
                    }
                }

                if (this.auditTick == window * 2) {
                    if (withEntity) {
                        for (Entity e : world.getEntities()) {
                            if (e.getScoreboardTags().contains("hopper_bench_tmp")) {
                                e.remove();
                            }
                        }
                    }
                    int totalPossible = 64 * 80; // 5120
                    int expectedOpen = switch (this.auditStep) {
                        case 4 -> 5120; // idle-backoff off
                        case 5 -> 640;  // max-ticks=8 -> 1/8 = 640
                        case 6 -> 128;  // max-ticks=40 -> 1/40 = 128
                        case 7 -> 5120; // entity in chunk wakes open-top hoppers!
                        default -> throw new IllegalStateException();
                    };
                    int expectedCapped = switch (this.auditStep) {
                        case 4 -> 5120;
                        case 5 -> 640;
                        case 6 -> 128;
                        case 7 -> 640;  // capped hoppers stay backed off even when entities occupy the chunk!
                        default -> throw new IllegalStateException();
                    };
                    check(this.auditAccumulatorA == expectedOpen,
                        "Open-top idle tryMoveItems count mismatch at step " + this.auditStep
                            + ": expected " + expectedOpen + " got " + this.auditAccumulatorA);
                    check(this.auditAccumulatorB == expectedCapped,
                        "Capped idle tryMoveItems count mismatch at step " + this.auditStep
                            + ": expected " + expectedCapped + " got " + this.auditAccumulatorB);

                    String key = switch (this.auditStep) {
                        case 4 -> "idle_off";
                        case 5 -> "idle_on_max8_empty_chunks";
                        case 6 -> "idle_on_max40_empty_chunks";
                        case 7 -> "idle_on_max8_entity_in_chunk";
                        default -> throw new IllegalStateException();
                    };
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("hoppers_per_bank", 64);
                    row.put("ticks", 80);
                    row.put("open_top_tryMoveItems_calls", this.auditAccumulatorA);
                    row.put("open_top_reduction_pct", 100.0 * (1.0 - (this.auditAccumulatorA / (double) totalPossible)));
                    row.put("capped_tryMoveItems_calls", this.auditAccumulatorB);
                    row.put("capped_reduction_pct", 100.0 * (1.0 - (this.auditAccumulatorB / (double) totalPossible)));
                    this.exactAudit.put(key, row);

                    this.auditStep++;
                    this.auditTick = 0;
                }
                return;
            }

            // Finish benchmark!
            disableBlockEntityTickingField.setBoolean(null, false);
            applyMatrixSpec(MATRIX.getFirst(), false, false);
            finishAndWriteBenchmarkReport();
            this.phase = 5;
            Bukkit.shutdown();
        }

        private void finishAndWriteBenchmarkReport() throws IOException {
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("phase", "benchmark");
            root.put("status", "PASS");
            root.put("methodology", Map.of(
                "schedule", "ABCD-DCBA interleaved (8 passes per workload = 2 passes x 40 ticks per config)",
                "warmup_ticks_per_stage", 80,
                "settle_ticks_per_pass", SETTLE_TICKS,
                "live_ticks_per_pass", LIVE_MEASURE_TICKS,
                "isolated_ticks_per_pass", ISOLATED_MEASURE_TICKS,
                "total_samples_per_cell", LIVE_MEASURE_TICKS * 2
            ));
            root.put("baseline_empty_world_mspt", summarizeMs(this.baselineLiveMs, 0, 0));

            Map<String, Object> workloadsOut = new LinkedHashMap<>();
            for (String workload : List.of("idle_1024", "full_target_1024", "mixed_2048")) {
                Map<String, Object> cells = new LinkedHashMap<>();
                double m0Mean = meanDouble(this.liveMsSamples.get(workload).get("M0_both_off"));
                for (MatrixSpec spec : MATRIX) {
                    List<Double> samples = this.liveMsSamples.get(workload).get(spec.id());
                    Map<String, Object> stats = summarizeMs(
                        samples,
                        this.gcCountDelta.get(workload).get(spec.id()),
                        this.gcTimeMsDelta.get(workload).get(spec.id())
                    );
                    double cellMean = meanDouble(samples);
                    stats.put("delta_vs_M0_pct", m0Mean > 0 ? 100.0 * (cellMean - m0Mean) / m0Mean : 0.0);
                    cells.put(spec.id(), stats);
                }
                workloadsOut.put(workload, cells);
            }
            root.put("live_world_mspt", workloadsOut);

            Map<String, Integer> bankSizes = Map.of(
                "idle_open_512", 512,
                "idle_capped_512", 512,
                "idle_combined_1024", 1024,
                "full_saturated_512", 512,
                "full_polling_512", 512,
                "full_combined_1024", 1024,
                "mixed_all_2048", 2048
            );
            Map<String, Object> isolatedOut = new LinkedHashMap<>();
            for (String sub : List.of(
                "idle_open_512", "idle_capped_512", "idle_combined_1024",
                "full_saturated_512", "full_polling_512", "full_combined_1024",
                "mixed_all_2048"
            )) {
                int count = bankSizes.get(sub);
                Map<String, Object> cells = new LinkedHashMap<>();
                double m0MeanNs = meanLong(this.probeNsSamples.get(sub).get("M0_both_off"));
                for (MatrixSpec spec : MATRIX) {
                    List<Long> samples = this.probeNsSamples.get(sub).get(spec.id());
                    Map<String, Object> stats = summarizeProbeNs(samples, count, m0MeanNs);
                    cells.put(spec.id(), stats);
                }
                isolatedOut.put(sub, cells);
            }
            root.put("isolated_probe_cost", isolatedOut);
            root.put("exact_probe_count_audit", this.exactAudit);

            writeJsonResult(root);
            getLogger().info("PASS hopper ABCD-DCBA matrix benchmark & exact probe count audit");
        }

        private Map<String, Object> summarizeMs(List<Double> samples, long gcCount, long gcTimeMs) {
            double[] arr = samples.stream().mapToDouble(Double::doubleValue).sorted().toArray();
            double sum = 0;
            int over50 = 0;
            for (double v : arr) {
                sum += v;
                if (v > 50.0) over50++;
            }
            double mean = arr.length == 0 ? 0 : sum / arr.length;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("samples", arr.length);
            m.put("mean_ms", mean);
            m.put("p50_ms", percentile(arr, 0.50));
            m.put("p95_ms", percentile(arr, 0.95));
            m.put("p99_ms", percentile(arr, 0.99));
            m.put("ticks_over_50ms", over50);
            m.put("gc_collections", gcCount);
            m.put("gc_time_ms", gcTimeMs);
            return m;
        }

        private Map<String, Object> summarizeProbeNs(List<Long> samples, int hopperCount, double m0MeanNs) {
            double[] arr = samples.stream().mapToDouble(Long::doubleValue).sorted().toArray();
            double sum = 0;
            for (double v : arr) sum += v;
            double meanNs = arr.length == 0 ? 0 : sum / arr.length;
            double p50Ns = percentile(arr, 0.50);
            double p95Ns = percentile(arr, 0.95);
            double p99Ns = percentile(arr, 0.99);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("samples", arr.length);
            m.put("hopper_count", hopperCount);
            m.put("mean_us_per_tick", meanNs / 1000.0);
            m.put("p50_us_per_tick", p50Ns / 1000.0);
            m.put("p95_us_per_tick", p95Ns / 1000.0);
            m.put("p99_us_per_tick", p99Ns / 1000.0);
            m.put("mean_ns_per_hopper", meanNs / hopperCount);
            m.put("p50_ns_per_hopper", p50Ns / hopperCount);
            m.put("reduction_vs_M0_pct", m0MeanNs > 0 ? 100.0 * (1.0 - (meanNs / m0MeanNs)) : 0.0);
            return m;
        }

        private double meanDouble(List<Double> list) {
            if (list.isEmpty()) return 0;
            double s = 0;
            for (double d : list) s += d;
            return s / list.size();
        }

        private double meanLong(List<Long> list) {
            if (list.isEmpty()) return 0;
            double s = 0;
            for (long d : list) s += d;
            return s / list.size();
        }

        private double percentile(double[] sorted, double q) {
            if (sorted.length == 0) return 0;
            int idx = Math.min(sorted.length - 1, Math.max(0, (int) Math.ceil(q * sorted.length) - 1));
            return sorted[idx];
        }
    }
}
