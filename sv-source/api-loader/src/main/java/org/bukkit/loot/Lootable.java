package org.bukkit.loot;

import org.jetbrains.annotations.Nullable;

public interface Lootable {
    void setLootTable(@Nullable LootTable var1);

    @Nullable
    LootTable getLootTable();

    void setLootTable(@Nullable LootTable var1, long var2);

    default boolean hasLootTable() {
        return this.getLootTable() != null;
    }

    default void clearLootTable() {
        this.setLootTable(null);
    }

    void setSeed(long var1);

    long getSeed();
}
