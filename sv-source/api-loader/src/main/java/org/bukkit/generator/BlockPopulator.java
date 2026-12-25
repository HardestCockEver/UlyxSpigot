package org.bukkit.generator;

import java.util.Random;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

public abstract class BlockPopulator {
    @Deprecated(since = "1.17.1")
    public void populate(@NotNull World world, @NotNull Random random, @NotNull Chunk source) {
    }

    public void populate(@NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ, @NotNull LimitedRegion limitedRegion) {
    }
}
