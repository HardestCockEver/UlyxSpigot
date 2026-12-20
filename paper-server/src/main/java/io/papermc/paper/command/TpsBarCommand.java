package io.papermc.paper.command;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.framework.qual.DefaultQualifier;

@DefaultQualifier(NonNull.class)
public final class TpsBarCommand extends Command {
    private static final String BASE_PERMISSION = "bukkit.command.tpsbar";
    private static final String OTHERS_PERMISSION = "bukkit.command.tpsbar.others";

    public TpsBarCommand(String name) {
        super(name);
        this.description = "Shows TPS, MSPT and ping in a live boss bar";
        this.usageMessage = "/tpsbar [on|off|toggle] [player]";
        this.setPermission("bukkit.command.tpsbar");
        PluginManager pluginManager = Bukkit.getServer().getPluginManager();
        if (pluginManager.getPermission("bukkit.command.tpsbar") == null) {
            pluginManager.addPermission(new Permission("bukkit.command.tpsbar", PermissionDefault.OP));
        }

        if (pluginManager.getPermission("bukkit.command.tpsbar.others") == null) {
            pluginManager.addPermission(new Permission("bukkit.command.tpsbar.others", PermissionDefault.OP));
        }
    }

    public List<String> tabComplete(CommandSender sender, String alias, String[] args, Location location) throws IllegalArgumentException {
        List<String> suggestions = new ArrayList<>();
        if (args.length == 1) {
            addModeSuggestions(args[0], suggestions);
            if (sender.hasPermission("bukkit.command.tpsbar.others")) {
                addPlayerSuggestions(args[0], suggestions);
            }

            return suggestions;
        } else if (args.length == 2 && isMode(args[0]) && sender.hasPermission("bukkit.command.tpsbar.others")) {
            addPlayerSuggestions(args[1], suggestions);
            return suggestions;
        } else if (args.length == 2 && !isMode(args[0])) {
            addModeSuggestions(args[1], suggestions);
            return suggestions;
        } else {
            return List.of();
        }
    }

    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        if (!this.testPermission(sender)) {
            return true;
        } else if (args.length > 2) {
            sender.sendMessage("Usage: " + this.usageMessage);
            return false;
        } else {
            TpsBarCommand.Mode mode = TpsBarCommand.Mode.TOGGLE;
            Player target = null;
            if (args.length == 1) {
                if (isMode(args[0])) {
                    mode = parseMode(args[0]);
                } else {
                    target = findPlayer(args[0]);
                    if (target == null) {
                        sender.sendMessage("[UlyxSpigot] Player not found: " + args[0]);
                        return true;
                    }
                }
            } else if (args.length == 2) {
                if (isMode(args[0])) {
                    mode = parseMode(args[0]);
                    target = findPlayer(args[1]);
                    if (target == null) {
                        sender.sendMessage("[UlyxSpigot] Player not found: " + args[1]);
                        return true;
                    }
                } else {
                    if (!isMode(args[1])) {
                        sender.sendMessage("Usage: " + this.usageMessage);
                        return false;
                    }

                    mode = parseMode(args[1]);
                    target = findPlayer(args[0]);
                    if (target == null) {
                        sender.sendMessage("[UlyxSpigot] Player not found: " + args[0]);
                        return true;
                    }
                }
            }

            if (target == null) {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("[UlyxSpigot] Console must specify a player.");
                    sender.sendMessage("Usage: " + this.usageMessage);
                    return true;
                }

                target = player;
            }

