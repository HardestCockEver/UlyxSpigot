package org.bukkit.command;

import co.aikar.timings.Timing;
import co.aikar.timings.TimingsCommand;
import co.aikar.timings.TimingsManager;
import com.destroystokyo.paper.event.server.ServerExceptionEvent;
import com.destroystokyo.paper.exception.ServerCommandException;
import com.destroystokyo.paper.exception.ServerTabCompleteException;
import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import org.apache.commons.lang3.StringUtils;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.command.defaults.BukkitCommand;
import org.bukkit.command.defaults.HelpCommand;
import org.bukkit.command.defaults.ReloadCommand;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class SimpleCommandMap implements CommandMap {
    protected final Map<String, Command> knownCommands;
    private final Server server;

    @Internal
    public SimpleCommandMap(@NotNull Server server, Map<String, Command> backing) {
        this.knownCommands = backing;
        this.server = server;
        this.setDefaultCommands();
    }

    private void setDefaultCommands() {
        ReloadCommand reload = new ReloadCommand("reload");
        this.knownCommands.put("bukkit:reload", reload);
        this.knownCommands.put("bukkit:rl", reload);
        this.register("bukkit", new TimingsCommand("timings"));
    }

    public void setFallbackCommands() {
        this.register("bukkit", new HelpCommand());
    }

    @Override
    public void registerAll(@NotNull String fallbackPrefix, @NotNull List<Command> commands) {
        if (commands != null) {
            for (Command c : commands) {
                this.register(fallbackPrefix, c);
            }
        }
    }

    @Override
    public boolean register(@NotNull String fallbackPrefix, @NotNull Command command) {
        return this.register(command.getName(), fallbackPrefix, command);
    }

    @Override
    public boolean register(@NotNull String label, @NotNull String fallbackPrefix, @NotNull Command command) {
        command.timings = TimingsManager.getCommandTiming(fallbackPrefix, command);
        label = label.toLowerCase(Locale.ROOT).trim();
        fallbackPrefix = fallbackPrefix.toLowerCase(Locale.ROOT).trim();
        boolean registered = this.register(label, command, false, fallbackPrefix);
        Iterator<String> iterator = command.getAliases().iterator();

        while (iterator.hasNext()) {
            if (!this.register(iterator.next(), command, true, fallbackPrefix)) {
                iterator.remove();
            }
        }

        if (!registered) {
            command.setLabel(fallbackPrefix + ":" + label);
        }

        command.register(this);
        return registered;
    }

    private synchronized boolean register(@NotNull String label, @NotNull Command command, boolean isAlias, @NotNull String fallbackPrefix) {
        this.knownCommands.put(fallbackPrefix + ":" + label, command);
        Command known = this.knownCommands.get(label);
        if ((command instanceof BukkitCommand || isAlias) && known != null && !known.canBeOverriden()) {
            return false;
        } else {
            boolean registered = true;
            Command conflict = this.knownCommands.get(label);
            if (conflict != null && conflict.getLabel().equals(label) && !conflict.canBeOverriden()) {
                return false;
            } else {
                if (!isAlias) {
                    command.setLabel(label);
                }

                this.knownCommands.put(label, command);
                return registered;
            }
        }
    }

    @Override
    public boolean dispatch(@NotNull CommandSender sender, @NotNull String commandLine) throws CommandException {
        String[] args = StringUtils.split(commandLine, ' ');
        if (args.length == 0) {
            return false;
        } else {
            String sentCommandLabel = args[0].toLowerCase(Locale.ROOT);
            Command target = this.getCommand(sentCommandLabel);
            if (target == null) {
                return false;
            } else {
                if (target.timings == null) {
                    target.timings = TimingsManager.getCommandTiming(null, target);
                }

                try {
                    try (Timing ignored = target.timings.startTiming()) {
                        target.execute(sender, sentCommandLabel, Arrays.copyOfRange(args, 1, args.length));
                    }

                    return true;
                } catch (CommandException var11) {
                    this.server.getPluginManager().callEvent(new ServerExceptionEvent(new ServerCommandException(var11, target, sender, args)));
                    throw var11;
                } catch (Throwable var12) {
                    String msg = "Unhandled exception executing '" + commandLine + "' in " + target;
                    this.server.getPluginManager().callEvent(new ServerExceptionEvent(new ServerCommandException(var12, target, sender, args)));
                    throw new CommandException(msg, var12);
                }
            }
        }
    }

    @Override
    public synchronized void clearCommands() {
        for (Entry<String, Command> entry : this.knownCommands.entrySet()) {
            entry.getValue().unregister(this);
        }

        this.knownCommands.clear();
        this.setDefaultCommands();
    }

    @Nullable
    @Override
    public Command getCommand(@NotNull String name) {
        return this.knownCommands.get(name.toLowerCase(Locale.ROOT));
    }

    @Nullable
    @Override
    public List<String> tabComplete(@NotNull CommandSender sender, @NotNull String cmdLine) {
        return this.tabComplete(sender, cmdLine, null);
    }

    @Nullable
    @Override
    public List<String> tabComplete(@NotNull CommandSender sender, @NotNull String cmdLine, @Nullable Location location) {
        Preconditions.checkArgument(sender != null, "Sender cannot be null");
        Preconditions.checkArgument(cmdLine != null, "Command line cannot null");
        int spaceIndex = cmdLine.indexOf(32);
        if (spaceIndex == -1) {
            ArrayList<String> completions = new ArrayList<>();
            Map<String, Command> knownCommands = this.knownCommands;
            String prefix = sender instanceof Player ? "/" : "";

            for (Entry<String, Command> commandEntry : knownCommands.entrySet()) {
                Command command = commandEntry.getValue();
                if (command.testPermissionSilent(sender)) {
                    String name = commandEntry.getKey();
                    if (StringUtil.startsWithIgnoreCase(name, cmdLine)) {
                        completions.add(prefix + name);
                    }
                }
            }

            Collections.sort(completions, String.CASE_INSENSITIVE_ORDER);
            return completions;
        } else {
            String commandName = cmdLine.substring(0, spaceIndex);
            Command target = this.getCommand(commandName);
            if (target == null) {
                return null;
            } else if (!target.testPermissionSilent(sender)) {
                return null;
            } else {
                String[] args = cmdLine.substring(spaceIndex + 1, cmdLine.length()).split(" ", -1);

                try {
                    return target.tabComplete(sender, commandName, args, location);
                } catch (CommandException var12) {
                    throw var12;
                } catch (Throwable var13) {
                    String msg = "Unhandled exception executing tab-completer for '" + cmdLine + "' in " + target;
                    this.server.getPluginManager().callEvent(new ServerExceptionEvent(new ServerTabCompleteException(msg, var13, target, sender, args)));
                    throw new CommandException(msg, var13);
                }
            }
        }
    }

    @NotNull
    public Collection<Command> getCommands() {
        return Collections.unmodifiableCollection(this.knownCommands.values());
    }

    public void registerServerAliases() {
        Map<String, String[]> values = this.server.getCommandAliases();

        for (Entry<String, String[]> entry : values.entrySet()) {
            String alias = entry.getKey();
            if (alias.contains(" ")) {
                this.server.getLogger().warning("Could not register alias " + alias + " because it contains illegal characters");
            } else {
                String[] commandStrings = entry.getValue();
                List<String> targets = new ArrayList<>();
                StringBuilder bad = new StringBuilder();

                for (String commandString : commandStrings) {
                    String[] commandArgs = commandString.split(" ");
                    Command command = this.getCommand(commandArgs[0]);
                    if (command == null) {
                        if (bad.length() > 0) {
                            bad.append(", ");
                        }

                        bad.append(commandString);
                    } else {
                        targets.add(commandString);
                    }
                }

                if (bad.length() > 0) {
                    this.server.getLogger().warning("Could not register alias " + alias + " because it contains commands that do not exist: " + bad);
                } else if (targets.size() > 0) {
                    this.knownCommands
                        .put(
                            alias.toLowerCase(Locale.ROOT),
                            new FormattedCommandAlias(alias.toLowerCase(Locale.ROOT), targets.toArray(new String[targets.size()]))
                        );
                } else {
                    this.knownCommands.remove(alias.toLowerCase(Locale.ROOT));
                }
            }
        }
    }

    @NotNull
    @Override
    public Map<String, Command> getKnownCommands() {
        return this.knownCommands;
    }
}
