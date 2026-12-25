package org.bukkit.inventory;

import org.bukkit.block.Furnace;
import org.jetbrains.annotations.Nullable;

public interface FurnaceInventory extends Inventory {
    @Nullable
    ItemStack getResult();

    @Nullable
    ItemStack getFuel();

    @Nullable
    ItemStack getSmelting();

    void setFuel(@Nullable ItemStack var1);

    void setResult(@Nullable ItemStack var1);

    void setSmelting(@Nullable ItemStack var1);

    boolean isFuel(@Nullable ItemStack var1);

    boolean canSmelt(@Nullable ItemStack var1);

    @Nullable
    Furnace getHolder();
}
