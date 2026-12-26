package org.ulyxspigot.ulyxspigot.async;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.jspecify.annotations.Nullable;
import org.spigotmc.SpigotConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

/**
 * Dynamic Per-Tick World Lease coordinator for parallel per-world ticking.
 *
 * <p>Outside Phase 2, every {@link ServerLevel} is owned by {@code server.getRunningThread()}.
 * When {@code experimental.parallel-world-ticking.enabled} is {@code true} and enough
 * unpinned worlds are loaded, Phase 2 assigns each non-coordinator world to a
 * {@link UlyxWorldTickThread}, runs the heaviest unpinned world (plus any pinned worlds)
 * on the coordinator thread, waits via a per-tick {@link CountDownLatch}, revokes all
 * leases back to the coordinator thread, and deterministically drains
 * {@link CrossWorldBarrierQueue} in Phase 3.
 *
 * <p>{@code performance.collect-world-mspt} stays strictly telemetry-only and never
 * enables parallel execution.
 */
public final class UlyxParallelWorldTicker {
   private static final Logger LOGGER = Logger.getLogger("UlyxSpigot");
   private static final Object POOL_LOCK = new Object();
   private static final AtomicInteger THREAD_SEQ = new AtomicInteger();
   private static final ThreadLocal<@Nullable ServerLevel> CURRENT_WORLD_SCOPE = new ThreadLocal<>();

   private static volatile boolean inParallelFanOut;
   private static volatile @Nullable ExecutorService workerPool;
   private static volatile int poolSize;

   private static final AtomicLong PARALLEL_TICKS = new AtomicLong();
   private static final AtomicLong SEQUENTIAL_FALLBACK_TICKS = new AtomicLong();
   private static final AtomicLong BARRIER_OPS_DRAINED = new AtomicLong();
   private static final AtomicLong LAST_BARRIER_NANOS = new AtomicLong();
   private static final AtomicInteger LAST_ACTIVE_WORKERS = new AtomicInteger();

   private UlyxParallelWorldTicker() {
   }

   public record StatusSnapshot(
      boolean enabled,
      int configuredThreads,
      int activePoolSize,
      int minActiveWorlds,
      double minAverageMspt,
      long parallelTicks,
      long sequentialFallbackTicks,
      long barrierOpsDrained,
      double lastBarrierMicros,
      int lastActiveWorkers
   ) {
   }

   public static boolean isInParallelFanOut() {
      return inParallelFanOut;
   }

   public static @Nullable ServerLevel currentWorldScope() {
      return CURRENT_WORLD_SCOPE.get();
   }

   public static void setCurrentWorldScope(@Nullable ServerLevel level) {
      if (level == null) {
         CURRENT_WORLD_SCOPE.remove();
      } else {
         CURRENT_WORLD_SCOPE.set(level);
      }
   }

   public static StatusSnapshot statusSnapshot() {
      return new StatusSnapshot(
         UlyxConfig.isParallelWorldTickingEnabled(),
         UlyxConfig.getParallelWorldTickingThreads(),
         poolSize,
         UlyxConfig.getParallelWorldTickingMinActiveWorlds(),
         UlyxConfig.getParallelWorldTickingMinAverageMspt(),
         PARALLEL_TICKS.get(),
         SEQUENTIAL_FALLBACK_TICKS.get(),
         BARRIER_OPS_DRAINED.get(),
         LAST_BARRIER_NANOS.get() / 1000.0,
         LAST_ACTIVE_WORKERS.get()
      );
   }

   static int resolvePoolSize(int configuredThreads, int loadedWorlds) {
      if (configuredThreads > 0) {
         return Math.clamp(configuredThreads, 1, 16);
      }
      int byWorlds = Math.max(1, loadedWorlds - 1);
      int byCores = Math.max(1, Runtime.getRuntime().availableProcessors() / 2);
      return Math.clamp(Math.min(byWorlds, byCores), 1, 4);
   }

   private static ExecutorService ensurePool(int desiredSize) {
      ExecutorService current = workerPool;
      if (current != null && !current.isShutdown()) {
         return current;
      }
      synchronized (POOL_LOCK) {
         current = workerPool;
         if (current != null && !current.isShutdown()) {
            return current;
         }
         int size = Math.max(1, desiredSize);
         ExecutorService created = Executors.newFixedThreadPool(size, task -> {
            UlyxWorldTickThread thread = new UlyxWorldTickThread(task, "Ulyx-WorldTick-" + THREAD_SEQ.incrementAndGet());
            thread.setUncaughtExceptionHandler((t, e) -> LOGGER.log(Level.SEVERE, "[UlyxSpigot] Uncaught error in " + t.getName(), e));
            return thread;
         });
         poolSize = size;
         workerPool = created;
         LOGGER.info("[UlyxSpigot] Parallel world ticker started with " + size + " worker thread(s) (experimental)");
         return created;
      }
   }

