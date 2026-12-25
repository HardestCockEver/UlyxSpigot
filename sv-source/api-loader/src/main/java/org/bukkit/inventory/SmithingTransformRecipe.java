package org.bukkit.inventory;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

public class SmithingTransformRecipe extends SmithingRecipe {
    private final RecipeChoice template;

    public SmithingTransformRecipe(
        @NotNull NamespacedKey key, @NotNull ItemStack result, @NotNull RecipeChoice template, @NotNull RecipeChoice base, @NotNull RecipeChoice addition
    ) {
        super(key, result, base, addition);
        this.template = template == null ? RecipeChoice.empty() : template.validate(true).clone();
    }

    public SmithingTransformRecipe(
        @NotNull NamespacedKey key,
        @NotNull ItemStack result,
        @NotNull RecipeChoice template,
        @NotNull RecipeChoice base,
        @NotNull RecipeChoice addition,
        boolean copyDataComponents
    ) {
        super(key, result, base, addition, copyDataComponents);
        this.template = template == null ? RecipeChoice.empty() : template.validate(true).clone();
    }

    @NotNull
    public RecipeChoice getTemplate() {
        return this.template != null ? this.template.clone() : null;
    }
}
