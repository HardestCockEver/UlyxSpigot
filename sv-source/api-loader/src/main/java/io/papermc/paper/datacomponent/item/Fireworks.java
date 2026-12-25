package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.List;
import org.bukkit.FireworkEffect;
import org.checkerframework.common.value.qual.IntRange;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface Fireworks {
    @Contract(value = "_, _ -> new", pure = true)
    static Fireworks fireworks(List<FireworkEffect> effects, int flightDuration) {
        return fireworks().addEffects(effects).flightDuration(flightDuration).build();
    }

    @Contract(value = "-> new", pure = true)
    static Fireworks.Builder fireworks() {
        return ItemComponentTypesBridge.bridge().fireworks();
    }

    @Contract(pure = true)
    @Unmodifiable List<FireworkEffect> effects();

    @Contract(pure = true)
    @IntRange(from = 0L, to = 255L) int flightDuration();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<Fireworks> {
        @Contract(value = "_ -> this", mutates = "this")
        Fireworks.Builder flightDuration(@IntRange(from = 0L, to = 255L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        Fireworks.Builder addEffect(FireworkEffect var1);

        @Contract(value = "_ -> this", mutates = "this")
        Fireworks.Builder addEffects(List<FireworkEffect> var1);
    }
}
