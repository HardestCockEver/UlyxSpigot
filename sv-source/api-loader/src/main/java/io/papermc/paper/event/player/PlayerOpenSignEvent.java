package io.papermc.paper.event.player;

import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerOpenSignEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Sign sign;
    private final Side side;
    private final PlayerOpenSignEvent.Cause cause;
    private boolean cancelled;

    @Internal
    public PlayerOpenSignEvent(Player editor, Sign sign, Side side, PlayerOpenSignEvent.Cause cause) {
        super(editor);
        this.sign = sign;
        this.side = side;
        this.cause = cause;
    }

    public Sign getSign() {
        return this.sign;
    }

    public Side getSide() {
        return this.side;
    }

    public PlayerOpenSignEvent.Cause getCause() {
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

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    public static enum Cause {
        PLACE,
        INTERACT,
        PLUGIN,
        UNKNOWN;
    }
}
