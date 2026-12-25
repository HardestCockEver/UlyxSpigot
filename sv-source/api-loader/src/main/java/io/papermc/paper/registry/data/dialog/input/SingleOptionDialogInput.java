package io.papermc.paper.registry.data.dialog.input;

import io.papermc.paper.registry.data.dialog.DialogInstancesProvider;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public non-sealed interface SingleOptionDialogInput extends DialogInput {
    @Contract(pure = true)
    @Range(from = 1L, to = 1024L) int width();

    @Contract(pure = true)
    @Unmodifiable List<SingleOptionDialogInput.OptionEntry> entries();

    @Contract(pure = true)
    Component label();

    @Contract(pure = true)
    boolean labelVisible();

    @NonExtendable
    public interface Builder {
        @Contract(value = "_ -> this", mutates = "this")
        SingleOptionDialogInput.Builder width(@Range(from = 1L, to = 1024L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        SingleOptionDialogInput.Builder labelVisible(boolean var1);

        @Contract(value = "-> new", pure = true)
        SingleOptionDialogInput build();
    }

    @NonExtendable
    public interface OptionEntry {
        @Contract(pure = true, value = "_, _, _ -> new")
        static SingleOptionDialogInput.OptionEntry create(String id, @Nullable Component display, boolean initial) {
            return DialogInstancesProvider.instance().singleOptionEntry(id, display, initial);
        }

        @Contract(pure = true)
        String id();

        @Contract(pure = true)
        @Nullable Component display();

        @Contract(pure = true)
        boolean initial();
    }
}
