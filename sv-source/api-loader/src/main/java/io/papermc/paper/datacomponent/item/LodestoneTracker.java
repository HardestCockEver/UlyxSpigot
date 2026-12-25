package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.bukkit.Location;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface LodestoneTracker {
    @Contract(value = "_, _ -> new", pure = true)
    static LodestoneTracker lodestoneTracker(@Nullable Location location, boolean tracked) {
        return lodestoneTracker().location(location).tracked(tracked).build();
    }

    @Contract(value = "-> new", pure = true)
    static LodestoneTracker.Builder lodestoneTracker() {
        return ItemComponentTypesBridge.bridge().lodestoneTracker();
    }

    @Contract(value = "-> new", pure = true)
    @Nullable Location location();

    @Contract(pure = true)
    boolean tracked();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<LodestoneTracker> {
        @Contract(value = "_ -> this", mutates = "this")
        LodestoneTracker.Builder location(@Nullable Location var1);

        @Contract(value = "_ -> this", mutates = "this")
        LodestoneTracker.Builder tracked(boolean var1);
    }
}
