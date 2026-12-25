package org.bukkit.inventory.view;

import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;

public interface FurnaceView extends InventoryView {
    @NotNull
    FurnaceInventory getTopInventory();

    float getCookTime();

    float getBurnTime();

    boolean isBurning();

    void setCookTime(int var1, int var2);

    void setBurnTime(int var1, int var2);
}
