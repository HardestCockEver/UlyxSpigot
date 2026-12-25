package org.bukkit.inventory;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface ArmoredMountInventory extends MountInventory {
    @Nullable ItemStack getArmor();

    void setArmor(@Nullable ItemStack var1);
}
