package org.bukkit.event.server;

import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;

public abstract class ServiceEvent extends ServerEvent {
    private final RegisteredServiceProvider<?> provider;

    protected ServiceEvent(@NotNull RegisteredServiceProvider<?> provider) {
        this.provider = provider;
    }

    @NotNull
    public RegisteredServiceProvider<?> getProvider() {
        return this.provider;
    }
}
