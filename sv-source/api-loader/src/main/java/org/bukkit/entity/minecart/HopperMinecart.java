package org.bukkit.entity.minecart;

import com.destroystokyo.paper.loottable.LootableEntityInventory;
import org.bukkit.entity.Minecart;
import org.bukkit.inventory.InventoryHolder;

public interface HopperMinecart extends Minecart, InventoryHolder, LootableEntityInventory {
    boolean isEnabled();

    void setEnabled(boolean var1);

    @Deprecated(forRemoval = true, since = "1.19.4")
    int getPickupCooldown();

    @Deprecated(forRemoval = true, since = "1.19.4")
    void setPickupCooldown(int var1);
}
