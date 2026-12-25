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
public interface BundleContents {
    @Contract(value = "_ -> new", pure = true)
    static BundleContents bundleContents(List<ItemStack> contents) {
        return ItemComponentTypesBridge.bridge().bundleContents().addAll(contents).build();
    }

    @Contract(value = "-> new", pure = true)
    static BundleContents.Builder bundleContents() {
        return ItemComponentTypesBridge.bridge().bundleContents();
    }

    @Contract(pure = true)
    @Unmodifiable List<ItemStack> contents();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<BundleContents> {
        @Contract(value = "_ -> this", mutates = "this")
        BundleContents.Builder add(ItemStack var1);

        @Contract(value = "_ -> this", mutates = "this")
        BundleContents.Builder addAll(List<ItemStack> var1);
    }
}
