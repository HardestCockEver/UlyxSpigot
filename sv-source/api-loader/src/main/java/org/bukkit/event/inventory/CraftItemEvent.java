package org.bukkit.event.inventory;

import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.Recipe;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class CraftItemEvent extends InventoryClickEvent {
    private final Recipe recipe;

    @Internal
    public CraftItemEvent(
        @NotNull Recipe recipe,
        @NotNull InventoryView view,
        @NotNull InventoryType.SlotType type,
        int slot,
        @NotNull ClickType click,
        @NotNull InventoryAction action
    ) {
        super(view, type, slot, click, action);
        this.recipe = recipe;
    }

    @Internal
    public CraftItemEvent(
        @NotNull Recipe recipe,
        @NotNull InventoryView view,
        @NotNull InventoryType.SlotType type,
        int slot,
        @NotNull ClickType click,
        @NotNull InventoryAction action,
        int key
    ) {
        super(view, type, slot, click, action, key);
        this.recipe = recipe;
    }

    @NotNull
    public CraftingInventory getInventory() {
        return (CraftingInventory)super.getInventory();
    }

    @NotNull
    public Recipe getRecipe() {
        return this.recipe;
    }
}
