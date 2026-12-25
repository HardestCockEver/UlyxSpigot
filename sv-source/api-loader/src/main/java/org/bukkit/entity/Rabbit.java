package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface Rabbit extends Animals {
    @NotNull
    Rabbit.Type getRabbitType();

    void setRabbitType(@NotNull Rabbit.Type var1);

    void setMoreCarrotTicks(int var1);

    int getMoreCarrotTicks();

    public static enum Type {
        BROWN,
        WHITE,
        BLACK,
        BLACK_AND_WHITE,
        GOLD,
        SALT_AND_PEPPER,
        THE_KILLER_BUNNY;
    }
}
