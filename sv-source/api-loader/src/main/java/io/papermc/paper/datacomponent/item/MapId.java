package io.papermc.paper.datacomponent.item;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@NonExtendable
@Experimental
public interface MapId {
    @Contract(value = "_ -> new", pure = true)
    static MapId mapId(int id) {
        return ItemComponentTypesBridge.bridge().mapId(id);
    }

    @Contract(pure = true)
    int id();
}
