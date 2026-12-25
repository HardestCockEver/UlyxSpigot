package org.bukkit.command;

import co.aikar.timings.TimingsManager;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

public class FormattedCommandAlias extends Command {
    private final String[] formatStrings;

    public FormattedCommandAlias(@NotNull String alias, @NotNull String[] formatStrings) {
        super(alias);
        this.timings = TimingsManager.getCommandTiming("minecraft", this);
        this.formatStrings = formatStrings;
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String[] args) {
        boolean result = false;
        ArrayList<String> commands = new ArrayList<>();

        for (String formatString : this.formatStrings) {
            try {
                commands.add(this.buildCommand(sender, formatString, args));
            } catch (Throwable var11) {
                if (var11 instanceof IllegalArgumentException) {
                    sender.sendMessage(var11.getMessage());
                } else {
                    sender.sendMessage(Component.text("An internal error occurred while attempting to perform this command", NamedTextColor.RED));
                }

                return false;
            }
        }

        for (String command : commands) {
            result |= Bukkit.dispatchCommand(sender, command);
        }

        return result;
    }

    private String buildCommand(@NotNull CommandSender sender, @NotNull String formatString, @NotNull String[] args) {
        if (formatString.contains("$sender")) {
            formatString = formatString.replaceAll(Pattern.quote("$sender"), Matcher.quoteReplacement(sender.getName()));
        }

        int index = formatString.indexOf(36);

        while (index != -1) {
            int start = index;
            if (index <= 0 || formatString.charAt(index - 1) != '\\') {
                boolean required = false;
                if (formatString.charAt(index + 1) == '$') {
                    required = true;
                    index++;
                }

                int argStart = ++index;

                while (index < formatString.length() && inRange(formatString.charAt(index) - '0', 0, 9)) {
                    index++;
                }

                if (argStart == index) {
                    throw new IllegalArgumentException("Invalid replacement token");
                }

                int position = Integer.parseInt(formatString.substring(argStart, index));
                if (position == 0) {
                    throw new IllegalArgumentException("Invalid replacement token");
                }

                position--;
                boolean rest = false;
                if (index < formatString.length() && formatString.charAt(index) == '-') {
                    rest = true;
                    index++;
                }

                if (required && position >= args.length) {
                    throw new IllegalArgumentException("Missing required argument " + (position + 1));
                }

                StringBuilder replacement = new StringBuilder();
                if (rest && position < args.length) {
                    for (int i = position; i < args.length; i++) {
                        if (i != position) {
                            replacement.append(' ');
                        }

                        replacement.append(args[i]);
                    }
                } else if (position < args.length) {
                    replacement.append(args[position]);
                }

                formatString = formatString.substring(0, start) + replacement.toString() + formatString.substring(index);
                index = start + replacement.length();
                index = formatString.indexOf(36, index);
            } else {
                formatString = formatString.substring(0, index - 1) + formatString.substring(index);
                index = formatString.indexOf(36, index);
            }
        }

        return formatString.trim();
    }

    @NotNull
    @Override
    public String getTimingName() {
        return "Command Forwarder - " + super.getTimingName();
    }

    private static boolean inRange(int i, int j, int k) {
        return i >= j && i <= k;
    }
}
