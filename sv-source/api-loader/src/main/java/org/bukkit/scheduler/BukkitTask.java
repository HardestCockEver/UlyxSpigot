package org.bukkit.scheduler;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public interface BukkitTask {
    int getTaskId();

    @NotNull
    Plugin getOwner();

    boolean isSync();

    boolean isCancelled();

    void cancel();
}
