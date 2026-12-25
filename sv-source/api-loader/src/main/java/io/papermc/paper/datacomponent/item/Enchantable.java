package io.papermc.paper.datacomponent.item;

import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface Enchantable {
    @Contract(value = "_ -> new", pure = true)
    static Enchantable enchantable(@Positive int level) {
        return ItemComponentTypesBridge.bridge().enchantable(level);
    }

    @Contract(pure = true)
    @Positive int value();
}
