import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.Hopper;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.ulyxspigot.ulyxspigot.async.UlyxParallelWorldTicker;
import org.ulyxspigot.ulyxspigot.async.UlyxWorldTickThread;

/**
 * Disposable 4-world live integration probe for Parallel World Ticking.
 * Runs exclusively in a temporary directory created by test_multiworld_parallel.py.
 */
public final class MultiWorldParallelProbe extends JavaPlugin implements Listener {
    private static final String EXTRA_WORLD = "ulyx_probe_extra";
    private final boolean expectParallel = Boolean.getBoolean("ulyx.expectParallel");
    private final boolean verifyRestart = Boolean.getBoolean("ulyx.verifyRestart");
    private final AtomicInteger cancelledInOverworld = new AtomicInteger();
    private final AtomicInteger sawWorkerThreadEvent = new AtomicInteger();
    private final AtomicBoolean crossWorldSyncBlocked = new AtomicBoolean();
    private final AtomicBoolean asyncTeleportOk = new AtomicBoolean();
    private final List<Long> tickNanos = new ArrayList<>();
    private final AtomicBoolean failed = new AtomicBoolean();
    private final AtomicBoolean guardTested = new AtomicBoolean();

    private World overworld;
    private World nether;
    private World end;
    private World extra;
    private Location owChestLoc;
    private Location netherChestLoc;
    private int phaseTick;
    private long lastTickStart;
    private boolean asyncTpLaunched;

    @Override
    public void onEnable() {
        if (!Boolean.getBoolean("ulyx.disposableProbe")) {
            getLogger().severe("Refusing to run outside disposable test harness");
            getServer().shutdown();
            return;
        }
        getServer().getPluginManager().registerEvents(this, this);
        overworld = getServer().getWorlds().get(0);
        nether = getOrCreateWorld("world_nether", World.Environment.NETHER);
        end = getOrCreateWorld("world_the_end", World.Environment.THE_END);
        extra = getOrCreateWorld(EXTRA_WORLD, World.Environment.NORMAL);
        if (nether == null || end == null || extra == null) {
            fail("Failed to load all 4 worlds");
            return;
        }

        owChestLoc = new Location(overworld, 8, 64, 8);
        netherChestLoc = new Location(nether, 8, 64, 8);
        if (verifyRestart) {
            getServer().getScheduler().runTaskLater(this, this::verifyRestartAndStop, 20L);
            return;
        }

        // Keep chunks force-loaded so all 4 worlds stay active during the tick window.
        for (World w : List.of(overworld, nether, end, extra)) {
            Chunk c = w.getChunkAt(0, 0);
            c.setForceLoaded(true);
            w.getBlockAt(8, 63, 8).setType(Material.BEDROCK, false);
        }

        // Setup Test A: Divergent hopper policies (Overworld cancels DIAMOND moves, Nether moves COBBLESTONE freely).
        setupHopperPair(overworld, 8, 64, 8, new ItemStack(Material.DIAMOND, 16));
        setupHopperPair(nether, 8, 64, 8, new ItemStack(Material.COBBLESTONE, 32));
        setupHopperPair(end, 8, 64, 8, new ItemStack(Material.IRON_INGOT, 16));
        setupChest(extra, 8, 64, 8, new ItemStack(Material.DIAMOND, 64));

        // Spawn lightweight entities across worlds so Phase 2 performs work in every dimension.
        for (World w : List.of(overworld, nether, end, extra)) {
            w.getBlockAt(4, 63, 4).setType(Material.STONE, false);
            Zombie z = (Zombie) w.spawnEntity(new Location(w, 4.5, 64, 4.5), EntityType.ZOMBIE);
            z.setAI(false);
            z.setPersistent(true);
            z.setRemoveWhenFarAway(false);
        }

        // Start recurring 1-tick collector to measure tick timing & launch async teleport / unload tests.
        lastTickStart = System.nanoTime();
        getServer().getScheduler().runTaskTimer(this, this::onTick, 1L, 1L);
    }

    private World getOrCreateWorld(String name, World.Environment env) {
        World existing = Bukkit.getWorld(name);
        if (existing != null) {
            return existing;
        }
        return Bukkit.createWorld(new WorldCreator(name).environment(env).type(WorldType.FLAT).generateStructures(false));
    }

