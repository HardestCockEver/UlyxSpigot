package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Powerable;
import org.jetbrains.annotations.NotNull;

public interface Comparator extends Directional, Powerable {
    @NotNull
    Comparator.Mode getMode();

    void setMode(@NotNull Comparator.Mode var1);

    public static enum Mode {
        COMPARE,
        SUBTRACT;
    }
}
