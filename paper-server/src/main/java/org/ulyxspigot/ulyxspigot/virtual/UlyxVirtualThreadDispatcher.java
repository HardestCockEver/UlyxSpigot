package org.ulyxspigot.ulyxspigot.virtual;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class UlyxVirtualThreadDispatcher {
   private static final Logger LOGGER = Logger.getLogger("UlyxSpigot");
   private static final int WORKERS_PER_CHANNEL = 1;
   private static volatile UlyxVirtualThreadDispatcher.WorkerGroup commandSendingGroup;
   private static volatile UlyxVirtualThreadDispatcher.WorkerGroup commandLoggingGroup;
   private static volatile UlyxVirtualThreadDispatcher.WorkerGroup chatTextFilteringGroup;
   private static volatile UlyxVirtualThreadDispatcher.WorkerGroup tabCompletingGroup;
   private static volatile UlyxVirtualThreadDispatcher.WorkerGroup authenticatorGroup;

   private UlyxVirtualThreadDispatcher() {
   }

   public static synchronized void reconfigure(
      boolean prestartEnabled,
      boolean commandSendingEnabled,
      boolean commandLoggingEnabled,
      boolean chatTextFilteringEnabled,
      boolean tabCompletingEnabled,
      boolean authenticatorEnabled
   ) {
      shutdown();
      if (prestartEnabled) {
         if (commandSendingEnabled) {
            commandSendingGroup = new UlyxVirtualThreadDispatcher.WorkerGroup("Ulyx-CommandSend-Worker-", 1);
         }

         if (commandLoggingEnabled) {
            commandLoggingGroup = new UlyxVirtualThreadDispatcher.WorkerGroup("Ulyx-CommandLog-Worker-", 1);
         }

         if (chatTextFilteringEnabled) {
            chatTextFilteringGroup = new UlyxVirtualThreadDispatcher.WorkerGroup("Ulyx-ChatFilter-Worker-", 1);
         }

         if (tabCompletingEnabled) {
            tabCompletingGroup = new UlyxVirtualThreadDispatcher.WorkerGroup("Ulyx-TabComplete-Worker-", 1);
         }

         if (authenticatorEnabled) {
            authenticatorGroup = new UlyxVirtualThreadDispatcher.WorkerGroup("Ulyx-Authenticator-Worker-", 1);
         }
      }
   }

   public static void executeCommandSending(Runnable task) {
      execute(task, commandSendingGroup, "Ulyx-CommandSend-");
   }

   public static void executeCommandLogging(Runnable task) {
      execute(task, commandLoggingGroup, "Ulyx-CommandLog-");
   }

   public static void executeAuthenticator(Runnable task) {
      execute(task, authenticatorGroup, "Ulyx-Authenticator-");
   }

   public static Executor chatTextFilteringExecutor() {
      UlyxVirtualThreadDispatcher.WorkerGroup localGroup = chatTextFilteringGroup;
      return localGroup != null ? localGroup : runnable -> Thread.ofVirtual().name("Ulyx-ChatFilter-", 0L).start(runnable);
   }

   public static Executor tabCompletingExecutor() {
      UlyxVirtualThreadDispatcher.WorkerGroup localGroup = tabCompletingGroup;
      return localGroup != null ? localGroup : runnable -> Thread.ofVirtual().name("Ulyx-TabComplete-", 0L).start(runnable);
   }

   private static void execute(Runnable task, UlyxVirtualThreadDispatcher.WorkerGroup group, String fallbackThreadPrefix) {
      Objects.requireNonNull(task, "task");
      if (group != null) {
         group.execute(task);
      } else {
         Thread.ofVirtual().name(fallbackThreadPrefix, 0L).start(task);
      }
   }

   public static synchronized void shutdown() {
      UlyxVirtualThreadDispatcher.WorkerGroup oldCommandSending = commandSendingGroup;
      UlyxVirtualThreadDispatcher.WorkerGroup oldCommandLogging = commandLoggingGroup;
      UlyxVirtualThreadDispatcher.WorkerGroup oldChatTextFiltering = chatTextFilteringGroup;
      UlyxVirtualThreadDispatcher.WorkerGroup oldTabCompleting = tabCompletingGroup;
      UlyxVirtualThreadDispatcher.WorkerGroup oldAuthenticator = authenticatorGroup;
      commandSendingGroup = null;
      commandLoggingGroup = null;
      chatTextFilteringGroup = null;
      tabCompletingGroup = null;
      authenticatorGroup = null;
      if (oldCommandSending != null) {
         oldCommandSending.shutdown();
      }

      if (oldCommandLogging != null) {
         oldCommandLogging.shutdown();
      }

      if (oldChatTextFiltering != null) {
         oldChatTextFiltering.shutdown();
      }

      if (oldTabCompleting != null) {
         oldTabCompleting.shutdown();
      }

      if (oldAuthenticator != null) {
         oldAuthenticator.shutdown();
      }
   }

   static {
      Runtime.getRuntime().addShutdownHook(new Thread(UlyxVirtualThreadDispatcher::shutdown, "UlyxVirtualThreadsShutdown"));
   }

   private static final class WorkerGroup implements Executor {
      private final String namePrefix;
      private final BlockingQueue<Runnable> queue = new LinkedBlockingQueue<>();
      private final AtomicBoolean running = new AtomicBoolean(true);
      private final List<Thread> workers;

      private WorkerGroup(String namePrefix, int workerCount) {
         this.namePrefix = namePrefix;
         int totalWorkers = Math.max(1, workerCount);
         List<Thread> createdWorkers = new ArrayList<>(totalWorkers);

         for (int i = 1; i <= totalWorkers; i++) {
            Thread worker = Thread.ofVirtual().name(namePrefix + i).start(this::runLoop);
            createdWorkers.add(worker);
         }

         this.workers = List.copyOf(createdWorkers);
      }

      @Override
      public void execute(Runnable command) {
         if (!this.running.get()) {
            Thread.ofVirtual().name(this.namePrefix + "fallback-", 0L).start(command);
         } else {
            this.queue.offer(command);
         }
      }

      private void runLoop() {
         while (this.running.get()) {
            try {
               Runnable task = this.queue.take();
               task.run();
            } catch (InterruptedException var2) {
               if (!this.running.get()) {
                  return;
               }
            } catch (Throwable var3) {
               UlyxVirtualThreadDispatcher.LOGGER.log(Level.WARNING, "[UlyxSpigot] Virtual thread worker task failed", var3);
            }
         }
      }

      private void shutdown() {
         if (this.running.compareAndSet(true, false)) {
            for (Thread worker : this.workers) {
               worker.interrupt();
            }

            this.queue.clear();
         }
      }
   }
}
