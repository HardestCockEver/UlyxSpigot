package org.bukkit.entity;

import org.bukkit.Rotation;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ItemFrame extends Hanging {
    @NotNull
    ItemStack getItem();

    void setItem(@Nullable ItemStack var1);

    void setItem(@Nullable ItemStack var1, boolean var2);

    float getItemDropChance();

    void setItemDropChance(float var1);

    @NotNull
    Rotation getRotation();

    void setRotation(@NotNull Rotation var1) throws IllegalArgumentException;

    boolean isVisible();

    void setVisible(boolean var1);

    boolean isFixed();

    void setFixed(boolean var1);
}
