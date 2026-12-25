package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.jetbrains.annotations.NotNull;

public interface Bed extends Directional {
    @NotNull
    Bed.Part getPart();

    void setPart(@NotNull Bed.Part var1);

    boolean isOccupied();

    void setOccupied(boolean var1);

    public static enum Part {
        HEAD,
        FOOT;
    }
}
