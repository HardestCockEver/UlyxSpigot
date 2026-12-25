import io.papermc.paper.event.player.PlayerFailMoveEvent;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Disposable negative-control listener for verifying PlayerFailMoveEvent firing
 * when Spigot movement thresholds are reverted to upstream defaults (0.0625 / 10.0).
 */
public final class FailMoveProbePlugin extends JavaPlugin implements Listener {
    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("FAIL_MOVE_PROBE_READY");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerFailMove(PlayerFailMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        getLogger().info(String.format(
            Locale.ROOT,
            "FAIL_MOVE_EVENT_FIRED: player=%s reason=%s allowed=%s logWarning=%s from=(%.3f,%.3f,%.3f) to=(%.3f,%.3f,%.3f)",
            event.getPlayer().getName(),
            event.getFailReason().name(),
            event.isAllowed(),
            event.getLogWarning(),
            from.getX(),
            from.getY(),
            from.getZ(),
            to.getX(),
            to.getY(),
            to.getZ()
        ));
    }
}
