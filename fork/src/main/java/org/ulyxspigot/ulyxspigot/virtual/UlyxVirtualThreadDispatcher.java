package org.ulyxspigot.ulyxspigot.virtual;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class UlyxVirtualThreadDispatcher {
   private static volatile UlyxVirtualThreadDispatcher.WorkerGroup commandLoggingGroup;
   private static volatile UlyxVirtualThreadDispatcher.WorkerGroup tabCompletingGroup;
   private static volatile UlyxVirtualThreadDispatcher.WorkerGroup authenticatorGroup;

   private UlyxVirtualThreadDispatcher() {
   }

   public static synchronized void reconfigure(
      boolean prestartEnabled,
      boolean commandLoggingEnabled,
      boolean tabCompletingEnabled,
      boolean authenticatorEnabled
   ) {
      shutdown();
      if (prestartEnabled) {
         if (commandLoggingEnabled) {
            commandLoggingGroup = new UlyxVirtualThreadDispatcher.WorkerGroup("Ulyx-CommandLog-Worker-", 1);
         }

         if (tabCompletingEnabled) {
            tabCompletingGroup = new UlyxVirtualThreadDispatcher.WorkerGroup("Ulyx-TabComplete-Worker-", 1);
         }

         if (authenticatorEnabled) {
            authenticatorGroup = new UlyxVirtualThreadDispatcher.WorkerGroup("Ulyx-Authenticator-Worker-", 1);
         }
      }
   }

   public static void executeCommandLogging(Runnable task) {
      execute(task, commandLoggingGroup, "Ulyx-CommandLog-");
   }

   public static void executeAuthenticator(Runnable task) {
      execute(task, authenticatorGroup, "Ulyx-Authenticator-");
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
      UlyxVirtualThreadDispatcher.WorkerGroup oldCommandLogging = commandLoggingGroup;
      UlyxVirtualThreadDispatcher.WorkerGroup oldTabCompleting = tabCompletingGroup;
      UlyxVirtualThreadDispatcher.WorkerGroup oldAuthenticator = authenticatorGroup;
      commandLoggingGroup = null;
      tabCompletingGroup = null;
      authenticatorGroup = null;
      if (oldCommandLogging != null) {
         oldCommandLogging.shutdown();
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
      private final ThreadPoolExecutor workers;

      private WorkerGroup(String namePrefix, int workerCount) {
         this.namePrefix = namePrefix;
         this.workers = new ThreadPoolExecutor(workerCount, workerCount, 0L, TimeUnit.MILLISECONDS,
            new LinkedBlockingQueue<>(), Thread.ofVirtual().name(namePrefix, 1L).factory());
         this.workers.prestartAllCoreThreads();
      }

      @Override
      public void execute(Runnable command) {
         try {
            this.workers.execute(command);
         } catch (RejectedExecutionException ex) {
            // Reload may retire the group after the caller acquired it.
            Thread.ofVirtual().name(this.namePrefix + "fallback-", 0L).start(command);
         }
      }

      private void shutdown() {
         this.workers.shutdown();
      }
   }
}
