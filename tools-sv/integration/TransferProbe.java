import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Container;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

/** Only run on a disposable world created by the integration runner. */
public final class TransferProbe extends JavaPlugin implements Listener {
    private World world;
    private boolean cancel = true;
    private int cancelled;
    private boolean cancelPickup = true;
    private int cancelledPickups;
    private final int x = 8, z = 8;
    private static final int CHAIN_OFFSET = 4;
    private static final int GOLD_COUNT = 12;

    @Override public void onEnable() {
        if (!Boolean.getBoolean("ulyx.disposableProbe")) throw new IllegalStateException("Disposable server only");
        if (!Bukkit.getName().equals("UlyxSpigot") || Bukkit.getVersionMessage().contains("Paper")) {
            throw new IllegalStateException("Unexpected Bukkit version: " + Bukkit.getVersionMessage());
        }
        var build = io.papermc.paper.ServerBuildInfo.buildInfo();
        if (!build.isBrandCompatible(io.papermc.paper.ServerBuildInfo.BRAND_PAPER_ID)
            || !build.brandId().asString().equals("ulyxspigot:ulyxspigot")) {
            throw new IllegalStateException("Unexpected build identity: " + build.brandId());
        }
        later(2, () -> {
            if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "version")) throw new AssertionError("Missing version command");
        });
        world = Bukkit.getWorlds().getFirst();
        world.setChunkForceLoaded(0, 0, true);
        var stand = world.spawn(new Location(world, x, 108, z), org.bukkit.entity.ArmorStand.class);
        try {
            Location dest = new Location(world, x + 1, 108, z);
            if (!stand.teleport(dest) || stand.getLocation().distanceSquared(dest) > 0.001) {
                throw new AssertionError("Bukkit teleport failed");
            }
            getLogger().info("PASS Bukkit teleport");
        } finally {
            stand.remove();
        }
        if (Boolean.getBoolean("ulyx.verifyRestart")) {
            later(10, () -> {
                verify(0, 0, 16);
                verifyPickupChain();
                getLogger().info("PASS restart conservation");
                Bukkit.shutdown();
            });
            return;
        }
        Bukkit.getPluginManager().registerEvents(this, this);
        world.getBlockAt(x, 100, z).setType(Material.BARREL);
        world.getBlockAt(x, 101, z).setType(Material.HOPPER);
        world.getBlockAt(x, 102, z).setType(Material.BARREL);
        // First allow the hopper to become idle. The source is changed through Bukkit.
        later(50, () -> {
            inventory(102).setItem(0, new ItemStack(Material.DIAMOND, 16));
            later(40, () -> {
                if (cancelled == 0) throw new AssertionError("No move event");
                verify(16, 0, 0);
                for (int i=0;i<inventory(100).getSize();i++) inventory(100).setItem(i, new ItemStack(Material.STONE,64));
                cancel = false;
                later(40, () -> {
                    int pulled = count(101);
                    if (pulled == 0) throw new AssertionError("Full output blocked pull");
                    verify(16-pulled, pulled, 0);
                    inventory(100).clear(0);
                    later(180, () -> {
                        verify(0, 0, 16);
                        getLogger().info("PASS cancellation, full destination, wake, transfer, 16 diamonds");
                        checkPickupChain();
                    });
                });
            });
        });
    }

    private void checkPickupChain() {
        int chainX = x + CHAIN_OFFSET;
        world.getBlockAt(chainX, 98, z).setType(Material.BARREL);
        world.getBlockAt(chainX, 99, z).setType(Material.HOPPER);
        world.getBlockAt(chainX, 100, z).setType(Material.HOPPER);
        later(40, () -> {
            Item item = world.dropItem(new Location(world, chainX + 0.5, 101.1, z + 0.5),
                new ItemStack(Material.GOLD_INGOT, GOLD_COUNT), dropped -> {
                    // Keep the item in suction range while the plugin cancels pickups.
                    dropped.setGravity(false);
                    dropped.setVelocity(new Vector(0, 0, 0));
                });
            later(30, () -> {
                if (cancelledPickups == 0 || !item.isValid() || item.getItemStack().getAmount() != GOLD_COUNT
                    || count(chainX, 98, Material.GOLD_INGOT) != 0 || count(chainX, 99, Material.GOLD_INGOT) != 0
                    || count(chainX, 100, Material.GOLD_INGOT) != 0) {
                    throw new AssertionError("Cancelled pickup changed the item or hopper chain");
                }
                cancelPickup = false;
                later(140, () -> {
                    if (item.isValid()) {
                        throw new AssertionError("Gold item entity was not collected at " + item.getLocation());
                    }
                    verifyPickupChain();
                    world.save();
                    getLogger().info("PASS item pickup cancellation, hopper chain, 12 gold ingots");
                    Bukkit.shutdown();
                });
            });
        });
    }

    private void verifyPickupChain() {
        int chainX = x + CHAIN_OFFSET;
        if (count(chainX, 98, Material.GOLD_INGOT) != GOLD_COUNT || count(chainX, 99, Material.GOLD_INGOT) != 0
            || count(chainX, 100, Material.GOLD_INGOT) != 0) {
            throw new AssertionError("Unexpected gold count in pickup chain");
        }
    }

    @EventHandler public void onMove(InventoryMoveItemEvent event) {
        if (cancel && event.getItem().getType() == Material.DIAMOND) {
            cancelled++;
            event.setCancelled(true);
        }
    }

    @EventHandler public void onPickup(InventoryPickupItemEvent event) {
        if (cancelPickup && event.getItem().getItemStack().getType() == Material.GOLD_INGOT) {
            cancelledPickups++;
            event.setCancelled(true);
        }
    }

    private void later(int ticks, Runnable check) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { check.run(); }
            catch (Throwable failure) {
                getLogger().severe("FAIL " + failure);
                Bukkit.shutdown();
            }
        }, ticks);
    }
    private Inventory inventory(int y) {
        return inventory(x, y);
    }
    private Inventory inventory(int blockX, int y) {
        return ((Container) world.getBlockAt(blockX, y, z).getState()).getInventory();
    }
    private int count(int y) {
        return count(x, y, Material.DIAMOND);
    }
    private int count(int blockX, int y, Material material) {
        int amount = 0;
        for (ItemStack item : inventory(blockX, y)) {
            if (item != null && item.getType() == material) amount += item.getAmount();
        }
        return amount;
    }
    private void verify(int source, int hopper, int destination) {
        if (count(102)!=source || count(101)!=hopper || count(100)!=destination)
            throw new AssertionError("Unexpected stacks: " + count(102) + "/" + count(101) + "/" + count(100));
    }
}
