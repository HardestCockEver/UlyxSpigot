package org.ulyxspigot.ulyxspigot.async;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;

/** Per-world MSPT collection on the server thread. */
public final class UlyxAsyncWorldTicking {
   private static final long WINDOW_5S_NANOS = TimeUnit.SECONDS.toNanos(5L);
   private static final long WINDOW_10S_NANOS = TimeUnit.SECONDS.toNanos(10L);
   private static final long WINDOW_1M_NANOS = TimeUnit.MINUTES.toNanos(1L);
   private static final int MAX_SAMPLES_PER_WORLD = 8192; // Bound memory even during tick sprints.
   private static volatile Map<String, WorldTickHistory> timings;

   private UlyxAsyncWorldTicking() {
   }

   public static void reconfigure(boolean shouldEnable, int ignoredThreads) {
      if (!shouldEnable) {
         timings = null;
      } else if (timings == null) {
         timings = new ConcurrentHashMap<>();
      }
   }

   public static boolean isEnabled() {
      return timings != null;
   }

   public static void tickAndRecord(ServerLevel level, BooleanSupplier hasTimeLeft) {
      if (!ca.spottedleaf.moonrise.common.util.TickThread.isTickThreadFor(level)) {
         throw new IllegalStateException("Cannot tick world " + level.dimension().identifier() + " outside its owning thread");
      }

      Map<String, WorldTickHistory> history = timings;
      long start = history == null ? 0L : System.nanoTime();
      level.tick(hasTimeLeft);
      if (history != null) {
         long end = System.nanoTime();
         String key = level.dimension().identifier().toString();
         WorldTickHistory samples = history.computeIfAbsent(key, ignored -> {
            // Retire inactive dimensions when new worlds appear, even without timing queries.
            history.values().removeIf(previous -> previous.isExpired(end));
            return new WorldTickHistory();
         });
         samples.add(end, end - start);
      }
   }

   public static double latestAvgMspt(String worldKey) {
      Map<String, WorldTickHistory> history = timings;
      if (history == null || worldKey == null) {
         return -1.0;
      }
      WorldTickHistory samples = history.get(worldKey);
      if (samples == null) {
         return -1.0;
      }
      WorldMsptSnapshot snap = samples.snapshot(worldKey, System.nanoTime());
      return snap == null ? -1.0 : snap.window5s().samples() > 0 ? snap.window5s().avgMspt() : snap.window1m().avgMspt();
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
