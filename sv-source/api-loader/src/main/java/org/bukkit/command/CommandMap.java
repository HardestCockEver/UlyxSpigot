package org.bukkit.command;

import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface CommandMap {
    void registerAll(@NotNull String var1, @NotNull List<Command> var2);

    boolean register(@NotNull String var1, @NotNull String var2, @NotNull Command var3);

    boolean register(@NotNull String var1, @NotNull Command var2);

    boolean dispatch(@NotNull CommandSender var1, @NotNull String var2) throws CommandException;

    void clearCommands();

    @Nullable
    Command getCommand(@NotNull String var1);

    @Nullable
    List<String> tabComplete(@NotNull CommandSender var1, @NotNull String var2) throws IllegalArgumentException;

    @Nullable
    List<String> tabComplete(@NotNull CommandSender var1, @NotNull String var2, @Nullable Location var3) throws IllegalArgumentException;

    @NotNull
    Map<String, Command> getKnownCommands();
}
