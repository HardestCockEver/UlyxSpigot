package io.papermc.paper.command;

import ca.spottedleaf.moonrise.common.time.TickData;
import ca.spottedleaf.moonrise.common.time.TickData.TickReportData;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent.Builder;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.framework.qual.DefaultQualifier;

@DefaultQualifier(NonNull.class)
public final class MSPTCommand extends Command {
    private static final ThreadLocal<DecimalFormat> ONE_DECIMAL_PLACES = ThreadLocal.withInitial(() -> new DecimalFormat("########0.0"));
    private static final Component SLASH = Component.text("/");

    public MSPTCommand(String name) {
        super(name);
        this.description = "View server tick times";
        this.usageMessage = "/mspt";
        this.setPermission("bukkit.command.mspt");
    }

    public List<String> tabComplete(CommandSender sender, String alias, String[] args, Location location) throws IllegalArgumentException {
        return Collections.emptyList();
    }

    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        if (!this.testPermission(sender)) {
            return true;
        } else {
            sendMsptMessage(sender);
            return true;
        }
    }

    public static void sendMsptMessage(CommandSender sender) {
        MinecraftServer server = MinecraftServer.getServer();
        List<Component> times = new ArrayList<>();
        times.addAll(eval(server.tickTimes5s));
        times.addAll(eval(server.tickTimes10s));
        times.addAll(eval(server.tickTimes1m));
        sender.sendMessage(
            ((Builder)((Builder)Component.text().content("Server tick times ").color(NamedTextColor.GOLD))
                    .append(
                        ((Builder)Component.text().color(NamedTextColor.YELLOW))
                            .append(
                                new Component[]{
                                    Component.text("("),
                                    Component.text("avg", NamedTextColor.GRAY),
                                    Component.text("/"),
                                    Component.text("min", NamedTextColor.GRAY),
                                    Component.text("/"),
                                    Component.text("max", NamedTextColor.GRAY),
                                    Component.text(")")
                                }
                            )
                    ))
                .append(
                    new Component[]{
                        Component.text(" from last 5s"),
                        Component.text(",", NamedTextColor.GRAY),
                        Component.text(" 10s"),
                        Component.text(",", NamedTextColor.GRAY),
                        Component.text(" 1m"),
                        Component.text(":", NamedTextColor.YELLOW)
                    }
                )
        );
        sender.sendMessage(
            ((Builder)Component.text().content("◴ ").color(NamedTextColor.GOLD))
                .append(
                    ((Builder)Component.text().color(NamedTextColor.GRAY))
                        .append(
                            new Component[]{
                                times.get(0),
                                SLASH,
                                times.get(1),
                                SLASH,
                                times.get(2),
                                Component.text(", ", NamedTextColor.YELLOW),
                                times.get(3),
                                SLASH,
                                times.get(4),
                                SLASH,
                                times.get(5),
                                Component.text(", ", NamedTextColor.YELLOW),
                                times.get(6),
                                SLASH,
                                times.get(7),
                                SLASH,
                                times.get(8)
                            }
                        )
                )
        );
    }

    private static List<Component> eval(TickData tickData) {
        TickReportData reportData = tickData.generateTickReport(null, System.nanoTime(), MinecraftServer.getServer().tickRateManager().nanosecondsPerTick());
        double avgD = reportData == null ? 0.0 : reportData.timePerTickData().segmentAll().average() * 1.0E-6;
        double minD = reportData == null ? 0.0 : reportData.timePerTickData().segmentAll().least() * 1.0E-6;
        double maxD = reportData == null ? 0.0 : reportData.timePerTickData().segmentAll().greatest() * 1.0E-6;
        return Arrays.asList(getColor(avgD), getColor(minD), getColor(maxD));
    }

    private static Component getColor(double avg) {
        return Component.text(
            ONE_DECIMAL_PLACES.get().format(avg), avg >= 50.0 ? NamedTextColor.RED : (avg >= 40.0 ? NamedTextColor.YELLOW : NamedTextColor.GREEN)
        );
    }
}
