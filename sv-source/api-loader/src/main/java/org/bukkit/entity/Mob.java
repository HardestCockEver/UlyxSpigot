package org.bukkit.entity;

import com.destroystokyo.paper.entity.Pathfinder;
import io.papermc.paper.entity.Leashable;
import net.kyori.adventure.util.TriState;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.loot.LootTable;
import org.bukkit.loot.Lootable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface Mob extends LivingEntity, Lootable, Leashable {
    boolean shouldDespawnInPeaceful();

    void setDespawnInPeacefulOverride(TriState var1);

    TriState getDespawnInPeacefulOverride();

    @Override
    EntityEquipment getEquipment();

    Pathfinder getPathfinder();

    boolean isInDaylight();

    void lookAt(Location var1);

    void lookAt(Location var1, float var2, float var3);

    void lookAt(Entity var1);

    void lookAt(Entity var1, float var2, float var3);

    void lookAt(double var1, double var3, double var5);

    void lookAt(double var1, double var3, double var5, float var7, float var8);

    int getHeadRotationSpeed();

    int getMaxHeadPitch();

    void setTarget(@Nullable LivingEntity var1);

    @Nullable LivingEntity getTarget();

    void setAware(boolean var1);

    boolean isAware();

    @Nullable Sound getAmbientSound();

    @Override
    default void setLootTable(@Nullable LootTable table, long seed) {
        this.setLootTable(table);
        this.setSeed(seed);
    }

    boolean isAggressive();

    void setAggressive(boolean var1);

    boolean isLeftHanded();

    void setLeftHanded(boolean var1);

    int getPossibleExperienceReward();
}
