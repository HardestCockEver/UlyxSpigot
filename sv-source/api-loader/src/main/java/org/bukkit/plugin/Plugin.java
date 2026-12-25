package org.bukkit.plugin;

import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.logging.Logger;
import net.kyori.adventure.key.Namespaced;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.apache.logging.log4j.LogManager;
import org.bukkit.Server;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.LoggerFactory;

public interface Plugin extends TabExecutor, LifecycleEventOwner, Namespaced {
    @NotNull
    File getDataFolder();

    @NotNull
    default Path getDataPath() {
        return this.getDataFolder().toPath();
    }

    @Deprecated
    @NotNull
    PluginDescriptionFile getDescription();

    @NotNull
    @Override
    PluginMeta getPluginMeta();

    @NotNull
    FileConfiguration getConfig();

    @Nullable
    InputStream getResource(@NotNull String var1);

    void saveConfig();

    void saveDefaultConfig();

    void saveResource(@NotNull String var1, boolean var2);

    void reloadConfig();

    @Deprecated(forRemoval = true)
    @NotNull
    PluginLoader getPluginLoader();

    @NotNull
    Server getServer();

    boolean isEnabled();

    void onDisable();

    void onLoad();

    void onEnable();

    boolean isNaggable();

    void setNaggable(boolean var1);

    @Nullable
    ChunkGenerator getDefaultWorldGenerator(@NotNull String var1, @Nullable String var2);

    @Nullable
    BiomeProvider getDefaultBiomeProvider(@NotNull String var1, @Nullable String var2);

    @NotNull
    Logger getLogger();

    @NotNull
    default ComponentLogger getComponentLogger() {
        return ComponentLogger.logger(this.getLogger().getName());
    }

    @NotNull
    default Logger getSLF4JLogger() {
        return LoggerFactory.getLogger(this.getLogger().getName());
    }

    @Deprecated
    @NotNull
    default Logger getLog4JLogger() {
        return LogManager.getLogger(this.getLogger().getName());
    }

    @NotNull
    String getName();

    @NotNull LifecycleEventManager<Plugin> getLifecycleManager();
}
