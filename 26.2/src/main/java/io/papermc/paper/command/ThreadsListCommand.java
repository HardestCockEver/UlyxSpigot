package io.papermc.paper.command;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.framework.qual.DefaultQualifier;

@DefaultQualifier(NonNull.class)
public final class ThreadsListCommand extends Command {
    private static final String BASE_PERMISSION = "bukkit.command.threadslist";
    private static final int PAGE_SIZE = 20;

    public ThreadsListCommand(String name) {
        super(name);
        this.description = "Lists running JVM threads";
        this.usageMessage = "/threadslist [page]";
        this.setAliases(List.of("threads"));
        this.setPermission("bukkit.command.threadslist");
        PluginManager pluginManager = Bukkit.getServer().getPluginManager();
        if (pluginManager.getPermission("bukkit.command.threadslist") == null) {
            pluginManager.addPermission(new Permission("bukkit.command.threadslist", PermissionDefault.OP));
        }
    }

    public List<String> tabComplete(CommandSender sender, String alias, String[] args, Location location) throws IllegalArgumentException {
        if (!ThreadCommandSupport.isEnabled()) {
            return List.of();
        } else if (args.length != 1) {
            return List.of();
        } else {
            List<Thread> threads = ThreadCommandSupport.getThreadSnapshot();
            int totalPages = Math.max(1, (threads.size() + 20 - 1) / 20);
            int maxPageSuggestions = Math.min(totalPages, 20);
            List<String> suggestions = new ArrayList<>(maxPageSuggestions);

            for (int page = 1; page <= maxPageSuggestions; page++) {
                String pageString = Integer.toString(page);
                if (CommandUtil.matches(args[0], pageString)) {
                    suggestions.add(pageString);
                }
            }

            return suggestions;
        }
    }

    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        if (!this.testPermission(sender)) {
            return true;
        } else if (!ThreadCommandSupport.isEnabled()) {
            ThreadCommandSupport.sendDisabledMessage(sender);
            return true;
        } else if (args.length > 1) {
            sender.sendMessage("Usage: " + this.usageMessage);
            return false;
        } else {
            int page = 1;
            if (args.length == 1) {
                try {
                    page = Integer.parseInt(args[0]);
                } catch (NumberFormatException var13) {
                    sender.sendMessage("[UlyxSpigot] Invalid page number: " + args[0]);
                    return true;
                }
            }

            List<Thread> threads = ThreadCommandSupport.getThreadSnapshot();
            if (threads.isEmpty()) {
                sender.sendMessage("[UlyxSpigot] No active threads found.");
                return true;
            } else {
                int totalThreads = threads.size();
                int totalPages = Math.max(1, (totalThreads + 20 - 1) / 20);
                if (page >= 1 && page <= totalPages) {
                    int virtualCount = 0;

                    for (Thread thread : threads) {
                        if (thread.isVirtual()) {
                            virtualCount++;
                        }
                    }

                    int startIndex = (page - 1) * 20;
                    int endExclusive = Math.min(startIndex + 20, totalThreads);
                    sender.sendMessage(
                        "[UlyxSpigot] Threads "
                            + (startIndex + 1)
                            + "-"
                            + endExclusive
                            + "/"
                            + totalThreads
                            + " (page "
                            + page
                            + "/"
                            + totalPages
                            + ", virtual="
                            + virtualCount
                            + ")"
                    );

                    for (int i = startIndex; i < endExclusive; i++) {
                        Thread threadx = threads.get(i);
                        sender.sendMessage(
                            "["
                                + threadx.getId()
                                + "] "
                                + threadx.getName()
                                + " | state="
                                + threadx.getState()
                                + " | daemon="
                                + threadx.isDaemon()
                                + " | virtual="
                                + threadx.isVirtual()
                        );
                    }

                    return true;
                } else {
                    sender.sendMessage("[UlyxSpigot] Page out of range. Valid range: 1-" + totalPages);
                    return true;
                }
            }
        }
    }
}
