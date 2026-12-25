package org.bukkit.entity;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

public interface ThrowableProjectile extends Projectile {
    @NotNull
    ItemStack getItem();

    void setItem(@NotNull ItemStack var1);
}
