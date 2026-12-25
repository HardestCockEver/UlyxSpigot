package io.papermc.paper.registry.data.dialog.input;

import net.kyori.adventure.text.Component;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public non-sealed interface NumberRangeDialogInput extends DialogInput {
    @Contract(pure = true)
    @Range(from = 1L, to = 1024L) int width();

    @Contract(pure = true)
    Component label();

    @Contract(pure = true)
    String labelFormat();

    @Contract(pure = true)
    float start();

    @Contract(pure = true)
    float end();

    @Contract(pure = true)
    @Nullable Float initial();

    @Contract(pure = true)
    @Positive @Nullable Float step();

    @NonExtendable
    public interface Builder {
        @Contract(value = "_ -> this", mutates = "this")
        NumberRangeDialogInput.Builder width(@Range(from = 1L, to = 1024L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        NumberRangeDialogInput.Builder labelFormat(String var1);

        @Contract(value = "_ -> this", mutates = "this")
        NumberRangeDialogInput.Builder initial(@Nullable Float var1);

        @Contract(value = "_ -> this", mutates = "this")
        NumberRangeDialogInput.Builder step(@Positive @Nullable Float var1);

        @Contract(pure = true, value = "-> new")
        NumberRangeDialogInput build();
    }
}
