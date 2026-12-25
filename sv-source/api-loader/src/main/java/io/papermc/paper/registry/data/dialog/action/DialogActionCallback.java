package io.papermc.paper.registry.data.dialog.action;

import io.papermc.paper.dialog.DialogResponseView;
import net.kyori.adventure.audience.Audience;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;

@FunctionalInterface
public interface DialogActionCallback {
    @OverrideOnly
    void accept(DialogResponseView var1, Audience var2);
}
