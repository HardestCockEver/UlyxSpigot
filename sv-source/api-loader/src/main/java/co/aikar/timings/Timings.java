package co.aikar.timings;

import com.google.common.base.Preconditions;
import com.google.common.collect.EvictingQueue;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.Queue;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent.Builder;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public final class Timings {
    static final List<CommandSender> requestingReport = Lists.newArrayList();
    private static final int MAX_HISTORY_FRAMES = 12;
    public static final Timing NULL_HANDLER = new NullTimingHandler();
    static boolean timingsEnabled = false;
    static boolean verboseEnabled = false;
    private static int historyInterval = -1;
    private static int historyLength = -1;
    private static boolean warnedAboutDeprecationOnEnable;

    private Timings() {
    }

    @NotNull
    public static Timing of(@NotNull Plugin plugin, @NotNull String name) {
        Timing pluginHandler = null;
        if (plugin != null) {
            pluginHandler = ofSafe(plugin.getName(), "Combined Total", TimingsManager.PLUGIN_GROUP_HANDLER);
        }

        return of(plugin, name, pluginHandler);
    }

    @NotNull
    public static Timing of(@NotNull Plugin plugin, @NotNull String name, @Nullable Timing groupHandler) {
        Preconditions.checkNotNull(plugin, "Plugin can not be null");
        Bukkit.getLogger()
            .warning(
                String.format(
                    "Plugin '%s' is creating timing '%s' - this is deprecated behavior, please report it to the authors: %s",
                    plugin.getName(),
                    name,
                    String.join(", ", plugin.getDescription().getAuthors())
                )
            );
        return TimingsManager.getHandler(plugin.getName(), name, groupHandler);
    }

    @NotNull
    public static Timing ofStart(@NotNull Plugin plugin, @NotNull String name) {
        return ofStart(plugin, name, null);
    }

    @NotNull
    public static Timing ofStart(@NotNull Plugin plugin, @NotNull String name, @Nullable Timing groupHandler) {
        Timing timing = of(plugin, name, groupHandler);
        timing.startTiming();
        return timing;
    }

    public static boolean isTimingsEnabled() {
        return timingsEnabled;
    }

    public static void setTimingsEnabled(boolean enabled) {
        if (enabled && !warnedAboutDeprecationOnEnable) {
            Bukkit.getLogger().severe(PlainTextComponentSerializer.plainText().serialize(deprecationMessage()));
            warnedAboutDeprecationOnEnable = true;
        }
    }

    public static Component deprecationMessage() {
        return ((Builder)((Builder)((Builder)((Builder)((Builder)((Builder)Component.text().color(TextColor.color(16763194)))
                                .append(Component.text("[!] The timings profiler is in no-op mode and will be fully removed in a later update.")))
                            .append(Component.newline()))
                        .append(Component.text("    We recommend migrating to the spark profiler.")))
                    .append(Component.newline()))
                .append(
                    Component.text("    For more information please visit: ")
                        .append(
                            Component.text()
                                .content("https://github.com/PaperMC/Paper/discussions/10565")
                                .clickEvent(ClickEvent.openUrl("https://github.com/PaperMC/Paper/discussions/10565"))
                        )
                ))
            .build();
    }

    public static boolean isVerboseTimingsEnabled() {
        return verboseEnabled;
    }

    public static void setVerboseTimingsEnabled(boolean enabled) {
        verboseEnabled = enabled;
        TimingsManager.needsRecheckEnabled = true;
    }

    public static int getHistoryInterval() {
        return historyInterval;
    }

    public static void setHistoryInterval(int interval) {
        historyInterval = Math.max(1200, interval);
        if (historyLength != -1) {
            setHistoryLength(historyLength);
        }
    }

    public static int getHistoryLength() {
        return historyLength;
    }

    public static void setHistoryLength(int length) {
        int maxLength = historyInterval * 12;
        if (System.getProperty("timings.bypassMax") != null) {
            maxLength = Integer.MAX_VALUE;
        }

        historyLength = Math.max(Math.min(maxLength, length), historyInterval);
        Queue<TimingHistory> oldQueue = TimingsManager.HISTORY;
        int frames = getHistoryLength() / getHistoryInterval();
        if (length > maxLength) {
            Bukkit.getLogger()
                .log(
                    Level.WARNING,
                    "Timings Length too high. Requested "
                        + length
                        + ", max is "
                        + maxLength
                        + ". To get longer history, you must increase your interval. Set Interval to "
                        + Math.ceil(length / 12)
                        + " to achieve this length."
                );
        }

        TimingsManager.HISTORY = EvictingQueue.create(frames);
        TimingsManager.HISTORY.addAll(oldQueue);
    }

    public static void reset() {
        TimingsManager.reset();
    }

    public static void generateReport(@Nullable CommandSender sender) {
        if (sender == null) {
            sender = Bukkit.getConsoleSender();
        }

        requestingReport.add(sender);
    }

    public static void generateReport(@NotNull TimingsReportListener sender) {
        Preconditions.checkNotNull(sender);
        requestingReport.add(sender);
    }

    @NotNull
    static TimingHandler ofSafe(@NotNull String name) {
        return ofSafe(null, name, null);
    }

    @NotNull
    static Timing ofSafe(@Nullable Plugin plugin, @NotNull String name) {
        Timing pluginHandler = null;
        if (plugin != null) {
            pluginHandler = ofSafe(plugin.getName(), "Combined Total", TimingsManager.PLUGIN_GROUP_HANDLER);
        }

        return ofSafe(plugin != null ? plugin.getName() : "Minecraft - Invalid Plugin", name, pluginHandler);
    }

    @NotNull
    static TimingHandler ofSafe(@NotNull String name, @Nullable Timing groupHandler) {
        return ofSafe(null, name, groupHandler);
    }

    @NotNull
    static TimingHandler ofSafe(@Nullable String groupName, @NotNull String name, @Nullable Timing groupHandler) {
        return TimingsManager.getHandler(groupName, name, groupHandler);
    }
}
