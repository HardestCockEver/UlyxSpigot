package io.papermc.paper.event.entity;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Tameable;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class TameableDeathMessageEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private Component deathMessage;
    private boolean cancelled;

    @Internal
    public TameableDeathMessageEvent(Tameable tameable, Component deathMessage) {
        super(tameable);
        this.deathMessage = deathMessage;
    }

    public void deathMessage(Component deathMessage) {
        this.deathMessage = deathMessage;
    }

    public Component deathMessage() {
        return this.deathMessage;
    }

    public Tameable getEntity() {
        return (Tameable)super.getEntity();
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
