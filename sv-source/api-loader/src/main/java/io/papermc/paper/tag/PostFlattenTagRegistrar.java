package io.papermc.paper.tag;

import io.papermc.paper.plugin.lifecycle.event.registrar.Registrar;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.tag.TagKey;
import java.util.Collection;
import java.util.Map;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface PostFlattenTagRegistrar<T> extends Registrar {
    RegistryKey<T> registryKey();

    @Contract(value = "-> new", pure = true)
    @Unmodifiable Map<TagKey<T>, Collection<TypedKey<T>>> getAllTags();

    @Contract(pure = true)
    boolean hasTag(TagKey<T> var1);

    @Contract(value = "_ -> new", pure = true)
    @Unmodifiable Collection<TypedKey<T>> getTag(TagKey<T> var1);

    @Contract(mutates = "this")
    void addToTag(TagKey<T> var1, Collection<TypedKey<T>> var2);

    @Contract(mutates = "this")
    void setTag(TagKey<T> var1, Collection<TypedKey<T>> var2);
}
