package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.List;
import org.bukkit.Color;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface PotionContents {
    @Contract(value = "-> new", pure = true)
    static PotionContents.Builder potionContents() {
        return ItemComponentTypesBridge.bridge().potionContents();
    }

    @Contract(pure = true)
    @Nullable PotionType potion();

    @Contract(pure = true)
    @Nullable Color customColor();

    @Contract(pure = true)
    @Unmodifiable List<PotionEffect> customEffects();

    @Contract(pure = true)
    @Nullable String customName();

    @Contract(pure = true)
    @Unmodifiable List<PotionEffect> allEffects();

    @Contract(pure = true)
    Color computeEffectiveColor();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<PotionContents> {
        @Contract(value = "_ -> this", mutates = "this")
        PotionContents.Builder potion(@Nullable PotionType var1);

        @Contract(value = "_ -> this", mutates = "this")
        PotionContents.Builder customColor(@Nullable Color var1);

        @Contract(value = "_ -> this", mutates = "this")
        PotionContents.Builder customName(@Nullable String var1);

        @Contract(value = "_ -> this", mutates = "this")
        PotionContents.Builder addCustomEffect(PotionEffect var1);

        @Contract(value = "_ -> this", mutates = "this")
        PotionContents.Builder addCustomEffects(List<PotionEffect> var1);
    }
}
