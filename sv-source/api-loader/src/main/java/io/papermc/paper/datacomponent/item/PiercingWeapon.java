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
public interface PiercingWeapon {
    static PiercingWeapon.Builder piercingWeapon() {
        return ItemComponentTypesBridge.bridge().piercingWeapon();
    }

    boolean dealsKnockback();

    boolean dismounts();

    @Nullable Key sound();

    @Nullable Key hitSound();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<PiercingWeapon> {
        @Contract(value = "_ -> this", mutates = "this")
        PiercingWeapon.Builder dealsKnockback(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        PiercingWeapon.Builder dismounts(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        PiercingWeapon.Builder sound(@Nullable Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        PiercingWeapon.Builder hitSound(@Nullable Key var1);
    }
}
