package org.bukkit.block.banner;

import com.google.common.base.Preconditions;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.util.OldEnum;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.ScheduledForRemoval;

public interface PatternType extends OldEnum<PatternType>, Keyed {
    PatternType BASE = getType("base");
    PatternType BORDER = getType("border");
    PatternType BRICKS = getType("bricks");
    PatternType CIRCLE = getType("circle");
    PatternType CREEPER = getType("creeper");
    PatternType CROSS = getType("cross");
    PatternType CURLY_BORDER = getType("curly_border");
    PatternType DIAGONAL_LEFT = getType("diagonal_left");
    PatternType DIAGONAL_RIGHT = getType("diagonal_right");
    PatternType DIAGONAL_UP_LEFT = getType("diagonal_up_left");
    PatternType DIAGONAL_UP_RIGHT = getType("diagonal_up_right");
    PatternType FLOW = getType("flow");
    PatternType FLOWER = getType("flower");
    PatternType GLOBE = getType("globe");
    PatternType GRADIENT = getType("gradient");
    PatternType GRADIENT_UP = getType("gradient_up");
    PatternType GUSTER = getType("guster");
    PatternType HALF_HORIZONTAL = getType("half_horizontal");
    PatternType HALF_HORIZONTAL_BOTTOM = getType("half_horizontal_bottom");
    PatternType HALF_VERTICAL = getType("half_vertical");
    PatternType HALF_VERTICAL_RIGHT = getType("half_vertical_right");
    PatternType MOJANG = getType("mojang");
    PatternType PIGLIN = getType("piglin");
    PatternType RHOMBUS = getType("rhombus");
    PatternType SKULL = getType("skull");
    PatternType SMALL_STRIPES = getType("small_stripes");
    PatternType SQUARE_BOTTOM_LEFT = getType("square_bottom_left");
    PatternType SQUARE_BOTTOM_RIGHT = getType("square_bottom_right");
    PatternType SQUARE_TOP_LEFT = getType("square_top_left");
    PatternType SQUARE_TOP_RIGHT = getType("square_top_right");
    PatternType STRAIGHT_CROSS = getType("straight_cross");
    PatternType STRIPE_BOTTOM = getType("stripe_bottom");
    PatternType STRIPE_CENTER = getType("stripe_center");
    PatternType STRIPE_DOWNLEFT = getType("stripe_downleft");
    PatternType STRIPE_DOWNRIGHT = getType("stripe_downright");
    PatternType STRIPE_LEFT = getType("stripe_left");
    PatternType STRIPE_MIDDLE = getType("stripe_middle");
    PatternType STRIPE_RIGHT = getType("stripe_right");
    PatternType STRIPE_TOP = getType("stripe_top");
    PatternType TRIANGLE_BOTTOM = getType("triangle_bottom");
    PatternType TRIANGLE_TOP = getType("triangle_top");
    PatternType TRIANGLES_BOTTOM = getType("triangles_bottom");
    PatternType TRIANGLES_TOP = getType("triangles_top");

    @Deprecated(since = "1.20.5", forRemoval = true)
    @Override
    default @NotNull Key key() {
        return Keyed.super.key();
    }

    @Deprecated(since = "1.20.5", forRemoval = true)
    @NotNull
    @Override
    NamespacedKey getKey();

    @Deprecated(since = "1.20.4", forRemoval = true)
    @NotNull
    String getIdentifier();

    @Deprecated(since = "1.20.4", forRemoval = true)
    @Contract("null -> null")
    @Nullable
    static PatternType getByIdentifier(@Nullable String identifier) {
        if (identifier == null) {
            return null;
        } else {
            for (PatternType type : RegistryAccess.registryAccess().getRegistry(RegistryKey.BANNER_PATTERN)) {
                if (identifier.equals(type.getIdentifier())) {
                    return type;
                }
            }

            return null;
        }
    }

    @NotNull
    private static PatternType getType(@NotNull @Value String key) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.BANNER_PATTERN).getOrThrow(Key.key("minecraft", key));
    }

    @Deprecated(since = "1.21", forRemoval = true)
    @NotNull
    @ScheduledForRemoval(inVersion = "1.22")
    static PatternType valueOf(@NotNull String name) {
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        PatternType type = key == null ? null : RegistryAccess.registryAccess().getRegistry(RegistryKey.BANNER_PATTERN).get(key);
        Preconditions.checkArgument(type != null, "No pattern type found with the name %s", name);
        return type;
    }

    @Deprecated(since = "1.21", forRemoval = true)
    @NotNull
    @ScheduledForRemoval(inVersion = "1.22")
    static PatternType[] values() {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.BANNER_PATTERN).stream().toArray(PatternType[]::new);
    }
}
