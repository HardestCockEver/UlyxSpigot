package io.papermc.paper.registry.set;

import com.google.common.base.Preconditions;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
record RegistryKeySetImpl<T extends Keyed>(RegistryKey<T> registryKey, List<TypedKey<T>> values) implements RegistryKeySet<T> {
    RegistryKeySetImpl(RegistryKey<T> registryKey, List<TypedKey<T>> values) {
        values = List.copyOf(values);
        this.registryKey = registryKey;
        this.values = values;
    }

    static <T extends Keyed> RegistryKeySet<T> create(RegistryKey<T> registryKey, Iterable<? extends T> values) {
        Registry<T> registry = RegistryAccess.registryAccess().getRegistry(registryKey);
        ArrayList<TypedKey<T>> keys = new ArrayList<>();

        for (T value : values) {
            NamespacedKey key = registry.getKey(value);
            Preconditions.checkArgument(key != null, value + " does not have a key in " + registryKey);
            keys.add(TypedKey.create(registryKey, key));
        }

        return new RegistryKeySetImpl<>(registryKey, keys);
    }

    @Override
    public boolean contains(TypedKey<T> valueKey) {
        return this.values.contains(valueKey);
    }

    @Override
    public Collection<T> resolve(Registry<T> registry) {
        List<T> values = new ArrayList<>(this.values.size());

        for (TypedKey<T> key : this.values) {
            T value = registry.get(key.key());
            Preconditions.checkState(value != null, "Trying to access unbound TypedKey: " + key);
            values.add(value);
        }

        return Collections.unmodifiableList(values);
    }
}
