package org.bukkit.inventory.meta.components;

import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.jetbrains.annotations.ApiStatus.Experimental;

@Experimental
public interface FoodComponent extends ConfigurationSerializable {
    int getNutrition();

    void setNutrition(int var1);

    float getSaturation();

    void setSaturation(float var1);

    boolean canAlwaysEat();

    void setCanAlwaysEat(boolean var1);
}
