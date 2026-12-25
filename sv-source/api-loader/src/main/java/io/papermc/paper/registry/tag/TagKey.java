package io.papermc.paper.registry.tag;

import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern;
import net.kyori.adventure.key.Keyed;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;

@NullMarked
public sealed interface TagKey<T> extends Keyed permits TagKeyImpl {
    @Contract(value = "_, _ -> new", pure = true)
    static <T> TagKey<T> create(RegistryKey<T> registryKey, Key key) {
        return new TagKeyImpl<>(registryKey, key);
    }

    static <T> TagKey<T> create(RegistryKey<T> registryKey, @KeyPattern String key) {
        return create(registryKey, Key.key(key));
    }

    RegistryKey<T> registryKey();
}
