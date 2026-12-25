package org.bukkit.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.MainHand;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.Obsolete;

@Obsolete
public class PlayerChangedMainHandEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final MainHand newMainHand;

    @Internal
    public PlayerChangedMainHandEvent(@NotNull Player player, @NotNull MainHand newMainHand) {
        super(player);
        this.newMainHand = newMainHand;
    }

    @Deprecated(since = "1.21.4", forRemoval = true)
    @NotNull
    public MainHand getMainHand() {
        return this.newMainHand == MainHand.LEFT ? MainHand.RIGHT : MainHand.LEFT;
    }

    @NotNull
    public MainHand getNewMainHand() {
        return this.newMainHand;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
