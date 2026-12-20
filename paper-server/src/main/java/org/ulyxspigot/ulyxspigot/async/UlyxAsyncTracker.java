package org.ulyxspigot.ulyxspigot.async;

import ca.spottedleaf.moonrise.common.list.ReferenceList;
import ca.spottedleaf.moonrise.common.util.TickThread;
import ca.spottedleaf.moonrise.patches.chunk_system.level.chunk.ChunkData;
import ca.spottedleaf.moonrise.patches.chunk_system.level.entity.server.ServerEntityLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap.TrackedEntity;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.bukkit.Bukkit;

public final class UlyxAsyncTracker {
   private UlyxAsyncTracker() {
   }

   public static void reconfigure(boolean shouldEnable) {
      if (shouldEnable) {
         Bukkit.getLogger().warning("[UlyxSpigot] Ignoring asynchronous.tracker.enabled: visibility, pairing events and entity updates must run together on the tick thread. Set this option to false to restore tracker thread checks.");
      }
   }

   public static boolean isEnabled() {
      // Select ChunkMap.newTrackerTick(). Locking one tracker cannot protect players,
      // plugin callbacks or the shared debug synchronizers from other tracker tasks.
      return false;
   }

   public static void executeOnMainThread(Runnable task) {
      if (task != null) {
         if (Bukkit.isPrimaryThread()) {
            task.run();
         } else {
            MinecraftServer.getServer().executeIfPossible(task);
         }
      }
   }

   // Compatibility entry point for direct callers. Never retry a partially sent slice.
   public static void tick(ServerLevel level) {
      TickThread.ensureTickThread("Cannot tick entity trackers asynchronously");
      ServerEntityLookup lookup = (ServerEntityLookup)level.moonrise$getEntityLookup();
      ReferenceList<Entity> entities = lookup.trackerEntities;
      Entity[] raw = (Entity[])entities.getRawDataUnchecked();
      for (int i = 0, size = entities.size(); i < size; i++) {
         Entity entity = raw[i];
         TrackedEntity tracker = entity == null ? null : entity.moonrise$getTrackedEntity();
         if (tracker == null) {
            continue;
         }
         ChunkData chunk = entity.moonrise$getChunkData();
         tracker.moonrise$tick(chunk == null ? null : chunk.nearbyPlayers);
         FullChunkStatus status = entity.moonrise$getChunkStatus();
         if (tracker.moonrise$hasPlayers() || status != null && status.isOrAfter(FullChunkStatus.ENTITY_TICKING)) {
            tracker.serverEntity.sendChanges();
         }
      }
   }

   public static void shutdown() {
      // No private callback queue to clear on reload.
   }
}
