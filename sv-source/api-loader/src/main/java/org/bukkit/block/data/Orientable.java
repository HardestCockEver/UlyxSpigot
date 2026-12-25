package org.bukkit.block.data;

import java.util.Set;
import org.bukkit.Axis;
import org.jetbrains.annotations.NotNull;

public interface Orientable extends BlockData {
    @NotNull
    Axis getAxis();

    void setAxis(@NotNull Axis var1);

    @NotNull
    Set<Axis> getAxes();
}
