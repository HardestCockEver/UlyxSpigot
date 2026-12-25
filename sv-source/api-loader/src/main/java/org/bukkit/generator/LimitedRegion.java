package org.bukkit.generator;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.RegionAccessor;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

public interface LimitedRegion extends RegionAccessor {
    int getBuffer();

    boolean isInRegion(@NotNull Location var1);

    boolean isInRegion(int var1, int var2, int var3);

    @NotNull
    List<BlockState> getTileEntities();

    default void setBlockData(@NotNull Vector vector, @NotNull BlockData data) {
        this.setBlockData(vector.getBlockX(), vector.getBlockY(), vector.getBlockZ(), data);
    }

    void setBlockState(int var1, int var2, int var3, @NotNull BlockState var4);

    default void setBlockState(@NotNull Vector location, @NotNull BlockState state) {
        this.setBlockState(location.getBlockX(), location.getBlockY(), location.getBlockZ(), state);
    }

    @NotNull
    default BlockState getBlockState(@NotNull Vector location) {
        return this.getBlockState(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    void scheduleBlockUpdate(int var1, int var2, int var3);

    default void scheduleBlockUpdate(@NotNull Vector location) {
        this.scheduleBlockUpdate(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    void scheduleFluidUpdate(int var1, int var2, int var3);

    default void scheduleFluidUpdate(@NotNull Vector location) {
        this.scheduleFluidUpdate(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    @NotNull
    World getWorld();

    @NotNull
    default BlockData getBlockData(@NotNull Vector vector) {
        return this.getBlockData(vector.getBlockX(), vector.getBlockY(), vector.getBlockZ());
    }

    int getCenterChunkX();

    default int getCenterBlockX() {
        return this.getCenterChunkX() << 4;
    }

    int getCenterChunkZ();

    default int getCenterBlockZ() {
        return this.getCenterChunkZ() << 4;
    }
}
