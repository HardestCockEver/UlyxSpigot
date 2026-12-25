package org.bukkit.inventory.view;

import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.inventory.EnchantingInventory;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

public interface EnchantmentView extends InventoryView {
    @NotNull
    EnchantingInventory getTopInventory();

    int getEnchantmentSeed();

    void setEnchantmentSeed(int var1);

    @Nullable EnchantmentOffer @NotNull [] getOffers();

    void setOffers(@Nullable EnchantmentOffer @NotNull [] var1) throws IllegalArgumentException;
}
