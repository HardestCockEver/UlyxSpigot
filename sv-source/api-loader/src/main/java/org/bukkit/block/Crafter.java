package org.bukkit.block;

import com.destroystokyo.paper.loottable.LootableBlockInventory;

public interface Crafter extends Container, LootableBlockInventory {
    int getCraftingTicks();

    void setCraftingTicks(int var1);

    boolean isSlotDisabled(int var1);

    void setSlotDisabled(int var1, boolean var2);

    boolean isTriggered();

    void setTriggered(boolean var1);
}
