package io.papermc.paper.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
public final class ThreadCommand extends Command {
    private static final String BASE_PERMISSION = "bukkit.command.thread";
    private static final int MAX_STACK_LINES = 12;

    public ThreadCommand(String name) {
        super(name);
        this.description = "Shows details about a specific JVM thread";
        this.usageMessage = "/thread <id|name...>";
        this.setAliases(List.of("threadinfo"));
        this.setPermission("bukkit.command.thread");
        PluginManager pluginManager = Bukkit.getServer().getPluginManager();
        if (pluginManager.getPermission("bukkit.command.thread") == null) {
            pluginManager.addPermission(new Permission("bukkit.command.thread", PermissionDefault.OP));
        }
    }

    public List<String> tabComplete(CommandSender sender, String alias, String[] args, Location location) throws IllegalArgumentException {
        if (!ThreadCommandSupport.isEnabled()) {
            return List.of();
        } else if (args.length != 1) {
            return List.of();
        } else {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> suggestions = new ArrayList<>();

            for (Thread thread : ThreadCommandSupport.getThreadSnapshot()) {
                String id = Long.toString(thread.getId());
                String suggestion = ThreadCommandSupport.toSuggestion(thread);
                if (id.startsWith(prefix) || suggestion.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    suggestions.add(suggestion);
                    if (suggestions.size() >= 100) {
                        break;
                    }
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
        } else if (args.length < 1) {
            sender.sendMessage("Usage: " + this.usageMessage);
            return false;
        } else {
            String query = String.join(" ", args).trim();
            List<Thread> threads = ThreadCommandSupport.getThreadSnapshot();
            Thread thread = ThreadCommandSupport.findThreadByQuery(query, threads);
            if (thread == null) {
                sender.sendMessage("[UlyxSpigot] Thread not found: " + query);
                return true;
            } else {
                ThreadGroup threadGroup = thread.getThreadGroup();
                sender.sendMessage("[UlyxSpigot] Thread info:");
                sender.sendMessage(" id: " + thread.getId());
                sender.sendMessage(" name: " + thread.getName());
                sender.sendMessage(" state: " + thread.getState());
                sender.sendMessage(" daemon: " + thread.isDaemon() + ", virtual: " + thread.isVirtual());
                sender.sendMessage(" priority: " + thread.getPriority() + ", alive: " + thread.isAlive() + ", interrupted: " + thread.isInterrupted());
                sender.sendMessage(" group: " + (threadGroup == null ? "<none>" : threadGroup.getName()));
                StackTraceElement[] stackTrace = thread.getStackTrace();
                if (stackTrace.length == 0) {
                    sender.sendMessage(" stack: <empty>");
                    return true;
                } else {
                    int lines = Math.min(12, stackTrace.length);
                    sender.sendMessage(" stack (top " + lines + "/" + stackTrace.length + "):");

                    for (int i = 0; i < lines; i++) {
                        sender.sendMessage("  at " + stackTrace[i]);
                    }

                    return true;
                }
            }
        }
    }
}
