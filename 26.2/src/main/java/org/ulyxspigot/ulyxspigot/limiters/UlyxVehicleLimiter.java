package org.ulyxspigot.ulyxspigot.limiters;

import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public final class UlyxVehicleLimiter {
   private static final double COLLISION_SCAN_RANGE = 0.35;

   private UlyxVehicleLimiter() {
   }

   public static boolean tryCullExcessMinecart(AbstractMinecart self, AbstractMinecart other) {
      return !UlyxConfig.isLimitersRemoveExcessMinecarts() ? false : tryCull(self, other, UlyxConfig.getLimitersExcessMinecartsLimit(), AbstractMinecart.class);
   }

   public static boolean tryCullExcessBoat(AbstractBoat self, AbstractBoat other) {
      return !UlyxConfig.isLimitersRemoveExcessBoats() ? false : tryCull(self, other, UlyxConfig.getLimitersExcessBoatsLimit(), AbstractBoat.class);
   }

   private static <T extends Entity> boolean tryCull(Entity self, Entity other, int limit, Class<T> vehicleClass) {
      if (limit >= 1 && self != null && other != null && !self.level().isClientSide()) {
         List<T> nearby = self.level().getEntitiesOfClass(vehicleClass, self.getBoundingBox().inflate(0.35), entity -> !entity.isRemoved() && entity.isAlive());
         if (nearby.size() <= limit) {
            return false;
         } else {
            Entity target = pickCullTarget(self, other);
            if (target == null) {
               return false;
            } else {
               target.discard();
               return true;
            }
         }
      } else {
         return false;
      }
   }

   private static Entity pickCullTarget(Entity self, Entity other) {
      if (!isProtectedForRemoval(other)) {
         return other;
      } else {
         return !isProtectedForRemoval(self) ? self : null;
      }
   }

   private static boolean isProtectedForRemoval(Entity entity) {
      return entity.isPassenger() || entity.isVehicle();
   }
}
