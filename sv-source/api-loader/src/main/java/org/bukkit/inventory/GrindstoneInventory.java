package org.bukkit.inventory;

import org.jetbrains.annotations.Nullable;

public interface GrindstoneInventory extends Inventory {
    @Nullable
    default ItemStack getUpperItem() {
        return this.getItem(0);
    }

    default void setUpperItem(@Nullable ItemStack upperItem) {
        this.setItem(0, upperItem);
    }

    @Nullable
    default ItemStack getLowerItem() {
        return this.getItem(1);
    }

    default void setLowerItem(@Nullable ItemStack lowerItem) {
        this.setItem(1, lowerItem);
    }

    @Nullable
    default ItemStack getResult() {
        return this.getItem(2);
    }

    default void setResult(@Nullable ItemStack result) {
        this.setItem(2, result);
    }
}
