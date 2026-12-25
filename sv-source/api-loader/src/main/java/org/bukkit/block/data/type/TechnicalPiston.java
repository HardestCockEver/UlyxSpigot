package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.jetbrains.annotations.NotNull;

public interface TechnicalPiston extends Directional {
    @NotNull
    TechnicalPiston.Type getType();

    void setType(@NotNull TechnicalPiston.Type var1);

    public static enum Type {
        NORMAL,
        STICKY;
    }
}
