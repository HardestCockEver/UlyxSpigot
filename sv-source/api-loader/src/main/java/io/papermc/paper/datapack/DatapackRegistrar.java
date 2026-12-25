package io.papermc.paper.datapack;

import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.registrar.Registrar;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@NonExtendable
@Experimental
public interface DatapackRegistrar extends Registrar {
    @Contract(pure = true)
    boolean hasPackDiscovered(String var1);

    @Contract(pure = true)
    DiscoveredDatapack getDiscoveredPack(String var1);

    @Contract(mutates = "this")
    boolean removeDiscoveredPack(String var1);

    @Contract(pure = true)
    @Unmodifiable Map<String, DiscoveredDatapack> getDiscoveredPacks();

    default @Nullable DiscoveredDatapack discoverPack(URI uri, String id) throws IOException {
        return this.discoverPack(uri, id, c -> {});
    }

    @Nullable DiscoveredDatapack discoverPack(URI var1, String var2, Consumer<DatapackRegistrar.Configurer> var3) throws IOException;

    default @Nullable DiscoveredDatapack discoverPack(Path path, String id) throws IOException {
        return this.discoverPack(path, id, c -> {});
    }

    @Nullable DiscoveredDatapack discoverPack(Path var1, String var2, Consumer<DatapackRegistrar.Configurer> var3) throws IOException;

    @Nullable DiscoveredDatapack discoverPack(PluginMeta var1, URI var2, String var3, Consumer<DatapackRegistrar.Configurer> var4) throws IOException;

    @Nullable DiscoveredDatapack discoverPack(PluginMeta var1, Path var2, String var3, Consumer<DatapackRegistrar.Configurer> var4) throws IOException;

    @NonExtendable
    @Experimental
    public interface Configurer {
        @Contract(value = "_ -> this", mutates = "this")
        DatapackRegistrar.Configurer title(Component var1);

        @Contract(value = "_ -> this", mutates = "this")
        DatapackRegistrar.Configurer autoEnableOnServerStart(boolean var1);

        @Contract(value = "_, _ -> this", mutates = "this")
        DatapackRegistrar.Configurer position(boolean var1, Datapack.Position var2);
    }
}
