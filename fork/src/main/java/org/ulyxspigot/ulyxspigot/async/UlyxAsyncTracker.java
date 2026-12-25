package org.ulyxspigot.ulyxspigot.async;

import ca.spottedleaf.moonrise.common.list.ReferenceList;
import ca.spottedleaf.moonrise.common.util.TickThread;
import ca.spottedleaf.moonrise.patches.chunk_system.level.chunk.ChunkData;
import ca.spottedleaf.moonrise.patches.chunk_system.level.entity.server.ServerEntityLookup;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.function.Function;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap.TrackedEntity;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.bukkit.Bukkit;
import org.jspecify.annotations.Nullable;

public final class UlyxAsyncTracker {
   private static volatile @Nullable ThreadPoolExecutor executor;
   private static final java.util.concurrent.atomic.AtomicBoolean busy = new java.util.concurrent.atomic.AtomicBoolean();

   // Owned by one ChunkMap. Probe again after a second if the worker misses most deadlines.
   public static final class Admission {
      private int cooldown;

      public boolean allow(int entities, int players) {
         if (cooldown > 0) {
            cooldown--;
            return false;
         }
         return enough((long)entities * players) && isEnabled() && !busy.get();
      }

      public boolean enough(long pairs) {
         // Conservative initial floor based on the 75-player dense arena, not a break-even guarantee.
         return pairs >= 75 * 75;
      }

      public void record(long ready, long total) {
         if (ready * 2 < total) cooldown = 20;
      }
   }

   /** Tick-local identity keys never leave the capture thread. */
   public static final class Viewers<T> {
      private final IdentityHashMap<T, PlayerSnapshot> snapshots;
      private final Function<T, PlayerSnapshot> capture;

      public Viewers(int size, Function<T, PlayerSnapshot> capture) {
         this.snapshots = new IdentityHashMap<>(size);
         this.capture = capture;
      }

      public PlayerSnapshot get(T viewer) {
         PlayerSnapshot snapshot = snapshots.get(viewer);
         if (snapshot == null) {
            snapshot = capture.apply(viewer);
            snapshots.put(viewer, snapshot);
         }
         return snapshot;
      }
   }

   private UlyxAsyncTracker() {
   }

   public static synchronized void reconfigure(boolean shouldEnable) {
      if (shouldEnable && executor == null) {
         executor = new ThreadPoolExecutor(0, 1, 30L, TimeUnit.SECONDS, new SynchronousQueue<>(), task -> {
            Thread thread = new Thread(task, "Ulyx Async Tracker");
            thread.setDaemon(true);
            return thread;
         });
      } else if (!shouldEnable && executor != null) {
         ThreadPoolExecutor previous = executor;
         executor = null;
         previous.shutdownNow();
      }
   }

   public static boolean isEnabled() {
      return executor != null;
   }

   public static @Nullable RangeBatch submit(int trackerCount, List<RangeSnapshot> snapshots) {
      ThreadPoolExecutor worker = executor;
      if (worker == null || snapshots.isEmpty()) {
         return null;
      }

      List<RangeSnapshot> inputs = List.copyOf(snapshots);
      RangeBatch batch = new RangeBatch(trackerCount, inputs);
      if (!busy.compareAndSet(false, true)) return null;
      try {
         // A busy worker rejects the batch; the tick never waits or queues stale snapshots.
         worker.execute(() -> {
            try {
               compute(inputs, batch);
            } finally {
               busy.set(false);
            }
         });
         return batch;
      } catch (RejectedExecutionException ignored) {
         busy.set(false);
         return null;
      }
   }

   private static void compute(List<RangeSnapshot> inputs, RangeBatch batch) {
      for (RangeSnapshot input : inputs) {
         if (Thread.currentThread().isInterrupted()) return;
         boolean[] inRange = new boolean[input.players().size()];
         for (int i = 0; i < inRange.length; i++) {
            PlayerSnapshot player = input.players().get(i);
            inRange[i] = isWithinRange(input.x(), input.y(), input.z(), player.x(), player.y(), player.z(),
               input.trackingRange(), player.viewDistance(), input.verticalRange());
         }
         batch.results.set(input.trackerIndex(), new RangeResult(input, inRange));
      }
   }

