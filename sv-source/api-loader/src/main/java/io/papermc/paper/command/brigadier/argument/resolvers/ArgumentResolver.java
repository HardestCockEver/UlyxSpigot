package io.papermc.paper.command.brigadier.argument.resolvers;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface ArgumentResolver<T> {
    T resolve(CommandSourceStack var1) throws CommandSyntaxException;
}
