package io.papermc.paper.command.brigadier.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

public interface CustomArgumentType<T, N> extends ArgumentType<T> {
    T parse(StringReader var1) throws CommandSyntaxException;

    default <S> T parse(StringReader reader, S source) throws CommandSyntaxException {
        return (T)super.parse(reader, source);
    }

    ArgumentType<N> getNativeType();

    @NonExtendable
    default Collection<String> getExamples() {
        return this.getNativeType().getExamples();
    }

    default <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        return super.listSuggestions(context, builder);
    }

    public interface Converted<T, N> extends CustomArgumentType<T, N> {
        @NonExtendable
        @Override
        default T parse(StringReader reader) throws CommandSyntaxException {
            return this.convert((N)this.getNativeType().parse(reader));
        }

        @NonExtendable
        @Override
        default <S> T parse(StringReader reader, S source) throws CommandSyntaxException {
            return this.convert((N)this.getNativeType().parse(reader, source), source);
        }

        T convert(N var1) throws CommandSyntaxException;

        default <S> T convert(N nativeType, S source) throws CommandSyntaxException {
            return this.convert(nativeType);
        }
    }
}
