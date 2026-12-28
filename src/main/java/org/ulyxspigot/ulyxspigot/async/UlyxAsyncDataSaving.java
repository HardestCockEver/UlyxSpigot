package org.ulyxspigot.ulyxspigot.async;

import com.mojang.logging.LogUtils;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter.ScopedCollector;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.TagValueOutput;
import org.bukkit.Bukkit;
import org.slf4j.Logger;
import org.spigotmc.SpigotConfig;

public final class UlyxAsyncDataSaving {
   private static final Logger LOGGER = LogUtils.getLogger();
   private static final AtomicInteger THREAD_COUNTER = new AtomicInteger();
   private static final Map<UUID, CompletableFuture<Void>> pending = new ConcurrentHashMap<>();
   private static volatile ExecutorService executor;
   private static volatile boolean enabled;

   private UlyxAsyncDataSaving() {
   }

   public static synchronized void reconfigure(boolean shouldEnable) {
      shutdown();
      enabled = shouldEnable;
      if (shouldEnable) {
         int threads = Math.max(1, Runtime.getRuntime().availableProcessors() / 4);
         ThreadFactory threadFactory = new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
               Thread thread = new Thread(runnable, "Ulyx DataSave Worker - " + UlyxAsyncDataSaving.THREAD_COUNTER.incrementAndGet());
               thread.setDaemon(true);
               return thread;
            }
         };
         ThreadPoolExecutor pool = new ThreadPoolExecutor(
            threads,
            threads,
            60L,
            TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(),
            threadFactory
         );
         pool.allowCoreThreadTimeOut(true);
         executor = pool;
         Bukkit.getLogger().info("[UlyxSpigot] Async data-saving enabled with " + threads + " thread(s)");
      }
   }

   public static void savePlayerData(PlayerDataStorage playerIo, ServerPlayer player) {
      if (!SpigotConfig.disablePlayerDataSaving) {
         if (enabled && executor != null) {
            CompoundTag compoundTag;
            try {
               ScopedCollector scopedCollector = new ScopedCollector(player.problemPath(), LOGGER);

               try {
                  TagValueOutput tagValueOutput = TagValueOutput.createWithContext(scopedCollector, player.registryAccess());
                  player.saveWithoutId(tagValueOutput);
                  compoundTag = tagValueOutput.buildResult();
               } catch (Throwable var10) {
                  try {
                     scopedCollector.close();
                  } catch (Throwable var8) {
                     var10.addSuppressed(var8);
                  }

                  throw var10;
               }

               scopedCollector.close();
            } catch (Exception var11) {
               Bukkit.getLogger().log(Level.WARNING, "[UlyxSpigot] Failed to encode player data for " + player.getScoreboardName(), (Throwable)var11);
               return;
            }

            UUID uuid = player.getUUID();
            String playerName = player.getScoreboardName();
            Path directory = playerIo.getPlayerDir().toPath();
            // No live player or mutable inventory state crosses the thread boundary.
            CompoundTag snapshot = compoundTag.copy();
            enqueue(uuid, () -> writePlayerData(directory, playerName, uuid.toString(), snapshot));
         } else {
            playerIo.save(player);
         }
      }
   }

   static synchronized void enqueue(UUID id, Runnable write) {
      if (executor == null) {
         write.run();
         return;
      }
      // Chain writes per UUID. Workers do not wait for other writes or for the tick thread.
      CompletableFuture<Void> previous = pending.get(id);
      CompletableFuture<Void> next = previous == null
         ? CompletableFuture.runAsync(write, executor)
         : previous.handleAsync((ignored, failure) -> { write.run(); return null; }, executor);
      pending.put(id, next);
      next.whenComplete((ignored, failure) -> {
         pending.remove(id, next);
         if (failure != null) LOGGER.error("Player save failed for {}", id, failure);
      });
   }

   public static synchronized void awaitSave(UUID id) {
      CompletableFuture<Void> write = pending.get(id);
      if (write != null) write.join();
   }

   private static void writePlayerData(Path path, String playerName, String stringUuid, CompoundTag snapshot) {
      try {
         Path tempPath = Files.createTempFile(path, stringUuid + "-", ".dat");
         try {
            NbtIo.writeCompressed(snapshot, tempPath);
            replaceWithBackup(path.resolve(stringUuid + ".dat"), tempPath, path.resolve(stringUuid + ".dat_old"));
         } finally {
            Files.deleteIfExists(tempPath);
         }
      } catch (Exception error) {
         LOGGER.error("Failed to save player data for {}", playerName, error);
      }
   }

   private static void replaceWithBackup(Path currentPath, Path tempPath, Path backupPath) throws Exception {
      if (Files.exists(currentPath)) Files.copy(currentPath, backupPath, StandardCopyOption.REPLACE_EXISTING);

      try {
         Files.move(tempPath, currentPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException var4) {
         Files.move(tempPath, currentPath, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   public static synchronized void shutdown() {
      ExecutorService localExecutor = executor;
      executor = null;
      enabled = false;
      if (localExecutor != null) {
         CompletableFuture.allOf(pending.values().toArray(CompletableFuture[]::new)).handle((done, error) -> null).join();
         localExecutor.shutdown();

         try {
            if (!localExecutor.awaitTermination(5L, TimeUnit.SECONDS)) {
               localExecutor.shutdownNow();
            }
         } catch (InterruptedException var2) {
            localExecutor.shutdownNow();
            Thread.currentThread().interrupt();
            Bukkit.getLogger().log(Level.WARNING, "Interrupted while shutting down async data-saving", (Throwable)var2);
         }
      }
   }

   static {
      Runtime.getRuntime().addShutdownHook(new Thread(UlyxAsyncDataSaving::shutdown, "UlyxDataSavingShutdown"));
   }
}
