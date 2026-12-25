package io.papermc.paper.datacomponent.item.blocksattacks;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.registry.set.RegistryKeySet;
import org.bukkit.damage.DamageType;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface DamageReduction {
    @Contract(value = "-> new", pure = true)
    static DamageReduction.Builder damageReduction() {
        return BlocksAttacksBridge.bridge().blocksAttacksDamageReduction();
    }

    @Nullable RegistryKeySet<DamageType> type();

    @Positive float horizontalBlockingAngle();

    float base();

    float factor();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<DamageReduction> {
        @Contract(value = "_ -> this", mutates = "this")
        DamageReduction.Builder type(RegistryKeySet<DamageType> var1);

        @Contract(value = "_ -> this", mutates = "this")
        DamageReduction.Builder horizontalBlockingAngle(@Positive float var1);

        @Contract(value = "_ -> this", mutates = "this")
        DamageReduction.Builder base(float var1);

        @Contract(value = "_ -> this", mutates = "this")
        DamageReduction.Builder factor(float var1);
    }
}
