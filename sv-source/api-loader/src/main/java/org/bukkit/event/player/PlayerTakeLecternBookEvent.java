package org.bukkit.event.player;

import org.bukkit.block.Lectern;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerTakeLecternBookEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Lectern lectern;
    private boolean cancelled;

    @Internal
    public PlayerTakeLecternBookEvent(@NotNull Player player, @NotNull Lectern lectern) {
        super(player);
        this.lectern = lectern;
    }

    @NotNull
    public Lectern getLectern() {
        return this.lectern;
    }

    @Nullable
    public ItemStack getBook() {
        return this.lectern.getInventory().getItem(0);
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
}
