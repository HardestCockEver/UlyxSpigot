package org.bukkit.block.spawner;

import com.google.common.base.Preconditions;
import java.util.Map;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.loot.LootTable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class SpawnerEntry {
    private EntitySnapshot snapshot;
    private int spawnWeight;
    private SpawnRule spawnRule;
    private SpawnerEntry.Equipment equipment;

    public SpawnerEntry(@NotNull EntitySnapshot snapshot, int spawnWeight, @Nullable SpawnRule spawnRule) {
        this(snapshot, spawnWeight, spawnRule, null);
    }

    public SpawnerEntry(@NotNull EntitySnapshot snapshot, int spawnWeight, @Nullable SpawnRule spawnRule, @Nullable SpawnerEntry.Equipment equipment) {
        Preconditions.checkArgument(snapshot != null, "Snapshot cannot be null");
        this.snapshot = snapshot;
        this.spawnWeight = spawnWeight;
        this.spawnRule = spawnRule;
        this.equipment = equipment;
    }

    @NotNull
    public EntitySnapshot getSnapshot() {
        return this.snapshot;
    }

    public void setSnapshot(@NotNull EntitySnapshot snapshot) {
        Preconditions.checkArgument(snapshot != null, "Snapshot cannot be null");
        this.snapshot = snapshot;
    }

    public int getSpawnWeight() {
        return this.spawnWeight;
    }

    public void setSpawnWeight(int spawnWeight) {
        this.spawnWeight = spawnWeight;
    }

    @Nullable
    public SpawnRule getSpawnRule() {
        return this.spawnRule == null ? null : this.spawnRule.clone();
    }

    public void setSpawnRule(@Nullable SpawnRule spawnRule) {
        this.spawnRule = spawnRule;
    }

    @Nullable
    public SpawnerEntry.Equipment getEquipment() {
        return this.equipment;
    }

    public void setEquipment(@Nullable SpawnerEntry.Equipment equipment) {
        this.equipment = equipment;
    }

    public static class Equipment {
        private LootTable equipmentLootTable;
        private final Map<EquipmentSlot, Float> dropChances;

        public Equipment(@NotNull LootTable equipmentLootTable, @NotNull Map<EquipmentSlot, Float> dropChances) {
            Preconditions.checkArgument(equipmentLootTable != null, "table cannot be null");
            this.equipmentLootTable = equipmentLootTable;
            this.dropChances = dropChances;
        }

        public void setEquipmentLootTable(@NotNull LootTable table) {
            Preconditions.checkArgument(table != null, "table cannot be null");
            this.equipmentLootTable = table;
        }

        @NotNull
        public LootTable getEquipmentLootTable() {
            return this.equipmentLootTable;
        }

        @NotNull
        public Map<EquipmentSlot, Float> getDropChances() {
            return this.dropChances;
        }
    }
}
