package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.bukkit.Color;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface DyedItemColor {
    @Contract(value = "_ -> new", pure = true)
    static DyedItemColor dyedItemColor(Color color) {
        return dyedItemColor().color(color).build();
    }

    @Contract(value = "-> new", pure = true)
    static DyedItemColor.Builder dyedItemColor() {
        return ItemComponentTypesBridge.bridge().dyedItemColor();
    }

    @Contract(value = "-> new", pure = true)
    Color color();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<DyedItemColor> {
        @Contract(value = "_ -> this", mutates = "this")
        DyedItemColor.Builder color(Color var1);
    }
}
