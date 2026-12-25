package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.List;
import org.bukkit.Color;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface CustomModelData {
    @Contract(value = "-> new", pure = true)
    static CustomModelData.Builder customModelData() {
        return ItemComponentTypesBridge.bridge().customModelData();
    }

    @Contract(pure = true)
    @Unmodifiable List<Float> floats();

    @Contract(pure = true)
    @Unmodifiable List<Boolean> flags();

    @Contract(pure = true)
    @Unmodifiable List<String> strings();

    @Contract(pure = true)
    @Unmodifiable List<Color> colors();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<CustomModelData> {
        @Contract(value = "_ -> this", mutates = "this")
        CustomModelData.Builder addFloat(float var1);

        @Contract(value = "_ -> this", mutates = "this")
        CustomModelData.Builder addFloats(List<Float> var1);

        @Contract(value = "_ -> this", mutates = "this")
        CustomModelData.Builder addFlag(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        CustomModelData.Builder addFlags(List<Boolean> var1);

        @Contract(value = "_ -> this", mutates = "this")
        CustomModelData.Builder addString(String var1);

        @Contract(value = "_ -> this", mutates = "this")
        CustomModelData.Builder addStrings(List<String> var1);

        @Contract(value = "_ -> this", mutates = "this")
        CustomModelData.Builder addColor(Color var1);

        @Contract(value = "_ -> this", mutates = "this")
        CustomModelData.Builder addColors(List<Color> var1);
    }
}
