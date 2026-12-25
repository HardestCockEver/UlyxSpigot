package org.bukkit.block.sign;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.material.Colorable;
import org.jetbrains.annotations.NotNull;

public interface SignSide extends Colorable {
    @NotNull
    List<Component> lines();

    @NotNull
    Component line(int var1) throws IndexOutOfBoundsException;

    void line(int var1, @NotNull Component var2) throws IndexOutOfBoundsException;

    @Deprecated
    @NotNull
    String[] getLines();

    @Deprecated
    @NotNull
    String getLine(int var1) throws IndexOutOfBoundsException;

    @Deprecated
    void setLine(int var1, @NotNull String var2) throws IndexOutOfBoundsException;

    boolean isGlowingText();

    void setGlowingText(boolean var1);
}
