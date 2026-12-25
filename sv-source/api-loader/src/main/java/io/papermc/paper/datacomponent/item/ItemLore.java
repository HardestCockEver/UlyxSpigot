package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface ItemLore {
    @Contract(value = "_ -> new", pure = true)
    static ItemLore lore(List<? extends ComponentLike> lines) {
        return lore().lines(lines).build();
    }

    @Contract(value = "-> new", pure = true)
    static ItemLore.Builder lore() {
        return ItemComponentTypesBridge.bridge().lore();
    }

    @Contract(pure = true)
    @Unmodifiable List<Component> lines();

    @Contract(pure = true)
    @Unmodifiable List<Component> styledLines();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<ItemLore> {
        @Contract(value = "_ -> this", mutates = "this")
        ItemLore.Builder lines(List<? extends ComponentLike> var1);

        @Contract(value = "_ -> this", mutates = "this")
        ItemLore.Builder addLine(ComponentLike var1);

        @Contract(value = "_ -> this", mutates = "this")
        ItemLore.Builder addLines(List<? extends ComponentLike> var1);
    }
}
