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

   public static boolean tryAcquireMerge(Level level) {
      if (level != null && !level.isClientSide()) {
         int limit = UlyxConfig.getLimitersItemMaxMergeAttemptsPerTick();
         if (limit < 0) {
            return true;
         } else {
            UlyxItemMergeLimiter.TickState state;
            synchronized (STATES) {
               state = STATES.computeIfAbsent(level, ignored -> new UlyxItemMergeLimiter.TickState());
            }

            synchronized (state) {
               long currentTick = level.getGameTime();
               if (state.tick != currentTick) {
                  state.reset(currentTick);
               }

               if (state.attempts >= limit) {
                  return false;
               } else {
                  state.attempts++;
                  return true;
               }
            }
         }
      } else {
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
