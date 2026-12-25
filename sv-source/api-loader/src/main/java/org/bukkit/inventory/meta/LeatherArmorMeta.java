package org.bukkit.inventory.meta;

import org.bukkit.Color;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface LeatherArmorMeta extends ItemMeta {
    @NotNull
    Color getColor();

    void setColor(@Nullable Color var1);

    @NotNull
    LeatherArmorMeta clone();

    boolean isDyed();
}
