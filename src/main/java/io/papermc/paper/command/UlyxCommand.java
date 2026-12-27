package io.papermc.paper.command;

import gg.pufferfish.pufferfish.PufferfishConfig;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.checkerframework.framework.qual.DefaultQualifier;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.antixray.MiningPatternAlerts;
import org.ulyxspigot.ulyxspigot.antixray.MiningPatternAlerts.PlayerMiningSnapshot;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncWorldTicking;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncWorldTicking.WindowMspt;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncWorldTicking.WorldMsptSnapshot;

@DefaultQualifier(NonNull.class)
public final class UlyxCommand extends Command {
   private static final String BASE_PERMISSION = "bukkit.command.ulyx";
   private static final String RELOAD_PERMISSION = "bukkit.command.ulyx.reload";
   private static final String MSPT_PERMISSION = "bukkit.command.ulyx.mspt";
   private static final String ANTIXRAY_PERMISSION = "bukkit.command.ulyx.antixray";
   private static final String ANTIXRAY_USAGE = "/ulyx antixray [status|inspect <player>|reset <player>]";
   private static final ThreadLocal<DecimalFormat> ONE_DECIMAL = ThreadLocal.withInitial(() -> new DecimalFormat("0.0"));

   public UlyxCommand(String name) {
      super(name);
      this.description = "UlyxSpigot related commands";
      this.usageMessage = "/ulyx <reload|mspt [world]|antixray [status|inspect <player>|reset <player>]>";
      this.setAliases(List.of("ulyxspigot"));
      this.setPermission(
         BASE_PERMISSION
            + ";"
            + RELOAD_PERMISSION
            + ";"
            + MSPT_PERMISSION
            + ";"
            + ANTIXRAY_PERMISSION
            + ";"
            + MiningPatternAlerts.NOTIFY_PERMISSION
      );
      Server server = Bukkit.getServer();
      if (server != null) {
         PluginManager pluginManager = server.getPluginManager();
         registerPermissionIfAbsent(pluginManager, BASE_PERMISSION, PermissionDefault.OP);
         registerPermissionIfAbsent(pluginManager, RELOAD_PERMISSION, PermissionDefault.OP);
         registerPermissionIfAbsent(pluginManager, MSPT_PERMISSION, PermissionDefault.OP);
         registerPermissionIfAbsent(pluginManager, ANTIXRAY_PERMISSION, PermissionDefault.OP);
         registerPermissionIfAbsent(pluginManager, MiningPatternAlerts.NOTIFY_PERMISSION, PermissionDefault.OP);
         registerPermissionIfAbsent(pluginManager, MiningPatternAlerts.BYPASS_PERMISSION, PermissionDefault.FALSE);
      }
   }

   private static void registerPermissionIfAbsent(PluginManager pluginManager, String node, PermissionDefault defaultValue) {
      if (pluginManager.getPermission(node) == null) {
         pluginManager.addPermission(new Permission(node, defaultValue));
      }
   }

   @Override
   public List<String> tabComplete(CommandSender sender, String alias, String[] args, @Nullable Location location) throws IllegalArgumentException {
      if (sender == null || args == null || args.length == 0 || !this.testPermissionSilent(sender)) {
         return List.of();
      }
      if (args.length == 1) {
         List<String> roots = new ArrayList<>(3);
         if (canUseReload(sender)) {
            roots.add("reload");
         }
         if (canUseMspt(sender)) {
            roots.add("mspt");
         }
         if (canUseAntiXray(sender)) {
            roots.add("antixray");
         }
         return filterMatching(args[0], roots);
      }
      if (args.length == 2) {
         if (args[0].equalsIgnoreCase("mspt") && canUseMspt(sender)) {
            return filterMatching(args[1], List.of("world"));
         }
         if (args[0].equalsIgnoreCase("antixray") && canUseAntiXray(sender)) {
            return filterMatching(args[1], List.of("status", "inspect", "reset"));
         }
         return List.of();
      }
      if (args.length == 3
         && args[0].equalsIgnoreCase("antixray")
         && (args[1].equalsIgnoreCase("inspect") || args[1].equalsIgnoreCase("reset"))
         && canUseAntiXray(sender)) {
         return filterMatching(args[2], collectCandidatePlayerNames());
      }
      return List.of();
   }

