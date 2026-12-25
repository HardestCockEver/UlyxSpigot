package io.papermc.paper.registry.data.dialog.type;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogInstancesProvider;
import io.papermc.paper.registry.set.RegistrySet;
import java.util.List;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jspecify.annotations.Nullable;

public sealed interface DialogType permits ConfirmationType, DialogListType, MultiActionType, NoticeType, ServerLinksType {
    @Contract(value = "_, _ -> new", pure = true)
    static ConfirmationType confirmation(ActionButton yesButton, ActionButton noButton) {
        return DialogInstancesProvider.instance().confirmation(yesButton, noButton);
    }

    @Contract(value = "_, _, _, _ -> new", pure = true)
    static DialogListType dialogList(
        RegistrySet<Dialog> dialogs, @Nullable ActionButton exitAction, @Positive int columns, @Range(from = 1L, to = 1024L) int buttonWidth
    ) {
        return dialogList(dialogs).exitAction(exitAction).columns(columns).buttonWidth(buttonWidth).build();
    }

    @Contract(value = "_ -> new", pure = true)
    static DialogListType.Builder dialogList(RegistrySet<Dialog> dialogs) {
        return DialogInstancesProvider.instance().dialogList(dialogs);
    }

    @Contract(value = "_, _, _ -> new", pure = true)
    static MultiActionType multiAction(List<ActionButton> actions, @Nullable ActionButton exitAction, @Positive int columns) {
        return multiAction(actions).exitAction(exitAction).columns(columns).build();
    }

    @Contract(value = "_ -> new", pure = true)
    static MultiActionType.Builder multiAction(List<ActionButton> actions) {
        return DialogInstancesProvider.instance().multiAction(actions);
    }

    @Contract(value = "-> new", pure = true)
    static NoticeType notice() {
        return DialogInstancesProvider.instance().notice();
    }

    @Contract(value = "_ -> new", pure = true)
    static NoticeType notice(ActionButton action) {
        return DialogInstancesProvider.instance().notice(action);
    }

    @Contract(value = "_, _, _ -> new", pure = true)
    static ServerLinksType serverLinks(@Nullable ActionButton exitAction, @Positive int columns, @Range(from = 1L, to = 1024L) int buttonWidth) {
        return DialogInstancesProvider.instance().serverLinks(exitAction, columns, buttonWidth);
    }
}
