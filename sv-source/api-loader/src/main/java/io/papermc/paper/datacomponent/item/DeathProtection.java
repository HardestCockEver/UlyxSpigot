package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import java.util.List;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface DeathProtection {
    @Contract(value = "_ -> new", pure = true)
    static DeathProtection deathProtection(List<ConsumeEffect> deathEffects) {
        return deathProtection().addEffects(deathEffects).build();
    }

    @Contract(value = "-> new", pure = true)
    static DeathProtection.Builder deathProtection() {
        return ItemComponentTypesBridge.bridge().deathProtection();
    }

    @Contract(value = "-> new", pure = true)
    @Unmodifiable List<ConsumeEffect> deathEffects();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<DeathProtection> {
        @Contract(value = "_ -> this", mutates = "this")
        DeathProtection.Builder addEffect(ConsumeEffect var1);

        @Contract(value = "_ -> this", mutates = "this")
        DeathProtection.Builder addEffects(List<ConsumeEffect> var1);
    }
}
