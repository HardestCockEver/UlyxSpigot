package org.bukkit.util;

import org.bukkit.Location;
import org.bukkit.block.Biome;
import org.jetbrains.annotations.NotNull;

public interface BiomeSearchResult {
    @NotNull
    Biome getBiome();

    @NotNull
    Location getLocation();
}
