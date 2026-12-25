package org.bukkit.util;

import java.util.Collection;
import org.jetbrains.annotations.NotNull;

public interface VoxelShape {
    @NotNull
    Collection<BoundingBox> getBoundingBoxes();

    boolean overlaps(@NotNull BoundingBox var1);
}
