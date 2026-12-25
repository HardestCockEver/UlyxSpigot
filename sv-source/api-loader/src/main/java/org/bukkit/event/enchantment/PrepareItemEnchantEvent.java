package org.bukkit.event.enchantment;

import org.bukkit.block.Block;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.inventory.InventoryEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.view.EnchantmentView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PrepareItemEnchantEvent extends InventoryEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Player enchanter;
    private final Block table;
    private final ItemStack item;
    private final EnchantmentOffer[] offers;
    private final int bonus;
    private boolean cancelled;

    @Internal
    public PrepareItemEnchantEvent(
        @NotNull Player enchanter,
        @NotNull EnchantmentView view,
        @NotNull Block table,
        @NotNull ItemStack item,
        @Nullable EnchantmentOffer @NotNull [] offers,
        int bonus
    ) {
        super(view);
        this.enchanter = enchanter;
        this.table = table;
        this.item = item;
        this.offers = offers;
        this.bonus = bonus;
    }

    @NotNull
    public EnchantmentView getView() {
        return (EnchantmentView)super.getView();
    }

    @NotNull
    public Player getEnchanter() {
        return this.enchanter;
    }

    @NotNull
    public Block getEnchantBlock() {
        return this.table;
    }

    @NotNull
    public ItemStack getItem() {
        return this.item;
    }

    @Deprecated(since = "1.20.5")
    @NotNull
    public int[] getExpLevelCostsOffered() {
        int[] levelOffers = new int[this.offers.length];

        for (int i = 0; i < this.offers.length; i++) {
            levelOffers[i] = this.offers[i] != null ? this.offers[i].getCost() : 0;
        }

        return levelOffers;
    }

    @Nullable
    public EnchantmentOffer @NotNull [] getOffers() {
        return this.offers;
    }

    public int getEnchantmentBonus() {
        return this.bonus;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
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
