package org.bukkit.inventory;

import com.google.common.base.Preconditions;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.set.RegistryKeySet;
import io.papermc.paper.registry.set.RegistrySet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.material.MaterialData;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jetbrains.annotations.ApiStatus.Obsolete;
import org.jspecify.annotations.NullMarked;

@NullMarked
@NonExtendable
public interface RecipeChoice extends Predicate<ItemStack>, Cloneable {
    static RecipeChoice empty() {
        return EmptyRecipeChoice.INSTANCE;
    }

    @Contract(pure = true, value = "_, _ -> new")
    static RecipeChoice.ItemTypeChoice itemType(ItemType itemType, ItemType... itemTypes) {
        List<ItemType> types = new ArrayList<>();
        types.add(itemType);
        types.addAll(Arrays.asList(itemTypes));
        return itemType(RegistrySet.keySetFromValues(RegistryKey.ITEM, types));
    }

    @Contract(pure = true, value = "_ -> new")
    static RecipeChoice.ItemTypeChoice itemType(RegistryKeySet<ItemType> itemTypes) {
        return new ItemTypeRecipeChoiceImpl(itemTypes);
    }

    @Deprecated(since = "1.13.1")
    ItemStack getItemStack();

    RecipeChoice clone();

    boolean test(ItemStack var1);

    @Internal
    default RecipeChoice validate(boolean allowEmptyRecipes) {
        return this;
    }

    public static final class ExactChoice implements RecipeChoice {
        private List<ItemStack> choices;

        public ExactChoice(ItemStack stack) {
            this(Arrays.asList(stack));
        }

        public ExactChoice(ItemStack... stacks) {
            this(Arrays.asList(stacks));
        }

        public ExactChoice(List<ItemStack> choices) {
            Preconditions.checkArgument(choices != null, "choices");
            Preconditions.checkArgument(!choices.isEmpty(), "Must have at least one choice");

            for (ItemStack choice : choices) {
                Preconditions.checkArgument(choice != null, "Cannot have null choice");
                Preconditions.checkArgument(!choice.getType().isAir(), "Cannot have empty/air choice");
            }

            this.choices = new ArrayList<>(choices);
        }

        @Deprecated(since = "1.13.1")
        @Override
        public ItemStack getItemStack() {
            return this.choices.get(0).clone();
        }

        public List<ItemStack> getChoices() {
            return Collections.unmodifiableList(this.choices);
        }

        public RecipeChoice.ExactChoice clone() {
            try {
                RecipeChoice.ExactChoice clone = (RecipeChoice.ExactChoice)super.clone();
                clone.choices = new ArrayList<>(this.choices.size());

                for (ItemStack choice : this.choices) {
                    clone.choices.add(choice.clone());
                }

                return clone;
            } catch (CloneNotSupportedException var4) {
                throw new AssertionError(var4);
            }
        }

        @Override
        public boolean test(ItemStack t) {
            for (ItemStack match : this.choices) {
                if (t.isSimilar(match)) {
                    return true;
                }
            }

            return false;
        }

        @Override
        public int hashCode() {
            int hash = 7;
            return 41 * hash + Objects.hashCode(this.choices);
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            } else if (obj == null) {
                return false;
            } else if (this.getClass() != obj.getClass()) {
                return false;
            } else {
                RecipeChoice.ExactChoice other = (RecipeChoice.ExactChoice)obj;
                return Objects.equals(this.choices, other.choices);
            }
        }

        @Override
        public String toString() {
            return "ExactChoice{choices=" + this.choices + "}";
        }

        @Override
        public RecipeChoice validate(boolean allowEmptyRecipes) {
            if (this.choices.stream().anyMatch(s -> s.getType().isAir())) {
                throw new IllegalArgumentException("RecipeChoice.ExactChoice cannot contain air");
            } else {
                return this;
            }
        }
    }

    public sealed interface ItemTypeChoice extends RecipeChoice permits ItemTypeRecipeChoiceImpl {
        RegistryKeySet<ItemType> itemTypes();
    }

    @Obsolete(since = "1.21.11")
    public static sealed class MaterialChoice implements RecipeChoice permits ItemTypeRecipeChoiceImpl {
        private List<Material> choices;

        protected MaterialChoice() {
        }

        public MaterialChoice(Material choice) {
            this(Arrays.asList(choice));
        }

        public MaterialChoice(Material... choices) {
            this(Arrays.asList(choices));
        }

        public MaterialChoice(Tag<Material> choices) {
            this(new ArrayList<>(Objects.requireNonNull(choices, "Cannot create a material choice with null tag").getValues()));
        }

        public MaterialChoice(List<Material> choices) {
            Preconditions.checkArgument(choices != null, "choices");
            Preconditions.checkArgument(!choices.isEmpty(), "Must have at least one choice");
            this.choices = new ArrayList<>(choices.size());

            for (Material choice : choices) {
                Preconditions.checkArgument(choice != null, "Cannot have null choice");
                if (choice.isLegacy()) {
                    choice = Bukkit.getUnsafe().fromLegacy(new MaterialData(choice, (byte)0), true);
                }

                Preconditions.checkArgument(!choice.isAir(), "Cannot have empty/air choice");
                Preconditions.checkArgument(choice.isItem(), "Cannot have non-item choice %s", choice);
                this.choices.add(choice);
            }
        }

        @Override
        public boolean test(ItemStack t) {
            for (Material match : this.choices) {
                if (t.getType() == match) {
                    return true;
                }
            }

            return false;
        }

        @Deprecated(since = "1.13.1")
        @Override
        public ItemStack getItemStack() {
            ItemStack stack = new ItemStack(this.choices.get(0));
            if (this.choices.size() > 1) {
                stack.setDurability((short)32767);
            }

            return stack;
        }

        public List<Material> getChoices() {
            return Collections.unmodifiableList(this.choices);
        }

        public RecipeChoice.MaterialChoice clone() {
            try {
                RecipeChoice.MaterialChoice clone = (RecipeChoice.MaterialChoice)super.clone();
                clone.choices = new ArrayList<>(this.choices);
                return clone;
            } catch (CloneNotSupportedException var2) {
                throw new AssertionError(var2);
            }
        }

        @Override
        public int hashCode() {
            int hash = 3;
            return 37 * hash + Objects.hashCode(this.choices);
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            } else if (obj == null) {
                return false;
            } else if (this.getClass() != obj.getClass()) {
                return false;
            } else {
                RecipeChoice.MaterialChoice other = (RecipeChoice.MaterialChoice)obj;
                return Objects.equals(this.choices, other.choices);
            }
        }

        @Override
        public String toString() {
            return "MaterialChoice{choices=" + this.choices + "}";
        }

        @Override
        public RecipeChoice validate(boolean allowEmptyRecipes) {
            if (this.choices.stream().anyMatch(Material::isAir)) {
                throw new IllegalArgumentException("RecipeChoice.MaterialChoice cannot contain air");
            } else {
                return this;
            }
        }
    }
}
