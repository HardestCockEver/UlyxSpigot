package org.bukkit.block;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootTable;
import org.jetbrains.annotations.Unmodifiable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface Vault extends TileState {
    double getActivationRange();

    void setActivationRange(double var1);

    double getDeactivationRange();

    void setDeactivationRange(double var1);

    ItemStack getKeyItem();

    void setKeyItem(ItemStack var1);

    LootTable getLootTable();

    void setLootTable(LootTable var1);

    @Nullable LootTable getDisplayedLootTable();

    void setDisplayedLootTable(@Nullable LootTable var1);

    long getNextStateUpdateTime();

    void setNextStateUpdateTime(long var1);

    @Unmodifiable Collection<UUID> getRewardedPlayers();

    boolean addRewardedPlayer(UUID var1);

    boolean removeRewardedPlayer(UUID var1);

    boolean hasRewardedPlayer(UUID var1);

    @Unmodifiable Set<UUID> getConnectedPlayers();

    boolean hasConnectedPlayer(UUID var1);

    ItemStack getDisplayedItem();

    void setDisplayedItem(ItemStack var1);
}
