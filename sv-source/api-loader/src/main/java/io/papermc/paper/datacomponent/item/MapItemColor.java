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
public interface MapItemColor {
    @Contract(value = "-> new", pure = true)
    static MapItemColor.Builder mapItemColor() {
        return ItemComponentTypesBridge.bridge().mapItemColor();
    }

    Color color();

    @NonExtendable
    public interface Builder extends DataComponentBuilder<MapItemColor> {
        @Contract(value = "_ -> this", mutates = "this")
        MapItemColor.Builder color(Color var1);
    }
}
