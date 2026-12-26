package org.spigotmc;

import com.google.common.base.Throwables;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

public class SpigotConfig {
    private static File CONFIG_FILE;
    private static final String HEADER = "This is the Spigot configuration file for Paper.\nAs you can see, there's tons to configure. Some options may impact gameplay, so use\nwith caution, and make sure you know what each option does before configuring.\n\nIf you need help with the configuration or have any questions related to Paper,\njoin us in our Discord or check the docs page.\n\nFile Reference: https://docs.papermc.io/paper/reference/spigot-configuration/\nDocs: https://docs.papermc.io/\nDiscord: https://discord.gg/papermc\nWebsite: https://papermc.io/\n";
    public static YamlConfiguration config;
    static int version;
    static Map<String, Command> commands;
    public static boolean logCommands;
    public static int tabComplete;
    public static boolean sendNamespaced;
    public static String whitelistMessage;
    public static String unknownCommandMessage;
    public static String serverFullMessage;
    public static String outdatedClientMessage = "Outdated client! Please use {0}";
    public static String outdatedServerMessage = "Outdated server! I'm still on {0}";
    public static int timeoutTime = 60;
    public static boolean restartOnCrash = true;
    public static String restartScript = "./start.sh";
    public static String restartMessage;
    public static boolean bungee;
    public static boolean disableStatSaving;
    public static Map<Identifier, Integer> forcedStats = new HashMap<>();
    public static int playerSample;
    public static int playerShuffle;
    public static boolean enableSpamExclusions = false;
    public static List<String> spamExclusions;
    public static boolean silentCommandBlocks;
    public static Set<String> replaceCommands;
    public static int userCacheCap;
    public static boolean saveUserCacheOnStopOnly;
    public static double movedWronglyThreshold;
    public static double movedTooQuicklyMultiplier;
    public static double maxAbsorption = 2048.0;
    public static double maxHealth = 1024.0;
    public static double movementSpeed = 1024.0;
    public static double attackDamage = 2048.0;
    public static boolean debug;
    public static boolean disableAdvancementSaving;
    public static List<String> disabledAdvancements;
    public static boolean logVillagerDeaths;
    public static boolean logNamedDeaths;
    public static boolean disablePlayerDataSaving;
    public static boolean belowZeroGenerationInExistingChunks;

    public static void init(File configFile) {
        CONFIG_FILE = configFile;
        config = new YamlConfiguration();

        try {
            config.load(CONFIG_FILE);
        } catch (IOException ignored) {
        } catch (InvalidConfigurationException ex) {
            (Bukkit.getServer() != null ? Bukkit.getLogger() : Logger.getLogger("SpigotConfig"))
                .log(Level.SEVERE, "Could not load spigot.yml, please correct your syntax errors", ex);
            throw Throwables.propagate(ex);
        }

        config.options().header(HEADER);
        config.options().copyDefaults(true);
        commands = new HashMap<>();
        commands.put("spigot", new SpigotCommand("spigot"));
        version = getInt("config-version", 13);
        set("config-version", 13);
        readConfig(SpigotConfig.class, null);
    }

    public static void registerCommands() {
        for (Entry<String, Command> entry : commands.entrySet()) {
            MinecraftServer.getServer().server.getCommandMap().register(entry.getKey(), "Spigot", entry.getValue());
        }
    }

    public static void readConfig(Class<?> clazz, Object instance) {
        for (Method method : clazz.getDeclaredMethods()) {
            if (Modifier.isPrivate(method.getModifiers()) && method.getParameterTypes().length == 0 && method.getReturnType() == void.class) {
                try {
                    method.setAccessible(true);
                    method.invoke(instance);
                } catch (InvocationTargetException ex) {
                    throw Throwables.propagate(ex.getCause());
                } catch (Exception ex) {
                    (Bukkit.getServer() != null ? Bukkit.getLogger() : Logger.getLogger("SpigotConfig"))
                        .log(Level.SEVERE, "Error invoking " + method, ex);
                }
            }
        }

        try {
            config.save(CONFIG_FILE);
        } catch (IOException ex) {
            (Bukkit.getServer() != null ? Bukkit.getLogger() : Logger.getLogger("SpigotConfig"))
                .log(Level.SEVERE, "Could not save " + CONFIG_FILE, ex);
        }
    }

    private static void set(String path, Object val) {
        config.set(path, val);
    }

    private static boolean getBoolean(String path, boolean def) {
        config.addDefault(path, def);
        return config.getBoolean(path, config.getBoolean(path));
    }

    private static int getInt(String path, int def) {
        config.addDefault(path, def);
        return config.getInt(path, config.getInt(path));
    }

