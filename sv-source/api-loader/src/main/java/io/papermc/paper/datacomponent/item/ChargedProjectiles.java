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
public interface ChargedProjectiles {
    @Contract(value = "_ -> new", pure = true)
    static ChargedProjectiles chargedProjectiles(List<ItemStack> projectiles) {
        return chargedProjectiles().addAll(projectiles).build();
    }

    @Contract(value = "-> new", pure = true)
    static ChargedProjectiles.Builder chargedProjectiles() {
        return ItemComponentTypesBridge.bridge().chargedProjectiles();
    }

    @Contract(value = "-> new", pure = true)
    @Unmodifiable List<ItemStack> projectiles();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<ChargedProjectiles> {
        @Contract(value = "_ -> this", mutates = "this")
        ChargedProjectiles.Builder add(ItemStack var1);

        @Contract(value = "_ -> this", mutates = "this")
        ChargedProjectiles.Builder addAll(List<ItemStack> var1);
    }
}
