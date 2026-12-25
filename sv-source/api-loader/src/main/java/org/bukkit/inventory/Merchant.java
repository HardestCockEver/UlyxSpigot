package org.bukkit.inventory;

import java.util.List;
import org.bukkit.entity.HumanEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Merchant {
    @NotNull
    List<MerchantRecipe> getRecipes();

    void setRecipes(@NotNull List<MerchantRecipe> var1);

    @NotNull
    MerchantRecipe getRecipe(int var1) throws IndexOutOfBoundsException;

    void setRecipe(int var1, @NotNull MerchantRecipe var2) throws IndexOutOfBoundsException;

    int getRecipeCount();

    boolean isTrading();

    @Nullable
    HumanEntity getTrader();
}
