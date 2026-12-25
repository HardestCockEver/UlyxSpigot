package org.bukkit.inventory;

import org.jetbrains.annotations.Nullable;

public interface SmithingInventory extends Inventory {
    @Nullable
    ItemStack getResult();

    void setResult(@Nullable ItemStack var1);

    @Nullable
    Recipe getRecipe();

    @Nullable
    default ItemStack getInputTemplate() {
        return this.getItem(0);
    }

    default void setInputTemplate(@Nullable ItemStack itemStack) {
        this.setItem(0, itemStack);
    }

    @Nullable
    default ItemStack getInputEquipment() {
        return this.getItem(1);
    }

    default void setInputEquipment(@Nullable ItemStack itemStack) {
        this.setItem(1, itemStack);
    }

    @Nullable
    default ItemStack getInputMineral() {
        return this.getItem(2);
    }

    default void setInputMineral(@Nullable ItemStack itemStack) {
        this.setItem(2, itemStack);
    }
}
