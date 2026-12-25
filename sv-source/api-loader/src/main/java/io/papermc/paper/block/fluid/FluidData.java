package io.papermc.paper.block.fluid;

import org.bukkit.Fluid;
import org.bukkit.Location;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Range;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface FluidData extends Cloneable {
    Fluid getFluidType();

    FluidData clone();

    Vector computeFlowDirection(Location var1);

    @Range(from = 0L, to = 8L) int getLevel();

    @Range(from = 0L, to = 1L) float computeHeight(Location var1);

    boolean isSource();
}
