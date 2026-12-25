package io.papermc.paper.potion;

import java.util.Objects;
import java.util.function.Predicate;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PotionMix implements Keyed {
    private final NamespacedKey key;
    private final ItemStack result;
    private final RecipeChoice input;
    private final RecipeChoice ingredient;

    public PotionMix(NamespacedKey key, ItemStack result, RecipeChoice input, RecipeChoice ingredient) {
        this.key = key;
        this.result = result.clone();
        this.input = input.clone();
        this.ingredient = ingredient.clone();
    }

    @Contract(value = "_ -> new", pure = true)
    public static RecipeChoice createPredicateChoice(Predicate<? super ItemStack> stackPredicate) {
        return new PredicateRecipeChoice(stackPredicate);
    }

    @Override
    public NamespacedKey getKey() {
        return this.key;
    }

    public ItemStack getResult() {
        return this.result.clone();
    }

    public RecipeChoice getInput() {
        return this.input.clone();
    }

    public RecipeChoice getIngredient() {
        return this.ingredient.clone();
    }

    @Override
    public String toString() {
        return "PotionMix{result=" + this.result + ", base=" + this.input + ", addition=" + this.ingredient + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        } else if (o != null && this.getClass() == o.getClass()) {
            PotionMix potionMix = (PotionMix)o;
            return this.key.equals(potionMix.key)
                && this.result.equals(potionMix.result)
                && this.input.equals(potionMix.input)
                && this.ingredient.equals(potionMix.ingredient);
        } else {
            return false;
        }
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.key, this.result, this.input, this.ingredient);
    }
}
