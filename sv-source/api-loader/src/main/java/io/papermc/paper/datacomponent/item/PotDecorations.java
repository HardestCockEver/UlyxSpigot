package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.bukkit.inventory.ItemType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface PotDecorations {
    @Contract(value = "_, _, _, _ -> new", pure = true)
    static PotDecorations potDecorations(@Nullable ItemType back, @Nullable ItemType left, @Nullable ItemType right, @Nullable ItemType front) {
        return potDecorations().back(back).left(left).right(right).front(front).build();
    }

    @Contract(value = "-> new", pure = true)
    static PotDecorations.Builder potDecorations() {
        return ItemComponentTypesBridge.bridge().potDecorations();
    }

    @Contract(pure = true)
    @Nullable ItemType back();

    @Contract(pure = true)
    @Nullable ItemType left();

    @Contract(pure = true)
    @Nullable ItemType right();

    @Contract(pure = true)
    @Nullable ItemType front();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<PotDecorations> {
        @Contract(value = "_ -> this", mutates = "this")
        PotDecorations.Builder back(@Nullable ItemType var1);

        @Contract(value = "_ -> this", mutates = "this")
        PotDecorations.Builder left(@Nullable ItemType var1);

        @Contract(value = "_ -> this", mutates = "this")
        PotDecorations.Builder right(@Nullable ItemType var1);

        @Contract(value = "_ -> this", mutates = "this")
        PotDecorations.Builder front(@Nullable ItemType var1);
    }
}
