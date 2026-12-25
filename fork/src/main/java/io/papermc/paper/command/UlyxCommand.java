package io.papermc.paper.command;

import gg.pufferfish.pufferfish.PufferfishConfig;
import java.text.DecimalFormat;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.framework.qual.DefaultQualifier;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncWorldTicking;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncWorldTicking.WindowMspt;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncWorldTicking.WorldMsptSnapshot;

@DefaultQualifier(NonNull.class)
public final class UlyxCommand extends Command {
   private static final String BASE_PERMISSION = "bukkit.command.ulyx";
   private static final ThreadLocal<DecimalFormat> ONE_DECIMAL = ThreadLocal.withInitial(() -> new DecimalFormat("0.0"));

   public UlyxCommand(String name) {
      super(name);
      this.description = "UlyxSpigot related commands";
      this.usageMessage = "/ulyx <reload|mspt [world]>";
      this.setAliases(List.of("ulyxspigot"));
      this.setPermission("bukkit.command.ulyx");
      PluginManager pluginManager = Bukkit.getServer().getPluginManager();
      if (pluginManager.getPermission("bukkit.command.ulyx") == null) {
         pluginManager.addPermission(new Permission("bukkit.command.ulyx", PermissionDefault.OP));
      }

      if (pluginManager.getPermission("bukkit.command.ulyx.reload") == null) {
         pluginManager.addPermission(new Permission("bukkit.command.ulyx.reload", PermissionDefault.OP));
      }

      if (pluginManager.getPermission("bukkit.command.ulyx.mspt") == null) {
         pluginManager.addPermission(new Permission("bukkit.command.ulyx.mspt", PermissionDefault.OP));
      }
   }

   public List<String> tabComplete(CommandSender sender, String alias, String[] args, Location location) throws IllegalArgumentException {
      if (args.length == 1) {
         return CommandUtil.getListMatchingLast(sender, args, List.of("reload", "mspt"));
      } else {
         return args.length == 2 && args[0].equalsIgnoreCase("mspt") ? CommandUtil.getListMatchingLast(sender, args, List.of("world")) : List.of();
      }
   }

   public boolean execute(CommandSender sender, String commandLabel, String[] args) {
      if (!this.testPermission(sender)) {
         return true;
      } else if (args.length >= 1 && args.length <= 2) {
         String subcommand = args[0].toLowerCase(Locale.ROOT);
         if (subcommand.equals("reload")) {
            if (args.length != 1) {
               sender.sendMessage(Component.text("Usage: " + this.usageMessage, NamedTextColor.RED));
               return false;
            } else if (!sender.hasPermission("bukkit.command.ulyx.reload") && !sender.hasPermission("bukkit.command.ulyx")) {
               sender.sendMessage(Bukkit.permissionMessage());
               return true;
            } else {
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
               } catch (Throwable var6) {
                  sender.sendMessage(Component.text("[UlyxSpigot] Reload failed. Check console for details.", NamedTextColor.RED));
                  Bukkit.getLogger().severe("[UlyxSpigot] Failed to reload config via /ulyx reload: " + var6.getMessage());
                  var6.printStackTrace();
               }

               return true;
            }
         } else if (!subcommand.equals("mspt")) {
            sender.sendMessage(Component.text("Usage: " + this.usageMessage, NamedTextColor.RED));
            return false;
         } else if (!sender.hasPermission("bukkit.command.ulyx.mspt")
            && !sender.hasPermission("bukkit.command.mspt")
            && !sender.hasPermission("bukkit.command.ulyx")) {
            sender.sendMessage(Bukkit.permissionMessage());
            return true;
         } else if (args.length == 1) {
            MSPTCommand.sendMsptMessage(sender);
            return true;
         } else if (args[1].equalsIgnoreCase("world")) {
            sendWorldMsptMessage(sender);
            return true;
         } else {
            sender.sendMessage(Component.text("Usage: " + this.usageMessage, NamedTextColor.RED));
            return false;
         }
      } else {
         sender.sendMessage(Component.text("Usage: " + this.usageMessage, NamedTextColor.RED));
         return false;
      }
   }

   private static void sendWorldMsptMessage(CommandSender sender) {
      if (UlyxConfig.isAsyncWorldTickingEnabled() && UlyxAsyncWorldTicking.isEnabled()) {
         List<WorldMsptSnapshot> snapshots = UlyxAsyncWorldTicking.getWorldMsptSnapshots();
         if (snapshots.isEmpty()) {
            sender.sendMessage("[UlyxSpigot] No per-world MSPT data yet. Wait a few seconds and run again.");
         } else {
            sender.sendMessage("[UlyxSpigot] Per-world MSPT (avg/min/max):");

            for (WorldMsptSnapshot snapshot : snapshots) {
               sender.sendMessage(
                  " - "
                     + snapshot.worldKey()
                     + " | 5s "
                     + formatWindow(snapshot.window5s())
                     + " | 10s "
                     + formatWindow(snapshot.window10s())
                     + " | 1m "
                     + formatWindow(snapshot.window1m())
               );
            }
         }
      } else {
          sender.sendMessage("[UlyxSpigot] Per-world MSPT collection is disabled. Enable performance.collect-world-mspt and run /ulyx reload.");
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
