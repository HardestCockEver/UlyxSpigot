package io.papermc.paper.registry.data.dialog.input;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public non-sealed interface BooleanDialogInput extends DialogInput {
    @Contract(pure = true)
    Component label();

    @Contract(pure = true)
    boolean initial();

    @Contract(pure = true)
    String onTrue();

    @Contract(pure = true)
    String onFalse();

    @NonExtendable
    public interface Builder {
        @Contract(value = "_ -> this", mutates = "this")
        BooleanDialogInput.Builder initial(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        BooleanDialogInput.Builder onTrue(String var1);

        @Contract(value = "_ -> this", mutates = "this")
        BooleanDialogInput.Builder onFalse(String var1);

        @Contract(value = "-> new", pure = true)
        BooleanDialogInput build();
    }
}
