package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.BuildableDataComponent;
import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import java.util.List;
import net.kyori.adventure.key.Key;
import org.checkerframework.checker.index.qual.NonNegative;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface Consumable extends BuildableDataComponent<Consumable, Consumable.Builder> {
    @Contract(value = "-> new", pure = true)
    static Consumable.Builder consumable() {
        return ItemComponentTypesBridge.bridge().consumable();
    }

    @Contract(pure = true)
    @NonNegative float consumeSeconds();

    @Contract(pure = true)
    ItemUseAnimation animation();

    @Contract(pure = true)
    Key sound();

    @Contract(pure = true)
    boolean hasConsumeParticles();

    @Contract(pure = true)
    @Unmodifiable List<ConsumeEffect> consumeEffects();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<Consumable> {
        @Contract(value = "_ -> this", mutates = "this")
        Consumable.Builder consumeSeconds(@NonNegative float var1);

        @Contract(value = "_ -> this", mutates = "this")
        Consumable.Builder animation(ItemUseAnimation var1);

        @Contract(value = "_ -> this", mutates = "this")
        Consumable.Builder sound(Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        Consumable.Builder hasConsumeParticles(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        Consumable.Builder effects(List<ConsumeEffect> var1);

        @Contract(value = "_ -> this", mutates = "this")
        Consumable.Builder addEffect(ConsumeEffect var1);

        @Contract(value = "_ -> this", mutates = "this")
        Consumable.Builder addEffects(List<ConsumeEffect> var1);
    }
}
