package org.bukkit.entity;

import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface TextDisplay extends Display {
    @Deprecated
    @Nullable
    String getText();

    @Deprecated
    void setText(@Nullable String var1);

    @NotNull Component text();

    void text(@Nullable Component var1);

    int getLineWidth();

    void setLineWidth(int var1);

    @Nullable
    Color getBackgroundColor();

    void setBackgroundColor(@Nullable Color var1);

    byte getTextOpacity();

    void setTextOpacity(byte var1);

    boolean isShadowed();

    void setShadowed(boolean var1);

    boolean isSeeThrough();

    void setSeeThrough(boolean var1);

    boolean isDefaultBackground();

    void setDefaultBackground(boolean var1);

    @NotNull
    TextDisplay.TextAlignment getAlignment();

    void setAlignment(@NotNull TextDisplay.TextAlignment var1);

    public static enum TextAlignment {
        CENTER,
        LEFT,
        RIGHT;
    }
}
