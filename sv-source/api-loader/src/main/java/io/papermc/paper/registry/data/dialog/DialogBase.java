package io.papermc.paper.registry.data.dialog;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.util.Index;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public interface DialogBase {
    @Contract(value = "_, _, _, _, _, _, _ -> new", pure = true)
    static DialogBase create(
        Component title,
        @Nullable Component externalTitle,
        boolean canCloseWithEscape,
        boolean pause,
        DialogBase.DialogAfterAction afterAction,
        List<? extends DialogBody> body,
        List<? extends DialogInput> inputs
    ) {
        return builder(title)
            .externalTitle(externalTitle)
            .canCloseWithEscape(canCloseWithEscape)
            .pause(pause)
            .afterAction(afterAction)
            .body(body)
            .inputs(inputs)
            .build();
    }

    @Contract(value = "_ -> new", pure = true)
    static DialogBase.Builder builder(Component title) {
        return DialogInstancesProvider.instance().dialogBaseBuilder(title);
    }

    @Contract(pure = true)
    Component title();

    @Contract(pure = true)
    @Nullable Component externalTitle();

    @Contract(pure = true)
    boolean canCloseWithEscape();

    @Contract(pure = true)
    boolean pause();

    @Contract(pure = true)
    DialogBase.DialogAfterAction afterAction();

    @Contract(pure = true)
    @Unmodifiable List<DialogBody> body();

    @Contract(pure = true)
    @Unmodifiable List<DialogInput> inputs();

    @NonExtendable
    public interface Builder {
        @Contract(value = "_ -> this", mutates = "this")
        DialogBase.Builder externalTitle(@Nullable Component var1);

        @Contract(value = "_ -> this", mutates = "this")
        DialogBase.Builder canCloseWithEscape(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        DialogBase.Builder pause(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        DialogBase.Builder afterAction(DialogBase.DialogAfterAction var1);

        @Contract(value = "_ -> this", mutates = "this")
        DialogBase.Builder body(List<? extends DialogBody> var1);

        @Contract(value = "_ -> this", mutates = "this")
        DialogBase.Builder inputs(List<? extends DialogInput> var1);

        @Contract(pure = true, value = "-> new")
        DialogBase build();
    }

    public static enum DialogAfterAction {
        CLOSE("close"),
        NONE("none"),
        WAIT_FOR_RESPONSE("wait_for_response");

        public static final Index<String, DialogBase.DialogAfterAction> NAMES = Index.create(DialogBase.DialogAfterAction.class, e -> e.name);
        private final String name;

        private DialogAfterAction(final String name) {
            this.name = name;
        }
    }
}
