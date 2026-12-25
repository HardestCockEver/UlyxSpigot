package org.bukkit.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerExpCooldownChangeEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PlayerExpCooldownChangeEvent.ChangeReason reason;
    private int newCooldown;

    @Internal
    public PlayerExpCooldownChangeEvent(@NotNull Player player, int newCooldown, @NotNull PlayerExpCooldownChangeEvent.ChangeReason reason) {
        super(player);
        this.newCooldown = newCooldown;
        this.reason = reason;
    }

    @NotNull
    public PlayerExpCooldownChangeEvent.ChangeReason getReason() {
        return this.reason;
    }

    public int getNewCooldown() {
        return this.newCooldown;
    }

    public void setNewCooldown(int newCooldown) {
        this.newCooldown = newCooldown;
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

    public static enum ChangeReason {
        PICKUP_ORB,
        PLUGIN;
    }
}
