package org.bukkit.event.inventory;

import org.bukkit.event.HandlerList;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.view.MerchantView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class TradeSelectEvent extends InventoryInteractEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final int index;

    @Internal
    public TradeSelectEvent(@NotNull MerchantView transaction, int newIndex) {
        super(transaction);
        this.index = newIndex;
    }

    @NotNull
    public MerchantInventory getInventory() {
        return (MerchantInventory)super.getInventory();
    }

    @NotNull
    public Merchant getMerchant() {
        return this.getInventory().getMerchant();
    }

    @NotNull
    public MerchantView getView() {
        return (MerchantView)super.getView();
    }

    public int getIndex() {
        return this.index;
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