    private static <T> List getList(String path, T def) {
        config.addDefault(path, def);
        return config.getList(path, config.getList(path));
    }

    private static String getString(String path, String def) {
        config.addDefault(path, def);
        return config.getString(path, config.getString(path));
    }

    private static double getDouble(String path, double def) {
        config.addDefault(path, def);
        return config.getDouble(path, config.getDouble(path));
    }

    private static void logCommands() {
        logCommands = getBoolean("commands.log", true);
    }

    private static void tabComplete() {
        if (version < 6) {
            boolean oldValue = getBoolean("commands.tab-complete", true);
            if (oldValue) {
                set("commands.tab-complete", 0);
            } else {
                set("commands.tab-complete", -1);
            }
        }

        tabComplete = getInt("commands.tab-complete", 0);
        sendNamespaced = getBoolean("commands.send-namespaced", true);
    }

    private static String transform(String s) {
        return ChatColor.translateAlternateColorCodes('&', s).replaceAll("\\\\n", "\n");
    }

    private static void messages() {
        if (version < 8) {
            set("messages.outdated-client", outdatedClientMessage);
            set("messages.outdated-server", outdatedServerMessage);
        }

        whitelistMessage = transform(getString("messages.whitelist", "You are not whitelisted on this server!"));
        unknownCommandMessage = transform(getString("messages.unknown-command", "Unknown command. Type \"/help\" for help."));
        serverFullMessage = transform(getString("messages.server-full", "The server is full!"));
        outdatedClientMessage = transform(getString("messages.outdated-client", outdatedClientMessage));
        outdatedServerMessage = transform(getString("messages.outdated-server", outdatedServerMessage));
    }

    private static void watchdog() {
        timeoutTime = getInt("settings.timeout-time", timeoutTime);
        restartOnCrash = getBoolean("settings.restart-on-crash", restartOnCrash);
        restartScript = getString("settings.restart-script", restartScript);
        restartMessage = transform(getString("messages.restart", "Server is restarting"));
        commands.put("restart", new RestartCommand("restart"));
    }

    private static void bungee() {
        if (version < 4) {
            set("settings.bungeecord", false);
            System.out.println("Outdated config, disabling BungeeCord support!");
        }

        bungee = getBoolean("settings.bungeecord", false);
    }

    private static void nettyThreads() {
        int count = getInt("settings.netty-threads", 4);
        System.setProperty("io.netty.eventLoopThreads", Integer.toString(count));
        (Bukkit.getServer() != null ? Bukkit.getLogger() : Logger.getLogger("SpigotConfig"))
            .log(Level.INFO, "Using {0} threads for Netty based IO", count);
    }

    private static void stats() {
        disableStatSaving = getBoolean("stats.disable-saving", false);
        if (!config.contains("stats.forced-stats")) {
            config.createSection("stats.forced-stats");
        }

        ConfigurationSection section = config.getConfigurationSection("stats.forced-stats");

        for (String name : section.getKeys(true)) {
            if (section.isInt(name)) {
                try {
                    Identifier key = Identifier.parse(name);
                    if (BuiltInRegistries.CUSTOM_STAT.get(key) == null) {
                        (Bukkit.getServer() != null ? Bukkit.getLogger() : Logger.getLogger("SpigotConfig"))
                            .log(Level.WARNING, "Ignoring non existent stats.forced-stats " + name);
                    } else {
                        forcedStats.put(key, section.getInt(name));
                    }
                } catch (Exception ex) {
                    (Bukkit.getServer() != null ? Bukkit.getLogger() : Logger.getLogger("SpigotConfig"))
                        .log(Level.WARNING, "Ignoring invalid stats.forced-stats " + name);
                }
            }
        }
    }

    private static void tpsCommand() {
        commands.put("tps", new TicksPerSecondCommand("tps"));
    }

    private static void playerSample() {
        playerSample = Math.max(getInt("settings.sample-count", 12), 0);
        (Bukkit.getServer() != null ? Bukkit.getLogger() : Logger.getLogger("SpigotConfig"))
            .log(Level.INFO, "Server Ping Player Sample Count: {0}", playerSample);
    }

    private static void playerShuffle() {
        playerShuffle = getInt("settings.player-shuffle", 0);
    }

    private static void spamExclusions() {
        spamExclusions = getList("commands.spam-exclusions", List.of("/skill"));
        if (config.get("commands.enable-spam-exclusions") instanceof Boolean value) {
            enableSpamExclusions = value;
        } else if (spamExclusions.size() == 1 && Objects.equals(spamExclusions.getFirst(), "/skill")) {
            enableSpamExclusions = false;
            set("commands.enable-spam-exclusions", false);
        } else {
            enableSpamExclusions = true;
            set("commands.enable-spam-exclusions", true);
        }
    }

