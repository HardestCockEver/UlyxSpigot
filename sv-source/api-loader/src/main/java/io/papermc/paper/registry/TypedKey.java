package io.papermc.paper.registry;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern;
import org.jspecify.annotations.NullMarked;

@NullMarked
public sealed interface TypedKey<T> extends Key permits TypedKeyImpl {
    Key key();

    RegistryKey<T> registryKey();

    static <T> TypedKey<T> create(RegistryKey<T> registryKey, Key key) {
        return new TypedKeyImpl<>(key, registryKey);
    }

    static <T> TypedKey<T> create(RegistryKey<T> registryKey, @KeyPattern String key) {
        return create(registryKey, Key.key(key));
    }
}
