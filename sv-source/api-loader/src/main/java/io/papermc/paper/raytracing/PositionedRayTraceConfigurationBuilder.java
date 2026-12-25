package io.papermc.paper.raytracing;

import java.util.function.Predicate;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.util.Vector;
import org.checkerframework.checker.index.qual.NonNegative;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface PositionedRayTraceConfigurationBuilder {
    @Contract(value = "_ -> this", mutates = "this")
    PositionedRayTraceConfigurationBuilder start(Location var1);

    @Contract(value = "_ -> this", mutates = "this")
    PositionedRayTraceConfigurationBuilder direction(Vector var1);

    @Contract(value = "_ -> this", mutates = "this")
    PositionedRayTraceConfigurationBuilder maxDistance(@NonNegative double var1);

    @Contract(value = "_ -> this", mutates = "this")
    PositionedRayTraceConfigurationBuilder fluidCollisionMode(FluidCollisionMode var1);

    @Contract(value = "_ -> this", mutates = "this")
    PositionedRayTraceConfigurationBuilder blockCollisionMode(BlockCollisionMode var1);

    @Contract(value = "_ -> this", mutates = "this")
    PositionedRayTraceConfigurationBuilder ignorePassableBlocks(boolean var1);

    @Contract(value = "_ -> this", mutates = "this")
    PositionedRayTraceConfigurationBuilder raySize(@NonNegative double var1);

    @Contract(value = "_ -> this", mutates = "this")
    PositionedRayTraceConfigurationBuilder entityFilter(Predicate<? super Entity> var1);

    @Contract(value = "_ -> this", mutates = "this")
    PositionedRayTraceConfigurationBuilder blockFilter(Predicate<? super Block> var1);

    @Contract(value = "_, _ -> this", mutates = "this")
    PositionedRayTraceConfigurationBuilder targets(RayTraceTarget var1, RayTraceTarget... var2);
}
