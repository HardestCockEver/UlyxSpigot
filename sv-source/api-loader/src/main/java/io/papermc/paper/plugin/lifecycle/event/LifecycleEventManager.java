package io.papermc.paper.plugin.lifecycle.event;

import io.papermc.paper.plugin.lifecycle.event.handler.LifecycleEventHandler;
import io.papermc.paper.plugin.lifecycle.event.handler.configuration.LifecycleEventHandlerConfiguration;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEventType;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface LifecycleEventManager<O extends LifecycleEventOwner> {
    default <E extends LifecycleEvent> void registerEventHandler(
        LifecycleEventType<? super O, ? extends E, ?> eventType, LifecycleEventHandler<? super E> eventHandler
    ) {
        this.registerEventHandler(eventType.newHandler(eventHandler));
    }

    void registerEventHandler(LifecycleEventHandlerConfiguration<? super O> var1);
}
