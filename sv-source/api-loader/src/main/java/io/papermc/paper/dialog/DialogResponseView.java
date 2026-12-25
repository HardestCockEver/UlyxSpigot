package io.papermc.paper.dialog;

import net.kyori.adventure.nbt.api.BinaryTagHolder;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@Experimental
@NonExtendable
public interface DialogResponseView {
    @Contract(pure = true)
    BinaryTagHolder payload();

    @Contract(pure = true)
    @Nullable String getText(String var1);

    @Contract(pure = true)
    @Nullable Boolean getBoolean(String var1);

    @Contract(pure = true)
    @Nullable Float getFloat(String var1);
}
