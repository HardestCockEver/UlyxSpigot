package org.bukkit.event.raid;

import org.bukkit.Raid;
import org.bukkit.World;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class RaidStopEvent extends RaidEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final RaidStopEvent.Reason reason;

    @Internal
    public RaidStopEvent(@NotNull Raid raid, @NotNull World world, @NotNull RaidStopEvent.Reason reason) {
        super(raid, world);
        this.reason = reason;
    }

    @NotNull
    public RaidStopEvent.Reason getReason() {
        return this.reason;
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

    public static enum Reason {
        PEACE,
        TIMEOUT,
        FINISHED,
        UNSPAWNABLE,
        NOT_IN_VILLAGE;
    }
}
