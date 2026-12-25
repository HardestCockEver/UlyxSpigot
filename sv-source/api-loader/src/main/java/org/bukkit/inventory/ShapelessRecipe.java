package org.bukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.material.MaterialData;
import org.jetbrains.annotations.NotNull;

public class ShapelessRecipe extends CraftingRecipe {
    private final List<RecipeChoice> ingredients = new ArrayList<>();

    @Deprecated(since = "1.12")
    public ShapelessRecipe(@NotNull ItemStack result) {
        this(NamespacedKey.randomKey(), result);
        new Throwable(
                "Warning: A plugin is creating a recipe using a Deprecated method. This will cause you to receive warnings stating 'Tried to load unrecognized recipe: bukkit:<ID>'. Please ask the author to give their recipe a static key using NamespacedKey."
            )
            .printStackTrace();
    }

    public ShapelessRecipe(@NotNull NamespacedKey key, @NotNull ItemStack result) {
        super(key, checkResult(result));
    }

    @Deprecated
    @NotNull
    public ShapelessRecipe addIngredient(@NotNull MaterialData ingredient) {
        return this.addIngredient(1, ingredient);
    }

    @NotNull
    public ShapelessRecipe addIngredient(@NotNull Material ingredient) {
        return this.addIngredient(1, ingredient, 0);
    }

    @Deprecated(since = "1.6.2")
    @NotNull
    public ShapelessRecipe addIngredient(@NotNull Material ingredient, int rawdata) {
        return this.addIngredient(1, ingredient, rawdata);
    }

    @Deprecated
    @NotNull
    public ShapelessRecipe addIngredient(int count, @NotNull MaterialData ingredient) {
        return this.addIngredient(count, ingredient.getItemType(), ingredient.getData());
    }

    @NotNull
    public ShapelessRecipe addIngredient(int count, @NotNull Material ingredient) {
        return this.addIngredient(count, ingredient, 0);
    }

    @Deprecated(since = "1.6.2")
    @NotNull
    public ShapelessRecipe addIngredient(int count, @NotNull Material ingredient, int rawdata) {
        Preconditions.checkArgument(this.ingredients.size() + count <= 9, "Shapeless recipes cannot have more than 9 ingredients");
        if (rawdata == -1) {
            int var4 = 32767;
        }

        while (count-- > 0) {
            this.ingredients.add(new RecipeChoice.MaterialChoice(Collections.singletonList(ingredient)));
        }

        return this;
    }

    @NotNull
    public ShapelessRecipe addIngredient(@NotNull RecipeChoice ingredient) {
        Preconditions.checkArgument(this.ingredients.size() + 1 <= 9, "Shapeless recipes cannot have more than 9 ingredients");
        this.ingredients.add(ingredient.validate(false).clone());
        return this;
    }

    @NotNull
    public ShapelessRecipe addIngredient(@NotNull ItemStack item) {
        return this.addIngredient(item.getAmount(), item);
    }

    @NotNull
    public ShapelessRecipe addIngredient(int count, @NotNull ItemStack item) {
        Preconditions.checkArgument(this.ingredients.size() + count <= 9, "Shapeless recipes cannot have more than 9 ingredients");
        Preconditions.checkArgument(!item.getType().isAir(), "Item cannot be air");
        item = item.clone();

        while (count-- > 0) {
            this.ingredients.add(new RecipeChoice.ExactChoice(item));
        }

        return this;
    }

    @NotNull
    public ShapelessRecipe removeIngredient(@NotNull ItemStack item) {
        return this.removeIngredient(1, item);
    }

    @NotNull
    public ShapelessRecipe removeIngredient(int count, @NotNull ItemStack item) {
        Iterator<RecipeChoice> iterator = this.ingredients.iterator();

        while (count > 0 && iterator.hasNext()) {
            RecipeChoice choice = iterator.next();
            if (choice.test(item)) {
                iterator.remove();
                count--;
            }
        }

        return this;
    }

    @NotNull
    public ShapelessRecipe removeIngredient(@NotNull RecipeChoice ingredient) {
        this.ingredients.remove(ingredient);
        return this;
    }

    @NotNull
    public ShapelessRecipe removeIngredient(@NotNull Material ingredient) {
        return this.removeIngredient(new ItemStack(ingredient));
    }

    @Deprecated
    @NotNull
    public ShapelessRecipe removeIngredient(@NotNull MaterialData ingredient) {
        return this.removeIngredient(ingredient.getItemType(), ingredient.getData());
    }

    @NotNull
    public ShapelessRecipe removeIngredient(int count, @NotNull Material ingredient) {
        return this.removeIngredient(count, new ItemStack(ingredient));
    }

    @Deprecated
    @NotNull
    public ShapelessRecipe removeIngredient(int count, @NotNull MaterialData ingredient) {
        return this.removeIngredient(count, ingredient.getItemType(), ingredient.getData());
    }

    @Deprecated(since = "1.6.2")
    @NotNull
    public ShapelessRecipe removeIngredient(@NotNull Material ingredient, int rawdata) {
        return this.removeIngredient(1, ingredient, rawdata);
    }

    @Deprecated(since = "1.6.2")
    @NotNull
    public ShapelessRecipe removeIngredient(int count, @NotNull Material ingredient, int rawdata) {
        Iterator<RecipeChoice> iterator = this.ingredients.iterator();

        while (count > 0 && iterator.hasNext()) {
            ItemStack stack = iterator.next().getItemStack();
            if (stack.getType() == ingredient && stack.getDurability() == rawdata) {
                iterator.remove();
                count--;
            }
        }

        return this;
    }

    @Deprecated
    @NotNull
    public List<ItemStack> getIngredientList() {
        ArrayList<ItemStack> result = new ArrayList<>(this.ingredients.size());

        for (RecipeChoice ingredient : this.ingredients) {
            result.add(ingredient.getItemStack().clone());
        }

        return result;
    }

    @NotNull
    public List<RecipeChoice> getChoiceList() {
        List<RecipeChoice> result = new ArrayList<>(this.ingredients.size());

        for (RecipeChoice ingredient : this.ingredients) {
            result.add(ingredient.clone());
        }

        return result;
    }
}
