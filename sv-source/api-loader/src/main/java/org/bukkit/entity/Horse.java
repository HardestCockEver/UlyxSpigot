package org.bukkit.entity;

import org.bukkit.inventory.HorseInventory;
import org.jetbrains.annotations.NotNull;

public interface Horse extends AbstractHorse {
    @NotNull
    Horse.Color getColor();

    void setColor(@NotNull Horse.Color var1);

    @NotNull
    Horse.Style getStyle();

    void setStyle(@NotNull Horse.Style var1);

    @Deprecated(since = "1.11", forRemoval = true)
    boolean isCarryingChest();

    @Deprecated(since = "1.11", forRemoval = true)
    void setCarryingChest(boolean var1);

    @NotNull
    HorseInventory getInventory();

    public static enum Color {
        WHITE,
        CREAMY,
        CHESTNUT,
        BROWN,
        BLACK,
        GRAY,
        DARK_BROWN;
    }

    public static enum Style {
        NONE,
        WHITE,
        WHITEFIELD,
        WHITE_DOTS,
        BLACK_DOTS;
    }

    @Deprecated(since = "1.11")
    public static enum Variant {
        HORSE,
        DONKEY,
        MULE,
        UNDEAD_HORSE,
        SKELETON_HORSE,
        LLAMA,
        CAMEL;
    }
}
