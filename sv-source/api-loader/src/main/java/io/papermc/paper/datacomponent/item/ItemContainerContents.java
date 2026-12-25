package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.List;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface ItemContainerContents {
    @Contract(value = "_ -> new", pure = true)
    static ItemContainerContents containerContents(List<ItemStack> contents) {
        return containerContents().addAll(contents).build();
    }

    @Contract(value = "-> new", pure = true)
    static ItemContainerContents.Builder containerContents() {
        return ItemComponentTypesBridge.bridge().itemContainerContents();
    }

    @Contract(value = "-> new", pure = true)
    @Unmodifiable List<ItemStack> contents();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<ItemContainerContents> {
        @Contract(value = "_ -> this", mutates = "this")
        ItemContainerContents.Builder add(ItemStack var1);

        @Contract(value = "_ -> this", mutates = "this")
        ItemContainerContents.Builder addAll(List<ItemStack> var1);
    }
}