   private static boolean isPinned(ServerLevel level, Set<String> pinnedNames) {
      if (pinnedNames.isEmpty()) {
         return false;
      }
      String worldName = level.getWorld().getName().toLowerCase(Locale.ROOT);
      String dimId = level.dimension().identifier().toString().toLowerCase(Locale.ROOT);
      String dimPath = level.dimension().identifier().getPath().toLowerCase(Locale.ROOT);
      return pinnedNames.contains(worldName) || pinnedNames.contains(dimId) || pinnedNames.contains(dimPath);
   }

   public static void tickWorlds(MinecraftServer server, Iterable<ServerLevel> levels, BooleanSupplier hasTimeLeft) {
      boolean hasMoveListeners = InventoryMoveItemEvent.getHandlerList().getRegisteredListeners().length > 0;
      boolean hasEntityMoveListeners = io.papermc.paper.event.entity.EntityMoveEvent.getHandlerList().getRegisteredListeners().length > 0;
      List<ServerLevel> allLevels = new ArrayList<>();
      for (ServerLevel level : levels) {
         allLevels.add(level);
      }

      boolean parallelEnabled = UlyxConfig.isParallelWorldTickingEnabled();
      int minActive = Math.max(2, UlyxConfig.getParallelWorldTickingMinActiveWorlds());
      double minAvgMspt = UlyxConfig.getParallelWorldTickingMinAverageMspt();

      List<ServerLevel> eligible = null;
      List<ServerLevel> pinned = null;
      if (parallelEnabled && allLevels.size() >= minActive) {
         boolean aboveMsptThreshold = minAvgMspt <= 0.0 || server.getAverageTickTimeNanos() / 1_000_000.0 >= minAvgMspt;
         if (aboveMsptThreshold) {
            Set<String> pinnedNames = UlyxConfig.getParallelWorldTickingPinnedWorlds();
            eligible = new ArrayList<>(allLevels.size());
            pinned = new ArrayList<>();
            for (ServerLevel level : allLevels) {
               if (level.ulyx$isUnloading() || isPinned(level, pinnedNames)) {
                  pinned.add(level);
               } else {
                  eligible.add(level);
               }
            }
            if (eligible.size() < minActive) {
               eligible = null;
            }
         }
      }

      if (eligible == null) {
         SEQUENTIAL_FALLBACK_TICKS.incrementAndGet();
         LAST_ACTIVE_WORKERS.set(0);
         tickSequential(server, allLevels, hasTimeLeft, hasMoveListeners, hasEntityMoveListeners);
         return;
      }

      tickParallel(server, allLevels, eligible, pinned, hasTimeLeft, hasMoveListeners, hasEntityMoveListeners);
   }

   private static void tickSequential(
      MinecraftServer server,
      List<ServerLevel> allLevels,
      BooleanSupplier hasTimeLeft,
      boolean hasMoveListeners,
      boolean hasEntityMoveListeners
   ) {
      ProfilerFiller profilerFiller = Profiler.get();
      Thread coordinator = server.getRunningThread();
      for (ServerLevel serverLevel : allLevels) {
         if (serverLevel.ulyx$isUnloading()) {
            continue;
         }
         serverLevel.hasPhysicsEvent = org.bukkit.event.block.BlockPhysicsEvent.getHandlerList().getRegisteredListeners().length > 0;
         serverLevel.hasEntityMoveEvent = hasEntityMoveListeners;
         serverLevel.updateLagCompensationTick();
         serverLevel.ulyx$skipHopperEvents = serverLevel.paperConfig().hopper.disableMoveEvent || !hasMoveListeners;
         net.minecraft.world.level.block.entity.HopperBlockEntity.skipHopperEvents = serverLevel.ulyx$skipHopperEvents;
         serverLevel.ulyx$acquireLease(coordinator);
         profilerFiller.push(() -> serverLevel + " " + serverLevel.dimension().identifier());
         profilerFiller.push("tick");
         try {
            tickLevelSingle(serverLevel, hasTimeLeft);
         } catch (Throwable t) {
            throw wrapLevelCrash(serverLevel, t);
         } finally {
            serverLevel.ulyx$releaseLease(coordinator);
            profilerFiller.pop();
            profilerFiller.pop();
         }
         serverLevel.explosionDensityCache.clear();
      }
      int drained = CrossWorldBarrierQueue.drainAll(server, allLevels);
      if (drained > 0) {
         BARRIER_OPS_DRAINED.addAndGet(drained);
      }
   }

