package org.bukkit.command;

import org.jetbrains.annotations.NotNull;

public interface CommandExecutor {
    boolean onCommand(@NotNull CommandSender var1, @NotNull Command var2, @NotNull String var3, @NotNull String[] var4);
}
