package io.papermc.paper.plugin.loader;

import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@OverrideOnly
public interface PluginLoader {
    void classloader(PluginClasspathBuilder var1);
}
