package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface UseCooldown {
    @Contract(value = "_ -> new", pure = true)
    static UseCooldown.Builder useCooldown(float seconds) {
        return ItemComponentTypesBridge.bridge().useCooldown(seconds);
    }

    @Contract(pure = true)
    float seconds();

    @Contract(pure = true)
    @Nullable Key cooldownGroup();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<UseCooldown> {
        @Contract(value = "_ -> this", mutates = "this")
        UseCooldown.Builder cooldownGroup(@Nullable Key var1);
    }
}
