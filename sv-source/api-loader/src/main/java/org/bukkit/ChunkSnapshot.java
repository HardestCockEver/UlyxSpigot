package org.bukkit;

import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface ChunkSnapshot {
    int getX();

    int getZ();

    @NotNull
    String getWorldName();

    @NotNull
    Material getBlockType(int var1, int var2, int var3);

    @NotNull
    BlockData getBlockData(int var1, int var2, int var3);

    @Deprecated(since = "1.6.2", forRemoval = true)
    int getData(int var1, int var2, int var3);

    int getBlockSkyLight(int var1, int var2, int var3);

    int getBlockEmittedLight(int var1, int var2, int var3);

    int getHighestBlockYAt(int var1, int var2);

    @Deprecated(since = "1.15")
    @NotNull
    Biome getBiome(int var1, int var2);

    @NotNull
    Biome getBiome(int var1, int var2, int var3);

    @Deprecated(since = "1.15")
    double getRawBiomeTemperature(int var1, int var2);

    double getRawBiomeTemperature(int var1, int var2, int var3);

    long getCaptureFullTime();

    boolean isSectionEmpty(int var1);

    boolean contains(@NotNull BlockData var1);

    boolean contains(@NotNull Biome var1);
}
