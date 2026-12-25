package org.bukkit.block;

import io.papermc.paper.command.CommandBlockHolder;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface CommandBlock extends TileState, CommandBlockHolder {
    @NotNull
    @Override
    String getCommand();

    @Override
    void setCommand(@Nullable String var1);

    @Deprecated
    @NotNull
    String getName();

    @Deprecated
    void setName(@Nullable String var1);

    @NotNull Component name();

    void name(@Nullable Component var1);
}
