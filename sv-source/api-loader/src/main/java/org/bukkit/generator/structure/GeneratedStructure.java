package org.bukkit.generator.structure;

import java.util.Collection;
import org.bukkit.persistence.PersistentDataHolder;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;

public interface GeneratedStructure extends PersistentDataHolder {
    @NotNull
    BoundingBox getBoundingBox();

    @NotNull
    Structure getStructure();

    @NotNull
    Collection<StructurePiece> getPieces();
}
