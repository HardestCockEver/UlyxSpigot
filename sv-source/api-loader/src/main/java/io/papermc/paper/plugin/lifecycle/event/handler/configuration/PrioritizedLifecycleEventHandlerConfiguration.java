package io.papermc.paper.plugin.lifecycle.event.handler.configuration;

import io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface PrioritizedLifecycleEventHandlerConfiguration<O extends LifecycleEventOwner> extends LifecycleEventHandlerConfiguration<O> {
    @Contract("_ -> this")
    PrioritizedLifecycleEventHandlerConfiguration<O> priority(int var1);

    @Contract("-> this")
    PrioritizedLifecycleEventHandlerConfiguration<O> monitor();
}
