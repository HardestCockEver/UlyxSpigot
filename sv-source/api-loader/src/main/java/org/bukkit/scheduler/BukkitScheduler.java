package org.bukkit.scheduler;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public interface BukkitScheduler {
    int scheduleSyncDelayedTask(@NotNull Plugin var1, @NotNull Runnable var2, long var3);

    @Deprecated(since = "1.7.10")
    int scheduleSyncDelayedTask(@NotNull Plugin var1, @NotNull BukkitRunnable var2, long var3);

    int scheduleSyncDelayedTask(@NotNull Plugin var1, @NotNull Runnable var2);

    @Deprecated(since = "1.7.10")
    int scheduleSyncDelayedTask(@NotNull Plugin var1, @NotNull BukkitRunnable var2);

    int scheduleSyncRepeatingTask(@NotNull Plugin var1, @NotNull Runnable var2, long var3, long var5);

    @Deprecated(since = "1.7.10")
    int scheduleSyncRepeatingTask(@NotNull Plugin var1, @NotNull BukkitRunnable var2, long var3, long var5);

    @Deprecated(since = "1.4.5")
    int scheduleAsyncDelayedTask(@NotNull Plugin var1, @NotNull Runnable var2, long var3);

    @Deprecated(since = "1.4.5")
    int scheduleAsyncDelayedTask(@NotNull Plugin var1, @NotNull Runnable var2);

    @Deprecated(since = "1.4.5")
    int scheduleAsyncRepeatingTask(@NotNull Plugin var1, @NotNull Runnable var2, long var3, long var5);

    @NotNull
    <T> Future<T> callSyncMethod(@NotNull Plugin var1, @NotNull Callable<T> var2);

    void cancelTask(int var1);

    void cancelTasks(@NotNull Plugin var1);

    boolean isCurrentlyRunning(int var1);

    boolean isQueued(int var1);

    @NotNull
    List<BukkitWorker> getActiveWorkers();

    @NotNull
    List<BukkitTask> getPendingTasks();

    @NotNull
    BukkitTask runTask(@NotNull Plugin var1, @NotNull Runnable var2) throws IllegalArgumentException;

    void runTask(@NotNull Plugin var1, @NotNull Consumer<? super BukkitTask> var2) throws IllegalArgumentException;

    @Deprecated(since = "1.7.10")
    @NotNull
    BukkitTask runTask(@NotNull Plugin var1, @NotNull BukkitRunnable var2) throws IllegalArgumentException;

    @NotNull
    BukkitTask runTaskAsynchronously(@NotNull Plugin var1, @NotNull Runnable var2) throws IllegalArgumentException;

    void runTaskAsynchronously(@NotNull Plugin var1, @NotNull Consumer<? super BukkitTask> var2) throws IllegalArgumentException;

    @Deprecated(since = "1.7.10")
    @NotNull
    BukkitTask runTaskAsynchronously(@NotNull Plugin var1, @NotNull BukkitRunnable var2) throws IllegalArgumentException;

    @NotNull
    BukkitTask runTaskLater(@NotNull Plugin var1, @NotNull Runnable var2, long var3) throws IllegalArgumentException;

    void runTaskLater(@NotNull Plugin var1, @NotNull Consumer<? super BukkitTask> var2, long var3) throws IllegalArgumentException;

    @Deprecated(since = "1.7.10")
    @NotNull
    BukkitTask runTaskLater(@NotNull Plugin var1, @NotNull BukkitRunnable var2, long var3) throws IllegalArgumentException;

    @NotNull
    BukkitTask runTaskLaterAsynchronously(@NotNull Plugin var1, @NotNull Runnable var2, long var3) throws IllegalArgumentException;

    void runTaskLaterAsynchronously(@NotNull Plugin var1, @NotNull Consumer<? super BukkitTask> var2, long var3) throws IllegalArgumentException;

    @Deprecated(since = "1.7.10")
    @NotNull
    BukkitTask runTaskLaterAsynchronously(@NotNull Plugin var1, @NotNull BukkitRunnable var2, long var3) throws IllegalArgumentException;

    @NotNull
    BukkitTask runTaskTimer(@NotNull Plugin var1, @NotNull Runnable var2, long var3, long var5) throws IllegalArgumentException;

    void runTaskTimer(@NotNull Plugin var1, @NotNull Consumer<? super BukkitTask> var2, long var3, long var5) throws IllegalArgumentException;

    @Deprecated(since = "1.7.10")
    @NotNull
    BukkitTask runTaskTimer(@NotNull Plugin var1, @NotNull BukkitRunnable var2, long var3, long var5) throws IllegalArgumentException;

    @NotNull
    BukkitTask runTaskTimerAsynchronously(@NotNull Plugin var1, @NotNull Runnable var2, long var3, long var5) throws IllegalArgumentException;

    void runTaskTimerAsynchronously(@NotNull Plugin var1, @NotNull Consumer<? super BukkitTask> var2, long var3, long var5) throws IllegalArgumentException;

    @Deprecated(since = "1.7.10")
    @NotNull
    BukkitTask runTaskTimerAsynchronously(@NotNull Plugin var1, @NotNull BukkitRunnable var2, long var3, long var5) throws IllegalArgumentException;

    @NotNull
    Executor getMainThreadExecutor(@NotNull Plugin var1);
}
