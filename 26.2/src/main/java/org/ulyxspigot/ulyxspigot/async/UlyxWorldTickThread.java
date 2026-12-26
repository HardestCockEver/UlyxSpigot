package org.ulyxspigot.ulyxspigot.async;

import ca.spottedleaf.moonrise.common.util.TickThread;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * Dedicated worker thread holding a single {@link ServerLevel} lease during
 * Phase 2 of {@link UlyxParallelWorldTicker}.
 */
public final class UlyxWorldTickThread extends TickThread {
   private volatile @Nullable ServerLevel leasedLevel;

   public UlyxWorldTickThread(Runnable target, String name) {
      super(target, name);
      this.setDaemon(true);
   }

   public @Nullable ServerLevel getLeasedLevel() {
      return this.leasedLevel;
   }

   void setLeasedLevel(@Nullable ServerLevel level) {
      this.leasedLevel = level;
   }
}
