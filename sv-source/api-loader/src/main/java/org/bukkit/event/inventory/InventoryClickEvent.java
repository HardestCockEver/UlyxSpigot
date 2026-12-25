package org.bukkit.event.inventory;

import org.bukkit.event.HandlerList;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class InventoryClickEvent extends InventoryInteractEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final ClickType click;
    private final InventoryAction action;
    private final InventoryType.SlotType slotType;
    private final int whichSlot;
    private final int rawSlot;
    private ItemStack current = null;
    private int hotbarKey = -1;

    @Internal
    public InventoryClickEvent(
        @NotNull InventoryView view, @NotNull InventoryType.SlotType type, int slot, @NotNull ClickType click, @NotNull InventoryAction action
    ) {
        super(view);
        this.slotType = type;
        this.rawSlot = slot;
        this.whichSlot = view.convertSlot(slot);
        this.click = click;
        this.action = action;
    }

    @Internal
    public InventoryClickEvent(
        @NotNull InventoryView view, @NotNull InventoryType.SlotType type, int slot, @NotNull ClickType click, @NotNull InventoryAction action, int key
    ) {
        this(view, type, slot, click, action);
        this.hotbarKey = key;
    }

    @NotNull
    public InventoryType.SlotType getSlotType() {
        return this.slotType;
    }

    @NotNull
    public ItemStack getCursor() {
        return this.getView().getCursor();
    }

    @Nullable
    public ItemStack getCurrentItem() {
        return this.slotType == InventoryType.SlotType.OUTSIDE ? this.current : this.getView().getItem(this.rawSlot);
    }

    public boolean isRightClick() {
        return this.click.isRightClick();
    }

    public boolean isLeftClick() {
        return this.click.isLeftClick();
    }

    public boolean isShiftClick() {
        return this.click.isShiftClick();
    }

    @Deprecated(since = "1.5.2")
    public void setCursor(@Nullable ItemStack stack) {
        this.getView().setCursor(stack);
    }

    public void setCurrentItem(@Nullable ItemStack stack) {
        if (this.slotType == InventoryType.SlotType.OUTSIDE) {
            this.current = stack;
        } else {
            this.getView().setItem(this.rawSlot, stack);
        }
    }

    @Nullable
    public Inventory getClickedInventory() {
        return this.getView().getInventory(this.rawSlot);
    }

    public int getSlot() {
        return this.whichSlot;
    }

    public int getRawSlot() {
        return this.rawSlot;
    }

    public int getHotbarButton() {
        return this.hotbarKey;
    }

    @NotNull
    public InventoryAction getAction() {
        return this.action;
    }

    @NotNull
    public ClickType getClick() {
        return this.click;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
