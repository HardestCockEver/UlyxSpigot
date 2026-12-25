package io.papermc.paper.command.brigadier;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.InternalAPIBridge;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.registrar.Registrar;
import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.function.Predicate;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public interface Commands extends Registrar {
    static LiteralArgumentBuilder<CommandSourceStack> literal(String literal) {
        return LiteralArgumentBuilder.literal(literal);
    }

    static <T> RequiredArgumentBuilder<CommandSourceStack, T> argument(String name, ArgumentType<T> argumentType) {
        return RequiredArgumentBuilder.argument(name, argumentType);
    }

    static Predicate<CommandSourceStack> restricted(Predicate<CommandSourceStack> predicate) {
        return InternalAPIBridge.get().restricted(predicate);
    }

    @Experimental
    CommandDispatcher<CommandSourceStack> getDispatcher();

    default @Unmodifiable Set<String> register(LiteralCommandNode<CommandSourceStack> node) {
        return this.register(node, null, Collections.emptyList());
    }

    default @Unmodifiable Set<String> register(LiteralCommandNode<CommandSourceStack> node, @Nullable String description) {
        return this.register(node, description, Collections.emptyList());
    }

    default @Unmodifiable Set<String> register(LiteralCommandNode<CommandSourceStack> node, Collection<String> aliases) {
        return this.register(node, null, aliases);
    }

    @Unmodifiable Set<String> register(LiteralCommandNode<CommandSourceStack> var1, @Nullable String var2, Collection<String> var3);

    @Unmodifiable Set<String> register(PluginMeta var1, LiteralCommandNode<CommandSourceStack> var2, @Nullable String var3, Collection<String> var4);

    @Internal
    @Unmodifiable Set<String> registerWithFlags(
        PluginMeta var1, LiteralCommandNode<CommandSourceStack> var2, @Nullable String var3, Collection<String> var4, Set<CommandRegistrationFlag> var5
    );

    default @Unmodifiable Set<String> register(String label, BasicCommand basicCommand) {
        return this.register(label, null, Collections.emptyList(), basicCommand);
    }

    default @Unmodifiable Set<String> register(String label, @Nullable String description, BasicCommand basicCommand) {
        return this.register(label, description, Collections.emptyList(), basicCommand);
    }

    default @Unmodifiable Set<String> register(String label, Collection<String> aliases, BasicCommand basicCommand) {
        return this.register(label, null, aliases, basicCommand);
    }

    @Unmodifiable Set<String> register(String var1, @Nullable String var2, Collection<String> var3, BasicCommand var4);

    @Unmodifiable Set<String> register(PluginMeta var1, String var2, @Nullable String var3, Collection<String> var4, BasicCommand var5);
}
