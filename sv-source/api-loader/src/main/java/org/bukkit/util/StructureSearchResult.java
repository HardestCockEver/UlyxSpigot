package org.bukkit.util;

import org.bukkit.Location;
import org.bukkit.generator.structure.Structure;
import org.jetbrains.annotations.NotNull;

public interface StructureSearchResult {
    @NotNull
    Structure getStructure();

    @NotNull
    Location getLocation();
}
