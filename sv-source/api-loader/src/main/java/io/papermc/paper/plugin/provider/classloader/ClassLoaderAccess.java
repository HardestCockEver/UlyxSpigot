package io.papermc.paper.plugin.provider.classloader;

import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Internal
public interface ClassLoaderAccess {
    boolean canAccess(ConfiguredPluginClassLoader var1);
}
