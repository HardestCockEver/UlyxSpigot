package org.bukkit.event.player;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerBedLeaveEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Block bed;
    private boolean setBedSpawn;
    private boolean cancelled;

    @Internal
    public PlayerBedLeaveEvent(@NotNull Player player, @NotNull Block bed, boolean setBedSpawn) {
        super(player);
        this.bed = bed;
        this.setBedSpawn = setBedSpawn;
    }

    @NotNull
    public Block getBed() {
        return this.bed;
    }

    @Deprecated(forRemoval = true)
    public boolean shouldSetSpawnLocation() {
        return this.setBedSpawn;
    }

    @Deprecated(forRemoval = true)
    public void setSpawnLocation(boolean setBedSpawn) {
        this.setBedSpawn = setBedSpawn;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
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
