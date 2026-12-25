package io.papermc.paper.datacomponent;

import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@NonExtendable
public interface DataComponentHolder extends DataComponentView {
    @Experimental
    <T> void setData(DataComponentType.Valued<T> var1, DataComponentBuilder<T> var2);

    @Experimental
    <T> void setData(DataComponentType.Valued<T> var1, T var2);

    @Experimental
    void setData(DataComponentType.NonValued var1);
}
