package org.bukkit.plugin;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

public class RegisteredListener {
    private final Listener listener;
    private final EventPriority priority;
    private final Plugin plugin;
    private final EventExecutor executor;
    private final boolean ignoreCancelled;

    public RegisteredListener(
        @NotNull Listener listener, @NotNull EventExecutor executor, @NotNull EventPriority priority, @NotNull Plugin plugin, boolean ignoreCancelled
    ) {
        this.listener = listener;
        this.priority = priority;
        this.plugin = plugin;
        this.executor = executor;
        this.ignoreCancelled = ignoreCancelled;
    }

    @NotNull
    public Listener getListener() {
        return this.listener;
    }

    @NotNull
    public Plugin getPlugin() {
        return this.plugin;
    }

    @NotNull
    public EventPriority getPriority() {
        return this.priority;
    }

    public void callEvent(@NotNull Event event) throws EventException {
        if (!(event instanceof Cancellable) || !((Cancellable)event).isCancelled() || !this.isIgnoringCancelled()) {
            this.executor.execute(this.listener, event);
        }
    }

    public boolean isIgnoringCancelled() {
        return this.ignoreCancelled;
    }

    @NotNull
    public EventExecutor getExecutor() {
        return this.executor;
    }

    @Override
    public String toString() {
        return "RegisteredListener{plugin=\""
            + this.plugin.getName()
            + "\", listener=\""
            + this.listener
            + "\", executor=\""
            + this.executor
            + "\", priority=\""
            + this.priority.name()
            + " ("
            + this.priority.getSlot()
            + ")\", ignoringCancelled="
            + this.ignoreCancelled
            + "}";
    }
}
