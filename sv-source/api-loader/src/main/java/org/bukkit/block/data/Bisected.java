package org.bukkit.block.data;

import org.jetbrains.annotations.NotNull;

public interface Bisected extends BlockData {
    @NotNull
    Bisected.Half getHalf();

    void setHalf(@NotNull Bisected.Half var1);

    public static enum Half {
        TOP,
        BOTTOM;
    }
}
