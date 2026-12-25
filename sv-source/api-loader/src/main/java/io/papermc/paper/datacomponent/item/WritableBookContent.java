package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.text.Filtered;
import java.util.List;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface WritableBookContent {
    @Contract(value = "-> new", pure = true)
    static WritableBookContent.Builder writeableBookContent() {
        return ItemComponentTypesBridge.bridge().writeableBookContent();
    }

    @Contract(pure = true)
    @Unmodifiable List<Filtered<String>> pages();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<WritableBookContent> {
        @Contract(value = "_ -> this", mutates = "this")
        WritableBookContent.Builder addPage(String var1);

        @Contract(value = "_ -> this", mutates = "this")
        WritableBookContent.Builder addPages(List<String> var1);

        @Contract(value = "_ -> this", mutates = "this")
        WritableBookContent.Builder addFilteredPage(Filtered<String> var1);

        @Contract(value = "_ -> this", mutates = "this")
        WritableBookContent.Builder addFilteredPages(List<Filtered<String>> var1);
    }
}
