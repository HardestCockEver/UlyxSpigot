package org.bukkit.inventory.view;

import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface AnvilView extends InventoryView {
    @NotNull
    AnvilInventory getTopInventory();

    @Nullable
    String getRenameText();

    int getRepairItemCountCost();

    int getRepairCost();

    int getMaximumRepairCost();

    void setRepairItemCountCost(int var1);

    void setRepairCost(int var1);

    void setMaximumRepairCost(int var1);

    boolean bypassesEnchantmentLevelRestriction();

    void bypassEnchantmentLevelRestriction(boolean var1);
}
