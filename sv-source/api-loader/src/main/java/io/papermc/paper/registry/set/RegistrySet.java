package io.papermc.paper.registry.set;

import com.google.common.collect.Lists;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import org.bukkit.Keyed;
import org.jetbrains.annotations.Contract;

public sealed interface RegistrySet<T> permits RegistryKeySet, RegistryValueSet {
    @Contract(value = "_, _ -> new", pure = true)
    static <T> RegistryValueSet<T> valueSet(RegistryKey<T> registryKey, Iterable<? extends T> values) {
        return RegistryValueSetImpl.create(registryKey, values);
    }

    @Contract(value = "_, _ -> new", pure = true)
    static <T extends Keyed> RegistryKeySet<T> keySetFromValues(RegistryKey<T> registryKey, Iterable<? extends T> values) {
        return RegistryKeySetImpl.create(registryKey, values);
    }

    @SafeVarargs
    static <T extends Keyed> RegistryKeySet<T> keySet(RegistryKey<T> registryKey, TypedKey<T>... keys) {
        return keySet(registryKey, Lists.newArrayList(keys));
    }

    @Contract(value = "_, _ -> new", pure = true)
    static <T extends Keyed> RegistryKeySet<T> keySet(RegistryKey<T> registryKey, Iterable<TypedKey<T>> keys) {
        return new RegistryKeySetImpl<>(registryKey, Lists.newArrayList(keys));
    }

    RegistryKey<T> registryKey();

    int size();

    default boolean isEmpty() {
        return this.size() == 0;
    }
}
