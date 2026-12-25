package org.bukkit.inventory;

import java.util.Collections;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.material.MaterialData;
import org.jetbrains.annotations.NotNull;

public class FurnaceRecipe extends CookingRecipe<FurnaceRecipe> {
    @Deprecated(since = "1.13", forRemoval = true)
    public FurnaceRecipe(@NotNull ItemStack result, @NotNull Material source) {
        this(NamespacedKey.randomKey(), result, source, 0, 0.0F, 200);
    }

    @Deprecated(since = "1.13", forRemoval = true)
    public FurnaceRecipe(@NotNull ItemStack result, @NotNull MaterialData source) {
        this(NamespacedKey.randomKey(), result, source.getItemType(), source.getData(), 0.0F, 200);
    }

    @Deprecated(since = "1.13", forRemoval = true)
    public FurnaceRecipe(@NotNull ItemStack result, @NotNull MaterialData source, float experience) {
        this(NamespacedKey.randomKey(), result, source.getItemType(), source.getData(), experience, 200);
    }

    @Deprecated(since = "1.6.2", forRemoval = true)
    public FurnaceRecipe(@NotNull ItemStack result, @NotNull Material source, int data) {
        this(NamespacedKey.randomKey(), result, source, data, 0.0F, 200);
    }

    public FurnaceRecipe(@NotNull NamespacedKey key, @NotNull ItemStack result, @NotNull Material source, float experience, int cookingTime) {
        this(key, result, source, 0, experience, cookingTime);
    }

    @Deprecated(since = "1.9", forRemoval = true)
    public FurnaceRecipe(@NotNull NamespacedKey key, @NotNull ItemStack result, @NotNull Material source, int data, float experience, int cookingTime) {
        this(key, result, new RecipeChoice.MaterialChoice(Collections.singletonList(source)), experience, cookingTime);
    }

    public FurnaceRecipe(@NotNull NamespacedKey key, @NotNull ItemStack result, @NotNull RecipeChoice input, float experience, int cookingTime) {
        super(key, result, input, experience, cookingTime);
    }

    @Deprecated(forRemoval = true)
    @NotNull
    public FurnaceRecipe setInput(@NotNull MaterialData input) {
        return this.setInput(input.getItemType(), input.getData());
    }

    @NotNull
    public FurnaceRecipe setInput(@NotNull Material input) {
        return (FurnaceRecipe)super.setInput(input);
    }

    @Deprecated(since = "1.6.2", forRemoval = true)
    public FurnaceRecipe setInput(@NotNull Material input, int data) {
        return this.setInputChoice(new RecipeChoice.MaterialChoice(Collections.singletonList(input)));
    }

    @NotNull
    public FurnaceRecipe setInputChoice(@NotNull RecipeChoice input) {
        return (FurnaceRecipe)super.setInputChoice(input);
    }
}
