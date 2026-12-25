package org.bukkit.command;

import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public interface PluginIdentifiableCommand {
    @NotNull
    Plugin getPlugin();
}
