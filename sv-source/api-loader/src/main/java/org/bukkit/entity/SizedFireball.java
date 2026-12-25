package org.bukkit.entity;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public interface SizedFireball extends Fireball {
    @NotNull
    ItemStack getDisplayItem();

    void setDisplayItem(@NotNull ItemStack var1);
}