   private static List<String> filterMatching(String token, Collection<String> candidates) {
      if (candidates.isEmpty()) {
         return List.of();
      }
      String query = token == null ? "" : token;
      List<String> matches = new ArrayList<>();
      for (String candidate : candidates) {
         if (candidate != null && CommandUtil.matches(query, candidate)) {
            matches.add(candidate);
         }
      }
      return matches;
   }

   private static Collection<String> collectCandidatePlayerNames() {
      Set<String> names = new LinkedHashSet<>();
      Server server = Bukkit.getServer();
      if (server != null) {
         for (Player online : server.getOnlinePlayers()) {
            if (online != null && online.getName() != null && !online.getName().isBlank()) {
               names.add(online.getName());
            }
         }
      }
      names.addAll(MiningPatternAlerts.trackedPlayerNames());
      return names;
   }

   private static boolean canUseReload(CommandSender sender) {
      return sender.hasPermission(RELOAD_PERMISSION) || sender.hasPermission(BASE_PERMISSION);
   }

   private static boolean canUseMspt(CommandSender sender) {
      return sender.hasPermission(MSPT_PERMISSION)
         || sender.hasPermission("bukkit.command.mspt")
         || sender.hasPermission(BASE_PERMISSION);
   }

   private static boolean canUseAntiXray(CommandSender sender) {
      return sender.hasPermission(ANTIXRAY_PERMISSION)
         || sender.hasPermission(MiningPatternAlerts.NOTIFY_PERMISSION)
         || sender.hasPermission(BASE_PERMISSION);
   }

   private static void sendNoPermission(CommandSender sender) {
      Server server = Bukkit.getServer();
      if (server != null) {
         sender.sendMessage(Bukkit.permissionMessage());
      } else {
         sender.sendMessage(Component.text("I'm sorry, but you do not have permission to perform this command.", NamedTextColor.RED));
      }
   }

   @Override
   public boolean execute(CommandSender sender, String commandLabel, String[] args) {
      if (!this.testPermissionSilent(sender)) {
         sendNoPermission(sender);
         return true;
      }
      if (args == null || args.length == 0) {
         sender.sendMessage(Component.text("Usage: " + this.usageMessage, NamedTextColor.RED));
         return false;
      }

      String subcommand = args[0].toLowerCase(Locale.ROOT);
      return switch (subcommand) {
         case "reload" -> this.executeReload(sender, args);
         case "mspt" -> this.executeMspt(sender, args);
         case "antixray" -> this.executeAntiXray(sender, args);
         default -> {
            sender.sendMessage(Component.text("Usage: " + this.usageMessage, NamedTextColor.RED));
            yield false;
         }
      };
   }

   private boolean executeReload(CommandSender sender, String[] args) {
      if (args.length != 1) {
         sender.sendMessage(Component.text("Usage: " + this.usageMessage, NamedTextColor.RED));
         return false;
      }
      if (!canUseReload(sender)) {
         sendNoPermission(sender);
         return true;
      }
      try {
         List<String> blockedOptions = UlyxConfig.getReloadBlockedOptionsFromFile();
         if (!blockedOptions.isEmpty()) {
            sender.sendMessage(
               Component.text(
                  "[UlyxSpigot] Reload blocked. These options require restart while enabled: " + String.join(", ", blockedOptions), NamedTextColor.RED
               )
            );
            sender.sendMessage(Component.text("[UlyxSpigot] Set them to false then run /ulyx reload, or restart the server.", NamedTextColor.RED));
            return true;
         }

         UlyxConfig.reload();
         PufferfishConfig.reload();
         sender.sendMessage(Component.text("[UlyxSpigot] Reloaded ulyxspigot/ulyxspigot.yml and pufferfish.yml", NamedTextColor.GREEN));
      } catch (Throwable ex) {
         sender.sendMessage(Component.text("[UlyxSpigot] Reload failed. Check console for details.", NamedTextColor.RED));
         if (Bukkit.getServer() != null) {
            Bukkit.getLogger().severe("[UlyxSpigot] Failed to reload config via /ulyx reload: " + ex.getMessage());
         }
         ex.printStackTrace();
      }
      return true;
   }

   private boolean executeMspt(CommandSender sender, String[] args) {
      if (args.length > 2) {
         sender.sendMessage(Component.text("Usage: " + this.usageMessage, NamedTextColor.RED));
         return false;
      }
      if (!canUseMspt(sender)) {
         sendNoPermission(sender);
         return true;
      }
      if (args.length == 1) {
         PaperMSPTCommand.sendMsptMessage(sender);
         return true;
      }
      if (args[1].equalsIgnoreCase("world")) {
         sendWorldMsptMessage(sender);
         return true;
      }
      sender.sendMessage(Component.text("Usage: " + this.usageMessage, NamedTextColor.RED));
      return false;
   }

