package org.bukkit.inventory;

import com.google.common.base.Preconditions;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.keys.ItemTypeKeys;
import io.papermc.paper.registry.set.RegistryKeySet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
final class ItemTypeRecipeChoiceImpl extends RecipeChoice.MaterialChoice implements RecipeChoice.ItemTypeChoice {
    private final RegistryKeySet<ItemType> itemTypes;
    private @Nullable List<Material> legacyChoices;

    ItemTypeRecipeChoiceImpl(RegistryKeySet<ItemType> itemTypes) {
        Preconditions.checkArgument(!itemTypes.isEmpty(), "ItemTypeChoice cannot be empty");
        Preconditions.checkArgument(!itemTypes.contains(ItemTypeKeys.AIR), "ItemTypeChoice cannot contain minecraft:air");
        this.itemTypes = itemTypes;
    }

    @Deprecated(since = "1.13.1")
    @Override
    public ItemStack getItemStack() {
        ItemType type = Registry.ITEM.getOrThrow(this.itemTypes.iterator().next());
        ItemStack item = type.createItemStack();
        if (this.itemTypes.size() > 1) {
            item.setDurability((short)32767);
        }

        return item;
    }

    public ItemTypeRecipeChoiceImpl clone() {
        return new ItemTypeRecipeChoiceImpl(this.itemTypes);
    }

    @Override
    public boolean test(ItemStack itemStack) {
        return this.itemTypes.contains(RegistryKey.ITEM.typedKey(itemStack.getType().key()));
    }

    @Override
    public RecipeChoice validate(boolean allowEmptyRecipes) {
        Preconditions.checkArgument(!this.itemTypes.contains(ItemTypeKeys.AIR), "ItemTypeChoice cannot contain minecraft:air");
        return this;
    }

    @Override
    public RegistryKeySet<ItemType> itemTypes() {
        return this.itemTypes;
    }

    @Override
    public List<Material> getChoices() {
        if (this.legacyChoices == null) {
            List<Material> choices = new ArrayList<>();

            for (TypedKey<ItemType> itemTypeKey : this.itemTypes) {
                choices.add(Registry.MATERIAL.getOrThrow(itemTypeKey));
            }

            this.legacyChoices = Collections.unmodifiableList(choices);
        }

        return this.legacyChoices;
    }

    @Override
    public boolean equals(@Nullable Object obj) {
        if (obj == this) {
            return true;
        } else if (obj != null && obj.getClass() == this.getClass()) {
            ItemTypeRecipeChoiceImpl that = (ItemTypeRecipeChoiceImpl)obj;
            return Objects.equals(this.itemTypes, that.itemTypes);
        } else {
            return false;
        }
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.itemTypes);
    }

    @Override
    public String toString() {
        return "ItemTypeRecipeChoiceImpl[itemTypes=" + this.itemTypes + "]";
    }
}
