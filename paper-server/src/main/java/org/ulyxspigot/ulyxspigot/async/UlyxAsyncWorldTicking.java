package org.ulyxspigot.ulyxspigot.async;

import ca.spottedleaf.moonrise.common.util.TickThread;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.level.ServerLevel;
import org.bukkit.Bukkit;

public final class UlyxAsyncWorldTicking {
   private static final long WINDOW_5S_NANOS = TimeUnit.SECONDS.toNanos(5L);
   private static final long WINDOW_10S_NANOS = TimeUnit.SECONDS.toNanos(10L);
   private static final long WINDOW_1M_NANOS = TimeUnit.MINUTES.toNanos(1L);
   private static final int MAX_SAMPLES_PER_WORLD = 8192; // Bound memory even during tick sprints.
   private static volatile Map<String, WorldTickHistory> timings;

   private UlyxAsyncWorldTicking() {
   }

   public static void reconfigure(boolean shouldEnable, int configuredThreads) {
      timings = shouldEnable ? new ConcurrentHashMap<>() : null;
      if (shouldEnable) {
         Bukkit.getLogger().warning("[UlyxSpigot] asynchronous.world-ticking.enabled now collects per-world MSPT only. Worlds tick serially; thread count ignored.");
      }
   }

   // MinecraftServer uses this switch to route ticks through the timing hook.
   public static boolean isEnabled() {
      return timings != null;
   }

   public static Future<?> submitWorldTick(ServerLevel level, Runnable task) {
      if (task != null) {
         // The caller sets shared state (e.g. HopperBlockEntity.skipHopperEvents)
         // immediately before each tick. Finish it before the next level is prepared.
         TickThread.ensureTickThread("Cannot tick worlds asynchronously");
         Map<String, WorldTickHistory> history = timings;
         long start = System.nanoTime();
         task.run();
         if (history != null) {
            long end = System.nanoTime();
            String key = worldKey(level);
            WorldTickHistory samples = history.get(key);
            if (samples == null) {
               // Only the tick thread writes samples. Retire inactive dimensions when
               // new worlds appear, even if nobody requests a timing snapshot.
               history.values().removeIf(previous -> previous.isExpired(end));
               samples = new WorldTickHistory();
               history.put(key, samples);
            }
            samples.add(end, end - start);
         }
      }
      return CompletableFuture.completedFuture(null);
   }

   private static String worldKey(ServerLevel level) {
      if (level == null) {
         return "unknown";
      } else {
         String key = String.valueOf(level.dimension().identifier());
         return key != null && !key.isBlank() ? key : "unknown";
      }
   }

   public static List<UlyxAsyncWorldTicking.WorldMsptSnapshot> getWorldMsptSnapshots() {
      Map<String, WorldTickHistory> history = timings;
      if (history == null || history.isEmpty()) {
         return List.of();
      } else {
         long nowNanos = System.nanoTime();
         List<UlyxAsyncWorldTicking.WorldMsptSnapshot> snapshots = new ArrayList<>(history.size());

         for (Entry<String, UlyxAsyncWorldTicking.WorldTickHistory> entry : history.entrySet()) {
            UlyxAsyncWorldTicking.WorldMsptSnapshot snapshot = entry.getValue().snapshot(entry.getKey(), nowNanos);
            if (snapshot != null && snapshot.window1m().samples() > 0) {
               snapshots.add(snapshot);
            }
         }

         snapshots.sort(Comparator.comparing(UlyxAsyncWorldTicking.WorldMsptSnapshot::worldKey));
         return snapshots;
      }
   }

   public static void joinAll(Collection<? extends Future<?>> futures) {
      Throwable failure = null;
      boolean interrupted = false;
      for (Future<?> future : futures) {
         for (;;) {
            try {
               future.get();
               break;
            } catch (InterruptedException ex) {
               interrupted = true;
            } catch (ExecutionException | CancellationException ex) {
               Throwable cause = ex instanceof ExecutionException && ex.getCause() != null ? ex.getCause() : ex;
               if (failure == null) {
                  failure = cause;
               } else if (failure != cause) {
                  failure.addSuppressed(cause);
               }
               break;
            }
         }
      }
      if (interrupted) {
         Thread.currentThread().interrupt();
      }
      if (failure instanceof RuntimeException runtimeException) {
         throw runtimeException;
      }
      if (failure instanceof Error error) {
         throw error;
      }
      if (failure != null) {
         throw new RuntimeException("World tick failed", failure);
      }
   }

   public static void shutdown() {
      timings = null;
   }

   public record WindowMspt(int samples, double avgMspt, double minMspt, double maxMspt) {
   }

   public record WorldMsptSnapshot(
      String worldKey, UlyxAsyncWorldTicking.WindowMspt window5s, UlyxAsyncWorldTicking.WindowMspt window10s, UlyxAsyncWorldTicking.WindowMspt window1m
   ) {
   }

   private static final class WorldTickHistory {
      private final ArrayDeque<UlyxAsyncWorldTicking.WorldTickSample> samples = new ArrayDeque<>();

      synchronized void add(long nowNanos, long tickNanos) {
         if (this.samples.size() == MAX_SAMPLES_PER_WORLD) {
            this.samples.removeFirst();
         }
         this.samples.addLast(new UlyxAsyncWorldTicking.WorldTickSample(nowNanos, tickNanos));
         this.trim(nowNanos);
      }

      synchronized boolean isExpired(long nowNanos) {
         return this.samples.isEmpty() || nowNanos - this.samples.getLast().timestampNanos() > WINDOW_1M_NANOS;
      }

      synchronized UlyxAsyncWorldTicking.WorldMsptSnapshot snapshot(String worldKey, long nowNanos) {
         this.trim(nowNanos);
         return this.samples.isEmpty()
            ? null
            : new UlyxAsyncWorldTicking.WorldMsptSnapshot(
               worldKey,
               this.computeWindow(nowNanos, UlyxAsyncWorldTicking.WINDOW_5S_NANOS),
               this.computeWindow(nowNanos, UlyxAsyncWorldTicking.WINDOW_10S_NANOS),
               this.computeWindow(nowNanos, UlyxAsyncWorldTicking.WINDOW_1M_NANOS)
            );
      }

      private void trim(long nowNanos) {
         long cutoff = nowNanos - UlyxAsyncWorldTicking.WINDOW_1M_NANOS;

         UlyxAsyncWorldTicking.WorldTickSample first;
         while ((first = this.samples.peekFirst()) != null && first.timestampNanos() < cutoff) {
            this.samples.pollFirst();
         }
      }

      private UlyxAsyncWorldTicking.WindowMspt computeWindow(long nowNanos, long windowNanos) {
         long cutoff = nowNanos - windowNanos;
         int count = 0;
         double total = 0.0;
         double min = Double.MAX_VALUE;
         double max = Double.MIN_VALUE;

         for (UlyxAsyncWorldTicking.WorldTickSample sample : this.samples) {
            if (sample.timestampNanos() >= cutoff) {
               double mspt = sample.tickNanos() / 1000000.0;
               total += mspt;
               min = Math.min(min, mspt);
               max = Math.max(max, mspt);
               count++;
            }
         }

         return count == 0 ? new UlyxAsyncWorldTicking.WindowMspt(0, 0.0, 0.0, 0.0) : new UlyxAsyncWorldTicking.WindowMspt(count, total / count, min, max);
      }
   }

   private record WorldTickSample(long timestampNanos, long tickNanos) {
   }
}
