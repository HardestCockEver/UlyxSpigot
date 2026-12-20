package org.ulyxspigot.ulyxspigot.debug;

import com.mojang.logging.LogUtils;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public final class UlyxDebug {
   private static final Logger LOGGER = LogUtils.getLogger();
   private static final int MAX_RATE_LIMIT_KEYS = 8192;
   private static final ConcurrentHashMap<String, Long> LAST_LOG_NANOS = new ConcurrentHashMap<>();

   private UlyxDebug() {
   }

   public static boolean pistonsEnabled() {
      return UlyxConfig.isDeveloperDebugPistons();
   }

   public static boolean itemEntitiesEnabled() {
      return UlyxConfig.isDeveloperDebugItemEntities();
   }

   public static boolean chunkTickingEnabled() {
      return UlyxConfig.isDeveloperDebugChunkTicking();
   }

   public static void piston(Level level, BlockPos pos, String stage, String details) {
      if (pistonsEnabled() && shouldLog(key("piston", level, pos, stage))) {
         LOGGER.info(
            "[UlyxDebug/Piston] world={} gameTick={} pos={},{},{} stage={} {}",
            new Object[]{world(level), level.getGameTime(), pos.getX(), pos.getY(), pos.getZ(), stage, details}
         );
      }
   }

   public static void item(ItemEntity entity, String stage, int age, int pickupDelay, String details) {
      if (itemEntitiesEnabled() && shouldLog("item|" + entity.getUUID() + "|" + stage)) {
         ItemStack stack = entity.getItem();
         Vec3 movement = entity.getDeltaMovement();
         LOGGER.info(
            "[UlyxDebug/Item] world={} gameTick={} id={} uuid={} item={} count={} age={} pickupDelay={} pos={},{},{} velocity={},{},{} onGround={} removed={} stage={} {}",
            new Object[]{
               world(entity.level()),
               entity.level().getGameTime(),
               entity.getId(),
               entity.getUUID(),
               stack.isEmpty() ? "empty" : BuiltInRegistries.ITEM.getKey(stack.getItem()),
               stack.getCount(),
               age,
               pickupDelay,
               entity.getX(),
               entity.getY(),
               entity.getZ(),
               movement.x,
               movement.y,
               movement.z,
               entity.onGround(),
               entity.isRemoved(),
               stage,
               details
            }
         );
      }
   }

   public static void blockEntity(Level level, BlockPos pos, String tickerType, String stage, String details) {
      if (chunkTickingEnabled() && shouldLog(key("block-entity", level, pos, stage))) {
         LOGGER.info(
            "[UlyxDebug/ChunkTick] world={} gameTick={} pos={},{},{} ticker={} stage={} {}",
            new Object[]{world(level), level.getGameTime(), pos.getX(), pos.getY(), pos.getZ(), tickerType, stage, details}
         );
      }
   }

   public static void chunkSummary(Level level, String stage, String details) {
      if (chunkTickingEnabled() && shouldLog("chunk-summary|" + world(level) + "|" + stage)) {
         LOGGER.info("[UlyxDebug/ChunkTick] world={} gameTick={} stage={} {}", new Object[]{world(level), level.getGameTime(), stage, details});
      }
   }

   private static String key(String category, Level level, BlockPos pos, String stage) {
      return category + "|" + world(level) + "|" + pos.asLong() + "|" + stage;
   }

   private static boolean shouldLog(String key) {
      int intervalMillis = UlyxConfig.getDeveloperDebugRateLimitMs();
      if (intervalMillis <= 0) {
         return true;
      } else {
         long now = System.nanoTime();
         long interval = TimeUnit.MILLISECONDS.toNanos(intervalMillis);
         Long previous = LAST_LOG_NANOS.get(key);
         if (previous == null) {
            if (LAST_LOG_NANOS.size() >= 8192) {
               LAST_LOG_NANOS.clear();
            }

            return LAST_LOG_NANOS.putIfAbsent(key, now) == null;
         } else {
            return now - previous < interval ? false : LAST_LOG_NANOS.replace(key, previous, now);
         }
      }
   }

   private static String world(Level level) {
      return String.valueOf(level.dimension());
   }
}