   public static boolean isWithinRange(double x, double y, double z, double playerX, double playerY, double playerZ,
      int trackingRange, int viewDistance, int verticalRange) {
      double dx = playerX - x;
      double dz = playerZ - z;
      double range = Math.min(trackingRange, viewDistance * 16);
      if (!(dx * dx + dz * dz <= range * range)) {
         return false;
      }
      if (verticalRange == -1) {
         return true;
      }
      double dy = playerY - y;
      double rangeY = verticalRange;
      return dy * dy <= rangeY * rangeY;
   }

   public record PlayerSnapshot(double x, double y, double z, int viewDistance) {
   }

   public record RangeSnapshot(int trackerIndex, double x, double y, double z, int trackingRange, int verticalRange, List<PlayerSnapshot> players) {
      public RangeSnapshot {
         players = List.copyOf(players);
      }
   }

   public static final class RangeBatch {
      private long readyPairs;

      public long readyPairs() {
         return readyPairs;
      }

      public @Nullable RangeResult consume(int index) {
         RangeResult result = get(index);
         if (result != null) readyPairs += result.inRange.length;
         return result;
      }
      private final AtomicReferenceArray<RangeResult> results;

      private final long totalPairs;

      public long totalPairs() {
         return totalPairs;
      }

      private RangeBatch(int trackerCount, List<RangeSnapshot> inputs) {
         long pairs = 0;
         for (RangeSnapshot input : inputs) pairs += input.players().size();
         this.totalPairs = pairs;
         this.results = new AtomicReferenceArray<>(trackerCount);
      }

      public @Nullable RangeResult get(int index) {
         return this.results.get(index);
      }
   }

   public static final class RangeResult {
      private final RangeSnapshot snapshot;
      private final boolean[] inRange;

      private RangeResult(RangeSnapshot snapshot, boolean[] inRange) {
         this.snapshot = snapshot;
         this.inRange = inRange;
      }

      public @Nullable Boolean getIfCurrent(int index, double x, double y, double z, double playerX, double playerY, double playerZ,
         int trackingRange, int viewDistance, int verticalRange) {
         if (index >= this.inRange.length || this.snapshot.x() != x || this.snapshot.z() != z || this.snapshot.trackingRange() != trackingRange
            || this.snapshot.verticalRange() != verticalRange || verticalRange != -1 && this.snapshot.y() != y) {
            return null;
         }
         PlayerSnapshot player = this.snapshot.players().get(index);
         if (player.x() != playerX || player.z() != playerZ || player.viewDistance() != viewDistance || verticalRange != -1 && player.y() != playerY) {
            return null;
         }
         return this.inRange[index];
      }
   }

   public static void executeOnMainThread(Runnable task) {
      if (task != null) {
         if (Bukkit.isPrimaryThread()) {
            task.run();
         } else {
            MinecraftServer.getServer().executeIfPossible(task);
         }
      }
   }

   // Compatibility entry point for direct callers. Never retry a partially sent slice.
   public static void tick(ServerLevel level) {
      TickThread.ensureTickThread("Cannot tick entity trackers asynchronously");
      ServerEntityLookup lookup = (ServerEntityLookup)level.moonrise$getEntityLookup();
      ReferenceList<Entity> entities = lookup.trackerEntities;
      Entity[] raw = (Entity[])entities.getRawDataUnchecked();
      for (int i = 0, size = entities.size(); i < size; i++) {
         Entity entity = raw[i];
         TrackedEntity tracker = entity == null ? null : entity.moonrise$getTrackedEntity();
         if (tracker == null) {
            continue;
         }
         ChunkData chunk = entity.moonrise$getChunkData();
         tracker.moonrise$tick(chunk == null ? null : chunk.nearbyPlayers);
         FullChunkStatus status = entity.moonrise$getChunkStatus();
         if (tracker.moonrise$hasPlayers() || status != null && status.isOrAfter(FullChunkStatus.ENTITY_TICKING)) {
            tracker.serverEntity.sendChanges();
         }
      }
   }

   public static void shutdown() {
      reconfigure(false);
   }
}
