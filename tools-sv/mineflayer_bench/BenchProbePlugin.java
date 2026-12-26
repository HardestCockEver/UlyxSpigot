package org.ulyxspigot.bench;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import com.destroystokyo.paper.event.server.ServerTickStartEvent;
import io.papermc.paper.ServerBuildInfo;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Furnace;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Hopper;
import org.bukkit.block.data.type.Observer;
import org.bukkit.block.data.type.Piston;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

/**
 * Disposable benchmark & invariant-verification probe for UlyxSpigot (1.21.11 Paper + Folia-safe).
 *
 * <p>Builds a walled flat arena in chunk (0, 0), an elevated 128-sticky-piston + 128-observer +
 * 128-hopper + 64-active-furnace heavy farm, an underground ore/chest vault for Anti-Xray testing,
 * and distant passive animal pens for AdaptiveWork / async tracker testing.
 *
 * <p>Refuses to enable unless either {@code -Dulyx.benchProbe=true} is set OR the primary world
 * name begins with {@code ulyxbench}, ensuring real production worlds are never touched.
 */
public final class BenchProbePlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private static final int EXPECTED_PISTONS = 128;
    private static final int EXPECTED_OBSERVERS = 128;
    private static final int EXPECTED_HOPPERS = 128;
    private static final int EXPECTED_FURNACES = 64;
    private static final int EXPECTED_STALLED_FURNACES = 16;
    private static final int EXPECTED_EMERALDS = 3584; // 16*3*64 (3072 ring) + 16*32 (512 full-target)
    private static final int EXPECTED_COBBLESTONE = 27648; // 16*27*64
    private static final int EXPECTED_IRON_TOTAL = 4096; // 64*64
    private static final int EXPECTED_STALLED_ITEMS = 2056; // 8*(64+64+64) + 8*(64+1)

    private static final List<String> SUBCOMMANDS = List.of(
        "status", "open_arena", "close_arena", "reset_bots",
        "run_window", "dash", "verify", "repro_limiter", "shutdown"
    );

    private World world;
    private int floorY;
    private int platformY;
    private boolean ready;
    private boolean arenaClosed = true;

    private final List<BlockPosKey> driverBlocks = new ArrayList<>(EXPECTED_PISTONS);
    private final List<BlockPosKey> pistonBlocks = new ArrayList<>(EXPECTED_PISTONS);
    private final List<BlockPosKey> goldRestBlocks = new ArrayList<>(EXPECTED_PISTONS);
    private final List<BlockPosKey> goldExtBlocks = new ArrayList<>(EXPECTED_PISTONS);
    private final List<BlockPosKey> observerBlocks = new ArrayList<>(EXPECTED_OBSERVERS);
    private final Set<BlockPosKey> pistonSet = new HashSet<>(256);
    private final Set<BlockPosKey> observerSet = new HashSet<>(256);

    private final List<BlockPosKey> hopperBlocks = new ArrayList<>(EXPECTED_HOPPERS);
    private final List<BlockPosKey> barrelBlocks = new ArrayList<>(48);
    private final List<BlockPosKey> furnaceBlocks = new ArrayList<>(EXPECTED_FURNACES);
    private final List<BlockPosKey> stalledFurnaceBlocks = new ArrayList<>(EXPECTED_STALLED_FURNACES);

    // Active tick-synchronized measurement window state (accessed on main tick thread)
    private boolean windowActive;
    private boolean windowTickStarted;
    private String windowLabel = "";
    private boolean windowFarm;
    private boolean windowDash;
    private int windowTargetTicks;
    private int windowTickIndex;
    private double[] windowTickMs;
    private long windowStartNano;
    private long windowGcCountStart;
    private long windowGcTimeMsStart;
    private long windowPistonExtends;
    private long windowPistonRetracts;
    private long windowObserverPulses;
    private long windowHopperMoves;
    private long windowFurnaceSmelts;
    private int windowStartLoadedChunks;

    private record BlockPosKey(int x, int y, int z) {
        Block toBlock(World w) {
            return w.getBlockAt(this.x, this.y, this.z);
        }
    }

    @Override
    public void onEnable() {
        List<World> worlds = Bukkit.getWorlds();
        if (worlds.isEmpty()) {
            getLogger().severe("No worlds loaded when BenchProbePlugin enabled; disabling.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        this.world = worlds.getFirst();
        boolean disposableFlag = Boolean.getBoolean("ulyx.benchProbe");
        boolean disposableWorld = this.world.getName().startsWith("ulyxbench");
        if (!disposableFlag && !disposableWorld) {
            getLogger().severe("Refusing to run BenchProbePlugin on non-disposable world '" + this.world.getName() + "'!");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        PluginCommand cmd = getCommand("ulyxbench");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        Bukkit.getPluginManager().registerEvents(this, this);

        // Folia-safe setup on the region owning chunk (0, 0)
        Bukkit.getRegionScheduler().run(this, this.world, 0, 0, task -> {
            try {
                setupArenaAndFarms();
            } catch (Throwable err) {
                getLogger().severe("ULYXBENCH_SETUP_ERROR " + err);
                err.printStackTrace();
            }
        });
    }

    private void setupArenaAndFarms() {
        this.world.setGameRule(GameRules.SPAWN_MOBS, false);
        this.world.setGameRule(GameRules.ADVANCE_TIME, false);
        this.world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        this.world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        this.world.setTime(6000L);

        for (int cx = -3; cx <= 3; cx++) {
            for (int cz = -3; cz <= 3; cz++) {
                this.world.setChunkForceLoaded(cx, cz, true);
            }
        }

        this.floorY = Math.max(-60, this.world.getHighestBlockYAt(8, 8));
        this.platformY = this.floorY + 8;

        // 1. Ground-level smooth stone arena in chunk (0, 0) + surrounding apron
        for (int x = -4; x <= 19; x++) {
            for (int z = -4; z <= 19; z++) {
                this.world.getBlockAt(x, this.floorY, z).setType(Material.SMOOTH_STONE, false);
                for (int y = this.floorY + 1; y <= this.floorY + 6; y++) {
                    this.world.getBlockAt(x, y, z).setType(Material.AIR, false);
                }
            }
        }
        setArenaWalls(true);
        this.world.setSpawnLocation(8, this.floorY + 1, 8);

        // 2. Buried ore, 6-face enclosed container vault, and occluded cave chamber beneath chunk (0, 0)
        //    Exercises Paper Anti-Xray (S21/S25), BlockEntityShield (S22), and LineOfSightHider 3D DDA (S23)
        int vaultY = Math.max(this.world.getMinHeight() + 1, this.floorY - 4);
        for (int x = 3; x <= 14; x++) {
            for (int z = 3; z <= 13; z++) {
                for (int dy = -1; dy <= 2; dy++) {
                    this.world.getBlockAt(x, vaultY + dy, z).setType(Material.STONE, false);
                }
            }
        }
        // 2a. 6-face buried 4-ore vault signature at z = 5
        this.world.getBlockAt(5, vaultY, 5).setType(Material.DIAMOND_ORE, false);
        this.world.getBlockAt(6, vaultY, 5).setType(Material.DEEPSLATE_DIAMOND_ORE, false);
        this.world.getBlockAt(7, vaultY, 5).setType(Material.GOLD_ORE, false);
        this.world.getBlockAt(8, vaultY, 5).setType(Material.IRON_ORE, false);
        // 2b. 6-face solid-stone-enclosed CHEST & ENDER_CHEST separated by STONE at x = 9, 11, 13 (BlockEntityShield)
        this.world.getBlockAt(10, vaultY, 5).setType(Material.CHEST, false);
        this.world.getBlockAt(12, vaultY, 5).setType(Material.ENDER_CHEST, false);
        // 2c. Sealed underground cave pocket at z = 10 (separated by 3 stone layers z = 6..8) for LineOfSightHider
        this.world.getBlockAt(6, vaultY, 10).setType(Material.CAVE_AIR, false);
        this.world.getBlockAt(7, vaultY, 10).setType(Material.CAVE_AIR, false);
        this.world.getBlockAt(8, vaultY, 10).setType(Material.CAVE_AIR, false);
        this.world.getBlockAt(5, vaultY, 10).setType(Material.DIAMOND_ORE, false);
        this.world.getBlockAt(9, vaultY, 10).setType(Material.EMERALD_ORE, false);
        this.world.getBlockAt(7, vaultY, 9).setType(Material.GOLD_ORE, false);

        // 3. Elevated Heavy Piston + Observer Farm: 8 x 16 = 128 sticky pistons + 128 observers
        this.driverBlocks.clear();
        this.pistonBlocks.clear();
        this.goldRestBlocks.clear();
        this.goldExtBlocks.clear();
        this.observerBlocks.clear();
        this.pistonSet.clear();
        this.observerSet.clear();

        int py = this.platformY + 1;
        for (int gx = 0; gx < 8; gx++) {
            int ux = 22 + gx * 3;
            for (int gz = 0; gz < 16; gz++) {
                int uz = -30 + gz * 4;
                for (int dz = 0; dz <= 3; dz++) {
                    this.world.getBlockAt(ux, this.platformY, uz + dz).setType(Material.SMOOTH_STONE, false);
                    for (int clearY = py; clearY <= py + 3; clearY++) {
                        this.world.getBlockAt(ux, clearY, uz + dz).setType(Material.AIR, false);
                    }
                }

                // Driver block (STONE at rest, REDSTONE_BLOCK when powered)
                Block driver = this.world.getBlockAt(ux, py, uz);
                driver.setType(Material.STONE, false);
                this.driverBlocks.add(new BlockPosKey(ux, py, uz));

                // Sticky Piston facing SOUTH (+Z)
                Block piston = this.world.getBlockAt(ux, py, uz + 1);
                piston.setType(Material.STICKY_PISTON, false);
                Piston pistonData = (Piston) piston.getBlockData();
                pistonData.setFacing(BlockFace.SOUTH);
                pistonData.setExtended(false);
                piston.setBlockData(pistonData, false);
                BlockPosKey pKey = new BlockPosKey(ux, py, uz + 1);
                this.pistonBlocks.add(pKey);
                this.pistonSet.add(pKey);

                // Target block pushed from uz+2 -> uz+3 and pulled back uz+3 -> uz+2
                Block goldRest = this.world.getBlockAt(ux, py, uz + 2);
                goldRest.setType(Material.GOLD_BLOCK, false);
                this.goldRestBlocks.add(new BlockPosKey(ux, py, uz + 2));
                this.goldExtBlocks.add(new BlockPosKey(ux, py, uz + 3));

                // Observer at (ux, py + 1, uz + 3) looking DOWN at (ux, py, uz + 3), output UP into air
                Block obs = this.world.getBlockAt(ux, py + 1, uz + 3);
                obs.setType(Material.OBSERVER, false);
                Observer obsData = (Observer) obs.getBlockData();
                obsData.setFacing(BlockFace.DOWN);
                obsData.setPowered(false);
                obs.setBlockData(obsData, false);
                BlockPosKey oKey = new BlockPosKey(ux, py + 1, uz + 3);
                this.observerBlocks.add(oKey);
                this.observerSet.add(oKey);
            }
        }

        // 4. Elevated 128 Hoppers: 96 ring hoppers + 16 full-target hoppers + 16 idle-backoff hoppers
        this.hopperBlocks.clear();
        this.barrelBlocks.clear();
        int hy = this.platformY + 2;

        // 4a. 16 x 6-hopper closed horizontal rings = 96 hoppers (3,072 emeralds circulating)
        for (int r = 0; r < 16; r++) {
            int hx = -42 + (r % 4) * 5;
            int hz = -30 + (r / 4) * 4;
            int[][] offsets = {
                {0, 0}, {1, 0}, {2, 0},
                {2, 1}, {1, 1}, {0, 1}
            };
            BlockFace[] facings = {
                BlockFace.EAST, BlockFace.EAST, BlockFace.SOUTH,
                BlockFace.WEST, BlockFace.WEST, BlockFace.NORTH
            };
            for (int i = 0; i < 6; i++) {
                int bx = hx + offsets[i][0];
                int bz = hz + offsets[i][1];
                this.world.getBlockAt(bx, this.platformY, bz).setType(Material.SMOOTH_STONE, false);
                this.world.getBlockAt(bx, hy - 1, bz).setType(Material.AIR, false);
                this.world.getBlockAt(bx, hy, bz).setType(Material.HOPPER, false);
                this.world.getBlockAt(bx, hy + 1, bz).setType(Material.SMOOTH_STONE, false);
            }
            for (int i = 0; i < 6; i++) {
                int bx = hx + offsets[i][0];
                int bz = hz + offsets[i][1];
                Block hb = this.world.getBlockAt(bx, hy, bz);
                Hopper hd = (Hopper) hb.getBlockData();
                hd.setFacing(facings[i]);
                hd.setEnabled(true);
                hb.setBlockData(hd, false);
                this.hopperBlocks.add(new BlockPosKey(bx, hy, bz));
                Inventory inv = ((Container) hb.getState(false)).getInventory();
                inv.clear();
                if (i % 2 == 0) {
                    inv.setItem(0, new ItemStack(Material.EMERALD, 64));
                }
            }
        }

        // 4b. 16 Full-Target Throttled Hoppers (512 emeralds + 27,648 cobblestone in full barrels)
        for (int k = 0; k < 16; k++) {
            int fx = -42 + (k % 8) * 3;
            int fz = -10 + (k / 8) * 3;
            this.world.getBlockAt(fx, this.platformY, fz).setType(Material.SMOOTH_STONE, false);
            Block barrel = this.world.getBlockAt(fx, hy - 1, fz);
            barrel.setType(Material.BARREL, false);
            Inventory barrelInv = ((Container) barrel.getState(false)).getInventory();
            barrelInv.clear();
            for (int slot = 0; slot < barrelInv.getSize(); slot++) {
                barrelInv.setItem(slot, new ItemStack(Material.COBBLESTONE, 64));
            }
            this.barrelBlocks.add(new BlockPosKey(fx, hy - 1, fz));

            Block hb = this.world.getBlockAt(fx, hy, fz);
            hb.setType(Material.HOPPER, false);
            Hopper hd = (Hopper) hb.getBlockData();
            hd.setFacing(BlockFace.DOWN);
            hd.setEnabled(true);
            hb.setBlockData(hd, false);
            Inventory hopperInv = ((Container) hb.getState(false)).getInventory();
            hopperInv.clear();
            hopperInv.setItem(0, new ItemStack(Material.EMERALD, 32));
            this.hopperBlocks.add(new BlockPosKey(fx, hy, fz));

            this.world.getBlockAt(fx, hy + 1, fz).setType(Material.SMOOTH_STONE, false);
        }

        // 4c. 16 Idle-Backoff Hoppers (empty barrel -> empty hopper -> empty barrel)
        for (int k = 0; k < 16; k++) {
            int ix = -42 + (k % 8) * 3;
            int iz = -2 + (k / 8) * 3;
            this.world.getBlockAt(ix, this.platformY, iz).setType(Material.SMOOTH_STONE, false);

            Block bottomBarrel = this.world.getBlockAt(ix, hy - 1, iz);
            bottomBarrel.setType(Material.BARREL, false);
            ((Container) bottomBarrel.getState(false)).getInventory().clear();
            this.barrelBlocks.add(new BlockPosKey(ix, hy - 1, iz));

            Block hb = this.world.getBlockAt(ix, hy, iz);
            hb.setType(Material.HOPPER, false);
            Hopper hd = (Hopper) hb.getBlockData();
            hd.setFacing(BlockFace.DOWN);
            hd.setEnabled(true);
            hb.setBlockData(hd, false);
            ((Container) hb.getState(false)).getInventory().clear();
            this.hopperBlocks.add(new BlockPosKey(ix, hy, iz));

            Block topBarrel = this.world.getBlockAt(ix, hy + 1, iz);
            topBarrel.setType(Material.BARREL, false);
            ((Container) topBarrel.getState(false)).getInventory().clear();
            this.barrelBlocks.add(new BlockPosKey(ix, hy + 1, iz));
        }

        // 5. Elevated 64 Active Furnaces: 8 x 8 smelting RAW_IRON with COAL
        this.furnaceBlocks.clear();
        int fy = this.platformY + 1;
        for (int gx = 0; gx < 8; gx++) {
            for (int gz = 0; gz < 8; gz++) {
                int fx = -42 + gx * 3;
                int fz = 8 + gz * 3;
                this.world.getBlockAt(fx, this.platformY, fz).setType(Material.SMOOTH_STONE, false);
                Block fb = this.world.getBlockAt(fx, fy, fz);
                fb.setType(Material.FURNACE, false);
                Directional fd = (Directional) fb.getBlockData();
                fd.setFacing(BlockFace.SOUTH);
                fb.setBlockData(fd, false);

                Furnace furnaceState = (Furnace) fb.getState(false);
                FurnaceInventory finv = furnaceState.getInventory();
                finv.clear();
                finv.setFuel(new ItemStack(Material.COAL, 64));
                finv.setSmelting(new ItemStack(Material.RAW_IRON, 64));
                this.furnaceBlocks.add(new BlockPosKey(fx, fy, fz));
            }
        }

        // 5b. Elevated 16 Stalled/Idle Furnaces exercising performance.idle-furnace-backoff (S26):
        //     8 full-output stalled furnaces (64 RAW_COPPER + 64 COAL + 64 COPPER_INGOT) +
        //     8 zero-burn empty-bucket stalled furnaces (64 RAW_GOLD + 1 BUCKET)
        this.stalledFurnaceBlocks.clear();
        for (int k = 0; k < EXPECTED_STALLED_FURNACES; k++) {
            int fx = -42 + (k % 8) * 3;
            int fz = 33 + (k / 8) * 3;
            this.world.getBlockAt(fx, this.platformY, fz).setType(Material.SMOOTH_STONE, false);
            Block fb = this.world.getBlockAt(fx, fy, fz);
            fb.setType(Material.FURNACE, false);
            Directional fd = (Directional) fb.getBlockData();
            fd.setFacing(BlockFace.SOUTH);
            fb.setBlockData(fd, false);

            Furnace furnaceState = (Furnace) fb.getState(false);
            FurnaceInventory finv = furnaceState.getInventory();
            finv.clear();
            if (k < 8) {
                finv.setSmelting(new ItemStack(Material.RAW_COPPER, 64));
                finv.setFuel(new ItemStack(Material.COAL, 64));
                finv.setResult(new ItemStack(Material.COPPER_INGOT, 64));
            } else {
                finv.setSmelting(new ItemStack(Material.RAW_GOLD, 64));
                finv.setFuel(new ItemStack(Material.BUCKET, 1));
            }
            this.stalledFurnaceBlocks.add(new BlockPosKey(fx, fy, fz));
        }

        // 6. Elevated Distant Sheep Pens for AdaptiveWork (36m and 50m tiers) + Async Tracker
        spawnAnimalPen(8, this.platformY, 44, 8);  // ~36.7m from (8, floorY+1, 8)
        spawnAnimalPen(8, this.platformY, -41, 8); // ~49.5m from (8, floorY+1, 8)

        // Allow 15 ticks for furnaces to ignite and any initial block ticks to settle
        Bukkit.getRegionScheduler().runDelayed(this, this.world, 0, 0, settleTask -> {
            this.ready = true;
            String brandId = ServerBuildInfo.buildInfo().brandId().asString();
            getLogger().info(
                "ULYXBENCH_READY {"
                    + "\"bukkitName\":\"" + escapeJson(Bukkit.getName()) + "\","
                    + "\"versionMessage\":\"" + escapeJson(Bukkit.getVersionMessage()) + "\","
                    + "\"brandId\":\"" + escapeJson(brandId) + "\","
                    + "\"world\":\"" + escapeJson(this.world.getName()) + "\","
                    + "\"floorY\":" + this.floorY + ","
                    + "\"platformY\":" + this.platformY + ","
                    + "\"pistons\":" + this.pistonBlocks.size() + ","
                    + "\"observers\":" + this.observerBlocks.size() + ","
                    + "\"hoppers\":" + this.hopperBlocks.size() + ","
                    + "\"furnaces\":" + this.furnaceBlocks.size() + ","
                    + "\"stalledFurnaces\":" + this.stalledFurnaceBlocks.size() + ","
                    + "\"expectedEmeralds\":" + EXPECTED_EMERALDS + ","
                    + "\"expectedCobblestone\":" + EXPECTED_COBBLESTONE + ","
                    + "\"expectedIronTotal\":" + EXPECTED_IRON_TOTAL
                    + "}"
            );
        }, 15L);
    }

    private void spawnAnimalPen(int centerX, int baseY, int centerZ, int count) {
        for (int x = centerX - 3; x <= centerX + 3; x++) {
            for (int z = centerZ - 3; z <= centerZ + 3; z++) {
                this.world.getBlockAt(x, baseY, z).setType(Material.SMOOTH_STONE, false);
                boolean edge = (x == centerX - 3 || x == centerX + 3 || z == centerZ - 3 || z == centerZ + 3);
                this.world.getBlockAt(x, baseY + 1, z).setType(edge ? Material.GLASS : Material.AIR, false);
                this.world.getBlockAt(x, baseY + 2, z).setType(edge ? Material.GLASS : Material.AIR, false);
            }
        }
        for (int i = 0; i < count; i++) {
            double sx = centerX - 1.5 + (i % 4);
            double sz = centerZ - 1.0 + (i / 4) * 2.0;
            this.world.spawn(new Location(this.world, sx, baseY + 1.0, sz), Sheep.class, sheep -> {
                sheep.setAdult();
                sheep.setPersistent(true);
            });
        }
    }

    private void setArenaWalls(boolean closed) {
        this.arenaClosed = closed;
        Material wallMat = closed ? Material.GLASS : Material.AIR;
        for (int x = -1; x <= 16; x++) {
            for (int z = -1; z <= 16; z++) {
                if (x == -1 || x == 16 || z == -1 || z == 16) {
                    for (int y = this.floorY + 1; y <= this.floorY + 3; y++) {
                        this.world.getBlockAt(x, y, z).setType(wallMat, true);
                    }
                }
            }
        }
    }

    private void setFarmPower(boolean powered) {
        Material mat = powered ? Material.REDSTONE_BLOCK : Material.STONE;
        for (int i = 0; i < this.driverBlocks.size(); i++) {
            this.driverBlocks.get(i).toBlock(this.world).setType(mat, true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        int idx = Math.max(0, Bukkit.getOnlinePlayers().size() - 1);
        double spawnX = 2.5 + (idx % 11);
        double spawnZ = 2.5 + ((idx / 11) % 11);
        Location target = new Location(this.world, spawnX, this.floorY + 1.0, spawnZ);
        player.getScheduler().run(this, task -> {
            player.setGameMode(GameMode.SURVIVAL);
            player.setHealth(20.0);
            player.setFoodLevel(20);
            player.setSaturation(20.0F);
            player.teleportAsync(target);
        }, null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        event.setCancelled(true);
        if (event.getEntity() instanceof Player player) {
            player.setFoodLevel(20);
            player.setSaturation(20.0F);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (this.windowActive) {
            Block b = event.getBlock();
            if (this.pistonSet.contains(new BlockPosKey(b.getX(), b.getY(), b.getZ()))) {
                this.windowPistonExtends++;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (this.windowActive) {
            Block b = event.getBlock();
            if (this.pistonSet.contains(new BlockPosKey(b.getX(), b.getY(), b.getZ()))) {
                this.windowPistonRetracts++;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onObserverRedstone(BlockRedstoneEvent event) {
        if (this.windowActive && event.getOldCurrent() == 0 && event.getNewCurrent() == 15) {
            Block b = event.getBlock();
            if (b.getType() == Material.OBSERVER
                && this.observerSet.contains(new BlockPosKey(b.getX(), b.getY(), b.getZ()))) {
                this.windowObserverPulses++;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHopperMove(InventoryMoveItemEvent event) {
        if (this.windowActive) {
            this.windowHopperMoves++;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFurnaceSmelt(FurnaceSmeltEvent event) {
        if (this.windowActive) {
            this.windowFurnaceSmelts++;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTickStart(ServerTickStartEvent event) {
        if (!this.windowActive || !this.ready) {
            return;
        }
        this.windowTickStarted = true;
        int t = this.windowTickIndex;
        if (t >= this.windowTargetTicks) {
            return;
        }
        if (this.windowFarm) {
            // 12-tick full cycle driven at start-of-tick so block events & observer ticks execute inside tick t:
            // ON at t % 12 == 0 (0..348), OFF at t % 12 == 6 (6..354); fully settled by t == 358.
            if (t % 12 == 0 && t <= this.windowTargetTicks - 12) {
                setFarmPower(true);
            } else if (t % 12 == 6 && t <= this.windowTargetTicks - 6) {
                setFarmPower(false);
            }
        }
        if (this.windowDash) {
            runDashStep(t);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTickEnd(ServerTickEndEvent event) {
        if (!this.windowActive || !this.windowTickStarted || !this.ready) {
            return;
        }
        int t = this.windowTickIndex;
        if (t < this.windowTargetTicks) {
            this.windowTickMs[t] = event.getTickDuration();
            this.windowTickIndex++;
            if (this.windowTickIndex >= this.windowTargetTicks) {
                finishWindow();
            }
        }
    }

    private void runDashStep(int tickInWindow) {
        if (tickInWindow == 0 && this.arenaClosed) {
            setArenaWalls(false);
        }
        boolean localDisposable = Boolean.getBoolean("ulyx.benchProbe");
        // On local disposable runs (0 external anticheats), apply radial velocity impulses + +18m teleport;
        // on live servers running production anticheats (e.g. AntiSuperhuman / GrimAC), execute two paced
        // radial teleportAsync rings anchored from (8.0, floorY + 1.0, 8.0) to r=16m (t=60) and r=34m (t=165)
        // across pre-loaded flat plains chunks (deterministically spanning 21-35+ unique chunks with 0 flying kicks).
        if (localDisposable && (tickInWindow == 10 || tickInWindow == 85 || tickInWindow == 155)) {
            double speed = (tickInWindow == 10) ? 1.65 : 1.50;
            List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
            int total = Math.max(1, players.size());
            for (int i = 0; i < players.size(); i++) {
                Player p = players.get(i);
                double angle = (2.0 * Math.PI * i) / total;
                Vector velocity = new Vector(Math.cos(angle) * speed, 0.26, Math.sin(angle) * speed);
                p.getScheduler().run(this, task -> {
                    if (p.isOnline()) {
                        p.setVelocity(velocity);
                    }
                }, null);
            }
        } else if (localDisposable && tickInWindow == 210) {
            List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
            int total = Math.max(1, players.size());
            int targetFloorY = this.floorY;
            World targetWorld = this.world;
            for (int i = 0; i < players.size(); i++) {
                Player p = players.get(i);
                double angle = (2.0 * Math.PI * i) / total;
                float yaw = (float) Math.toDegrees(Math.atan2(-Math.cos(angle), Math.sin(angle)));
                p.getScheduler().run(this, task -> {
                    if (p.isOnline()) {
                        Location cur = p.getLocation();
                        double destX = cur.getX() + Math.cos(angle) * 18.0;
                        double destZ = cur.getZ() + Math.sin(angle) * 18.0;
                        Location dest = new Location(targetWorld, destX, targetFloorY + 1.0, destZ, yaw, 0.0F);
                        p.teleportAsync(dest);
                    }
                }, null);
            }
        } else if (!localDisposable && (tickInWindow == 60 || tickInWindow == 165)) {
            double radius = (tickInWindow == 60) ? 16.0 : 34.0;
            List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
            int total = Math.max(1, players.size());
            int targetFloorY = this.floorY;
            World targetWorld = this.world;
            for (int i = 0; i < players.size(); i++) {
                Player p = players.get(i);
                double angle = (2.0 * Math.PI * i) / total;
                float yaw = (float) Math.toDegrees(Math.atan2(-Math.cos(angle), Math.sin(angle)));
                double destX = 8.0 + Math.cos(angle) * radius;
                double destZ = 8.0 + Math.sin(angle) * radius;
                p.getScheduler().run(this, task -> {
                    if (p.isOnline()) {
                        Location dest = new Location(targetWorld, destX, targetFloorY + 1.0, destZ, yaw, 0.0F);
                        p.teleportAsync(dest);
                    }
                }, null);
            }
        }
    }

    private void startWindow(String label, int ticks, boolean farm, boolean dash) {
        if (this.windowActive) {
            setFarmPower(false);
        }
        this.windowLabel = label;
        this.windowTargetTicks = Math.max(12, ticks);
        this.windowTickIndex = 0;
        this.windowTickStarted = false;
        this.windowTickMs = new double[this.windowTargetTicks];
        this.windowFarm = farm;
        this.windowDash = dash;
        this.windowStartNano = System.nanoTime();
        long[] gc = readGcTotals();
        this.windowGcCountStart = gc[0];
        this.windowGcTimeMsStart = gc[1];
        this.windowPistonExtends = 0L;
        this.windowPistonRetracts = 0L;
        this.windowObserverPulses = 0L;
        this.windowHopperMoves = 0L;
        this.windowFurnaceSmelts = 0L;
        this.windowStartLoadedChunks = this.world.getLoadedChunks().length;
        this.windowActive = true;
    }

    private void finishWindow() {
        this.windowActive = false;
        this.windowTickStarted = false;
        if (this.windowFarm) {
            setFarmPower(false);
        }
        long elapsedNano = Math.max(1L, System.nanoTime() - this.windowStartNano);
        double wallSeconds = elapsedNano / 1_000_000_000.0;
        double actualTps = Math.min(20.0, this.windowTargetTicks / wallSeconds);

        long[] gcEnd = readGcTotals();
        long gcCountDelta = gcEnd[0] - this.windowGcCountStart;
        long gcTimeMsDelta = gcEnd[1] - this.windowGcTimeMsStart;

        double[] sorted = Arrays.copyOf(this.windowTickMs, this.windowTargetTicks);
        Arrays.sort(sorted);
        double sum = 0.0;
        int over50 = 0;
        for (double v : sorted) {
            sum += v;
            if (v > 50.0) {
                over50++;
            }
        }
        double avg = sum / this.windowTargetTicks;
        double min = sorted[0];
        double max = sorted[sorted.length - 1];
        double p50 = percentile(sorted, 0.50);
        double p95 = percentile(sorted, 0.95);
        double p99 = percentile(sorted, 0.99);

        InvariantSnapshot inv = inspectInvariants();
        int endLoadedChunks = this.world.getLoadedChunks().length;

        getLogger().info(
            "ULYXBENCH_WINDOW_DONE {"
                + "\"label\":\"" + escapeJson(this.windowLabel) + "\","
                + "\"ticks\":" + this.windowTargetTicks + ","
                + "\"farm\":" + this.windowFarm + ","
                + "\"dash\":" + this.windowDash + ","
                + "\"onlinePlayers\":" + Bukkit.getOnlinePlayers().size() + ","
                + "\"msptAvg\":" + fmt(avg) + ","
                + "\"msptMin\":" + fmt(min) + ","
                + "\"msptMax\":" + fmt(max) + ","
                + "\"p50\":" + fmt(p50) + ","
                + "\"p95\":" + fmt(p95) + ","
                + "\"p99\":" + fmt(p99) + ","
                + "\"ticksOver50ms\":" + over50 + ","
                + "\"tps\":" + fmt(actualTps) + ","
                + "\"wallMs\":" + fmt(elapsedNano / 1_000_000.0) + ","
                + "\"gcCount\":" + gcCountDelta + ","
                + "\"gcTimeMs\":" + gcTimeMsDelta + ","
                + "\"loadedChunksStart\":" + this.windowStartLoadedChunks + ","
                + "\"loadedChunksEnd\":" + endLoadedChunks + ","
                + "\"pistonExtends\":" + this.windowPistonExtends + ","
                + "\"pistonRetracts\":" + this.windowPistonRetracts + ","
                + "\"observerPulses\":" + this.windowObserverPulses + ","
                + "\"hopperMoveEvents\":" + this.windowHopperMoves + ","
                + "\"furnaceSmeltEvents\":" + this.windowFurnaceSmelts + ","
                + inv.toJsonFields()
                + "}"
        );
    }

    private record InvariantSnapshot(
        int displacedPistonBlocks,
        int stuckExtendedPistons,
        int stuckPoweredObservers,
        int conservedEmeralds,
        int conservedCobblestone,
        int conservedIronTotal,
        int producedIronIngots,
        int litFurnaces,
        int conservedStalledFurnaceItems
    ) {
        String toJsonFields() {
            return "\"displacedPistonBlocks\":" + this.displacedPistonBlocks + ","
                + "\"stuckExtendedPistons\":" + this.stuckExtendedPistons + ","
                + "\"stuckPoweredObservers\":" + this.stuckPoweredObservers + ","
                + "\"conservedEmeralds\":" + this.conservedEmeralds + ","
                + "\"expectedEmeralds\":" + EXPECTED_EMERALDS + ","
                + "\"conservedCobblestone\":" + this.conservedCobblestone + ","
                + "\"expectedCobblestone\":" + EXPECTED_COBBLESTONE + ","
                + "\"conservedIronTotal\":" + this.conservedIronTotal + ","
                + "\"expectedIronTotal\":" + EXPECTED_IRON_TOTAL + ","
                + "\"producedIronIngots\":" + this.producedIronIngots + ","
                + "\"litFurnaces\":" + this.litFurnaces + ","
                + "\"conservedStalledFurnaceItems\":" + this.conservedStalledFurnaceItems + ","
                + "\"expectedStalledFurnaceItems\":" + EXPECTED_STALLED_ITEMS;
        }
    }

    private InvariantSnapshot inspectInvariants() {
        int displaced = 0;
        int stuckPistons = 0;
        for (int i = 0; i < this.pistonBlocks.size(); i++) {
            Block pb = this.pistonBlocks.get(i).toBlock(this.world);
            if (pb.getType() != Material.STICKY_PISTON) {
                stuckPistons++;
            } else if (pb.getBlockData() instanceof Piston pd && pd.isExtended()) {
                stuckPistons++;
            }
            Block rest = this.goldRestBlocks.get(i).toBlock(this.world);
            Block ext = this.goldExtBlocks.get(i).toBlock(this.world);
            if (rest.getType() != Material.GOLD_BLOCK || ext.getType() != Material.AIR) {
                displaced++;
            }
        }

        int stuckObs = 0;
        for (int i = 0; i < this.observerBlocks.size(); i++) {
            Block ob = this.observerBlocks.get(i).toBlock(this.world);
            if (ob.getType() != Material.OBSERVER) {
                stuckObs++;
            } else if (ob.getBlockData() instanceof Observer od && od.isPowered()) {
                stuckObs++;
            }
        }

        int emeralds = 0;
        int cobble = 0;
        for (BlockPosKey key : this.hopperBlocks) {
            Block b = key.toBlock(this.world);
            if (b.getState(false) instanceof Container c) {
                for (ItemStack item : c.getInventory().getContents()) {
                    if (item != null) {
                        if (item.getType() == Material.EMERALD) {
                            emeralds += item.getAmount();
                        } else if (item.getType() == Material.COBBLESTONE) {
                            cobble += item.getAmount();
                        }
                    }
                }
            }
        }
        for (BlockPosKey key : this.barrelBlocks) {
            Block b = key.toBlock(this.world);
            if (b.getState(false) instanceof Container c) {
                for (ItemStack item : c.getInventory().getContents()) {
                    if (item != null) {
                        if (item.getType() == Material.EMERALD) {
                            emeralds += item.getAmount();
                        } else if (item.getType() == Material.COBBLESTONE) {
                            cobble += item.getAmount();
                        }
                    }
                }
            }
        }

        int rawIron = 0;
        int ironIngots = 0;
        int lit = 0;
        for (BlockPosKey key : this.furnaceBlocks) {
            Block b = key.toBlock(this.world);
            BlockState st = b.getState(false);
            if (st instanceof Furnace f) {
                if (f.getBurnTime() > 0) {
                    lit++;
                }
                for (ItemStack item : f.getInventory().getContents()) {
                    if (item != null) {
                        if (item.getType() == Material.RAW_IRON) {
                            rawIron += item.getAmount();
                        } else if (item.getType() == Material.IRON_INGOT) {
                            ironIngots += item.getAmount();
                        }
                    }
                }
            }
        }

        int stalledItems = 0;
        for (BlockPosKey key : this.stalledFurnaceBlocks) {
            Block b = key.toBlock(this.world);
            BlockState st = b.getState(false);
            if (st instanceof Furnace f) {
                for (ItemStack item : f.getInventory().getContents()) {
                    if (item != null && !item.getType().isAir()) {
                        stalledItems += item.getAmount();
                    }
                }
            }
        }

        return new InvariantSnapshot(
            displaced, stuckPistons, stuckObs, emeralds, cobble, rawIron + ironIngots, ironIngots, lit, stalledItems
        );
    }

    /**
     * Isolated diagnostic reproducer at chunk (-5, -5) for UlyxRedstoneLimiter state-corruption bugs
     * when {@code limiters.redstone.enabled: true} (maxPistonPerTick=2, maxObserverPerTick=2) drops
     * scheduled Observer turn-off ticks or Piston retract block events.
     */
    private void runIsolatedLimiterBugRepro() {
        this.world.setChunkForceLoaded(-5, -5, true);
        int baseX = -78;
        int baseZ = -76;
        int ry = this.platformY + 1;

        // Part A: 4 sticky pistons extended in two legal 2-piston batches, then depowered simultaneously
        List<Block> drivers = new ArrayList<>(4);
        List<Block> pistons = new ArrayList<>(4);
        List<Block> goldRests = new ArrayList<>(4);

        for (int i = 0; i < 4; i++) {
            int ux = baseX + i * 3;
            for (int dz = 0; dz <= 3; dz++) {
                this.world.getBlockAt(ux, this.platformY, baseZ + dz).setType(Material.SMOOTH_STONE, false);
                for (int cy = ry; cy <= ry + 3; cy++) {
                    this.world.getBlockAt(ux, cy, baseZ + dz).setType(Material.AIR, false);
                }
            }
            Block drv = this.world.getBlockAt(ux, ry, baseZ);
            drv.setType(Material.STONE, false);
            drivers.add(drv);

            Block pst = this.world.getBlockAt(ux, ry, baseZ + 1);
            pst.setType(Material.STICKY_PISTON, false);
            Piston pd = (Piston) pst.getBlockData();
            pd.setFacing(BlockFace.SOUTH);
            pd.setExtended(false);
            pst.setBlockData(pd, false);
            pistons.add(pst);

            Block gr = this.world.getBlockAt(ux, ry, baseZ + 2);
            gr.setType(Material.GOLD_BLOCK, false);
            goldRests.add(gr);
        }

        // Part B: 5 standalone observers watching target blocks below them (z = baseZ + 6)
        List<Block> obsTargets = new ArrayList<>(5);
        List<Block> observers = new ArrayList<>(5);
        for (int i = 0; i < 5; i++) {
            int ox = baseX + i * 2;
            int oz = baseZ + 6;
            this.world.getBlockAt(ox, this.platformY, oz).setType(Material.SMOOTH_STONE, false);
            Block target = this.world.getBlockAt(ox, ry, oz);
            target.setType(Material.AIR, false);
            obsTargets.add(target);

            Block obs = this.world.getBlockAt(ox, ry + 1, oz);
            obs.setType(Material.OBSERVER, false);
            Observer od = (Observer) obs.getBlockData();
            od.setFacing(BlockFace.DOWN);
            od.setPowered(false);
            obs.setBlockData(od, false);
            observers.add(obs);
            this.world.getBlockAt(ox, ry + 2, oz).setType(Material.AIR, false);
        }

        // Extend batch 1 (pistons 0..1, 2 <= maxPistonPerTick=2)
        Bukkit.getRegionScheduler().runDelayed(this, this.world, -5, -5, t1 -> {
            drivers.get(0).setType(Material.REDSTONE_BLOCK, true);
            drivers.get(1).setType(Material.REDSTONE_BLOCK, true);

            // Extend batch 2 two ticks later (pistons 2..3, 2 <= maxPistonPerTick=2) -> all 4 pistons now EXTENDED
            Bukkit.getRegionScheduler().runDelayed(this, this.world, -5, -5, t2 -> {
                drivers.get(2).setType(Material.REDSTONE_BLOCK, true);
                drivers.get(3).setType(Material.REDSTONE_BLOCK, true);

                // Trigger observers 3..4 (2 <= maxObserverPerTick=2) -> they turn POWERED=true in +2t and schedule OFF in +4t
                Bukkit.getRegionScheduler().runDelayed(this, this.world, -5, -5, t3 -> {
                    obsTargets.get(3).setType(Material.STONE, true);
                    obsTargets.get(4).setType(Material.STONE, true);

                    // +2t later: observers 3..4 just became POWERED=true (turn-off due in +2t).
                    // Now trigger observers 0..2 so at +2t all 5 observers compete for maxObserverPerTick=2,
                    // AND depower all 4 extended pistons simultaneously so 4 retracts compete for maxPistonPerTick=2!
                    Bukkit.getRegionScheduler().runDelayed(this, this.world, -5, -5, t4 -> {
                        obsTargets.get(0).setType(Material.STONE, true);
                        obsTargets.get(1).setType(Material.STONE, true);
                        obsTargets.get(2).setType(Material.STONE, true);
                        for (Block drv : drivers) {
                            drv.setType(Material.STONE, true);
                        }

                        // Wait 12 ticks of complete quiescence, then inspect stuck states
                        Bukkit.getRegionScheduler().runDelayed(this, this.world, -5, -5, t5 -> {
                            int stuckPoweredObs = 0;
                            for (Block obs : observers) {
                                if (obs.getBlockData() instanceof Observer od && od.isPowered()) {
                                    stuckPoweredObs++;
                                }
                            }
                            int stuckExtendedPst = 0;
                            int displacedGold = 0;
                            for (int i = 0; i < 4; i++) {
                                if (pistons.get(i).getBlockData() instanceof Piston pd && pd.isExtended()) {
                                    stuckExtendedPst++;
                                }
                                if (goldRests.get(i).getType() != Material.GOLD_BLOCK) {
                                    displacedGold++;
                                }
                            }
                            // Mutate watched blocks under stuck observers to prove they remain permanently bricked even under zero load
                            for (Block target : obsTargets) {
                                target.setType(Material.AIR, true);
                            }
                            int finalStuckObs = stuckPoweredObs;
                            int finalStuckPst = stuckExtendedPst;
                            int finalDisplaced = displacedGold;
                            Bukkit.getRegionScheduler().runDelayed(this, this.world, -5, -5, t6 -> {
                                int stillBrickedObs = 0;
                                for (Block obs : observers) {
                                    if (obs.getBlockData() instanceof Observer od && od.isPowered()) {
                                        stillBrickedObs++;
                                    }
                                }
                                getLogger().info(
                                    "ULYXBENCH_LIMITER_REPRO {"
                                        + "\"pistonRigUnits\":4,"
                                        + "\"observerRigUnits\":5,"
                                        + "\"stuckPoweredObserversAfterQuiescence\":" + finalStuckObs + ","
                                        + "\"stillBrickedObserversAfterRetry\":" + stillBrickedObs + ","
                                        + "\"stuckUnpoweredExtendedPistons\":" + finalStuckPst + ","
                                        + "\"displacedBlocksOnUnpoweredRig\":" + finalDisplaced
                                        + "}"
                                );
                            }, 10L);
                        }, 12L);
                    }, 2L);
                }, 4L);
            }, 2L);
        }, 4L);
    }

    private void resetBotsToArena() {
        setArenaWalls(true);
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            double spawnX = 2.5 + (i % 11);
            double spawnZ = 2.5 + ((i / 11) % 11);
            Location target = new Location(this.world, spawnX, this.floorY + 1.0, spawnZ);
            p.getScheduler().run(this, task -> {
                if (p.isOnline()) {
                    p.setVelocity(new Vector(0.0, 0.0, 0.0));
                    p.teleportAsync(target);
                }
            }, null);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Component.text("Usage: /ulyxbench <" + String.join("|", SUBCOMMANDS) + ">", NamedTextColor.YELLOW));
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "status", "verify" -> {
                Bukkit.getRegionScheduler().run(this, this.world, 0, 0, task -> {
                    if (this.windowActive) {
                        setFarmPower(false);
                        this.windowActive = false;
        this.windowTickStarted = false;
                    }
                    InvariantSnapshot inv = inspectInvariants();
                    String json = "{"
                        + "\"ready\":" + this.ready + ","
                        + "\"onlinePlayers\":" + Bukkit.getOnlinePlayers().size() + ","
                        + "\"loadedChunks\":" + this.world.getLoadedChunks().length + ","
                        + "\"arenaClosed\":" + this.arenaClosed + ","
                        + inv.toJsonFields()
                        + "}";
                    getLogger().info("ULYXBENCH_VERIFY " + json);
                    sender.sendMessage(Component.text("[UlyxBench] Verified invariants: " + json, NamedTextColor.GREEN));
                });
                return true;
            }
            case "open_arena" -> {
                Bukkit.getRegionScheduler().run(this, this.world, 0, 0, task -> {
                    setArenaWalls(false);
                    getLogger().info("ULYXBENCH_ARENA {\"arenaClosed\":false}");
                    sender.sendMessage(Component.text("[UlyxBench] Arena walls opened.", NamedTextColor.AQUA));
                });
                return true;
            }
            case "close_arena" -> {
                Bukkit.getRegionScheduler().run(this, this.world, 0, 0, task -> {
                    setArenaWalls(true);
                    getLogger().info("ULYXBENCH_ARENA {\"arenaClosed\":true}");
                    sender.sendMessage(Component.text("[UlyxBench] Arena walls closed.", NamedTextColor.AQUA));
                });
                return true;
            }
            case "reset_bots" -> {
                Bukkit.getRegionScheduler().run(this, this.world, 0, 0, task -> {
                    resetBotsToArena();
                    getLogger().info("ULYXBENCH_RESET {\"players\":" + Bukkit.getOnlinePlayers().size() + "}");
                    sender.sendMessage(Component.text("[UlyxBench] Teleported all bots back into chunk (0,0) arena.", NamedTextColor.GREEN));
                });
                return true;
            }
            case "run_window" -> {
                if (args.length < 4) {
                    sender.sendMessage(Component.text("Usage: /ulyxbench run_window <label> <ticks> <farm:true|false>", NamedTextColor.RED));
                    return true;
                }
                String winLabel = args[1];
                int ticks = parsePositiveInt(args[2], 360);
                boolean farm = Boolean.parseBoolean(args[3]);
                Bukkit.getRegionScheduler().run(this, this.world, 0, 0, task -> {
                    startWindow(winLabel, ticks, farm, false);
                    sender.sendMessage(Component.text("[UlyxBench] Started window '" + winLabel + "' (" + ticks + " ticks, farm=" + farm + ")", NamedTextColor.AQUA));
                });
                return true;
            }
            case "dash" -> {
                String winLabel = args.length >= 2 ? args[1] : "phase3_chunk_dash";
                int ticks = args.length >= 3 ? parsePositiveInt(args[2], 300) : 300;
                Bukkit.getRegionScheduler().run(this, this.world, 0, 0, task -> {
                    startWindow(winLabel, ticks, true, true);
                    sender.sendMessage(Component.text("[UlyxBench] Started chunk-load & velocity dash '" + winLabel + "' (" + ticks + " ticks)", NamedTextColor.AQUA));
                });
                return true;
            }
            case "repro_limiter" -> {
                Bukkit.getRegionScheduler().run(this, this.world, -5, -5, task -> {
                    runIsolatedLimiterBugRepro();
                    sender.sendMessage(Component.text("[UlyxBench] Triggered isolated redstone limiter bug check.", NamedTextColor.YELLOW));
                });
                return true;
            }
            case "shutdown" -> {
                sender.sendMessage(Component.text("[UlyxBench] Shutting down disposable benchmark server.", NamedTextColor.YELLOW));
                Bukkit.getGlobalRegionScheduler().runDelayed(this, task -> Bukkit.shutdown(), 2L);
                return true;
            }
            default -> {
                sender.sendMessage(Component.text("Unknown subcommand. Usage: /ulyxbench <" + String.join("|", SUBCOMMANDS) + ">", NamedTextColor.RED));
                return true;
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> matches = new ArrayList<>();
            for (String s : SUBCOMMANDS) {
                if (s.startsWith(prefix)) {
                    matches.add(s);
                }
            }
            return matches;
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("run_window")) {
            return List.of("true", "false");
        }
        return Collections.emptyList();
    }

    private static int parsePositiveInt(String raw, int fallback) {
        try {
            int val = Integer.parseInt(raw);
            return val > 0 ? val : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static long[] readGcTotals() {
        long count = 0L;
        long timeMs = 0L;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            long c = bean.getCollectionCount();
            long t = bean.getCollectionTime();
            if (c > 0) {
                count += c;
            }
            if (t > 0) {
                timeMs += t;
            }
        }
        return new long[]{count, timeMs};
    }

    private static double percentile(double[] sorted, double p) {
        if (sorted.length == 0) {
            return 0.0;
        }
        double idx = p * (sorted.length - 1);
        int lo = (int) Math.floor(idx);
        int hi = Math.min(sorted.length - 1, lo + 1);
        double frac = idx - lo;
        return sorted[lo] * (1.0 - frac) + sorted[hi] * frac;
    }

    private static String fmt(double val) {
        return String.format(Locale.ROOT, "%.3f", val);
    }

    private static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }
}
