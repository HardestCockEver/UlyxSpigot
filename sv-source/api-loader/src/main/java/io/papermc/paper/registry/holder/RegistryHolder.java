package io.papermc.paper.registry.holder;

import io.papermc.paper.registry.TypedKey;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
public sealed interface RegistryHolder<API, ENTRY> permits RegistryHolder.Reference, RegistryHolder.Inlined {
    @NonExtendable
    public non-sealed interface Inlined<API, ENTRY> extends RegistryHolder<API, ENTRY> {
        ENTRY entry();
    }

    @NonExtendable
    public non-sealed interface Reference<API, ENTRY> extends RegistryHolder<API, ENTRY> {
        TypedKey<API> key();
    }
}
