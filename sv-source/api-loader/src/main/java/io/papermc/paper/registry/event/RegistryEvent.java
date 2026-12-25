package io.papermc.paper.registry.event;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEvent;
import io.papermc.paper.registry.RegistryKey;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface RegistryEvent<T> extends LifecycleEvent {
    RegistryKey<T> registryKey();
}
