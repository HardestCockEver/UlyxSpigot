package org.ulyxspigot.antixrayprobe;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.spigotmc.event.player.PlayerSpawnLocationEvent;

/**
 * Disposable runtime probe plugin loaded only inside a temporary runner directory.
 * Hosts registered {@link ProbeScenario}s so S21..S25 scenarios share one harness.
 */
public final class AntiXrayProbePlugin extends JavaPlugin implements Listener {

    private final Map<String, ProbeScenario> scenarios = new LinkedHashMap<>();
    private World world;

    @Override
    public void onEnable() {
        if (!Boolean.getBoolean("ulyx.antixrayProbe")) {
            throw new IllegalStateException("AntiXrayProbePlugin may only run in disposable probe mode");
        }

        registerScenario(new CaveRevealScenario());

        this.world = Bukkit.getWorlds().getFirst();
        String activeFilter = System.getProperty("ulyx.antixrayScenarios", "");
        List<String> enabledIds = activeFilter.isBlank()
            ? List.copyOf(this.scenarios.keySet())
            : List.of(activeFilter.split(","));

        for (String id : enabledIds) {
            ProbeScenario scenario = this.scenarios.get(id.trim());
            if (scenario == null) {
                throw new IllegalArgumentException("Unknown probe scenario: " + id);
            }
            scenario.prepareWorld(this, this.world);
        }

        Bukkit.getPluginManager().registerEvents(this, this);
        // Watchdog timeout so a failed client never leaves the disposable server hanging on CI
        int timeoutTicks = Integer.getInteger("ulyx.antixrayTimeoutTicks", 20 * 90);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            getLogger().severe("FAIL AntiXrayProbe timed out waiting for client completion");
            Bukkit.shutdown();
        }, timeoutTicks);

        getLogger().info("ANTI_XRAY_PROBE_READY scenarios=" + String.join(",", enabledIds));
    }

    public void registerScenario(ProbeScenario scenario) {
        this.scenarios.put(scenario.id(), scenario);
    }

    @EventHandler
    public void onSpawnLocation(PlayerSpawnLocationEvent event) {
        if (this.world != null) {
            event.setSpawnLocation(new Location(this.world, 8.5, 34.0, 4.5, 0.0F, 0.0F));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        for (ProbeScenario scenario : this.scenarios.values()) {
            scenario.onBotJoin(this, this.world, player);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player) || args.length < 2) {
            return false;
        }
        ProbeScenario scenario = this.scenarios.get(args[0]);
        if (scenario == null) {
            getLogger().severe("FAIL Unknown scenario in /axprobe: " + args[0]);
            Bukkit.shutdown();
            return true;
        }
        try {
            scenario.onClientSignal(this, this.world, player, args[1]);
        } catch (Throwable t) {
            getLogger().severe("FAIL Scenario " + args[0] + " action " + args[1] + " threw: " + t);
            t.printStackTrace();
            Bukkit.shutdown();
        }
        return true;
    }
}
