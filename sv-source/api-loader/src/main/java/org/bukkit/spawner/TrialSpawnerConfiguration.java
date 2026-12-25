package org.bukkit.spawner;

import java.util.Map;
import org.bukkit.loot.LootTable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
public interface TrialSpawnerConfiguration extends BaseSpawner {
    float getBaseSpawnsBeforeCooldown();

    void setBaseSpawnsBeforeCooldown(float var1);

    float getBaseSimultaneousEntities();

    void setBaseSimultaneousEntities(float var1);

    float getAdditionalSpawnsBeforeCooldown();

    void setAdditionalSpawnsBeforeCooldown(float var1);

    float getAdditionalSimultaneousEntities();

    void setAdditionalSimultaneousEntities(float var1);

    Map<LootTable, Integer> getPossibleRewards();

    void addPossibleReward(LootTable var1, int var2);

    void removePossibleReward(LootTable var1);

    void setPossibleRewards(Map<LootTable, Integer> var1);
}
