package org.bukkit.generator.structure;

import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

public interface StructurePiece {
    @NotNull
    BoundingBox getBoundingBox();
}
