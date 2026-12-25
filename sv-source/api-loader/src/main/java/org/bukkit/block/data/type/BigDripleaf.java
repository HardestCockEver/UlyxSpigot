package org.bukkit.block.data.type;

import org.jetbrains.annotations.NotNull;

public interface BigDripleaf extends Dripleaf {
    @NotNull
    BigDripleaf.Tilt getTilt();

    void setTilt(@NotNull BigDripleaf.Tilt var1);

    public static enum Tilt {
        NONE,
        UNSTABLE,
        PARTIAL,
        FULL;
    }
}
