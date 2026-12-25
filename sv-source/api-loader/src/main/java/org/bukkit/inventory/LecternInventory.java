package org.bukkit.inventory;

import org.bukkit.block.Lectern;
import org.jetbrains.annotations.Nullable;

public interface LecternInventory extends Inventory {
    @Nullable
    Lectern getHolder();

    @Nullable
    default ItemStack getBook() {
        return this.getItem(0);
    }

    default void setBook(@Nullable ItemStack book) {
        this.setItem(0, book);
    }
}
