package io.papermc.paper.registry.data.dialog.input;

import io.papermc.paper.registry.data.dialog.DialogInstancesProvider;
import net.kyori.adventure.text.Component;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public non-sealed interface TextDialogInput extends DialogInput {
    @Contract(pure = true)
    @Range(from = 1L, to = 1024L) int width();

    @Contract(pure = true)
    Component label();

    @Contract(pure = true)
    boolean labelVisible();

    @Contract(pure = true)
    String initial();

    @Contract(pure = true)
    @Positive int maxLength();

    @Contract(pure = true)
    TextDialogInput.@Nullable MultilineOptions multiline();

    @NonExtendable
    public interface Builder {
        @Contract(value = "_ -> this", mutates = "this")
        TextDialogInput.Builder width(@Range(from = 1L, to = 1024L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        TextDialogInput.Builder labelVisible(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        TextDialogInput.Builder initial(String var1);

        @Contract(value = "_ -> this", mutates = "this")
        TextDialogInput.Builder maxLength(@Positive int var1);

        @Contract(value = "_ -> this", mutates = "this")
        TextDialogInput.Builder multiline(TextDialogInput.@Nullable MultilineOptions var1);

        @Contract(value = "-> new", pure = true)
        TextDialogInput build();
    }

    @NonExtendable
    public interface MultilineOptions {
        static TextDialogInput.MultilineOptions create(@Positive @Nullable Integer maxLines, @Nullable @Range(from = 1L, to = 512L) Integer height) {
            return DialogInstancesProvider.instance().multilineOptions(maxLines, height);
        }

        @Contract(pure = true)
        @Positive @Nullable Integer maxLines();

        @Contract(pure = true)
        @Nullable @Range(from = 1L, to = 512L) Integer height();
    }
}
