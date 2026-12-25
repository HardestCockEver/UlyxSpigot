package org.bukkit.block;

import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceInventory;
import org.jetbrains.annotations.NotNull;

public interface Furnace extends Container {
    short getBurnTime();

    void setBurnTime(short var1);

    short getCookTime();

    void setCookTime(short var1);

    int getCookTimeTotal();

    void setCookTimeTotal(int var1);

    @NotNull
    Map<CookingRecipe<?>, Integer> getRecipesUsed();

    double getCookSpeedMultiplier();

    void setCookSpeedMultiplier(double var1);

    int getRecipeUsedCount(@NotNull NamespacedKey var1);

    boolean hasRecipeUsedCount(@NotNull NamespacedKey var1);

    void setRecipeUsedCount(@NotNull CookingRecipe<?> var1, int var2);

    void setRecipesUsed(@NotNull Map<CookingRecipe<?>, Integer> var1);

    @NotNull
    FurnaceInventory getInventory();

    @NotNull
    FurnaceInventory getSnapshotInventory();
}
