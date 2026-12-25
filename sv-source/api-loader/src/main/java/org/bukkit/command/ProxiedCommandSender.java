package org.bukkit.command;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.MessageType;
import net.kyori.adventure.audience.ForwardingAudience.Single;
import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

public interface ProxiedCommandSender extends CommandSender, Single {
    @NotNull
    CommandSender getCaller();

    @NotNull
    CommandSender getCallee();

    @Override
    default void sendMessage(@NotNull Identity source, @NotNull Component message, @NotNull MessageType type) {
        super.sendMessage(source, message, type);
    }

    @NotNull
    default Audience audience() {
        return this.getCaller();
    }
}
