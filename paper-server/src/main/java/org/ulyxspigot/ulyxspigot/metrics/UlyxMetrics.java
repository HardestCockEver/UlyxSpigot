package org.ulyxspigot.ulyxspigot.metrics;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bstats.MetricsBase;
import org.bstats.charts.SimplePie;
import org.bstats.json.JsonObjectBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

/**
 * bStats wrapper for the server itself (service {@value #SERVICE_ID}).
 * Construction and submission happen on bStats' own daemon scheduler; no
 * Bukkit scheduler or tick-thread work is involved.
 */
public final class UlyxMetrics {
   public static final int SERVICE_ID = 36282;
   public static final String TEST_PROPERTY = "ulyxspigot.metrics.test";

   // Keep in sync with the fixed VERSION file for this milestone.
   private static final String FALLBACK_VERSION = "0.1.0";
   private static final Object LOCK = new Object();
   private static volatile MetricsBase metrics;
   private static volatile boolean running;

   private UlyxMetrics() {
   }

   public static boolean isTestMode() {
      return Boolean.getBoolean(TEST_PROPERTY);
   }

   public static boolean resolveEnabled(boolean ulyxEnabled, boolean bStatsEnabled, boolean testMode) {
      return !testMode && ulyxEnabled && bStatsEnabled;
   }

   public static File bStatsConfigFile() {
      return new File(new File("plugins", "bStats"), "config.yml");
   }

   public static boolean isRunning() {
      return running && metrics != null;
   }

   public static void start() {
      synchronized (LOCK) {
         if (running || metrics != null || isTestMode()) {
            return;
         }

         Server server = Bukkit.getServer();
         if (server == null || !UlyxConfig.isMetricsEnabled()) {
            return;
         }

         Logger logger = logger(server);
         try {
            YamlConfiguration bStatsConfig = loadOrCreateConfig(bStatsConfigFile(), true);
            boolean globalEnabled = bStatsConfig.getBoolean("enabled", true);
            if (!resolveEnabled(true, globalEnabled, false)) {
               return;
            }

            String serverUuid = bStatsConfig.getString("serverUuid");
            if (serverUuid == null || serverUuid.isBlank()) {
               logger.warning("[UlyxSpigot] bStats server UUID is missing; metrics remain disabled");
               return;
            }

            boolean logErrors = bStatsConfig.getBoolean("logFailedRequests", false);
            boolean logSentData = bStatsConfig.getBoolean("logSentData", false);
            boolean logResponseStatusText = bStatsConfig.getBoolean("logResponseStatusText", false);

            // A null submit-task consumer keeps chart collection and platform
            // data assembly on bStats' daemon thread instead of the tick thread.
            MetricsBase created = new MetricsBase(
               "bukkit",
               serverUuid,
               SERVICE_ID,
               true,
               builder -> appendPlatformData(builder, server),
               UlyxMetrics::appendServiceData,
               null,
               () -> metrics != null && UlyxConfig.isMetricsEnabled(),
               (message, error) -> logger.log(Level.WARNING, message, error),
               logger::info,
               logErrors,
               logSentData,
               logResponseStatusText,
               true
            );
            metrics = created;
            running = true;
            created.addCustomChart(new SimplePie("minecraft_version", () -> minecraftVersion(server)));
            created.addCustomChart(new SimplePie("server_online_mode", () -> server.getOnlineMode() ? "online" : "offline"));
         } catch (Throwable err) {
            metrics = null;
            running = false;
            logger.log(Level.WARNING, "[UlyxSpigot] bStats metrics could not start and remain disabled", err);
         }
      }
   }

   public static void shutdown() {
      MetricsBase toStop;
      synchronized (LOCK) {
         toStop = metrics;
         metrics = null;
         running = false;
      }
      if (toStop != null) {
         try {
            toStop.shutdown();
         } catch (Throwable err) {
            try {
               logger(Bukkit.getServer()).log(Level.WARNING, "[UlyxSpigot] bStats metrics shutdown failed", err);
            } catch (Throwable ignored) {
               // Shutdown must never block or fail server stopping.
            }
         }
      }
   }

   /**
    * Loads the shared bStats config, creating it with defaults only when a
    * value is missing. Existing values (notably {@code enabled: false}) are
    * preserved.
    */
   public static YamlConfiguration loadOrCreateConfig(File file, boolean defaultEnabled) throws IOException {
      File parent = file.getParentFile();
      if (parent != null && !parent.exists()) {
         Files.createDirectories(parent.toPath());
      }

      boolean existed = Files.isRegularFile(file.toPath());
      YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
      boolean changed = false;

      if (!config.isSet("enabled")) {
         config.set("enabled", defaultEnabled);
         changed = true;
      }
      String serverUuid = config.getString("serverUuid");
      if (serverUuid == null || serverUuid.isBlank()) {
         config.set("serverUuid", UUID.randomUUID().toString());
         changed = true;
      }
      if (!config.isSet("logFailedRequests")) {
         config.set("logFailedRequests", false);
         changed = true;
      }
      if (!config.isSet("logSentData")) {
         config.set("logSentData", false);
         changed = true;
      }
      if (!config.isSet("logResponseStatusText")) {
         config.set("logResponseStatusText", false);
         changed = true;
      }

      if (!existed || changed) {
         if (!existed) {
            config.options().header(
               "bStats (https://bStats.org) collects some basic information for server owners, like\n"
                  + "how many people use this server software and their player count. Data is anonymous,\n"
                  + "sent every 30 minutes from a background thread, and can be turned off here or with\n"
                  + "metrics.enabled: false in ulyxspigot/ulyxspigot.yml.\n"
                  + "Learn more here: https://bstats.org/docs/server-owners"
            );
         }
         config.save(file);
      }
      return config;
   }

   private static void appendPlatformData(JsonObjectBuilder builder, Server server) {
      builder.appendField("playerAmount", server.getOnlinePlayers().size());
      builder.appendField("onlineMode", server.getOnlineMode() ? 1 : 0);
      builder.appendField("bukkitVersion", valueOrUnknown(server.getVersion()));
      builder.appendField("bukkitName", valueOrUnknown(server.getName()));
      builder.appendField("javaVersion", valueOrUnknown(System.getProperty("java.version")));
      builder.appendField("osName", valueOrUnknown(System.getProperty("os.name")));
      builder.appendField("osArch", valueOrUnknown(System.getProperty("os.arch")));
      builder.appendField("osVersion", valueOrUnknown(System.getProperty("os.version")));
      builder.appendField("coreCount", Runtime.getRuntime().availableProcessors());
   }

   private static void appendServiceData(JsonObjectBuilder builder) {
      builder.appendField("pluginVersion", serviceVersion());
   }

   private static String minecraftVersion(Server server) {
      String version = server.getBukkitVersion();
      if (version == null || version.isBlank()) {
         return "unknown";
      }
      int dash = version.indexOf('-');
      return dash > 0 ? version.substring(0, dash) : version;
   }

   private static String serviceVersion() {
      Package pkg = UlyxMetrics.class.getPackage();
      String version = pkg == null ? null : pkg.getImplementationVersion();
      return version == null || version.isBlank() ? FALLBACK_VERSION : version;
   }

   private static String valueOrUnknown(String value) {
      return value == null || value.isBlank() ? "unknown" : value;
   }

   private static Logger logger(Server server) {
      return server != null ? server.getLogger() : Logger.getLogger("UlyxSpigot");
   }
}
