package io.papermc.paper.registry.event;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.RegistryBuilderFactory;
import io.papermc.paper.registry.TypedKey;
import java.util.function.Consumer;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface WritableRegistry<T, B extends RegistryBuilder<T>> {
    default void register(TypedKey<T> key, Consumer<? super B> value) {
        this.registerWith(key, factory -> value.accept(factory.empty()));
    }

    void registerWith(TypedKey<T> var1, Consumer<RegistryBuilderFactory<T, B>> var2);
}
