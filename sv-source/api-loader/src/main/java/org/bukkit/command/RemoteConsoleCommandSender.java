package org.bukkit.command;

import java.net.SocketAddress;
import org.jetbrains.annotations.NotNull;

public interface RemoteConsoleCommandSender extends CommandSender {
    @NotNull
    SocketAddress getAddress();
}
