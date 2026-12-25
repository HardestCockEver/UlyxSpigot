package org.bukkit.event.player;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerExpChangeEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    @Nullable
    private final Entity source;
    private int exp;

    @Internal
    public PlayerExpChangeEvent(@NotNull Player player, int expAmount) {
        this(player, null, expAmount);
    }

    @Internal
    public PlayerExpChangeEvent(@NotNull Player player, @Nullable Entity sourceEntity, int expAmount) {
        super(player);
        this.source = sourceEntity;
        this.exp = expAmount;
    }

    @Nullable
    public Entity getSource() {
        return this.source;
    }

    public int getAmount() {
        return this.exp;
    }

    public void setAmount(int amount) {
        this.exp = amount;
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
