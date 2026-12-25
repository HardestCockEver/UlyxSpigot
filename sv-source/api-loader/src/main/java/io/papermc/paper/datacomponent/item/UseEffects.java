package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface UseEffects {
    static UseEffects.Builder useEffects() {
        return ItemComponentTypesBridge.bridge().useEffects();
    }

    @Contract(pure = true)
    boolean canSprint();

    @Contract(pure = true)
    boolean interactVibrations();

    @Contract(pure = true)
    float speedMultiplier();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<UseEffects> {
        @Contract(value = "_ -> this", mutates = "this")
        UseEffects.Builder canSprint(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        UseEffects.Builder interactVibrations(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        UseEffects.Builder speedMultiplier(float var1);
    }
}
