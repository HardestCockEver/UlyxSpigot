package io.papermc.paper.tag;

import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Keyed;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface TagEntry<T> extends Keyed {
    @Contract(value = "_ -> new", pure = true)
    static <T> TagEntry<T> valueEntry(TypedKey<T> entryKey) {
        return valueEntry(entryKey, true);
    }

    @Contract(value = "_, _ -> new", pure = true)
    static <T> TagEntry<T> valueEntry(TypedKey<T> entryKey, boolean isRequired) {
        return new TagEntryImpl<>(entryKey.key(), false, isRequired);
    }

    @Contract(value = "_ -> new", pure = true)
    static <T> TagEntry<T> tagEntry(TagKey<T> tagKey) {
        return tagEntry(tagKey, true);
    }

    @Contract(value = "_, _ -> new", pure = true)
    static <T> TagEntry<T> tagEntry(TagKey<T> tagKey, boolean isRequired) {
        return new TagEntryImpl<>(tagKey.key(), true, isRequired);
    }

    @Contract(pure = true)
    boolean isTag();

    @Contract(pure = true)
    boolean isRequired();
}