   private static void tickParallel(
      MinecraftServer server,
      List<ServerLevel> allLevels,
      List<ServerLevel> eligible,
      List<ServerLevel> pinned,
      BooleanSupplier hasTimeLeft,
      boolean hasMoveListeners,
      boolean hasEntityMoveListeners
   ) {
      Thread coordinator = server.getRunningThread();
      boolean hasPhysicsListeners = org.bukkit.event.block.BlockPhysicsEvent.getHandlerList().getRegisteredListeners().length > 0;
      for (ServerLevel level : allLevels) {
         level.hasPhysicsEvent = hasPhysicsListeners;
         level.hasEntityMoveEvent = hasEntityMoveListeners;
         level.updateLagCompensationTick();
         level.ulyx$skipHopperEvents = level.paperConfig().hopper.disableMoveEvent || !hasMoveListeners;
      }

      // Run the heaviest eligible world directly on the coordinator thread so it does real work.
      int coordinatorIdx = pickHeaviestIndex(eligible);
      ServerLevel coordinatorWorld = eligible.get(coordinatorIdx);
      List<ServerLevel> workerWorlds = new ArrayList<>(eligible.size() - 1);
      for (int i = 0; i < eligible.size(); i++) {
         if (i != coordinatorIdx) {
            workerWorlds.add(eligible.get(i));
         }
      }

      int targetPool = resolvePoolSize(UlyxConfig.getParallelWorldTickingThreads(), eligible.size());
      ExecutorService pool = ensurePool(targetPool);
      CountDownLatch latch = new CountDownLatch(workerWorlds.size());
      AtomicReference<@Nullable Throwable> firstFailure = new AtomicReference<>();
      AtomicReference<@Nullable ServerLevel> failedWorld = new AtomicReference<>();

      inParallelFanOut = true;
      PARALLEL_TICKS.incrementAndGet();
      LAST_ACTIVE_WORKERS.set(workerWorlds.size());

      try {
         // Phase 2A: Fan out worker worlds
         for (ServerLevel world : workerWorlds) {
            pool.execute(() -> {
               Thread current = Thread.currentThread();
               UlyxWorldTickThread wt = current instanceof UlyxWorldTickThread uwt ? uwt : null;
               world.ulyx$acquireLease(current);
               if (wt != null) {
                  wt.setLeasedLevel(world);
               }
               setCurrentWorldScope(world);
               try {
                  tickLevelSingle(world, hasTimeLeft);
               } catch (Throwable t) {
                  if (firstFailure.compareAndSet(null, t)) {
                     failedWorld.set(world);
                  }
                  RuntimeException fatal = t instanceof RuntimeException re ? re : wrapLevelCrash(world, t);
                  MinecraftServer.setFatalException(fatal);
                  server.moonrise$setChunkSystemCrash(fatal);
               } finally {
                  setCurrentWorldScope(null);
                  if (wt != null) {
                     wt.setLeasedLevel(null);
                  }
                  world.ulyx$releaseLease(coordinator);
                  latch.countDown();
               }
            });
         }

         // Phase 2B: Coordinator ticks the heaviest eligible world inline
         ProfilerFiller profilerFiller = Profiler.get();
         coordinatorWorld.ulyx$acquireLease(coordinator);
         setCurrentWorldScope(coordinatorWorld);
         profilerFiller.push(() -> coordinatorWorld + " " + coordinatorWorld.dimension().identifier());
         profilerFiller.push("tick");
         try {
            tickLevelSingle(coordinatorWorld, hasTimeLeft);
         } catch (Throwable t) {
            if (firstFailure.compareAndSet(null, t)) {
               failedWorld.set(coordinatorWorld);
            }
            RuntimeException fatal = t instanceof RuntimeException re ? re : wrapLevelCrash(coordinatorWorld, t);
            MinecraftServer.setFatalException(fatal);
            server.moonrise$setChunkSystemCrash(fatal);
         } finally {
            setCurrentWorldScope(null);
            coordinatorWorld.ulyx$releaseLease(coordinator);
            profilerFiller.pop();
            profilerFiller.pop();
         }

         // Phase 3A: Join all worker leases
         boolean interrupted = false;
         while (true) {
            try {
               latch.await();
               break;
            } catch (InterruptedException ie) {
               interrupted = true;
            }
         }
         if (interrupted) {
            Thread.currentThread().interrupt();
         }
      } finally {
         inParallelFanOut = false;
         for (ServerLevel level : allLevels) {
            if (level.ulyx$getOwningThread() != coordinator) {
               level.ulyx$releaseLease(coordinator);
            }
         }
      }

      Throwable error = firstFailure.get();
      if (error != null) {
         ServerLevel bad = failedWorld.get();
         throw bad != null ? wrapLevelCrash(bad, error) : (error instanceof RuntimeException re ? re : new RuntimeException(error));
      }

      // Phase 3B: Coordinator sequentially drains pinned worlds, then deterministic barrier queue
      if (pinned != null && !pinned.isEmpty()) {
         ProfilerFiller profilerFiller = Profiler.get();
         for (ServerLevel level : pinned) {
            if (level.ulyx$isUnloading()) {
               continue;
            }
            net.minecraft.world.level.block.entity.HopperBlockEntity.skipHopperEvents = level.ulyx$skipHopperEvents;
            level.ulyx$acquireLease(coordinator);
            profilerFiller.push(() -> level + " " + level.dimension().identifier());
            profilerFiller.push("tick");
            try {
               tickLevelSingle(level, hasTimeLeft);
            } catch (Throwable t) {
               throw wrapLevelCrash(level, t);
            } finally {
               level.ulyx$releaseLease(coordinator);
               profilerFiller.pop();
               profilerFiller.pop();
            }
         }
      }

      long barrierStart = System.nanoTime();
      int drained = CrossWorldBarrierQueue.drainAll(server, allLevels);
      LAST_BARRIER_NANOS.set(System.nanoTime() - barrierStart);
      if (drained > 0) {
         BARRIER_OPS_DRAINED.addAndGet(drained);
      }

      for (ServerLevel level : allLevels) {
         level.explosionDensityCache.clear();
      }
   }