   private boolean executeAntiXray(CommandSender sender, String[] args) {
      if (!canUseAntiXray(sender)) {
         sendNoPermission(sender);
         return true;
      }
      if (args.length == 1 || (args.length == 2 && args[1].equalsIgnoreCase("status"))) {
         sendAntiXrayStatus(sender);
         return true;
      }
      if (args.length == 3 && args[1].equalsIgnoreCase("inspect")) {
         sendAntiXrayInspect(sender, args[2]);
         return true;
      }
      if (args.length == 3 && args[1].equalsIgnoreCase("reset")) {
         sendAntiXrayReset(sender, args[2]);
         return true;
      }
      sender.sendMessage(Component.text("Usage: " + ANTIXRAY_USAGE, NamedTextColor.RED));
      return false;
   }

   private static void sendAntiXrayStatus(CommandSender sender) {
      UlyxConfig.MiningAlertsPolicy policy = UlyxConfig.miningAlertsPolicy();
      Component stateBadge = policy.enabled()
         ? Component.text("ENABLED", NamedTextColor.GREEN, TextDecoration.BOLD)
         : Component.text("DISABLED", NamedTextColor.RED, TextDecoration.BOLD);

      sender.sendMessage(
         Component.text()
            .append(Component.text("[UlyxSpigot] ", NamedTextColor.GOLD))
            .append(Component.text("Anti-Xray Mining Alerts: ", NamedTextColor.YELLOW))
            .append(stateBadge)
            .build()
      );
      sender.sendMessage(
         Component.text()
            .append(Component.text(" - Policy: ", NamedTextColor.GRAY))
            .append(Component.text("window=" + policy.windowSeconds() + "s", NamedTextColor.WHITE))
            .append(Component.text(", min-stone=" + policy.minStoneBlocks(), NamedTextColor.WHITE))
            .append(
               Component.text(
                  String.format(Locale.ROOT, ", threshold=%.1f%%, buried-weight=%.1fx, cooldown=%ds",
                     policy.oreRatioThreshold() * 100.0,
                     policy.buriedVeinWeight(),
                     policy.alertCooldownSeconds()
                  ),
                  NamedTextColor.WHITE
               )
            )
            .build()
      );
      sender.sendMessage(
         Component.text()
            .append(Component.text(" - Runtime: ", NamedTextColor.GRAY))
            .append(Component.text(MiningPatternAlerts.trackedPlayerCount() + " tracked player(s)", NamedTextColor.AQUA))
            .append(Component.text(", ", NamedTextColor.GRAY))
            .append(Component.text(MiningPatternAlerts.totalAlertsTriggered() + " alert(s) triggered", NamedTextColor.GOLD))
            .build()
      );
   }

   private record ResolvedTarget(UUID uuid, String displayName, boolean online) {
   }

   private static @Nullable ResolvedTarget resolvePlayerTarget(@Nullable String input) {
      if (input == null || input.isBlank()) {
         return null;
      }
      String trimmed = input.trim();
      Server server = Bukkit.getServer();
      if (server != null) {
         Player exact = server.getPlayerExact(trimmed);
         if (exact != null) {
            return new ResolvedTarget(exact.getUniqueId(), exact.getName(), true);
         }
      }

      UUID trackedId = MiningPatternAlerts.findTrackedUuidByName(trimmed);
      if (trackedId != null) {
         PlayerMiningSnapshot snap = MiningPatternAlerts.inspect(trackedId, UlyxConfig.miningAlertsPolicy(), System.nanoTime());
         String displayName = snap != null ? snap.playerName() : trimmed;
         return new ResolvedTarget(trackedId, displayName, false);
      }

      if (server != null) {
         OfflinePlayer cached = server.getOfflinePlayerIfCached(trimmed);
         if (cached != null) {
            String name = cached.getName() != null ? cached.getName() : trimmed;
            return new ResolvedTarget(cached.getUniqueId(), name, cached.isOnline());
         }
      }

      try {
         UUID parsed = UUID.fromString(trimmed);
         return new ResolvedTarget(parsed, trimmed, false);
      } catch (IllegalArgumentException ignored) {
         return null;
      }
   }

