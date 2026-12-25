package org.bukkit.event;

import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

public abstract class Event {
    private String name;
    private final boolean isAsync;

    public Event() {
        this(false);
    }

    public Event(boolean isAsync) {
        this.isAsync = isAsync;
    }

    public boolean callEvent() {
        Bukkit.getPluginManager().callEvent(this);
        return this instanceof Cancellable ? !((Cancellable)this).isCancelled() : true;
    }

    @NotNull
    public String getEventName() {
        if (this.name == null) {
            this.name = this.getClass().getSimpleName();
        }

        return this.name;
    }

    @NotNull
    public abstract HandlerList getHandlers();

    public final boolean isAsynchronous() {
        return this.isAsync;
    }

    public static enum Result {
        DENY,
        DEFAULT,
        ALLOW;
    }
}
