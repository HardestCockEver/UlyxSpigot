import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Container;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Only run on a disposable world created by the integration runner. */
public final class TransferProbe extends JavaPlugin implements Listener {
    private World world;
    private boolean cancel = true;
    private int cancelled;
    private final int x = 8, z = 8;

    @Override public void onEnable() {
        if (!Boolean.getBoolean("ulyx.disposableProbe")) throw new IllegalStateException("Disposable server only");
        world = Bukkit.getWorlds().getFirst();
        world.setChunkForceLoaded(0, 0, true);
        if (Boolean.getBoolean("ulyx.verifyRestart")) {
            later(10, () -> {
                verify(0, 0, 16);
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
                        world.save();
                        getLogger().info("PASS cancellation, full destination, wake, transfer, 16 diamonds");
                        Bukkit.shutdown();
                    });
                });
            });
        });
    }

    @EventHandler public void onMove(InventoryMoveItemEvent event) {
        if (cancel && event.getItem().getType() == Material.DIAMOND) {
            cancelled++;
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
        return ((Container) world.getBlockAt(x, y, z).getState()).getInventory();
    }
    private int count(int y) {
        int amount=0;
        for (ItemStack item : inventory(y)) if (item != null && item.getType()==Material.DIAMOND) amount+=item.getAmount();
        return amount;
    }
    private void verify(int source, int hopper, int destination) {
        if (count(102)!=source || count(101)!=hopper || count(100)!=destination)
            throw new AssertionError("Unexpected stacks: " + count(102) + "/" + count(101) + "/" + count(100));
    }
}
