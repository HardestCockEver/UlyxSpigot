package org.bukkit.entity.minecart;

import io.papermc.paper.command.CommandBlockHolder;
import org.bukkit.entity.Minecart;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface CommandMinecart extends Minecart, CommandBlockHolder {
    @NotNull
    @Override
    String getCommand();

    @Override
    void setCommand(@Nullable String var1);

    @Deprecated
    void setName(@Nullable String var1);
}
