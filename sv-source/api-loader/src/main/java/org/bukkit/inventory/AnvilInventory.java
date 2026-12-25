package org.bukkit.inventory;

import org.jetbrains.annotations.Nullable;

public interface AnvilInventory extends Inventory {
    @Deprecated(forRemoval = true, since = "1.21")
    @Nullable
    String getRenameText();

    @Deprecated(forRemoval = true, since = "1.21")
    int getRepairCostAmount();

    @Deprecated(forRemoval = true, since = "1.21")
    void setRepairCostAmount(int var1);

    @Deprecated(forRemoval = true, since = "1.21")
    int getRepairCost();

    @Deprecated(forRemoval = true, since = "1.21")
    void setRepairCost(int var1);

    @Deprecated(forRemoval = true, since = "1.21")
    int getMaximumRepairCost();

    @Deprecated(forRemoval = true, since = "1.21")
    void setMaximumRepairCost(int var1);

    @Nullable
    default ItemStack getFirstItem() {
        return this.getItem(0);
    }

    default void setFirstItem(@Nullable ItemStack firstItem) {
        this.setItem(0, firstItem);
    }

    @Nullable
    default ItemStack getSecondItem() {
        return this.getItem(1);
    }

    default void setSecondItem(@Nullable ItemStack secondItem) {
        this.setItem(1, secondItem);
    }

    @Nullable
    default ItemStack getResult() {
        return this.getItem(2);
    }

    default void setResult(@Nullable ItemStack result) {
        this.setItem(2, result);
    }
}
