package org.bukkit.block;

import org.bukkit.DyeColor;
import org.bukkit.UndefinedNullability;
import org.bukkit.material.Colorable;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public interface Bed extends TileState, Colorable {
    @NotNull
    @Override
    DyeColor getColor();

    @Deprecated(forRemoval = true)
    @Contract("_ -> fail")
    @Override
    void setColor(@UndefinedNullability("not supported") DyeColor var1);
}
