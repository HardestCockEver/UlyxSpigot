package org.ulyxspigot.ulyxspigot.async;

import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Deterministic per-world outbox drained on the coordinator thread at Phase 3
 * (End-of-Tick Barrier) after all parallel world leases have been revoked.
 *
 * <p>Each {@link WorldOutbox} is written exclusively by the thread owning that
 * world during Phase 2 (no lock contention) and drained after the per-tick
 * {@link java.util.concurrent.CountDownLatch} establishes a happens-before edge.
 * Stale operations whose {@code loadGeneration} no longer matches the level or
 * whose level is unloading are discarded unconditionally.
 */
public final class CrossWorldBarrierQueue {
   private static final Logger LOGGER = Logger.getLogger("UlyxSpigot");
   private static final AtomicLong SEQ_GEN = new AtomicLong();

   private CrossWorldBarrierQueue() {
   }

   public record Entry(long loadGeneration, long seqId, String debugTag, Consumer<MinecraftServer> action) {
   }

   public static final class WorldOutbox {
      private final ArrayDeque<Entry> queue = new ArrayDeque<>();

      public void enqueue(long loadGeneration, String debugTag, Consumer<MinecraftServer> action) {
         if (action == null) {
            return;
         }
         this.queue.addLast(new Entry(loadGeneration, SEQ_GEN.incrementAndGet(), debugTag, action));
      }

      public int size() {
         return this.queue.size();
      }

      public boolean isEmpty() {
         return this.queue.isEmpty();
      }

      public int purgeStale(long currentLoadGeneration) {
         int removed = 0;
         var it = this.queue.iterator();
         while (it.hasNext()) {
            if (it.next().loadGeneration() != currentLoadGeneration) {
               it.remove();
               removed++;
            }
         }
         return removed;
      }

      public void clear() {
         this.queue.clear();
      }

      Entry poll() {
         return this.queue.pollFirst();
      }
   }

   /**
    * Drain all world outboxes in deterministic {@code levels} registration order,
    * skipping operations belonging to an unloaded or reloaded generation.
    */
   public static int drainAll(MinecraftServer server, List<ServerLevel> levels) {
      int executed = 0;
      for (ServerLevel level : levels) {
         executed += drainOne(server, level, level.ulyx$barrierOutbox(), level.ulyx$getLoadGeneration(), level.ulyx$isUnloading());
      }
      return executed;
   }

   public static int drainOne(
      @org.jspecify.annotations.Nullable MinecraftServer server,
      @org.jspecify.annotations.Nullable ServerLevel level,
      WorldOutbox outbox,
      long activeGeneration,
      boolean unloading
   ) {
      if (outbox == null || outbox.isEmpty()) {
         return 0;
      }
      if (unloading) {
         outbox.clear();
         return 0;
      }
      int executed = 0;
      Entry entry;
      while ((entry = outbox.poll()) != null) {
         if (entry.loadGeneration() != activeGeneration) {
            continue;
         }
         if (level != null && level.ulyx$isUnloading()) {
            outbox.clear();
            break;
         }
         try {
            entry.action().accept(server);
            executed++;
         } catch (Throwable err) {
            LOGGER.log(
               Level.SEVERE,
               "[UlyxSpigot] CrossWorldBarrierQueue op failed (" + entry.debugTag() + ", gen=" + entry.loadGeneration() + ")",
               err
            );
         }
      }
      return executed;
   }
}
