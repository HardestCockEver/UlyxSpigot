package org.ulyxspigot.ulyxspigot;

import com.google.common.util.concurrent.MoreExecutors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.Bukkit;

public final class UlyxAsyncChunkSend {
   private static final AtomicBoolean WARNED = new AtomicBoolean();

   // Keep the old field for callers compiled against previous server builds. No
   // queue or worker: a later unload must not overtake a chunk sent by the loader.
   @Deprecated
   public static final ExecutorService POOL = MoreExecutors.newDirectExecutorService();

   private UlyxAsyncChunkSend() {
   }

   public static void warnIfConfigured() {
      if (!WARNED.get() && UlyxConfig.isAsyncChunkSendingEnabled() && WARNED.compareAndSet(false, true)) {
         Bukkit.getLogger().warning("[UlyxSpigot] Ignoring asynchronous.chunks-sending.enabled: live chunk data must be copied and queued on the tick thread.");
      }
   }

   // ClientboundLevelChunkPacketData still references this legacy marker in instanceof checks.
   public static final class AsyncChunkSendThread extends Thread {
      private AsyncChunkSendThread() {
      }
   }
}
