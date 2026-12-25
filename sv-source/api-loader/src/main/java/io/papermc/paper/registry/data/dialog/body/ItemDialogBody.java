package io.papermc.paper.registry.data.dialog.body;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public non-sealed interface ItemDialogBody extends DialogBody {
    @Contract(pure = true)
    ItemStack item();

    @Contract(pure = true)
    @Nullable PlainMessageDialogBody description();

    @Contract(pure = true)
    boolean showDecorations();

    @Contract(pure = true)
    boolean showTooltip();

    @Contract(pure = true)
    @Range(from = 1L, to = 256L) int width();

    @Contract(pure = true)
    @Range(from = 1L, to = 256L) int height();

    @NonExtendable
    public interface Builder {
        @Contract(value = "_ -> this", mutates = "this")
        ItemDialogBody.Builder description(@Nullable PlainMessageDialogBody var1);

        @Contract(value = "_ -> this", mutates = "this")
        ItemDialogBody.Builder showDecorations(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        ItemDialogBody.Builder showTooltip(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        ItemDialogBody.Builder width(@Range(from = 1L, to = 256L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        ItemDialogBody.Builder height(@Range(from = 1L, to = 256L) int var1);

        @Contract(value = "-> new", pure = true)
        ItemDialogBody build();
    }
}
