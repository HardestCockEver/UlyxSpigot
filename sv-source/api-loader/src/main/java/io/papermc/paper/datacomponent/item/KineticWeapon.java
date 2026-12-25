package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import net.kyori.adventure.key.Key;
import org.checkerframework.checker.index.qual.NonNegative;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface KineticWeapon {
    @Contract(value = "-> new", pure = true)
    static KineticWeapon.Builder kineticWeapon() {
        return ItemComponentTypesBridge.bridge().kineticWeapon();
    }

    @Contract(value = "_, _, _ -> new", pure = true)
    static KineticWeapon.Condition condition(@NonNegative int maxDurationTicks, float minSpeed, float minRelativeSpeed) {
        return ItemComponentTypesBridge.bridge().kineticWeaponCondition(maxDurationTicks, minSpeed, minRelativeSpeed);
    }

    @Contract(pure = true)
    @NonNegative int contactCooldownTicks();

    @Contract(pure = true)
    @NonNegative int delayTicks();

    @Contract(pure = true)
    KineticWeapon.@Nullable Condition dismountConditions();

    @Contract(pure = true)
    KineticWeapon.@Nullable Condition knockbackConditions();

    @Contract(pure = true)
    KineticWeapon.@Nullable Condition damageConditions();

    float forwardMovement();

    float damageMultiplier();

    @Contract(pure = true)
    @Nullable Key sound();

    @Contract(pure = true)
    @Nullable Key hitSound();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<KineticWeapon> {
        @Contract(value = "_ -> this", mutates = "this")
        KineticWeapon.Builder contactCooldownTicks(@NonNegative int var1);

        @Contract(value = "_ -> this", mutates = "this")
        KineticWeapon.Builder delayTicks(@NonNegative int var1);

        @Contract(value = "_ -> this", mutates = "this")
        KineticWeapon.Builder dismountConditions(KineticWeapon.@Nullable Condition var1);

        @Contract(value = "_ -> this", mutates = "this")
        KineticWeapon.Builder knockbackConditions(KineticWeapon.@Nullable Condition var1);

        @Contract(value = "_ -> this", mutates = "this")
        KineticWeapon.Builder damageConditions(KineticWeapon.@Nullable Condition var1);

        @Contract(value = "_ -> this", mutates = "this")
        KineticWeapon.Builder forwardMovement(float var1);

        @Contract(value = "_ -> this", mutates = "this")
        KineticWeapon.Builder damageMultiplier(float var1);

        @Contract(value = "_ -> this", mutates = "this")
        KineticWeapon.Builder sound(@Nullable Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        KineticWeapon.Builder hitSound(@Nullable Key var1);
    }

    public interface Condition {
        @Contract(pure = true)
        @NonNegative int maxDurationTicks();

        @Contract(pure = true)
        float minSpeed();

        @Contract(pure = true)
        float minRelativeSpeed();
    }
}
