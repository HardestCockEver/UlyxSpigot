package io.papermc.paper.registry.data.dialog.type;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.set.RegistrySet;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public non-sealed interface DialogListType extends DialogType {
    @Contract(pure = true)
    RegistrySet<Dialog> dialogs();

    @Contract(pure = true)
    @Nullable ActionButton exitAction();

    @Contract(pure = true)
    @Positive int columns();

    @Contract(pure = true)
    @Range(from = 1L, to = 1024L) int buttonWidth();

    @NonExtendable
    public interface Builder {
        @Contract(value = "_ -> this", mutates = "this")
        DialogListType.Builder exitAction(@Nullable ActionButton var1);

        @Contract(value = "_ -> this", mutates = "this")
        DialogListType.Builder columns(@Positive int var1);

        @Contract(value = "_ -> this", mutates = "this")
        DialogListType.Builder buttonWidth(@Range(from = 1L, to = 1024L) int var1);

        @Contract(value = "-> new", pure = true)
        DialogListType build();
    }
}
