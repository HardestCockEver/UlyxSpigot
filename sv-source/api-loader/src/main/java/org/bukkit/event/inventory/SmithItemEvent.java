package org.bukkit.event.inventory;

import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.SmithingInventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class SmithItemEvent extends InventoryClickEvent {
    @Internal
    public SmithItemEvent(
        @NotNull InventoryView view, @NotNull InventoryType.SlotType type, int slot, @NotNull ClickType click, @NotNull InventoryAction action
    ) {
        super(view, type, slot, click, action);
    }

    @Internal
    public SmithItemEvent(
        @NotNull InventoryView view, @NotNull InventoryType.SlotType type, int slot, @NotNull ClickType click, @NotNull InventoryAction action, int key
    ) {
        super(view, type, slot, click, action, key);
    }

    @NotNull
    public SmithingInventory getInventory() {
        return (SmithingInventory)super.getInventory();
    }
}
