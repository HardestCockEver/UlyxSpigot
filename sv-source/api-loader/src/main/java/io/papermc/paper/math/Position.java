package io.papermc.paper.math;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
public interface Position {
    FinePosition FINE_ZERO = new FinePositionImpl(0.0, 0.0, 0.0);
    BlockPosition BLOCK_ZERO = new BlockPositionImpl(0, 0, 0);

    int blockX();

    int blockY();

    int blockZ();

    double x();

    double y();

    double z();

    boolean isBlock();

    boolean isFine();

    default boolean isFinite() {
        return Double.isFinite(this.x()) && Double.isFinite(this.y()) && Double.isFinite(this.z());
    }

    Position offset(int var1, int var2, int var3);

    FinePosition offset(double var1, double var3, double var5);

    @Contract(value = "-> new", pure = true)
    default FinePosition toCenter() {
        return new FinePositionImpl(this.blockX() + 0.5, this.blockY() + 0.5, this.blockZ() + 0.5);
    }

    @Contract(pure = true)
    BlockPosition toBlock();

    @Contract(value = "-> new", pure = true)
    default Vector toVector() {
        return new Vector(this.x(), this.y(), this.z());
    }

    @Contract(value = "_ -> new", pure = true)
    default Location toLocation(World world) {
        return new Location(world, this.x(), this.y(), this.z());
    }

    @Contract(value = "_, _, _ -> new", pure = true)
    static BlockPosition block(int x, int y, int z) {
        return new BlockPositionImpl(x, y, z);
    }

    @Contract(value = "_ -> new", pure = true)
    static BlockPosition block(Location location) {
        return new BlockPositionImpl(location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    @Contract(value = "_, _, _ -> new", pure = true)
    static FinePosition fine(double x, double y, double z) {
        return new FinePositionImpl(x, y, z);
    }

    @Contract(value = "_ -> new", pure = true)
    static FinePosition fine(Location location) {
        return new FinePositionImpl(location.getX(), location.getY(), location.getZ());
    }
}
