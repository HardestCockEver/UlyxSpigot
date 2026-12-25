package io.papermc.paper.registry.data.dialog;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import io.papermc.paper.registry.data.dialog.input.BooleanDialogInput;
import io.papermc.paper.registry.data.dialog.input.NumberRangeDialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.ConfirmationType;
import io.papermc.paper.registry.data.dialog.type.DialogListType;
import io.papermc.paper.registry.data.dialog.type.MultiActionType;
import io.papermc.paper.registry.data.dialog.type.NoticeType;
import io.papermc.paper.registry.data.dialog.type.ServerLinksType;
import io.papermc.paper.registry.set.RegistrySet;
import java.util.List;
import java.util.Optional;
import java.util.ServiceLoader;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.nbt.api.BinaryTagHolder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.ClickCallback.Options;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.Nullable;

@Internal
public interface DialogInstancesProvider {
    static DialogInstancesProvider instance() {
        final class Holder {
            static final Optional<DialogInstancesProvider> INSTANCE = ServiceLoader.load(
                    DialogInstancesProvider.class, DialogInstancesProvider.class.getClassLoader()
                )
                .findFirst();
        }

        return Holder.INSTANCE.orElseThrow();
    }

    DialogBase.Builder dialogBaseBuilder(Component var1);

    ActionButton.Builder actionButtonBuilder(Component var1);

    DialogAction.CustomClickAction register(DialogActionCallback var1, Options var2);

    DialogAction.StaticAction staticAction(ClickEvent var1);

    DialogAction.CommandTemplateAction commandTemplate(String var1);

    DialogAction.CustomClickAction customClick(Key var1, @Nullable BinaryTagHolder var2);

    ItemDialogBody.Builder itemDialogBodyBuilder(ItemStack var1);

    PlainMessageDialogBody plainMessageDialogBody(Component var1);

    PlainMessageDialogBody plainMessageDialogBody(Component var1, int var2);

    BooleanDialogInput.Builder booleanBuilder(String var1, Component var2);

    NumberRangeDialogInput.Builder numberRangeBuilder(String var1, Component var2, float var3, float var4);

    SingleOptionDialogInput.Builder singleOptionBuilder(String var1, Component var2, List<SingleOptionDialogInput.OptionEntry> var3);

    SingleOptionDialogInput.OptionEntry singleOptionEntry(String var1, @Nullable Component var2, boolean var3);

    TextDialogInput.Builder textBuilder(String var1, Component var2);

    TextDialogInput.MultilineOptions multilineOptions(@Nullable Integer var1, @Nullable Integer var2);

    ConfirmationType confirmation(ActionButton var1, ActionButton var2);

    DialogListType.Builder dialogList(RegistrySet<Dialog> var1);

    MultiActionType.Builder multiAction(List<ActionButton> var1);

    NoticeType notice();

    NoticeType notice(ActionButton var1);

    ServerLinksType serverLinks(@Nullable ActionButton var1, int var2, int var3);
}
