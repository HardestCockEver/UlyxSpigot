package org.ulyxspigot.ulyxspigot.async;

import ca.spottedleaf.moonrise.common.util.TickThread;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** Compatibility for the legacy worker settings. Live node evaluators belong to the tick thread. */
public final class UlyxAsyncPathfinding {
   private static boolean warned;

   private UlyxAsyncPathfinding() {
   }

   public static synchronized void reconfigure(boolean shouldEnable, int configuredThreads) {
      if (shouldEnable && !warned) {
         Logger.getLogger("UlyxSpigot").warning(
            "asynchronous.pathfinding.enabled is ignored: live-world path searches run on the tick thread."
         );
      }
      warned = shouldEnable;
   }

   public static boolean canOffload() {
      return false;
   }

   public static <T> T supply(Supplier<T> supplier) {
      TickThread.ensureTickThread("Cannot run live-world pathfinding asynchronously");
      return supplier.get();
   }

   public static synchronized void shutdown() {
      warned = false;
   }
}