            if (!(sender instanceof Player senderPlayer && senderPlayer.getUniqueId().equals(target.getUniqueId()))
                && !sender.hasPermission("bukkit.command.tpsbar.others")) {
                sender.sendMessage(Bukkit.permissionMessage());
                return true;
            } else {
                boolean currentlyEnabled = TpsBarCommand.TpsBarService.isEnabled(target.getUniqueId());

                boolean newState = switch (mode) {
                    case ON -> true;
                    case OFF -> false;
                    case TOGGLE -> !currentlyEnabled;
                };
                TpsBarCommand.TpsBarService.setEnabled(target, newState);
                if (sender.equals(target)) {
                    sender.sendMessage("[UlyxSpigot] TPS bar " + (newState ? "enabled" : "disabled") + ".");
                } else {
                    sender.sendMessage("[UlyxSpigot] TPS bar " + (newState ? "enabled" : "disabled") + " for " + target.getName() + ".");
                    target.sendMessage("[UlyxSpigot] TPS bar " + (newState ? "enabled" : "disabled") + " by " + sender.getName() + ".");
                }

                return true;
            }
        }
    }

    private static Player findPlayer(String input) {
        Player player = Bukkit.getPlayerExact(input);
        if (player == null) {
            player = Bukkit.getPlayer(input);
        }

        return player;
    }

    private static boolean isMode(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        return lower.equals("on") || lower.equals("off") || lower.equals("toggle");
    }

    private static TpsBarCommand.Mode parseMode(String value) {
        String var1 = value.toLowerCase(Locale.ROOT);

        return switch (var1) {
            case "on" -> TpsBarCommand.Mode.ON;
            case "off" -> TpsBarCommand.Mode.OFF;
            default -> TpsBarCommand.Mode.TOGGLE;
        };
    }

    private static void addModeSuggestions(String input, List<String> suggestions) {
        if (CommandUtil.matches(input, "on")) {
            suggestions.add("on");
        }

        if (CommandUtil.matches(input, "off")) {
            suggestions.add("off");
        }

        if (CommandUtil.matches(input, "toggle")) {
            suggestions.add("toggle");
        }
    }

    private static void addPlayerSuggestions(String input, List<String> suggestions) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (CommandUtil.matches(input, player.getName())) {
                suggestions.add(player.getName());
            }
        }
    }

    private static enum Mode {
        ON,
        OFF,
        TOGGLE;
    }

    private static final class TpsBarService {
        private static final long UPDATE_INTERVAL_MS = 250L;
        private static final Set<UUID> ENABLED_PLAYERS = ConcurrentHashMap.newKeySet();
        private static final Map<UUID, BossBar> ACTIVE_BARS = new ConcurrentHashMap<>();
        private static final Object SCHEDULER_LOCK = new Object();
        private static final ThreadLocal<DecimalFormat> TPS_FORMAT = ThreadLocal.withInitial(() -> new DecimalFormat("0.00"));
        private static final ThreadLocal<DecimalFormat> MSPT_FORMAT = ThreadLocal.withInitial(() -> new DecimalFormat("0.0"));
        private static volatile ScheduledExecutorService updater;

        static boolean isEnabled(UUID playerId) {
            return ENABLED_PLAYERS.contains(playerId);
        }

        static void setEnabled(Player player, boolean enabled) {
            UUID playerId = player.getUniqueId();
            if (enabled) {
                ENABLED_PLAYERS.add(playerId);
                BossBar bar = ACTIVE_BARS.computeIfAbsent(playerId, id -> Bukkit.createBossBar("", BarColor.GREEN, BarStyle.SOLID, new BarFlag[0]));
                if (!bar.getPlayers().contains(player)) {
                    bar.addPlayer(player);
                }

                bar.setVisible(true);
                startUpdater();
                queueUpdate();
            } else {
                ENABLED_PLAYERS.remove(playerId);
                removeBar(playerId);
                stopUpdaterIfIdle();
            }
        }

        private static void startUpdater() {
            synchronized (SCHEDULER_LOCK) {
                if (updater == null || updater.isShutdown()) {
                    updater = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
                        @Override
                        public Thread newThread(Runnable runnable) {
                            Thread thread = new Thread(runnable, "Ulyx-TPSBar-Updater");
                            thread.setDaemon(true);
                            return thread;
                        }
                    });
                    updater.scheduleAtFixedRate(() -> {
                        if (!ENABLED_PLAYERS.isEmpty()) {
                            MinecraftServer server = MinecraftServer.getServer();
                            if (server != null) {
                                try {
                                    server.processQueue.add(TpsBarCommand.TpsBarService::updateBarsOnMainThread);
                                } catch (Throwable var2) {
                                }
                            }
                        }
                    }, 250L, 250L, TimeUnit.MILLISECONDS);
                }
            }
        }

        private static void stopUpdaterIfIdle() {
            if (ENABLED_PLAYERS.isEmpty()) {
                synchronized (SCHEDULER_LOCK) {
                    if (ENABLED_PLAYERS.isEmpty()) {
                        if (updater != null) {
                            updater.shutdownNow();
                            updater = null;
                        }
                    }
                }
            }
        }

        private static void queueUpdate() {
            MinecraftServer server = MinecraftServer.getServer();
            if (server != null) {
                try {
                    server.processQueue.add(TpsBarCommand.TpsBarService::updateBarsOnMainThread);
                } catch (Throwable var2) {
                }
            }
        }

        private static void updateBarsOnMainThread() {
            if (!ENABLED_PLAYERS.isEmpty()) {
                double[] tpsValues = Bukkit.getTPS();
                double tps = clamp(tpsValues.length > 0 ? tpsValues[0] : 20.0, 0.0, 20.0);
                double mspt = Math.max(0.0, Bukkit.getServer().getAverageTickTime());
                double progress = clamp(tps / 20.0, 0.0, 1.0);
                BarColor barColor = pickBarColor(tps);

                for (UUID playerId : new ArrayList<>(ENABLED_PLAYERS)) {
                    Player player = Bukkit.getPlayer(playerId);
                    if (player != null && player.isOnline()) {
                        BossBar bar = ACTIVE_BARS.computeIfAbsent(playerId, id -> Bukkit.createBossBar("", barColor, BarStyle.SOLID, new BarFlag[0]));
                        if (!bar.getPlayers().contains(player)) {
                            bar.addPlayer(player);
                        }

                        bar.setColor(barColor);
                        bar.setStyle(BarStyle.SOLID);
                        bar.setProgress(progress);
                        bar.setTitle(formatTitle(tps, mspt, Math.max(0, player.getPing())));
                        bar.setVisible(true);
                    } else {
                        ENABLED_PLAYERS.remove(playerId);
                        removeBar(playerId);
                    }
                }

                if (ENABLED_PLAYERS.isEmpty()) {
                    stopUpdaterIfIdle();
                }
            }
        }

        private static void removeBar(UUID playerId) {
            BossBar bar = ACTIVE_BARS.remove(playerId);
            if (bar != null) {
                bar.removeAll();
                bar.setVisible(false);
            }
        }

        private static BarColor pickBarColor(double tps) {
            if (tps >= 18.0) {
                return BarColor.GREEN;
            } else {
                return tps >= 15.0 ? BarColor.YELLOW : BarColor.RED;
            }
        }

        private static String formatTitle(double tps, double mspt, int ping) {
            return "§6TPS§7: "
                + colorForTps(tps)
                + TPS_FORMAT.get().format(tps)
                + " §8| §6MSPT§7: "
                + colorForMspt(mspt)
                + MSPT_FORMAT.get().format(mspt)
                + " §8| §6Ping§7: "
                + colorForPing(ping)
                + ping
                + "ms";
        }

        private static String colorForTps(double tps) {
            if (tps >= 18.0) {
                return "§a";
            } else {
                return tps >= 15.0 ? "§e" : "§c";
            }
        }

        private static String colorForMspt(double mspt) {
            if (mspt <= 40.0) {
                return "§a";
            } else {
                return mspt <= 50.0 ? "§e" : "§c";
            }
        }

        private static String colorForPing(int ping) {
            if (ping <= 80) {
                return "§a";
            } else {
                return ping <= 150 ? "§e" : "§c";
            }
        }

        private static double clamp(double value, double min, double max) {
            return Math.max(min, Math.min(max, value));
        }
    }
}
