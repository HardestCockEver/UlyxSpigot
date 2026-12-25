package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.text.Filtered;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import org.checkerframework.common.value.qual.IntRange;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface WrittenBookContent {
    @Contract(value = "_, _ -> new", pure = true)
    static WrittenBookContent.Builder writtenBookContent(String title, String author) {
        return writtenBookContent(Filtered.of(title, null), author);
    }

    @Contract(value = "_, _ -> new", pure = true)
    static WrittenBookContent.Builder writtenBookContent(Filtered<String> title, String author) {
        return ItemComponentTypesBridge.bridge().writtenBookContent(title, author);
    }

    @Contract(pure = true)
    Filtered<String> title();

    @Contract(pure = true)
    String author();

    @Contract(pure = true)
    @IntRange(from = 0L, to = 3L) int generation();

    @Contract(pure = true)
    @Unmodifiable List<Filtered<Component>> pages();

    @Contract(pure = true)
    boolean resolved();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<WrittenBookContent> {
        @Contract(value = "_ -> this", mutates = "this")
        WrittenBookContent.Builder title(String var1);

        @Contract(value = "_ -> this", mutates = "this")
        WrittenBookContent.Builder filteredTitle(Filtered<String> var1);

        @Contract(value = "_ -> this", mutates = "this")
        WrittenBookContent.Builder author(String var1);

        @Contract(value = "_ -> this", mutates = "this")
        WrittenBookContent.Builder generation(@IntRange(from = 0L, to = 3L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        WrittenBookContent.Builder resolved(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        WrittenBookContent.Builder addPage(ComponentLike var1);

        @Contract(value = "_ -> this", mutates = "this")
        WrittenBookContent.Builder addPages(List<? extends ComponentLike> var1);

        @Contract(value = "_ -> this", mutates = "this")
        WrittenBookContent.Builder addFilteredPage(Filtered<? extends ComponentLike> var1);

        @Contract(value = "_ -> this", mutates = "this")
        WrittenBookContent.Builder addFilteredPages(List<Filtered<? extends ComponentLike>> var1);
    }
}