    private static void silentCommandBlocks() {
        silentCommandBlocks = getBoolean("commands.silent-commandblock-console", false);
    }

    private static void replaceCommands() {
        if (config.contains("replace-commands")) {
            set("commands.replace-commands", config.getStringList("replace-commands"));
            config.set("replace-commands", null);
        }

        replaceCommands = new HashSet<>(getList("commands.replace-commands", Arrays.asList("setblock", "summon", "testforblock", "tellraw")));
    }

    private static void userCacheCap() {
        userCacheCap = getInt("settings.user-cache-size", 1000);
    }

    private static void saveUserCacheOnStopOnly() {
        saveUserCacheOnStopOnly = getBoolean("settings.save-user-cache-on-stop-only", false);
    }

    private static void ulyxRaiseMovementDefault(String path, double oldDefault) {
        String marker = "ulyxspigot-migrations." + path.substring(path.indexOf('.') + 1);
        if (config.getBoolean(marker, false)) {
            return;
        }
        if (config.isSet(path) && Double.compare(config.getDouble(path), oldDefault) == 0) {
            config.set(path, Double.MAX_VALUE);
            String message = "Migrated " + path + " in spigot.yml from legacy default " + oldDefault + " to " + Double.MAX_VALUE
                + "; set " + path + ": " + oldDefault + " in spigot.yml and run /spigot reload (or restart) to restore it.";
            if (Bukkit.getServer() != null) {
                Bukkit.getLogger().info(message);
            } else {
                Logger.getLogger("SpigotConfig").info(message);
            }
        }
        config.set(marker, true);
    }

    private static void movedWronglyThreshold() {
        ulyxRaiseMovementDefault("settings.moved-wrongly-threshold", 0.0625D);
        movedWronglyThreshold = getDouble("settings.moved-wrongly-threshold", Double.MAX_VALUE);
    }

    private static void movedTooQuicklyMultiplier() {
        ulyxRaiseMovementDefault("settings.moved-too-quickly-multiplier", 10.0D);
        movedTooQuicklyMultiplier = getDouble("settings.moved-too-quickly-multiplier", Double.MAX_VALUE);
    }

    private static void attributeMaxes() {
        maxAbsorption = getDouble("settings.attribute.maxAbsorption.max", maxAbsorption);
        ((RangedAttribute)Attributes.MAX_ABSORPTION.value()).maxValue = maxAbsorption;
        maxHealth = getDouble("settings.attribute.maxHealth.max", maxHealth);
        ((RangedAttribute)Attributes.MAX_HEALTH.value()).maxValue = maxHealth;
        movementSpeed = getDouble("settings.attribute.movementSpeed.max", movementSpeed);
        ((RangedAttribute)Attributes.MOVEMENT_SPEED.value()).maxValue = movementSpeed;
        attackDamage = getDouble("settings.attribute.attackDamage.max", attackDamage);
        ((RangedAttribute)Attributes.ATTACK_DAMAGE.value()).maxValue = attackDamage;
    }

    private static void debug() {
        debug = getBoolean("settings.debug", false);
        if (debug && !LogManager.getRootLogger().isTraceEnabled()) {
            LoggerContext ctx = (LoggerContext)LogManager.getContext(false);
            Configuration conf = ctx.getConfiguration();
            conf.getLoggerConfig("").setLevel(org.apache.logging.log4j.Level.ALL);
            ctx.updateLoggers(conf);
        }

        if (LogManager.getRootLogger().isTraceEnabled()) {
            (Bukkit.getServer() != null ? Bukkit.getLogger() : Logger.getLogger("SpigotConfig")).info("Debug logging is enabled");
        }
    }

    private static void disabledAdvancements() {
        disableAdvancementSaving = getBoolean("advancements.disable-saving", false);
        disabledAdvancements = getList("advancements.disabled", List.of("minecraft:story/disabled"));
    }

    private static void logDeaths() {
        logVillagerDeaths = getBoolean("settings.log-villager-deaths", true);
        logNamedDeaths = getBoolean("settings.log-named-deaths", true);
    }

    private static void disablePlayerDataSaving() {
        disablePlayerDataSaving = getBoolean("players.disable-saving", false);
    }

    private static void belowZeroGenerationInExistingChunks() {
        belowZeroGenerationInExistingChunks = getBoolean("world-settings.default.below-zero-generation-in-existing-chunks", true);
    }
}
