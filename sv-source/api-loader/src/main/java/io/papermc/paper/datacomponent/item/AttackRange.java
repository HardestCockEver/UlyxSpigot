package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface AttackRange {
    @Contract(value = "-> new", pure = true)
    static AttackRange.Builder attackRange() {
        return ItemComponentTypesBridge.bridge().attackRange();
    }

    @Contract(pure = true)
    @Range(from = 0L, to = 64L) float minReach();

    @Contract(pure = true)
    @Range(from = 0L, to = 64L) float maxReach();

    @Contract(pure = true)
    @Range(from = 0L, to = 64L) float minCreativeReach();

    @Contract(pure = true)
    @Range(from = 0L, to = 64L) float maxCreativeReach();

    @Contract(pure = true)
    @Range(from = 0L, to = 1L) float hitboxMargin();

    @Contract(pure = true)
    @Range(from = 0L, to = 2L) float mobFactor();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<AttackRange> {
        @Contract(value = "_ -> this", mutates = "this")
        AttackRange.Builder minReach(@Range(from = 0L, to = 64L) float var1);

        @Contract(value = "_ -> this", mutates = "this")
        AttackRange.Builder maxReach(@Range(from = 0L, to = 64L) float var1);

        @Contract(value = "_ -> this", mutates = "this")
        AttackRange.Builder minCreativeReach(@Range(from = 0L, to = 64L) float var1);

        @Contract(value = "_ -> this", mutates = "this")
        AttackRange.Builder maxCreativeReach(@Range(from = 0L, to = 64L) float var1);

        @Contract(value = "_ -> this", mutates = "this")
        AttackRange.Builder hitboxMargin(@Range(from = 0L, to = 1L) float var1);

        @Contract(value = "_ -> this", mutates = "this")
        AttackRange.Builder mobFactor(@Range(from = 0L, to = 2L) float var1);
    }
}
