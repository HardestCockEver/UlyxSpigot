package org.ulyxspigot.ulyxspigot.async;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.PotentialCalculator;
import org.bukkit.Bukkit;

public final class UlyxAsyncMobSpawning {
   private static volatile ThreadPoolExecutor worker;

   private UlyxAsyncMobSpawning() {
   }

   public static synchronized void reconfigure(boolean enabled) {
      if (!enabled) {
         shutdown();
      } else if (worker == null) {
         worker = new ThreadPoolExecutor(
            0, 1, 30L, TimeUnit.SECONDS, new SynchronousQueue<>(),
            task -> Thread.ofPlatform().name("Ulyx Async Mob Spawning").daemon().inheritInheritableThreadLocals(false).unstarted(task)
         );
      }
   }

   public static boolean isEnabled() {
      return worker != null;
   }

   public static Counts calculate(List<MobSnapshot> mobs, Runnable updateLiveCaps) {
      List<MobSnapshot> snapshot = List.copyOf(mobs);
      ThreadPoolExecutor executor = worker;
      CompletableFuture<Counts> pending = null;
      if (executor != null && !snapshot.isEmpty()) {
         try {
            pending = CompletableFuture.supplyAsync(() -> count(snapshot), executor);
         } catch (RejectedExecutionException ignored) {
            // A busy or stopping worker must not delay the tick.
         }
      }

      try {
         updateLiveCaps.run();
         if (pending != null) {
            try {
               Counts result = pending.getNow(null);
               if (result != null) {
                  return result;
               }
            } catch (CompletionException failure) {
               Bukkit.getLogger().log(Level.WARNING, "[UlyxSpigot] Async mob count failed; retrying on the tick thread", failure.getCause());
            }
         }
      } finally {
         if (pending != null) {
            pending.cancel(false);
         }
      }

      // Use the same tick's snapshot when the worker has not finished.
      return count(snapshot);
   }

   private static Counts count(List<MobSnapshot> snapshot) {
      Object2IntOpenHashMap<MobCategory> categoryCounts = new Object2IntOpenHashMap<>();
      PotentialCalculator potential = new PotentialCalculator();
      for (MobSnapshot mob : snapshot) {
         categoryCounts.addTo(mob.category(), 1);
         if (mob.charge() != 0.0) {
            potential.addCharge(new BlockPos(mob.x(), mob.y(), mob.z()), mob.charge());
         }
      }
      return new Counts(categoryCounts, potential);
   }

   public static synchronized void shutdown() {
      ThreadPoolExecutor previous = worker;
      worker = null;
      if (previous != null) {
         previous.shutdown();
      }
   }

   public record MobSnapshot(MobCategory category, int x, int y, int z, double charge) {
   }

   // A completed result belongs exclusively to the tick thread that consumes it.
   public record Counts(Object2IntOpenHashMap<MobCategory> categoryCounts, PotentialCalculator potential) {
   }
}
