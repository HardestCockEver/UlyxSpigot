package io.papermc.paper.registry.data.dialog.type;

import io.papermc.paper.registry.data.dialog.ActionButton;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public non-sealed interface NoticeType extends DialogType {
    @Contract(pure = true)
    ActionButton action();
}
