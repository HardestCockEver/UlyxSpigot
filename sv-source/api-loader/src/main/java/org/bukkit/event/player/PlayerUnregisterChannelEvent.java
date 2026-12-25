package org.bukkit.event.player;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerUnregisterChannelEvent extends PlayerChannelEvent {
    @Internal
    public PlayerUnregisterChannelEvent(@NotNull Player player, @NotNull String channel) {
        super(player, channel);
    }
}
