package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

public interface WanderingTrader extends AbstractVillager {
    int getDespawnDelay();

    void setDespawnDelay(int var1);

    void setCanDrinkPotion(boolean var1);

    boolean canDrinkPotion();

    void setCanDrinkMilk(boolean var1);

    boolean canDrinkMilk();

    @Nullable
    Location getWanderingTowards();

    void setWanderingTowards(@Nullable Location var1);
}
