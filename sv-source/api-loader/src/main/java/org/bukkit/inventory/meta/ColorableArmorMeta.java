package org.bukkit.inventory.meta;

import org.jetbrains.annotations.NotNull;

public interface ColorableArmorMeta extends ArmorMeta, LeatherArmorMeta {
    @NotNull
    ColorableArmorMeta clone();
}
