package com.destroystokyo.paper.event.inventory;

import org.bukkit.event.inventory.PrepareInventoryResultEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class PrepareResultEvent extends PrepareInventoryResultEvent {
    @Internal
    public PrepareResultEvent(InventoryView inventory, @Nullable ItemStack result) {
        super(inventory, result);
    }

    @Override
    public @Nullable ItemStack getResult() {
        return super.getResult();
    }

    @Override
    public void setResult(@Nullable ItemStack result) {
        super.setResult(result);
    }
}
