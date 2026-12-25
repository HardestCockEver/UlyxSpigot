package io.papermc.paper.registry.data.dialog.body;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;

public non-sealed interface PlainMessageDialogBody extends DialogBody {
    @Contract(pure = true)
    Component contents();

    @Contract(pure = true)
    @Range(from = 1L, to = 1024L) int width();
}
