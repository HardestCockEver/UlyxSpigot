package io.papermc.paper.registry.set;

import com.google.common.collect.Lists;
import io.papermc.paper.registry.RegistryKey;
import java.util.List;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
record RegistryValueSetImpl<T>(RegistryKey<T> registryKey, List<T> values) implements RegistryValueSet<T> {
    RegistryValueSetImpl(RegistryKey<T> registryKey, List<T> values) {
        values = List.copyOf(values);
        this.registryKey = registryKey;
        this.values = values;
    }

    static <T> RegistryValueSet<T> create(RegistryKey<T> registryKey, Iterable<? extends T> values) {
        return new RegistryValueSetImpl<>(registryKey, Lists.newArrayList(values));
    }
}
