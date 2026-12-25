package org.bukkit.entity;

import org.bukkit.inventory.AbstractHorseInventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public interface AbstractHorse extends Vehicle, InventoryHolder, Tameable {
    @Deprecated(since = "1.11", forRemoval = true)
    @NotNull
    Horse.Variant getVariant();

    @Deprecated(since = "1.11", forRemoval = true)
    @Contract("_ -> fail")
    void setVariant(Horse.Variant var1);

    int getDomestication();

    void setDomestication(int var1);

    int getMaxDomestication();

    void setMaxDomestication(int var1);

    double getJumpStrength();

    void setJumpStrength(double var1);

    @Deprecated(forRemoval = true)
    boolean isEatingHaystack();

    @Deprecated(forRemoval = true)
    void setEatingHaystack(boolean var1);

    @NotNull
    AbstractHorseInventory getInventory();

    boolean isEatingGrass();

    void setEatingGrass(boolean var1);

    boolean isRearing();

    void setRearing(boolean var1);

    boolean isEating();

    void setEating(boolean var1);
}
