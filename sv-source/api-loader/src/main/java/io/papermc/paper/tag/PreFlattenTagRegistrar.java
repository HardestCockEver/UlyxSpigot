package io.papermc.paper.tag;

import io.papermc.paper.plugin.lifecycle.event.registrar.Registrar;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface PreFlattenTagRegistrar<T> extends Registrar {
    RegistryKey<T> registryKey();

    @Contract(value = "-> new", pure = true)
    @Unmodifiable Map<TagKey<T>, Collection<TagEntry<T>>> getAllTags();

    @Contract(pure = true)
    boolean hasTag(TagKey<T> var1);

    @Contract(value = "_ -> new", pure = true)
    @Unmodifiable List<TagEntry<T>> getTag(TagKey<T> var1);

    @Contract(mutates = "this")
    void addToTag(TagKey<T> var1, Collection<TagEntry<T>> var2);

    @Contract(mutates = "this")
    void setTag(TagKey<T> var1, Collection<TagEntry<T>> var2);
}