    private void setupChest(World w, int x, int y, int z, ItemStack content) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(Material.CHEST, false);
        Chest chest = (Chest) b.getState();
        chest.getBlockInventory().clear();
        chest.getBlockInventory().setItem(0, content);
    }

    private void setupHopperPair(World w, int x, int y, int z, ItemStack content) {
        w.getBlockAt(x, y, z).setType(Material.CHEST, false);
        Chest dst = (Chest) w.getBlockAt(x, y, z).getState();
        dst.getBlockInventory().clear();

        w.getBlockAt(x, y + 1, z).setType(Material.HOPPER, false);
        Hopper hopper = (Hopper) w.getBlockAt(x, y + 1, z).getState();
        hopper.getInventory().clear();
        hopper.getInventory().setItem(0, content);
    }

    @EventHandler
    public void onMove(InventoryMoveItemEvent event) {
        World srcWorld = event.getSource().getLocation() != null ? event.getSource().getLocation().getWorld() : null;
        if (Thread.currentThread() instanceof UlyxWorldTickThread) {
            sawWorkerThreadEvent.incrementAndGet();
            if (expectParallel && srcWorld != null && !srcWorld.equals(end) && guardTested.compareAndSet(false, true)) {
                // Attempt an illegal cross-world synchronous teleport from a worker thread -> must throw!
                if (!end.getEntities().isEmpty()) {
                    try {
                        end.getEntities().get(0).teleport(new Location(overworld, 4.5, 64, 4.5));
                    } catch (IllegalStateException expected) {
                        crossWorldSyncBlocked.set(true);
                    }
                }
            }
        }
        if (srcWorld != null && srcWorld.equals(overworld) && event.getItem().getType() == Material.DIAMOND) {
            event.setCancelled(true);
            cancelledInOverworld.incrementAndGet();
        }
    }

    private void onTick() {
        long now = System.nanoTime();
        if (phaseTick > 10) {
            tickNanos.add(now - lastTickStart);
        }
        lastTickStart = now;
        phaseTick++;

        if (phaseTick == 30 && !asyncTpLaunched) {
            asyncTpLaunched = true;
            // Launch cross-world teleportAsync via Coordinator scheduler.
            Zombie subject = (Zombie) overworld.spawnEntity(new Location(overworld, 2.5, 64, 2.5), EntityType.ZOMBIE);
            subject.setAI(false);
            subject.setPersistent(false);
            CompletableFuture<Boolean> fut = subject.teleportAsync(new Location(end, 2.5, 64, 2.5));
            fut.whenComplete((ok, err) -> {
                if (err == null && Boolean.TRUE.equals(ok) && subject.getWorld().equals(end)) {
                    asyncTeleportOk.set(true);
                }
            });
        }

        if (phaseTick == 75) {
            // Test C: Unload & reload extra world cleanly on Coordinator and verify 64 diamonds preserved.
            boolean unloaded = Bukkit.unloadWorld(EXTRA_WORLD, true);
            if (!unloaded) {
                fail("Failed to unload " + EXTRA_WORLD);
                return;
            }
            World reloaded = getOrCreateWorld(EXTRA_WORLD, World.Environment.NORMAL);
            if (reloaded == null) {
                fail("Failed to reload " + EXTRA_WORLD);
                return;
            }
            int extraDiamonds = countMaterial(((Chest) reloaded.getBlockAt(8, 64, 8).getState()).getBlockInventory(), Material.DIAMOND);
            if (extraDiamonds != 64) {
                fail("Expected 64 diamonds after unload/reload of " + EXTRA_WORLD + ", got " + extraDiamonds);
                return;
            }
            extra = reloaded;
        }

        if (phaseTick >= 90) {
            finishAndShutdown();
        }
    }

    private int countMaterial(Inventory inv, Material mat) {
        int total = 0;
        for (ItemStack item : inv.getContents()) {
            if (item != null && item.getType() == mat) {
                total += item.getAmount();
            }
        }
        return total;
    }

    private int totalAcrossPair(World w, int x, int y, int z, Material mat) {
        int dst = countMaterial(((Chest) w.getBlockAt(x, y, z).getState()).getBlockInventory(), mat);
        int src = countMaterial(((Hopper) w.getBlockAt(x, y + 1, z).getState()).getInventory(), mat);
        return dst + src;
    }

    private void finishAndShutdown() {
        if (failed.get()) {
            return;
        }
        UlyxParallelWorldTicker.StatusSnapshot snap = UlyxParallelWorldTicker.statusSnapshot();
        int owSrcDiamonds = countMaterial(((Hopper) overworld.getBlockAt(8, 65, 8).getState()).getInventory(), Material.DIAMOND);
        int owDstDiamonds = countMaterial(((Chest) overworld.getBlockAt(8, 64, 8).getState()).getBlockInventory(), Material.DIAMOND);
        int netherTotalCobble = totalAcrossPair(nether, 8, 64, 8, Material.COBBLESTONE);
        int endTotalIron = totalAcrossPair(end, 8, 64, 8, Material.IRON_INGOT);

        double avgMs = tickNanos.stream().mapToLong(Long::longValue).average().orElse(0.0) / 1_000_000.0;
        getLogger().info(String.format(
            "PROBE_STATS expectParallel=%s enabled=%s parallelTicks=%d seqTicks=%d workerEvents=%d barrierOps=%d lastBarrierUs=%.1f avgTickMs=%.2f owCancel=%d owSrc=%d owDst=%d netherCobble=%d endIron=%d syncBlocked=%s asyncTp=%s",
            expectParallel, snap.enabled(), snap.parallelTicks(), snap.sequentialFallbackTicks(),
            sawWorkerThreadEvent.get(), snap.barrierOpsDrained(), snap.lastBarrierMicros(), avgMs,
            cancelledInOverworld.get(), owSrcDiamonds, owDstDiamonds, netherTotalCobble, endTotalIron,
            crossWorldSyncBlocked.get(), asyncTeleportOk.get()
        ));

        if (!expectParallel && snap.parallelTicks() != 0) {
            fail("Expected parallelTicks=0 when disabled (collect-world-mspt must stay telemetry-only), got " + snap.parallelTicks());
            return;
        }
        if (expectParallel && snap.parallelTicks() <= 0) {
            fail("Expected parallelTicks > 0 when enabled across 4 worlds, got 0");
            return;
        }
        if (owSrcDiamonds != 16 || owDstDiamonds != 0) {
            fail("Overworld hopper cancellation failed: src=" + owSrcDiamonds + " dst=" + owDstDiamonds);
            return;
        }
        if (netherTotalCobble != 32) {
            fail("Nether cobblestone conservation failed: " + netherTotalCobble);
            return;
        }
        if (endTotalIron != 16) {
            fail("End iron conservation failed: " + endTotalIron);
            return;
        }
        if (!asyncTeleportOk.get()) {
            fail("Cross-world teleportAsync did not complete cleanly");
            return;
        }
        getLogger().info("PASS multiworld parallel probe (expectParallel=" + expectParallel + ")");
        getServer().shutdown();
    }

    private void verifyRestartAndStop() {
        int owSrcDiamonds = countMaterial(((Hopper) overworld.getBlockAt(8, 65, 8).getState()).getInventory(), Material.DIAMOND);
        int owDstDiamonds = countMaterial(((Chest) overworld.getBlockAt(8, 64, 8).getState()).getBlockInventory(), Material.DIAMOND);
        int netherTotalCobble = totalAcrossPair(nether, 8, 64, 8, Material.COBBLESTONE);
        int endTotalIron = totalAcrossPair(end, 8, 64, 8, Material.IRON_INGOT);
        int extraDiamonds = countMaterial(((Chest) extra.getBlockAt(8, 64, 8).getState()).getBlockInventory(), Material.DIAMOND);
        if (owSrcDiamonds != 16 || owDstDiamonds != 0 || netherTotalCobble != 32 || endTotalIron != 16 || extraDiamonds != 64) {
            fail("Restart conservation mismatch: ow=" + owSrcDiamonds + "/" + owDstDiamonds + " nether=" + netherTotalCobble + " end=" + endTotalIron + " extra=" + extraDiamonds);
            return;
        }
        getLogger().info("PASS multiworld restart conservation");
        getServer().shutdown();
    }

    private void fail(String msg) {
        failed.set(true);
        getLogger().severe("FAIL " + msg);
        getServer().shutdown();
    }
}
