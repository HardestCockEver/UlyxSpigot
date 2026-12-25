package io.papermc.paper.registry.data.dialog;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import io.papermc.paper.registry.set.RegistryValueSetBuilder;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface DialogRegistryEntry {
    @Contract(pure = true)
    DialogBase base();

    @Contract(pure = true)
    DialogType type();

    @NonExtendable
    public interface Builder extends DialogRegistryEntry, RegistryBuilder<Dialog> {
        @Contract(value = "-> new", pure = true)
        RegistryValueSetBuilder<Dialog, DialogRegistryEntry.Builder> registryValueSet();

        @Contract(value = "_ -> this", mutates = "this")
        DialogRegistryEntry.Builder base(DialogBase var1);

        @Contract(value = "_ -> this", mutates = "this")
        DialogRegistryEntry.Builder type(DialogType var1);
    }
}
