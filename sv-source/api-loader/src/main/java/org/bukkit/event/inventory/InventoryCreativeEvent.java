package org.bukkit.event.inventory;

import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class InventoryCreativeEvent extends InventoryClickEvent {
    private ItemStack item;

    @Internal
    public InventoryCreativeEvent(@NotNull InventoryView view, @NotNull InventoryType.SlotType type, int slot, @NotNull ItemStack newItem) {
        super(view, type, slot, ClickType.CREATIVE, InventoryAction.PLACE_ALL);
        this.item = newItem;
    }

    @NotNull
    @Override
    public ItemStack getCursor() {
        return this.item;
    }

    @Override
    public void setCursor(@NotNull ItemStack item) {
        this.item = item;
    }
}
