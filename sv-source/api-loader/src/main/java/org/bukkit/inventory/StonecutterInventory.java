package org.bukkit.inventory;

import org.jetbrains.annotations.Nullable;

public interface StonecutterInventory extends Inventory {
    @Nullable
    default ItemStack getInputItem() {
        return this.getItem(0);
    }

    default void setInputItem(@Nullable ItemStack itemStack) {
        this.setItem(0, itemStack);
    }

    @Nullable
    default ItemStack getResult() {
        return this.getItem(1);
    }

    default void setResult(@Nullable ItemStack itemStack) {
        this.setItem(1, itemStack);
    }
}
