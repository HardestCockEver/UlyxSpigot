package org.bukkit.inventory;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

public class TransmuteRecipe extends CraftingRecipe implements ComplexRecipe {
    private final RecipeChoice input;
    private final RecipeChoice material;

    public TransmuteRecipe(@NotNull NamespacedKey key, @NotNull Material result, @NotNull RecipeChoice input, @NotNull RecipeChoice material) {
        super(key, checkResult(new ItemStack(result)));
        this.input = input.validate(false).clone();
        this.material = material.validate(false).clone();
    }

    @NotNull
    public RecipeChoice getInput() {
        return this.input.clone();
    }

    @NotNull
    public RecipeChoice getMaterial() {
        return this.material.clone();
    }
}
