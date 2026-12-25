package io.papermc.paper.registry.data.dialog.type;

import io.papermc.paper.registry.data.dialog.ActionButton;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public non-sealed interface ConfirmationType extends DialogType {
    @Contract(pure = true)
    ActionButton yesButton();

    @Contract(pure = true)
    ActionButton noButton();
}
