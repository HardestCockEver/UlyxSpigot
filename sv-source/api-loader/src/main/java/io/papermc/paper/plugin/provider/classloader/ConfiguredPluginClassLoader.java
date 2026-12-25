package io.papermc.paper.plugin.provider.classloader;

import io.papermc.paper.plugin.configuration.PluginMeta;
import java.io.Closeable;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Internal
public interface ConfiguredPluginClassLoader extends Closeable {
    PluginMeta getConfiguration();

    Class<?> loadClass(String var1, boolean var2, boolean var3, boolean var4) throws ClassNotFoundException;

    void init(JavaPlugin var1);

    @Nullable JavaPlugin getPlugin();

    @Nullable PluginClassLoaderGroup getGroup();
}
