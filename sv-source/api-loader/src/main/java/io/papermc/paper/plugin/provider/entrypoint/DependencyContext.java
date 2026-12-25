package io.papermc.paper.plugin.provider.entrypoint;

import io.papermc.paper.plugin.configuration.PluginMeta;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Internal
public interface DependencyContext {
    boolean isTransitiveDependency(PluginMeta var1, PluginMeta var2);

    boolean hasDependency(String var1);
}
