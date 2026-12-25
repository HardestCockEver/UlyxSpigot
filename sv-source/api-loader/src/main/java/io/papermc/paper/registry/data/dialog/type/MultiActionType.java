package io.papermc.paper.registry.data.dialog.type;

import io.papermc.paper.registry.data.dialog.ActionButton;
import java.util.List;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public non-sealed interface MultiActionType extends DialogType {
    @Contract(pure = true)
    @Unmodifiable List<ActionButton> actions();

    @Contract(pure = true)
    @Nullable ActionButton exitAction();

    @Contract(pure = true)
    @Positive int columns();

    @NonExtendable
    public interface Builder {
        @Contract(value = "_ -> this", mutates = "this")
        MultiActionType.Builder exitAction(@Nullable ActionButton var1);

        @Contract(value = "_ -> this", mutates = "this")
        MultiActionType.Builder columns(@Positive int var1);

        @Contract(value = "-> new", pure = true)
        MultiActionType build();
    }
}
