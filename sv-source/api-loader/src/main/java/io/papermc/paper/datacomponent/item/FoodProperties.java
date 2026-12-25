package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.BuildableDataComponent;
import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.checkerframework.checker.index.qual.NonNegative;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface FoodProperties extends BuildableDataComponent<FoodProperties, FoodProperties.Builder> {
    @Contract(value = "-> new", pure = true)
    static FoodProperties.Builder food() {
        return ItemComponentTypesBridge.bridge().food();
    }

    @Contract(pure = true)
    @NonNegative int nutrition();

    @Contract(pure = true)
    float saturation();

    @Contract(pure = true)
    boolean canAlwaysEat();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<FoodProperties> {
        @Contract(value = "_ -> this", mutates = "this")
        FoodProperties.Builder canAlwaysEat(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        FoodProperties.Builder saturation(float var1);

        @Contract(value = "_ -> this", mutates = "this")
        FoodProperties.Builder nutrition(@NonNegative int var1);
    }
}
