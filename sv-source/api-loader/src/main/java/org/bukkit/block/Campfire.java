package org.bukkit.block;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

public interface Campfire extends TileState {
    int getSize();

    @Nullable
    ItemStack getItem(int var1);

    void setItem(int var1, @Nullable ItemStack var2);

    int getCookTime(int var1);

    void setCookTime(int var1, int var2);

    int getCookTimeTotal(int var1);

    void setCookTimeTotal(int var1, int var2);

    void stopCooking();

    void startCooking();

    boolean stopCooking(int var1);

    boolean startCooking(int var1);

    boolean isCookingDisabled(int var1);
}
