package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.Map;
import org.bukkit.map.MapCursor;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface MapDecorations {
    @Contract(value = "_ -> new", pure = true)
    static MapDecorations mapDecorations(Map<String, MapDecorations.DecorationEntry> entries) {
        return mapDecorations().putAll(entries).build();
    }

    @Contract(value = "-> new", pure = true)
    static MapDecorations.Builder mapDecorations() {
        return ItemComponentTypesBridge.bridge().mapDecorations();
    }

    @Contract(value = "_, _, _, _ -> new", pure = true)
    static MapDecorations.DecorationEntry decorationEntry(MapCursor.Type type, double x, double z, float rotation) {
        return ItemComponentTypesBridge.bridge().decorationEntry(type, x, z, rotation);
    }

    @Contract(pure = true)
    MapDecorations.@Nullable DecorationEntry decoration(String var1);

    @Contract(pure = true)
    @Unmodifiable Map<String, MapDecorations.DecorationEntry> decorations();

    @NonExtendable
    @Experimental
    public interface Builder extends DataComponentBuilder<MapDecorations> {
        @Contract(value = "_, _ -> this", mutates = "this")
        MapDecorations.Builder put(String var1, MapDecorations.DecorationEntry var2);

        @Contract(value = "_ -> this", mutates = "this")
        MapDecorations.Builder putAll(Map<String, MapDecorations.DecorationEntry> var1);
    }

    @Experimental
    @NonExtendable
    public interface DecorationEntry {
        @Contract(pure = true)
        MapCursor.Type type();

        @Contract(pure = true)
        double x();

        @Contract(pure = true)
        double z();

        @Contract(pure = true)
        float rotation();
    }
}
