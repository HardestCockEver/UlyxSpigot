package io.papermc.paper.datacomponent.item.blocksattacks;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.checkerframework.checker.index.qual.NonNegative;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface ItemDamageFunction {
    @Contract(value = "-> new", pure = true)
    static ItemDamageFunction.Builder itemDamageFunction() {
        return BlocksAttacksBridge.bridge().blocksAttacksItemDamageFunction();
    }

    @NonNegative float threshold();

    float base();

    float factor();

    int damageToApply(float var1);

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<ItemDamageFunction> {
        @Contract(value = "_ -> this", mutates = "this")
        ItemDamageFunction.Builder threshold(@NonNegative float var1);

        @Contract(value = "_ -> this", mutates = "this")
        ItemDamageFunction.Builder base(float var1);

        @Contract(value = "_ -> this", mutates = "this")
        ItemDamageFunction.Builder factor(float var1);
    }
}
