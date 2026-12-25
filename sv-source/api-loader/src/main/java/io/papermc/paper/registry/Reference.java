package io.papermc.paper.registry;

import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true, since = "1.20.6")
public interface Reference<T extends Keyed> extends Keyed {
    @Deprecated(forRemoval = true, since = "1.20.6")
    @NotNull
    T value();

    @Deprecated(forRemoval = true, since = "1.20.6")
    @Nullable
    T valueOrNull();

    @Deprecated(forRemoval = true, since = "1.20.6")
    @NotNull
    static <T extends Keyed> Reference<T> create(@NotNull Registry<T> registry, @NotNull NamespacedKey key) {
        return new ReferenceImpl<>(registry, key);
    }
}
