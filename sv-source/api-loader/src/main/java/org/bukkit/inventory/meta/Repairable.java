package org.bukkit.inventory.meta;

import org.jetbrains.annotations.NotNull;

public interface Repairable extends ItemMeta {
    boolean hasRepairCost();

    int getRepairCost();

    void setRepairCost(int var1);

    @NotNull
    Repairable clone();
}
