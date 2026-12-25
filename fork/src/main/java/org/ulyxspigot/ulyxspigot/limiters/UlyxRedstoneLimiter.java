package org.ulyxspigot.ulyxspigot.limiters;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public final class UlyxRedstoneLimiter {
   private static final Map<Level, UlyxRedstoneLimiter.TickState> STATES = Collections.synchronizedMap(new WeakHashMap<>());
   private static final ConcurrentHashMap<Block, Boolean> REDSTONE_LIKE_CACHE = new ConcurrentHashMap<>();
   private static final ThreadLocal<UlyxRedstoneLimiter.ThreadStateCache> THREAD_STATE = ThreadLocal.withInitial(UlyxRedstoneLimiter.ThreadStateCache::new);

   private UlyxRedstoneLimiter() {
   }

   public static boolean tryAcquireRedstone(Level level, BlockState state, Block neighborBlock) {
       if (!UlyxConfig.isLimitersRedstoneEnabled() || UlyxConfig.getLimitersRedstoneMaxRedstonePerTick() < 0
             || state == null || neighborBlock == null) {
         return true;
      } else {
         return !isRedstoneLikeBlock(state.getBlock()) && !isRedstoneLikeBlock(neighborBlock)
            ? true
            : tryAcquire(level, UlyxRedstoneLimiter.CounterType.REDSTONE);
      }
   }

   public static boolean tryAcquirePiston(Level level) {
      return tryAcquire(level, UlyxRedstoneLimiter.CounterType.PISTON);
   }

   public static boolean tryAcquireHopper(Level level) {
      return tryAcquire(level, UlyxRedstoneLimiter.CounterType.HOPPER);
   }

   public static boolean tryAcquireDispenser(Level level) {
      return tryAcquire(level, UlyxRedstoneLimiter.CounterType.DISPENSER);
   }

   public static boolean tryAcquireDropper(Level level) {
      return tryAcquire(level, UlyxRedstoneLimiter.CounterType.DROPPER);
   }

   public static boolean tryAcquireObserver(Level level) {
      return tryAcquire(level, UlyxRedstoneLimiter.CounterType.OBSERVER);
   }

   public static int getEffectiveMaxPistonPush() {
      return !UlyxConfig.isLimitersRedstoneEnabled() ? 12 : Math.min(12, Math.max(0, UlyxConfig.getLimitersRedstoneMaxPistonPush()));
   }

   private static boolean tryAcquire(Level level, UlyxRedstoneLimiter.CounterType counterType) {
      if (level != null && !level.isClientSide() && UlyxConfig.isLimitersRedstoneEnabled()) {
         UlyxRedstoneLimiter.TickState state = stateFor(level);
         synchronized (state) {
            long tick = level.getGameTime();
            if (state.tick != tick) {
               state.reset(tick);
            }

            int limit = resolveLimit(counterType);
            if (counterType == UlyxRedstoneLimiter.CounterType.OBSERVER) {
               int threshold = UlyxConfig.getLimitersRedstoneBlockThreshold("OBSERVER");
               if (threshold >= 0) {
                  limit = Math.min(limit, threshold);
               }
            }

            if (limit < 0) {
               return true;
            } else {
               int current = readCounter(state, counterType);
               if (current >= limit) {
                  return false;
               } else {
                  writeCounter(state, counterType, current + 1);
                  return true;
               }
            }
         }
      } else {
         return true;
      }
   }

   private static int resolveLimit(UlyxRedstoneLimiter.CounterType counterType) {
      return switch (counterType) {
         case REDSTONE -> UlyxConfig.getLimitersRedstoneMaxRedstonePerTick();
         case PISTON -> UlyxConfig.getLimitersRedstoneMaxPistonPerTick();
         case HOPPER -> UlyxConfig.getLimitersRedstoneMaxHopperPerTick();
         case DISPENSER -> UlyxConfig.getLimitersRedstoneMaxDispenserPerTick();
         case DROPPER -> UlyxConfig.getLimitersRedstoneMaxDropperPerTick();
         case OBSERVER -> UlyxConfig.getLimitersRedstoneMaxObserverPerTick();
      };
   }

   private static UlyxRedstoneLimiter.TickState stateFor(Level level) {
      UlyxRedstoneLimiter.ThreadStateCache cache = THREAD_STATE.get();
      if (cache.levelRef.get() == level) {
         return cache.state;
      } else {
         UlyxRedstoneLimiter.TickState state;
         synchronized (STATES) {
            state = STATES.computeIfAbsent(level, ignored -> new UlyxRedstoneLimiter.TickState());
         }

         cache.levelRef = new WeakReference<>(level);
         cache.state = state;
         return state;
      }
   }

   private static boolean isRedstoneLikeBlock(Block block) {
      Boolean cached = REDSTONE_LIKE_CACHE.get(block);
      if (cached != null) {
         return cached;
      } else {
         boolean result = computeRedstoneLike(block);
         REDSTONE_LIKE_CACHE.put(block, result);
         return result;
      }
   }

   private static boolean computeRedstoneLike(Block block) {
      String key = BuiltInRegistries.BLOCK.getKey(block).getPath();
      return key.contains("redstone")
         || key.contains("repeater")
         || key.contains("comparator")
         || key.contains("observer")
         || key.contains("piston")
         || key.contains("lever")
         || key.contains("button")
         || key.contains("pressure_plate")
         || key.contains("tripwire")
         || key.contains("daylight_detector")
         || key.contains("target");
   }

   private static int readCounter(UlyxRedstoneLimiter.TickState state, UlyxRedstoneLimiter.CounterType counterType) {
      return switch (counterType) {
         case REDSTONE -> state.redstone;
         case PISTON -> state.piston;
         case HOPPER -> state.hopper;
         case DISPENSER -> state.dispenser;
         case DROPPER -> state.dropper;
         case OBSERVER -> state.observer;
      };
   }

   private static void writeCounter(UlyxRedstoneLimiter.TickState state, UlyxRedstoneLimiter.CounterType counterType, int value) {
      switch (counterType) {
         case REDSTONE:
            state.redstone = value;
            break;
         case PISTON:
            state.piston = value;
            break;
         case HOPPER:
            state.hopper = value;
            break;
         case DISPENSER:
            state.dispenser = value;
            break;
         case DROPPER:
            state.dropper = value;
            break;
         case OBSERVER:
            state.observer = value;
      }
   }

   private static enum CounterType {
      REDSTONE,
      PISTON,
      HOPPER,
      DISPENSER,
      DROPPER,
      OBSERVER;
   }

   private static final class ThreadStateCache {
      private WeakReference<Level> levelRef = new WeakReference<>(null);
      private UlyxRedstoneLimiter.TickState state;
   }

   private static final class TickState {
      private long tick = Long.MIN_VALUE;
      private int redstone;
      private int piston;
      private int hopper;
      private int dispenser;
      private int dropper;
      private int observer;

      private void reset(long gameTick) {
         this.tick = gameTick;
         this.redstone = 0;
         this.piston = 0;
         this.hopper = 0;
         this.dispenser = 0;
         this.dropper = 0;
         this.observer = 0;
      }
   }
}
