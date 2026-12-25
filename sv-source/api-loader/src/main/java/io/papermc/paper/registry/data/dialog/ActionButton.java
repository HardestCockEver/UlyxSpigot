package io.papermc.paper.registry.data.dialog;

import io.papermc.paper.registry.data.dialog.action.DialogAction;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public interface ActionButton {
    @Contract(value = "_, _, _, _ -> new", pure = true)
    static ActionButton create(Component label, @Nullable Component tooltip, @Range(from = 1L, to = 1024L) int width, @Nullable DialogAction action) {
        return builder(label).tooltip(tooltip).width(width).action(action).build();
    }

    @Contract(pure = true, value = "_ -> new")
    static ActionButton.Builder builder(Component label) {
        return DialogInstancesProvider.instance().actionButtonBuilder(label);
    }

    @Contract(pure = true)
    Component label();

    @Contract(pure = true)
    @Nullable Component tooltip();

    @Contract(pure = true)
    @Range(from = 1L, to = 1024L) int width();

    @Contract(pure = true)
    @Nullable DialogAction action();

    @NonExtendable
    public interface Builder {
        @Contract(value = "_ -> this", mutates = "this")
        ActionButton.Builder tooltip(@Nullable Component var1);

        @Contract(value = "_ -> this", mutates = "this")
        ActionButton.Builder width(@Range(from = 1L, to = 1024L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        ActionButton.Builder action(@Nullable DialogAction var1);

        @Contract(value = "-> new", pure = true)
        ActionButton build();
    }
}
