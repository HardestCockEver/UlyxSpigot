package org.bukkit.entity;

import com.destroystokyo.paper.entity.RangedEntity;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public interface Piglin extends PiglinAbstract, InventoryHolder, RangedEntity {
    boolean isAbleToHunt();

    void setIsAbleToHunt(boolean var1);

    boolean addBarterMaterial(@NotNull Material var1);

    boolean removeBarterMaterial(@NotNull Material var1);

    boolean addMaterialOfInterest(@NotNull Material var1);

    boolean removeMaterialOfInterest(@NotNull Material var1);

    @NotNull
    Set<Material> getInterestList();

    @NotNull
    Set<Material> getBarterList();

    void setChargingCrossbow(boolean var1);

    boolean isChargingCrossbow();

    void setDancing(boolean var1);

    void setDancing(long var1);

    boolean isDancing();
}
