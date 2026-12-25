package org.bukkit.inventory;

import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Internal
record EmptyRecipeChoice() implements RecipeChoice {
    static final RecipeChoice INSTANCE = new EmptyRecipeChoice();

    @Deprecated(since = "1.13.1")
    @Override
    public ItemStack getItemStack() {
        throw new UnsupportedOperationException("This is an empty RecipeChoice");
    }

    @Override
    public RecipeChoice clone() {
        return this;
    }

    @Override
    public boolean test(ItemStack itemStack) {
        return false;
    }

    @Override
    public RecipeChoice validate(boolean allowEmptyRecipes) {
        if (allowEmptyRecipes) {
            return this;
        } else {
            throw new IllegalArgumentException("empty RecipeChoice isn't allowed here");
        }
    }
}
