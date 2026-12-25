package io.papermc.paper.registry;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Namespace;
import net.kyori.adventure.key.KeyPattern.Value;
import org.jspecify.annotations.NullMarked;

@NullMarked
record TypedKeyImpl<T>(Key key, RegistryKey<T> registryKey) implements TypedKey<T> {
    @Namespace
    public String namespace() {
        return this.key.namespace();
    }

    @Value
    public String value() {
        return this.key.value();
    }

    public String asString() {
        return this.key.asString();
    }
}