   private static void sendAntiXrayInspect(CommandSender sender, String targetArg) {
      if (targetArg == null || targetArg.isBlank()) {
         sender.sendMessage(Component.text("Usage: " + ANTIXRAY_USAGE, NamedTextColor.RED));
         return;
      }
      ResolvedTarget target = resolvePlayerTarget(targetArg);
      if (target == null) {
         sender.sendMessage(
            Component.text()
               .append(Component.text("[UlyxSpigot] ", NamedTextColor.GOLD))
               .append(Component.text("Player '" + targetArg + "' is offline or has no recorded mining activity.", NamedTextColor.YELLOW))
               .build()
         );
         return;
      }

      UlyxConfig.MiningAlertsPolicy policy = UlyxConfig.miningAlertsPolicy();
      PlayerMiningSnapshot snapshot = MiningPatternAlerts.inspect(target.uuid(), policy, System.nanoTime());
      if (snapshot == null || (snapshot.sampledBlocks() == 0 && snapshot.rawOreBlocks() == 0 && snapshot.alertsTriggered() == 0)) {
         sender.sendMessage(
            Component.text()
               .append(Component.text("[UlyxSpigot] ", NamedTextColor.GOLD))
               .append(Component.text("No underground mining activity recorded for ", NamedTextColor.GRAY))
               .append(Component.text(target.displayName(), NamedTextColor.YELLOW))
               .append(Component.text(" in the last " + policy.windowSeconds() + "s.", NamedTextColor.GRAY))
               .build()
         );
         return;
      }

      String ratioPct = String.format(Locale.ROOT, "%.1f%%", snapshot.weightedRatio() * 100.0);
      String thresholdPct = String.format(Locale.ROOT, "%.1f%%", policy.oreRatioThreshold() * 100.0);
      NamedTextColor ratioColor = snapshot.weightedRatio() >= policy.oreRatioThreshold() ? NamedTextColor.RED : NamedTextColor.GREEN;

      sender.sendMessage(
         Component.text()
            .append(Component.text("[UlyxSpigot] ", NamedTextColor.GOLD))
            .append(Component.text("Mining Window Inspect: ", NamedTextColor.YELLOW))
            .append(Component.text(snapshot.playerName(), NamedTextColor.AQUA))
            .append(Component.text(" (" + snapshot.windowSeconds() + "s window)", NamedTextColor.GRAY))
            .build()
      );
      sender.sendMessage(
         Component.text()
            .append(Component.text(" - Blocks: ", NamedTextColor.GRAY))
            .append(Component.text(snapshot.stoneBlocks() + " base", NamedTextColor.WHITE))
            .append(Component.text(", ", NamedTextColor.GRAY))
            .append(Component.text(snapshot.rawOreBlocks() + " raw ore", NamedTextColor.WHITE))
            .append(Component.text(" | Veins: ", NamedTextColor.GRAY))
            .append(Component.text(snapshot.veinsFound() + " total", NamedTextColor.GOLD))
            .append(Component.text(" (" + snapshot.buriedVeins() + " buried)", NamedTextColor.RED))
            .build()
      );
      sender.sendMessage(
         Component.text()
            .append(Component.text(" - Weighted Ratio: ", NamedTextColor.GRAY))
            .append(Component.text(ratioPct, ratioColor))
            .append(Component.text(" / threshold " + thresholdPct, NamedTextColor.DARK_GRAY))
            .append(Component.text(" | Alerts: ", NamedTextColor.GRAY))
            .append(Component.text(String.valueOf(snapshot.alertsTriggered()), NamedTextColor.GOLD))
            .append(
               Component.text(
                  snapshot.cooldownRemainingSeconds() > 0 ? " (cooldown " + snapshot.cooldownRemainingSeconds() + "s)" : "",
                  NamedTextColor.GRAY
               )
            )
            .build()
      );
      if (snapshot.lastWorld() != null && snapshot.lastBlockId() != null) {
         String tpCmd = "/tp " + snapshot.lastX() + " " + snapshot.lastY() + " " + snapshot.lastZ();
         sender.sendMessage(
            Component.text()
               .append(Component.text(" - Latest Vein: ", NamedTextColor.GRAY))
               .append(Component.text(snapshot.lastBlockId(), NamedTextColor.AQUA))
               .append(Component.text(" in " + snapshot.lastWorld() + " @ ", NamedTextColor.GRAY))
               .append(
                  Component.text(snapshot.lastX() + ", " + snapshot.lastY() + ", " + snapshot.lastZ() + " [TP]", NamedTextColor.AQUA)
                     .clickEvent(ClickEvent.suggestCommand(tpCmd))
               )
               .build()
         );
      }
   }

