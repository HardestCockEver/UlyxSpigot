package com.destroystokyo.paper.loottable;

import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.loot.Lootable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface LootableInventory extends Lootable {
    boolean isRefillEnabled();

    boolean hasBeenFilled();

    default boolean hasPlayerLooted(Player player) {
        return this.hasPlayerLooted(player.getUniqueId());
    }

    boolean canPlayerLoot(UUID var1);

    boolean hasPlayerLooted(UUID var1);

    default @Nullable Long getLastLooted(Player player) {
        return this.getLastLooted(player.getUniqueId());
    }

    @Nullable Long getLastLooted(UUID var1);

    default boolean setHasPlayerLooted(Player player, boolean looted) {
        return this.setHasPlayerLooted(player.getUniqueId(), looted);
    }

    boolean setHasPlayerLooted(UUID var1, boolean var2);

    boolean hasPendingRefill();

    long getLastFilled();

    long getNextRefill();

    long setNextRefill(long var1);
}
