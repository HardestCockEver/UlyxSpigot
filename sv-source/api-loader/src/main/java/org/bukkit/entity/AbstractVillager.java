package org.bukkit.entity;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.Merchant;
import org.jetbrains.annotations.NotNull;

public interface AbstractVillager extends Breedable, NPC, InventoryHolder, Merchant {
    @NotNull
    @Override
    Inventory getInventory();

    void resetOffers();
}
