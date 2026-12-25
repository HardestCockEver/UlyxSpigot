package io.papermc.paper.event.entity;

import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class ElderGuardianAppearanceEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Player affectedPlayer;
    private boolean cancelled;

    @Internal
    public ElderGuardianAppearanceEvent(ElderGuardian guardian, Player affectedPlayer) {
        super(guardian);
        this.affectedPlayer = affectedPlayer;
    }

    public Player getAffectedPlayer() {
        return this.affectedPlayer;
    }

    public ElderGuardian getEntity() {
        return (ElderGuardian)super.getEntity();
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
}
