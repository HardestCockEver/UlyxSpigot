package io.papermc.paper.registry.set;

import java.util.Collection;
import java.util.Iterator;
import org.jetbrains.annotations.Unmodifiable;

public sealed interface RegistryValueSet<T> extends Iterable<T>, RegistrySet<T> permits RegistryValueSetImpl {
    @Override
    default int size() {
        return this.values().size();
    }

    @Unmodifiable Collection<T> values();

    @Override
    default Iterator<T> iterator() {
        return this.values().iterator();
    }
}