   private static void sendAntiXrayReset(CommandSender sender, String targetArg) {
      if (targetArg == null || targetArg.isBlank()) {
         sender.sendMessage(Component.text("Usage: " + ANTIXRAY_USAGE, NamedTextColor.RED));
         return;
      }
      ResolvedTarget target = resolvePlayerTarget(targetArg);
      if (target != null && MiningPatternAlerts.reset(target.uuid())) {
         sender.sendMessage(
            Component.text()
               .append(Component.text("[UlyxSpigot] ", NamedTextColor.GOLD))
               .append(Component.text("Cleared anti-xray mining window for ", NamedTextColor.GREEN))
               .append(Component.text(target.displayName(), NamedTextColor.YELLOW))
               .append(Component.text(".", NamedTextColor.GREEN))
               .build()
         );
      } else {
         String label = target != null ? target.displayName() : targetArg.trim();
         sender.sendMessage(
            Component.text()
               .append(Component.text("[UlyxSpigot] ", NamedTextColor.GOLD))
               .append(Component.text("No active anti-xray mining data to reset for '" + label + "'.", NamedTextColor.YELLOW))
               .build()
         );
      }
   }

   private static void sendWorldMsptMessage(CommandSender sender) {
      org.ulyxspigot.ulyxspigot.async.UlyxParallelWorldTicker.StatusSnapshot pwt =
         org.ulyxspigot.ulyxspigot.async.UlyxParallelWorldTicker.statusSnapshot();
      Component pwtBadge = pwt.enabled()
         ? Component.text("ENABLED", NamedTextColor.GREEN, TextDecoration.BOLD)
         : Component.text("DISABLED", NamedTextColor.RED, TextDecoration.BOLD);
      sender.sendMessage(
         Component.text()
            .append(Component.text("[UlyxSpigot] ", NamedTextColor.GOLD))
            .append(Component.text("Parallel World Ticking: ", NamedTextColor.YELLOW))
            .append(pwtBadge)
            .append(
               Component.text(
                  String.format(
                     Locale.ROOT,
                     " (pool=%d, parallelTicks=%d, seqTicks=%d, barrierOps=%d, lastBarrier=%.1fus)",
                     pwt.activePoolSize(),
                     pwt.parallelTicks(),
                     pwt.sequentialFallbackTicks(),
                     pwt.barrierOpsDrained(),
                     pwt.lastBarrierMicros()
                  ),
                  NamedTextColor.GRAY
               )
            )
            .build()
      );
      if (UlyxConfig.isAsyncWorldTickingEnabled() && UlyxAsyncWorldTicking.isEnabled()) {
         List<WorldMsptSnapshot> snapshots = UlyxAsyncWorldTicking.getWorldMsptSnapshots();
         if (snapshots.isEmpty()) {
            sender.sendMessage(Component.text("[UlyxSpigot] No per-world MSPT data yet. Wait a few seconds and run again.", NamedTextColor.YELLOW));
         } else {
            sender.sendMessage(Component.text("[UlyxSpigot] Per-world MSPT (avg/min/max):", NamedTextColor.GOLD));

            for (WorldMsptSnapshot snapshot : snapshots) {
               sender.sendMessage(
                  Component.text(
                     " - "
                        + snapshot.worldKey()
                        + " | 5s "
                        + formatWindow(snapshot.window5s())
                        + " | 10s "
                        + formatWindow(snapshot.window10s())
                        + " | 1m "
                        + formatWindow(snapshot.window1m()),
                     NamedTextColor.WHITE
                  )
               );
            }
         }
      } else {
         sender.sendMessage(
            Component.text("[UlyxSpigot] Per-world MSPT collection is disabled. Enable performance.collect-world-mspt and run /ulyx reload.", NamedTextColor.YELLOW)
         );
      }
   }

   private static String formatWindow(WindowMspt window) {
      return window.samples() <= 0
         ? "n/a"
         : ONE_DECIMAL.get().format(window.avgMspt())
            + "/"
            + ONE_DECIMAL.get().format(window.minMspt())
            + "/"
            + ONE_DECIMAL.get().format(window.maxMspt())
            + " (n="
            + window.samples()
            + ")";
   }
}
