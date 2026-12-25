package io.papermc.paper.registry;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface RegistryBuilderFactory<T, B extends RegistryBuilder<T>> {
    @Contract("-> new")
    B empty();

    @Contract("_ -> new")
    B copyFrom(TypedKey<T> var1);
}
