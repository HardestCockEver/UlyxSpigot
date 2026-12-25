package io.papermc.paper.registry.data.dialog.type;

import io.papermc.paper.registry.data.dialog.ActionButton;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public non-sealed interface ServerLinksType extends DialogType {
    @Contract(pure = true)
    @Nullable ActionButton exitAction();

    @Contract(pure = true)
    @Positive int columns();

    @Contract(pure = true)
    @Range(from = 1L, to = 1024L) int buttonWidth();
}
