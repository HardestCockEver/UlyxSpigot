package io.papermc.paper.plugin.lifecycle.event;

import io.papermc.paper.plugin.configuration.PluginMeta;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface LifecycleEventOwner {
    PluginMeta getPluginMeta();
}
