package org.bukkit.inventory.view;

import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.LecternInventory;
import org.jetbrains.annotations.NotNull;

public interface LecternView extends InventoryView {
    @NotNull
    LecternInventory getTopInventory();

    int getPage();

    void setPage(int var1);
}
