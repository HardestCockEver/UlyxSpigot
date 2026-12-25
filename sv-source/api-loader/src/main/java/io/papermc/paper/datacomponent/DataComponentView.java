package io.papermc.paper.datacomponent;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@NonExtendable
public interface DataComponentView {
    @Contract(pure = true)
    @Experimental
    <T> @Nullable T getData(DataComponentType.Valued<T> var1);

    @Contract(value = "_, !null -> !null", pure = true)
    @Experimental
    <T> @Nullable T getDataOrDefault(DataComponentType.Valued<? extends T> var1, @Nullable T var2);

    @Contract(pure = true)
    @Experimental
    boolean hasData(DataComponentType var1);
}
