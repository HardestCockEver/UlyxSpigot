package org.bukkit.inventory.view;

import org.bukkit.inventory.CrafterInventory;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;

public interface CrafterView extends InventoryView {
    @NotNull
    CrafterInventory getTopInventory();

    boolean isSlotDisabled(int var1);

    boolean isPowered();

    void setSlotDisabled(int var1, boolean var2);
}
