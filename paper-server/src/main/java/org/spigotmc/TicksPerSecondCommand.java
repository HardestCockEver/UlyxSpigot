package org.spigotmc;

import java.text.DecimalFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.TextComponent.Builder;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class TicksPerSecondCommand extends Command {
    private boolean hasShownMemoryWarning;
    private static final ThreadLocal<DecimalFormat> ONE_DECIMAL_PLACES = ThreadLocal.withInitial(() -> new DecimalFormat("########0.0"));
    private static final Component WARN_MSG = ((Builder)((Builder)Component.text().append(Component.text("Warning: ", NamedTextColor.RED)))
            .append(
                Component.text(
                    "Memory usage on modern garbage collectors is not a stable value and it is perfectly normal to see it reach max. Please do not pay it much attention.",
                    NamedTextColor.GOLD
                )
            ))
        .build();

    public TicksPerSecondCommand(String name) {
        super(name);
        this.description = "Gets the current ticks per second for the server";
        this.usageMessage = "/tps";
        this.setPermission("bukkit.command.tps");
    }

    public boolean execute(CommandSender sender, String currentAlias, String[] args) {
        if (!this.testPermission(sender)) {
            return true;
        } else {
            if (UlyxConfig.isUseSparkTpsAtTpsCommand()) {
                Command sparkCommand = sender.getServer().getCommandMap().getCommand("spark");
                if (sparkCommand != null) {
                    try {
                        if (sparkCommand.execute(sender, "spark", new String[]{"tps"})) {
                            return true;
                        }
                    } catch (Throwable var7) {
                    }
                }
            }

            double[] tps = Bukkit.getTPS();
            Component[] tpsAvg = new Component[tps.length];

            for (int i = 0; i < tps.length; i++) {
                tpsAvg[i] = format(tps[i]);
            }

            Builder builder = Component.text();
            builder.append(Component.text("TPS from last 1m, 5m, 15m: ", NamedTextColor.GOLD));
            builder.append(Component.join(JoinConfiguration.commas(true), tpsAvg));
            sender.sendMessage(builder.asComponent());
            if (args.length > 0 && args[0].equals("mem") && sender.hasPermission("bukkit.command.tpsmemory")) {
                sender.sendMessage(
                    ((Builder)Component.text().append(Component.text("Current Memory Usage: ", NamedTextColor.GOLD)))
                        .append(
                            Component.text(
                                (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576L
                                    + "/"
                                    + Runtime.getRuntime().totalMemory() / 1048576L
                                    + " mb (Max: "
                                    + Runtime.getRuntime().maxMemory() / 1048576L
                                    + " mb)",
                                NamedTextColor.GREEN
                            )
                        )
                );
                if (!this.hasShownMemoryWarning) {
                    sender.sendMessage(WARN_MSG);
                    this.hasShownMemoryWarning = true;
                }
            }

            return true;
        }
    }

    private static Component format(double tps) {
        TextColor color = tps > 18.0 ? NamedTextColor.GREEN : (tps > 16.0 ? NamedTextColor.YELLOW : NamedTextColor.RED);
        String amount = ONE_DECIMAL_PLACES.get().format(tps);
        return Component.text(amount, color);
    }
}
