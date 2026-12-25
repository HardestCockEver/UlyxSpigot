package org.bukkit.scheduler;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public interface BukkitWorker {
    int getTaskId();

    @NotNull
    Plugin getOwner();

    @NotNull
    Thread getThread();
}
