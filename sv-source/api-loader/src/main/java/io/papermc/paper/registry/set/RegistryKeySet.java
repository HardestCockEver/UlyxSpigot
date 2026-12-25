package io.papermc.paper.registry.set;

import io.papermc.paper.registry.TypedKey;
import java.util.Collection;
import java.util.Iterator;
import org.bukkit.Keyed;
import org.bukkit.Registry;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public non-sealed interface RegistryKeySet<T extends Keyed> extends Iterable<TypedKey<T>>, RegistrySet<T> {
    @Override
    default int size() {
        return this.values().size();
    }

    @Unmodifiable Collection<TypedKey<T>> values();

    @Unmodifiable Collection<T> resolve(Registry<T> var1);

    boolean contains(TypedKey<T> var1);

    @Override
    default Iterator<TypedKey<T>> iterator() {
        return this.values().iterator();
    }
}
