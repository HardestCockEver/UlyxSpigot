package org.bukkit.command.defaults;

import com.destroystokyo.paper.util.VersionFetcher;
import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.io.Resources;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import java.io.BufferedReader;
import java.io.IOException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TextComponent.Builder;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public class VersionCommand extends BukkitCommand {
    private VersionFetcher versionFetcher;
    private final ReentrantLock versionLock = new ReentrantLock();
    private boolean hasVersion = false;
    private Component versionMessage = null;
    private final Set<CommandSender> versionWaiters = new HashSet<>();
    private boolean versionTaskStarted = false;
    private long lastCheck = 0L;

    private VersionFetcher getVersionFetcher() {
        if (this.versionFetcher == null) {
            this.versionFetcher = Bukkit.getUnsafe().getVersionFetcher();
        }

        return this.versionFetcher;
    }

    public VersionCommand(@NotNull String name) {
        super(name);
        this.description = "Gets the version of this server including any plugins in use";
        this.usageMessage = "/version [plugin name]";
        this.setPermission("bukkit.command.version");
        this.setAliases(Arrays.asList("ver", "about"));
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String currentAlias, @NotNull String[] args) {
        if (!this.testPermission(sender)) {
            return true;
        } else {
            if (args.length == 0) {
                this.sendVersion(sender);
            } else {
                StringBuilder name = new StringBuilder();

                for (String arg : args) {
                    if (name.length() > 0) {
                        name.append(' ');
                    }

                    name.append(arg);
                }

                String pluginName = name.toString();
                Plugin exactPlugin = Bukkit.getPluginManager().getPlugin(pluginName);
                if (exactPlugin != null) {
                    this.describeToSender(exactPlugin, sender);
                    return true;
                }

                boolean found = false;
                pluginName = pluginName.toLowerCase(Locale.ROOT);

                for (Plugin plugin : Bukkit.getPluginManager().getPlugins()) {
                    if (plugin.getName().toLowerCase(Locale.ROOT).contains(pluginName)) {
                        this.describeToSender(plugin, sender);
                        found = true;
                    }
                }

                if (!found) {
                    sender.sendMessage("This server is not running any plugin by that name.");
                    sender.sendMessage("Use /plugins to get a list of plugins.");
                }
            }

            return true;
        }
    }

    private void describeToSender(@NotNull Plugin plugin, @NotNull CommandSender sender) {
        PluginDescriptionFile desc = plugin.getDescription();
        sender.sendMessage(
            ((Builder)((Builder)Component.text().append(Component.text(desc.getName(), NamedTextColor.GREEN))).append(Component.text(" version ")))
                .append(
                    ((TextComponent)Component.text(desc.getVersion(), NamedTextColor.GREEN)
                            .hoverEvent(Component.text("Click to copy to clipboard", NamedTextColor.WHITE)))
                        .clickEvent(ClickEvent.copyToClipboard(desc.getVersion()))
                )
        );
        if (desc.getDescription() != null) {
            sender.sendMessage(desc.getDescription());
        }

        if (desc.getWebsite() != null) {
            sender.sendMessage("Website: " + ChatColor.GREEN + desc.getWebsite());
        }

        if (!desc.getAuthors().isEmpty()) {
            if (desc.getAuthors().size() == 1) {
                sender.sendMessage("Author: " + this.getNameList(desc.getAuthors()));
            } else {
                sender.sendMessage("Authors: " + this.getNameList(desc.getAuthors()));
            }
        }

        if (!desc.getContributors().isEmpty()) {
            sender.sendMessage("Contributors: " + this.getNameList(desc.getContributors()));
        }
    }

    @NotNull
    private String getNameList(@NotNull List<String> names) {
        StringBuilder result = new StringBuilder();

        for (int i = 0; i < names.size(); i++) {
            if (result.length() > 0) {
                result.append(ChatColor.WHITE);
                if (i < names.size() - 1) {
                    result.append(", ");
                } else {
                    result.append(" and ");
                }
            }

            result.append(ChatColor.GREEN);
            result.append(names.get(i));
        }

        return result.toString();
    }

    @NotNull
    @Override
    public List<String> tabComplete(@NotNull CommandSender sender, @NotNull String alias, @NotNull String[] args) {
        Preconditions.checkArgument(sender != null, "Sender cannot be null");
        Preconditions.checkArgument(args != null, "Arguments cannot be null");
        Preconditions.checkArgument(alias != null, "Alias cannot be null");
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            String toComplete = args[0].toLowerCase(Locale.ROOT);

            for (Plugin plugin : Bukkit.getPluginManager().getPlugins()) {
                if (StringUtil.startsWithIgnoreCase(plugin.getName(), toComplete)) {
                    completions.add(plugin.getName());
                }
            }

            return completions;
        } else {
            return ImmutableList.of();
        }
    }

    private void sendVersion(@NotNull CommandSender sender) {
        if (this.hasVersion) {
            if (System.currentTimeMillis() - this.lastCheck <= this.getVersionFetcher().getCacheTime()) {
                sender.sendMessage(this.versionMessage);
                return;
            }

            this.lastCheck = System.currentTimeMillis();
            this.hasVersion = false;
        }

        this.versionLock.lock();

        try {
            if (!this.hasVersion) {
                this.versionWaiters.add(sender);
                sender.sendMessage(Component.text("Checking version, please wait...", NamedTextColor.WHITE, new TextDecoration[]{TextDecoration.ITALIC}));
                if (!this.versionTaskStarted) {
                    this.versionTaskStarted = true;
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            VersionCommand.this.obtainVersion();
                        }
                    }).start();
                }

                return;
            }

            sender.sendMessage(this.versionMessage);
        } finally {
            this.versionLock.unlock();
        }
    }

    private void obtainVersion() {
        String version = Bukkit.getVersion();
        if (version.startsWith("null")) {
            this.setVersionMessage(Component.text("Unknown version, custom build?", NamedTextColor.YELLOW));
        } else {
            this.setVersionMessage(this.getVersionFetcher().getVersionMessage(version));
        }
    }

    private void setVersionMessage(@NotNull Component msg) {
        this.lastCheck = System.currentTimeMillis();
        Component message = Component.textOfChildren(
            new ComponentLike[]{Component.text(Bukkit.getVersionMessage(), NamedTextColor.WHITE), Component.newline(), msg}
        );
        this.versionMessage = ((Builder)((Builder)((Builder)Component.text().append(message))
                    .hoverEvent(Component.text("Click to copy to clipboard", NamedTextColor.WHITE)))
                .clickEvent(ClickEvent.copyToClipboard(PlainTextComponentSerializer.plainText().serialize(message))))
            .build();
        this.versionLock.lock();

        try {
            this.hasVersion = true;
            this.versionTaskStarted = false;

            for (CommandSender sender : this.versionWaiters) {
                sender.sendMessage(this.versionMessage);
            }

            this.versionWaiters.clear();
        } finally {
            this.versionLock.unlock();
        }
    }

    private static int getDistance(@NotNull String repo, @NotNull String hash) {
        try {
            BufferedReader reader = Resources.asCharSource(
                    new URL(
                        "https://hub.spigotmc.org/stash/rest/api/1.0/projects/SPIGOT/repos/"
                            + repo
                            + "/commits?since="
                            + URLEncoder.encode(hash, StandardCharsets.UTF_8)
                            + "&withCounts=true"
                    ),
                    StandardCharsets.UTF_8
                )
                .openBufferedStream();

            byte var4;
            try {
                JsonObject obj = (JsonObject)new Gson().fromJson(reader, JsonObject.class);
                return obj.get("totalCount").getAsInt();
            } catch (JsonSyntaxException var9) {
                var9.printStackTrace();
                var4 = -1;
            } finally {
                reader.close();
            }

            return var4;
        } catch (IOException var11) {
            var11.printStackTrace();
            return -1;
        }
    }
}
