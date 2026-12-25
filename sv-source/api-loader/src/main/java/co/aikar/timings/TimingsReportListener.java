package co.aikar.timings;

import com.google.common.base.Preconditions;
import com.google.common.collect.Lists;
import java.util.List;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience;
import net.kyori.adventure.audience.MessageType;
import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.MessageCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public class TimingsReportListener implements ForwardingAudience, MessageCommandSender {
    private final List<CommandSender> senders;
    private final Runnable onDone;
    private String timingsURL;

    public TimingsReportListener(@NotNull CommandSender senders) {
        this(senders, null);
    }

    public TimingsReportListener(@NotNull CommandSender sender, @Nullable Runnable onDone) {
        this(Lists.newArrayList(new CommandSender[]{sender}), onDone);
    }

    public TimingsReportListener(@NotNull List<CommandSender> senders) {
        this(senders, null);
    }

    public TimingsReportListener(@NotNull List<CommandSender> senders, @Nullable Runnable onDone) {
        Preconditions.checkNotNull(senders);
        Preconditions.checkArgument(!senders.isEmpty(), "senders is empty");
        this.senders = Lists.newArrayList(senders);
        this.onDone = onDone;
    }

    @Nullable
    public String getTimingsURL() {
        return this.timingsURL;
    }

    public void done() {
        this.done(null);
    }

    public void done(@Nullable String url) {
        this.timingsURL = url;
        if (this.onDone != null) {
            this.onDone.run();
        }

        for (CommandSender sender : this.senders) {
            if (sender instanceof TimingsReportListener) {
                ((TimingsReportListener)sender).done();
            }
        }
    }

    @Override
    public void sendMessage(@NotNull Identity source, @NotNull Component message, @NotNull MessageType type) {
        super.sendMessage(source, message, type);
    }

    @NotNull
    public Iterable<? extends Audience> audiences() {
        return this.senders;
    }

    @Override
    public void sendMessage(@NotNull String message) {
        this.senders.forEach(sender -> sender.sendMessage(message));
    }

    public void addConsoleIfNeeded() {
        boolean hasConsole = false;

        for (CommandSender sender : this.senders) {
            if (sender instanceof ConsoleCommandSender || sender instanceof RemoteConsoleCommandSender) {
                hasConsole = true;
            }
        }

        if (!hasConsole) {
            this.senders.add(Bukkit.getConsoleSender());
        }
    }
}
