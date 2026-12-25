package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.potion.SuspiciousEffectEntry;
import java.util.Collection;
import java.util.List;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface SuspiciousStewEffects {
    @Contract(value = "_ -> new", pure = true)
    static SuspiciousStewEffects suspiciousStewEffects(Collection<SuspiciousEffectEntry> effects) {
        return suspiciousStewEffects().addAll(effects).build();
    }

    @Contract(value = "-> new", pure = true)
    static SuspiciousStewEffects.Builder suspiciousStewEffects() {
        return ItemComponentTypesBridge.bridge().suspiciousStewEffects();
    }

    @Contract(pure = true)
    @Unmodifiable List<SuspiciousEffectEntry> effects();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<SuspiciousStewEffects> {
        @Contract(value = "_ -> this", mutates = "this")
        SuspiciousStewEffects.Builder add(SuspiciousEffectEntry var1);

        @Contract(value = "_ -> this", mutates = "this")
        SuspiciousStewEffects.Builder addAll(Collection<SuspiciousEffectEntry> var1);
    }
}
