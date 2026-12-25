package io.papermc.paper.command;

import net.kyori.adventure.text.Component;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface CommandBlockHolder {
    String getCommand();

    void setCommand(@Nullable String var1);

    Component lastOutput();

    void lastOutput(@Nullable Component var1);

    int getSuccessCount();

    void setSuccessCount(int var1);
}
