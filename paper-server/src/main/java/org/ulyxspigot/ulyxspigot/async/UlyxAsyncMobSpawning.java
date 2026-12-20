package org.ulyxspigot.ulyxspigot.async;

import ca.spottedleaf.moonrise.common.util.TickThread;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.NaturalSpawner.SpawnState;
import org.bukkit.Bukkit;

public final class UlyxAsyncMobSpawning {
   private UlyxAsyncMobSpawning() {
   }

   public static void reconfigure(boolean shouldEnable) {
      if (shouldEnable) {
         Bukkit.getLogger().warning("[UlyxSpigot] Ignoring asynchronous.mob-spawning.enabled: mob caps require the current tick's entities and chunks.");
      }
   }

   public static SpawnState createState(ServerLevel level, Supplier<SpawnState> syncComputer) {
      if (syncComputer == null) {
         return null;
      }
      // ServerChunkCache supplies live entity iteration and chunk lookups. Spawning
      // also mutates the resulting counts, so never reuse a previous tick's state.
      if (level != null) {
         TickThread.ensureTickThread("Cannot compute live mob caps asynchronously");
      }
      return syncComputer.get();
   }

   public static void shutdown() {
      // No world references or tasks are retained between ticks.
   }
}
