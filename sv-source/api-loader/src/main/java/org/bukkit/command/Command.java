package org.bukkit.command;

import co.aikar.timings.Timing;
import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.TextComponent.Builder;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.CommandMinecart;
import org.bukkit.permissions.Permissible;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public abstract class Command {
    private String name;
    private String nextLabel;
    private String label;
    private List<String> aliases;
    private List<String> activeAliases;
    private CommandMap commandMap;
    protected String description;
    protected String usageMessage;
    private String permission;
    private Component permissionMessage;
    @Deprecated(forRemoval = true)
    public Timing timings;

    @Deprecated(forRemoval = true)
    @NotNull
    public String getTimingName() {
        return this.getName();
    }

    protected Command(@NotNull String name) {
        this(name, "", "/" + name, new ArrayList<>());
    }

    protected Command(@NotNull String name, @NotNull String description, @NotNull String usageMessage, @NotNull List<String> aliases) {
        this.name = name;
        this.nextLabel = name;
        this.label = name;
        this.description = description == null ? "" : description;
        this.usageMessage = usageMessage == null ? "/" + name : usageMessage;
        this.aliases = aliases;
        this.activeAliases = new ArrayList<>(aliases);
    }

    public abstract boolean execute(@NotNull CommandSender var1, @NotNull String var2, @NotNull String[] var3);

    @NotNull
    public List<String> tabComplete(@NotNull CommandSender sender, @NotNull String alias, @NotNull String[] args) throws IllegalArgumentException {
        return this.tabComplete0(sender, alias, args, null);
    }

    @NotNull
    public List<String> tabComplete(@NotNull CommandSender sender, @NotNull String alias, @NotNull String[] args, @Nullable Location location) throws IllegalArgumentException {
        return this.tabComplete(sender, alias, args);
    }

    @NotNull
    private List<String> tabComplete0(@NotNull CommandSender sender, @NotNull String alias, @NotNull String[] args, @Nullable Location location) throws IllegalArgumentException {
        Preconditions.checkArgument(sender != null, "Sender cannot be null");
        Preconditions.checkArgument(args != null, "Arguments cannot be null");
        Preconditions.checkArgument(alias != null, "Alias cannot be null");
        if (args.length != 0 && sender.getServer().suggestPlayerNamesWhenNullTabCompletions()) {
            String lastWord = args[args.length - 1];
            Player senderPlayer = sender instanceof Player ? (Player)sender : null;
            ArrayList<String> matchedPlayers = new ArrayList<>();

            for (Player player : sender.getServer().getOnlinePlayers()) {
                String name = player.getName();
                if ((senderPlayer == null || senderPlayer.canSee(player)) && StringUtil.startsWithIgnoreCase(name, lastWord)) {
                    matchedPlayers.add(name);
                }
            }

            Collections.sort(matchedPlayers, String.CASE_INSENSITIVE_ORDER);
            return matchedPlayers;
        } else {
            return ImmutableList.of();
        }
    }

    @NotNull
    public String getName() {
        return this.name;
    }

    public boolean setName(@NotNull String name) {
        if (!this.isRegistered()) {
            this.name = name == null ? "" : name;
            return true;
        } else {
            return false;
        }
    }

    @Nullable
    public String getPermission() {
        return this.permission;
    }

    public void setPermission(@Nullable String permission) {
        this.permission = permission;
    }

    public boolean testPermission(@NotNull CommandSender target) {
        if (this.testPermissionSilent(target)) {
            return true;
        } else {
            Component permissionMessage = this.permissionMessage != null ? this.permissionMessage : Bukkit.permissionMessage();
            if (!permissionMessage.equals(Component.empty())) {
                target.sendMessage(
                    permissionMessage.replaceText(
                        (TextReplacementConfig)TextReplacementConfig.builder().matchLiteral("<permission>").replacement(this.permission).build()
                    )
                );
            }

            return false;
        }
    }

    public boolean testPermissionSilent(@NotNull CommandSender target) {
        if (this.permission != null && this.permission.length() != 0) {
            for (String p : this.permission.split(";")) {
                if (target.hasPermission(p)) {
                    return true;
                }
            }

            return false;
        } else {
            return true;
        }
    }

    @NotNull
    public String getLabel() {
        return this.label;
    }

    public boolean setLabel(@NotNull String name) {
        if (name == null) {
            name = "";
        }

        this.nextLabel = name;
        if (!this.isRegistered()) {
            this.label = name;
            return true;
        } else {
            return false;
        }
    }

    public boolean register(@NotNull CommandMap commandMap) {
        if (this.allowChangesFrom(commandMap)) {
            this.commandMap = commandMap;
            return true;
        } else {
            return false;
        }
    }

    public boolean unregister(@NotNull CommandMap commandMap) {
        if (this.allowChangesFrom(commandMap)) {
            this.commandMap = null;
            this.activeAliases = new ArrayList<>(this.aliases);
            this.label = this.nextLabel;
            return true;
        } else {
            return false;
        }
    }

    private boolean allowChangesFrom(@NotNull CommandMap commandMap) {
        return null == this.commandMap || this.commandMap == commandMap;
    }

    public boolean isRegistered() {
        return null != this.commandMap;
    }

    @NotNull
    public List<String> getAliases() {
        return this.activeAliases;
    }

    @Deprecated(since = "1.20.4")
    @Nullable
    public String getPermissionMessage() {
        return (String)LegacyComponentSerializer.legacySection().serializeOrNull(this.permissionMessage);
    }

    @NotNull
    public String getDescription() {
        return this.description;
    }

    @NotNull
    public String getUsage() {
        return this.usageMessage;
    }

    @NotNull
    public Command setAliases(@NotNull List<String> aliases) {
        this.aliases = aliases;
        if (!this.isRegistered()) {
            this.activeAliases = new ArrayList<>(aliases);
        }

        return this;
    }

    @NotNull
    public Command setDescription(@NotNull String description) {
        this.description = description == null ? "" : description;
        return this;
    }

    @Deprecated(since = "1.20.4")
    @NotNull
    public Command setPermissionMessage(@Nullable String permissionMessage) {
        this.permissionMessage = LegacyComponentSerializer.legacySection().deserializeOrNull(permissionMessage);
        return this;
    }

    @NotNull
    public Command setUsage(@NotNull String usage) {
        this.usageMessage = usage == null ? "" : usage;
        return this;
    }

    @Deprecated
    public @Nullable Component permissionMessage() {
        return this.permissionMessage;
    }

    @Deprecated
    public void permissionMessage(@Nullable Component permissionMessage) {
        this.permissionMessage = permissionMessage;
    }

    public static void broadcastCommandMessage(@NotNull CommandSender source, @NotNull String message) {
        broadcastCommandMessage(source, message, true);
    }

    public static void broadcastCommandMessage(@NotNull CommandSender source, @NotNull String message, boolean sendToSource) {
        broadcastCommandMessage(source, LegacyComponentSerializer.legacySection().deserialize(message), sendToSource);
    }

    public static void broadcastCommandMessage(@NotNull CommandSender source, @NotNull Component message) {
        broadcastCommandMessage(source, message, true);
    }

    public static void broadcastCommandMessage(@NotNull CommandSender source, @NotNull Component message, boolean sendToSource) {
        Builder result = (Builder)((Builder)((Builder)((Builder)((Builder)Component.text().color(NamedTextColor.WHITE))
                        .decoration(TextDecoration.ITALIC, false))
                    .append(source.name()))
                .append(Component.text(": ")))
            .append(message);
        if (source instanceof BlockCommandSender blockCommandSender) {
            if (!blockCommandSender.getBlock().getWorld().getGameRuleValue(GameRules.COMMAND_BLOCK_OUTPUT)) {
                Bukkit.getConsoleSender().sendMessage(result);
                return;
            }
        } else if (source instanceof CommandMinecart commandMinecart && !commandMinecart.getWorld().getGameRuleValue(GameRules.COMMAND_BLOCK_OUTPUT)) {
            Bukkit.getConsoleSender().sendMessage(result);
            return;
        }

        Set<Permissible> users = Bukkit.getPluginManager().getPermissionSubscriptions("bukkit.broadcast.admin");
        Builder colored = (Builder)((Builder)((Builder)Component.text().color(NamedTextColor.GRAY)).decorate(TextDecoration.ITALIC))
            .append(new ComponentLike[]{Component.text("["), result, Component.text("]")});
        if (sendToSource && !(source instanceof ConsoleCommandSender)) {
            source.sendMessage(message);
        }

        for (Permissible user : users) {
            if (user instanceof CommandSender && user.hasPermission("bukkit.broadcast.admin")) {
                CommandSender target = (CommandSender)user;
                if (target instanceof ConsoleCommandSender) {
                    target.sendMessage(result);
                } else if (target != source) {
                    target.sendMessage(colored);
                }
            }
        }
    }

    @Override
    public String toString() {
        return this.getClass().getName() + "(" + this.name + ")";
    }

    @Internal
    public boolean canBeOverriden() {
        return false;
    }
}
