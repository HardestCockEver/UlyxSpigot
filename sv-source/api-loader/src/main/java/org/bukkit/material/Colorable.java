package org.bukkit.material;

import org.bukkit.DyeColor;
import org.bukkit.UndefinedNullability;
import org.jetbrains.annotations.Nullable;

public interface Colorable {
    @Nullable
    DyeColor getColor();

    void setColor(@UndefinedNullability("defined by subclass") DyeColor var1);
}
