package io.papermc.paper.datacomponent;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface DataComponentBuilder<C> {
    @Contract(value = "-> new", pure = true)
    C build();
}
