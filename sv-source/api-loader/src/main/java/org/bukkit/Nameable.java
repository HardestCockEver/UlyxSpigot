package org.bukkit;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Nullable;

public interface Nameable {
    @Nullable Component customName();

    void customName(@Nullable Component var1);

    @Deprecated
    @Nullable
    String getCustomName();

    @Deprecated
    void setCustomName(@Nullable String var1);
}
