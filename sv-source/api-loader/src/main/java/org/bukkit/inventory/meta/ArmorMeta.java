package org.bukkit.inventory.meta;

import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ArmorMeta extends ItemMeta {
    boolean hasTrim();

    void setTrim(@Nullable ArmorTrim var1);

    @Nullable
    ArmorTrim getTrim();

    @NotNull
    ArmorMeta clone();
}
