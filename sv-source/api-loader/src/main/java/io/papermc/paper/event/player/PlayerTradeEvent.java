package io.papermc.paper.event.player;

import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Player;
import org.bukkit.inventory.MerchantRecipe;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.Obsolete;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerTradeEvent extends PlayerPurchaseEvent {
    @Internal
    public PlayerTradeEvent(Player player, AbstractVillager villager, MerchantRecipe trade, boolean rewardExp, boolean increaseTradeUses) {
        super(player, villager, trade, rewardExp, increaseTradeUses);
    }

    public AbstractVillager getMerchant() {
        return (AbstractVillager)super.getMerchant();
    }

    @Obsolete
    public AbstractVillager getVillager() {
        return this.getMerchant();
    }
}
