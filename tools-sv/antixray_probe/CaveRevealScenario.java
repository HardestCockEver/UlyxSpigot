package org.ulyxspigot.antixrayprobe;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * S21 scenario: builds an underground stone cave at Y=34..37 in chunk (0, 0) containing:
 *  - Buried diamond ore at (12, 35, 4), completely sealed on all 6 faces by solid stone
 *    (with adjacent cave-wall stone at (11, 35, 4) separating it from cave air at (10, 35, 4)).
 *  - Buried gold ore at (6, 35, 1), completely sealed on all 6 faces by solid stone
 *    (with adjacent cave-wall stone at (6, 35, 2) separating it from cave air at (6, 35, 3)).
 *  - Air-exposed diamond ore at (8, 35, 6), whose North face (8, 35, 5) touches cave air.
 */
public final class CaveRevealScenario implements ProbeScenario {

    public static final String ID = "cave_reveal";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public void prepareWorld(JavaPlugin plugin, World world) {
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                world.setChunkForceLoaded(cx, cz, true);
                world.getChunkAt(cx, cz);
            }
        }

        // Guarantee solid stone shell around the cave in chunk (0, 0) well below max-block-height (64)
        for (int x = 1; x <= 14; x++) {
            for (int y = 30; y <= 40; y++) {
                for (int z = 0; z <= 13; z++) {
                    world.getBlockAt(x, y, z).setType(Material.STONE, false);
                }
            }
        }

        // Carve air chamber inside the stone cave: x = 6..10, y = 34..37, z = 3..5
        for (int x = 6; x <= 10; x++) {
            for (int y = 34; y <= 37; y++) {
                for (int z = 3; z <= 5; z++) {
                    world.getBlockAt(x, y, z).setType(Material.AIR, false);
                }
            }
        }

        // 1. Buried diamond ore sealed on all 6 faces by stone; (11, 35, 4) is the stone wall next to cave air (10, 35, 4)
        world.getBlockAt(11, 35, 4).setType(Material.STONE, false);
        world.getBlockAt(12, 35, 4).setType(Material.DIAMOND_ORE, false);

        // 2. Buried gold ore sealed on all 6 faces by stone; (6, 35, 2) is the stone wall next to cave air (6, 35, 3)
        world.getBlockAt(6, 35, 2).setType(Material.STONE, false);
        world.getBlockAt(6, 35, 1).setType(Material.GOLD_ORE, false);

        // 3. Air-exposed diamond ore at (8, 35, 6); North neighbor (8, 35, 5) is cave air
        world.getBlockAt(8, 35, 6).setType(Material.DIAMOND_ORE, false);

        if (world.getBlockAt(12, 35, 4).getType() != Material.DIAMOND_ORE
            || world.getBlockAt(6, 35, 1).getType() != Material.GOLD_ORE
            || world.getBlockAt(8, 35, 6).getType() != Material.DIAMOND_ORE
            || world.getBlockAt(8, 35, 5).getType() != Material.AIR) {
            throw new IllegalStateException("CaveRevealScenario world fixture setup failed");
        }

        world.setSpawnLocation(8, 34, 4);
        plugin.getLogger().info("Prepared scenario=" + ID
            + " buriedBreak=(12,35,4) coverBreak=(11,35,4)"
            + " buriedClick=(6,35,1) coverClick=(6,35,2)"
            + " exposed=(8,35,6)");
    }

    @Override
    public void onBotJoin(JavaPlugin plugin, World world, Player bot) {
        bot.setGameMode(GameMode.SURVIVAL);
        bot.teleport(new Location(world, 8.5, 34.0, 4.5, 0.0F, 0.0F));
    }

    @Override
    public void onClientSignal(JavaPlugin plugin, World world, Player bot, String action) {
        switch (action) {
            case "break_cover" -> {
                if (world.getBlockAt(12, 35, 4).getType() != Material.DIAMOND_ORE) {
                    throw new IllegalStateException("Expected server truth at (12,35,4) to remain DIAMOND_ORE");
                }
                plugin.getLogger().info("Breaking adjacent cover stone at (11,35,4) to reveal buried ore at (12,35,4)");
                world.getBlockAt(11, 35, 4).setType(Material.AIR, true);
            }
            case "finish" -> {
                plugin.getLogger().info("PASS server-side scenario=" + ID + " completed; shutting down disposable server");
                bot.kick(net.kyori.adventure.text.Component.text("PROBE_FINISH_OK"));
                Bukkit.getScheduler().runTaskLater(plugin, Bukkit::shutdown, 1L);
            }
            default -> throw new IllegalArgumentException("Unknown action for " + ID + ": " + action);
        }
    }
}
