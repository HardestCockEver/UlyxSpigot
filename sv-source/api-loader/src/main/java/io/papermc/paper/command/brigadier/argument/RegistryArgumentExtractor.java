package io.papermc.paper.command.brigadier.argument;

import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;

public final class RegistryArgumentExtractor {
    public static <T, S> TypedKey<T> getTypedKey(CommandContext<S> context, RegistryKey<T> registryKey, String name) {
        TypedKey<T> typedKey = (TypedKey<T>)context.getArgument(name, TypedKey.class);
        if (typedKey.registryKey().equals(registryKey)) {
            return typedKey;
        } else {
            throw new IllegalArgumentException(registryKey + " is not the correct registry for " + typedKey);
        }
    }

    private RegistryArgumentExtractor() {
    }
}
