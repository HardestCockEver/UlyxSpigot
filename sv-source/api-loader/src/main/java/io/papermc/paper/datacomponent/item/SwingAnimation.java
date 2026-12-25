package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface SwingAnimation {
    @Contract(value = "-> new", pure = true)
    static SwingAnimation.Builder swingAnimation() {
        return ItemComponentTypesBridge.bridge().swingAnimation();
    }

    @Contract(pure = true)
    SwingAnimation.Animation type();

    @Contract(pure = true)
    @Positive int duration();

    public static enum Animation {
        NONE,
        WHACK,
        STAB;
    }

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<SwingAnimation> {
        @Contract(value = "_ -> this", mutates = "this")
        SwingAnimation.Builder type(SwingAnimation.Animation var1);

        @Contract(value = "_ -> this", mutates = "this")
        SwingAnimation.Builder duration(@Positive int var1);
    }
}
