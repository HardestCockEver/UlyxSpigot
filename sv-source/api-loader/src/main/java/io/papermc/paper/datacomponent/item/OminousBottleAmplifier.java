package io.papermc.paper.datacomponent.item;

import org.checkerframework.common.value.qual.IntRange;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface OminousBottleAmplifier {
    @Contract(value = "_ -> new", pure = true)
    static OminousBottleAmplifier amplifier(@IntRange(from = 0L, to = 4L) int amplifier) {
        return ItemComponentTypesBridge.bridge().ominousBottleAmplifier(amplifier);
    }

    @Contract(pure = true)
    @IntRange(from = 0L, to = 4L) int amplifier();
}
