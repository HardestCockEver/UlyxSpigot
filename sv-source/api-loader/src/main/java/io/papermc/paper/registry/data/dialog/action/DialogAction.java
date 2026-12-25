package io.papermc.paper.registry.data.dialog.action;

import io.papermc.paper.registry.data.dialog.DialogInstancesProvider;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.ClickCallback.Options;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

public sealed interface DialogAction permits DialogAction.CommandTemplateAction, DialogAction.CustomClickAction, DialogAction.StaticAction {
    @Contract(pure = true, value = "_ -> new")
    static DialogAction.CommandTemplateAction commandTemplate(String template) {
        return DialogInstancesProvider.instance().commandTemplate(template);
    }

    @Contract(pure = true, value = "_ -> new")
    static DialogAction.StaticAction staticAction(ClickEvent value) {
        return DialogInstancesProvider.instance().staticAction(value);
    }

    @Contract(pure = true, value = "_, _ -> new")
    static DialogAction.CustomClickAction customClick(Key id, @Nullable BinaryTagHolder additions) {
        return DialogInstancesProvider.instance().customClick(id, additions);
    }

    @Contract(pure = true, value = "_, _ -> new")
    static DialogAction.CustomClickAction customClick(DialogActionCallback callback, Options options) {
        return DialogInstancesProvider.instance().register(callback, options);
    }

    @NonExtendable
    public non-sealed interface CommandTemplateAction extends DialogAction {
        @Contract(pure = true)
        String template();
    }

    @NonExtendable
    public non-sealed interface CustomClickAction extends DialogAction {
        @Contract(pure = true)
        Key id();

        @Contract(pure = true)
        @Nullable BinaryTagHolder additions();
    }

    @NonExtendable
    public non-sealed interface StaticAction extends DialogAction {
        @Contract(pure = true)
        ClickEvent value();
    }
}