   private static int pickHeaviestIndex(List<ServerLevel> eligible) {
      if (eligible.size() <= 1 || !UlyxAsyncWorldTicking.isEnabled()) {
         return 0;
      }
      int bestIdx = 0;
      double bestAvg = -1.0;
      for (int i = 0; i < eligible.size(); i++) {
         String key = eligible.get(i).dimension().identifier().toString();
         double avg = UlyxAsyncWorldTicking.latestAvgMspt(key);
         if (avg > bestAvg) {
            bestAvg = avg;
            bestIdx = i;
         }
      }
      return bestIdx;
   }

   private static void tickLevelSingle(ServerLevel level, BooleanSupplier hasTimeLeft) {
      if (UlyxAsyncWorldTicking.isEnabled()) {
         UlyxAsyncWorldTicking.tickAndRecord(level, hasTimeLeft);
      } else {
         level.tick(hasTimeLeft);
      }
   }

   private static ReportedException wrapLevelCrash(ServerLevel level, Throwable t) {
      if (t instanceof ReportedException re) {
         return re;
      }
      CrashReport crashReport = CrashReport.forThrowable(t, "Exception ticking world");
      level.fillReportDetails(crashReport);
      CrashReportCategory cat = crashReport.addCategory("UlyxSpigot parallel world ticker");
      cat.setDetail("World", level.dimension().identifier().toString());
      cat.setDetail("Thread", Thread.currentThread().getName());
      return new ReportedException(crashReport);
   }

   /**
    * Idempotent shutdown invoked at the very start of {@code MinecraftServer.stopServer()},
    * before disabling plugins or closing chunk/region storage.
    */
   public static void shutdown(@Nullable Iterable<ServerLevel> levels) {
      ExecutorService toStop;
      synchronized (POOL_LOCK) {
         toStop = workerPool;
         workerPool = null;
         poolSize = 0;
      }
      if (toStop != null) {
         toStop.shutdown();
         try {
            if (!toStop.awaitTermination(5L, TimeUnit.SECONDS)) {
               toStop.shutdownNow();
               toStop.awaitTermination(2L, TimeUnit.SECONDS);
            }
         } catch (InterruptedException ie) {
            toStop.shutdownNow();
            Thread.currentThread().interrupt();
         }
      }
      inParallelFanOut = false;
      LAST_ACTIVE_WORKERS.set(0);
      Thread current = Thread.currentThread();
      if (levels != null) {
         for (ServerLevel level : levels) {
            if (level != null) {
               level.ulyx$releaseLease(current);
               level.ulyx$barrierOutbox().clear();
            }
         }
      }
   }
}
