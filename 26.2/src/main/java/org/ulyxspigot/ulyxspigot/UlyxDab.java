package org.ulyxspigot.ulyxspigot;

import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

public final class UlyxDab {
   private static volatile Set<EntityType<?>> disabledTypes;
   private static volatile int startDistanceSquared = -1;

   private UlyxDab() {
   }

   static void invalidate() {
      disabledTypes = null;
      startDistanceSquared = -1;
   }

   public static boolean dabEnabled(EntityType<?> type) {
      Set<EntityType<?>> disabled = disabledTypes;
      if (disabled == null) {
         disabled = new HashSet<>();

         for (String key : UlyxConfig.getPerformanceDynamicBrainDisabledEntities()) {
            Optional.ofNullable(Identifier.tryParse(key.toLowerCase(Locale.ROOT)))
               .flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional)
               .ifPresent(disabled::add);
         }

         disabledTypes = disabled;
      }

      return !disabled.contains(type);
   }

   public static int startDistanceSquared() {
      int cached = startDistanceSquared;
      if (cached < 0) {
         int distance = Math.min(46340, UlyxConfig.getPerformanceDynamicBrainMinimumDistance());
         cached = distance * distance;
         startDistanceSquared = cached;
      }

      return cached;
   }
}
