package org.bukkit.block.data.type;

import org.bukkit.block.data.Ageable;
import org.jetbrains.annotations.NotNull;

public interface Bamboo extends Ageable, Sapling {
    @NotNull
    Bamboo.Leaves getLeaves();

    void setLeaves(@NotNull Bamboo.Leaves var1);

    public static enum Leaves {
        NONE,
        SMALL,
        LARGE;
    }
}
