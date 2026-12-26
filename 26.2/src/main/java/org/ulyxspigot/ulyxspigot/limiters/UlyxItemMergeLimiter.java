package org.ulyxspigot.ulyxspigot.limiters;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.level.Level;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public final class UlyxItemMergeLimiter {
   private static final Map<Level, UlyxItemMergeLimiter.TickState> STATES = Collections.synchronizedMap(new WeakHashMap<>());

   private UlyxItemMergeLimiter() {
   }

   // Advisory only: each candidate must still acquire an attempt after its wall check.
   public static boolean hasMergeBudget(Level level) {
      return checkMergeBudget(level, false);
   }

   public static boolean tryAcquireMerge(Level level) {
      return checkMergeBudget(level, true);
   }

   private static boolean checkMergeBudget(Level level, boolean acquire) {
      if (level == null || level.isClientSide()) {
         return true;
      }

      int limit = UlyxConfig.getLimitersItemMaxMergeAttemptsPerTick();
      if (limit <= 0) {
         return limit < 0;
      }

      TickState state = acquire ? STATES.computeIfAbsent(level, ignored -> new TickState()) : STATES.get(level);
      if (state == null) {
         return true;
      }

      synchronized (state) {
         long currentTick = level.getGameTime();
         if (state.tick != currentTick) {
            state.reset(currentTick);
         }
         if (state.attempts >= limit) {
            return false;
         }
         if (acquire) {
            state.attempts++;
         }
         return true;
      }
   }

   private static final class TickState {
      private long tick = Long.MIN_VALUE;
      private int attempts;

      private void reset(long gameTick) {
         this.tick = gameTick;
         this.attempts = 0;
      }
   }
}
