package org.bukkit.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public abstract class PlayerEvent extends Event {
    protected Player player;

    protected PlayerEvent(@NotNull Player player) {
        this.player = player;
    }

    protected PlayerEvent(@NotNull Player player, boolean async) {
        super(async);
        this.player = player;
    }

    @NotNull
    public final Player getPlayer() {
        return this.player;
    }
}
