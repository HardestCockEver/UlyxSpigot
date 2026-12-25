package org.bukkit.event.player;

import org.bukkit.Warning;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

@Deprecated(forRemoval = true)
@Warning
public class PlayerSignOpenEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Sign sign;
    private final Side side;
    private final PlayerSignOpenEvent.Cause cause;
    private boolean cancelled;

    @Internal
    public PlayerSignOpenEvent(@NotNull Player player, @NotNull Sign sign, @NotNull Side side, @NotNull PlayerSignOpenEvent.Cause cause) {
        super(player);
        this.sign = sign;
        this.side = side;
        this.cause = cause;
    }

    @NotNull
    public Sign getSign() {
        return this.sign;
    }

    @NotNull
    public Side getSide() {
        return this.side;
    }

    @NotNull
    public PlayerSignOpenEvent.Cause getCause() {
        return this.cause;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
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

    public static enum Cause {
        INTERACT,
        PLACE,
        PLUGIN,
        UNKNOWN;
    }
}
