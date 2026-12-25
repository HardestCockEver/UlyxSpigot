package org.ulyxspigot.antixrayprobe;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Modular server-side runtime probe scenario contract.
 * Designed so S21 (Engine), S22 (BlockEntity Shield), S23 (Raytrace Hider), S24, and S25
 * can register additional scenarios without modifying the server runner or bot transport.
 */
public interface ProbeScenario {

    String id();

    /** Prepare disposable test world structures before the localhost bot connects. */
    void prepareWorld(JavaPlugin plugin, World world);

    /** Position or configure the localhost bot player on join. */
    default void onBotJoin(JavaPlugin plugin, World world, Player bot) {
    }

    /** Handle a step signal triggered by the localhost bot over `/axprobe <scenarioId> <action>`. */
    default void onClientSignal(JavaPlugin plugin, World world, Player bot, String action) {
    }
}
